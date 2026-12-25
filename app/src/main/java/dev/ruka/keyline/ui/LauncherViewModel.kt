package dev.ruka.keyline.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import dev.ruka.keyline.data.apps.AppActions
import dev.ruka.keyline.data.apps.AppsSnapshot
import dev.ruka.keyline.data.apps.InstalledAppsRepository
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import dev.ruka.keyline.BuildConfig
import dev.ruka.keyline.R
import dev.ruka.keyline.data.calendar.CalendarRepository
import dev.ruka.keyline.data.contacts.ContactHit
import dev.ruka.keyline.data.contacts.ContactsRepository
import dev.ruka.keyline.domain.backup.ConfigBackup
import dev.ruka.keyline.domain.search.QuickCalculator
import java.text.SimpleDateFormat
import java.util.Date
import dev.ruka.keyline.data.prefs.PreferencesRepository
import dev.ruka.keyline.data.settings.SettingsAvailability
import dev.ruka.keyline.data.settings.settingsTitleRes
import dev.ruka.keyline.data.usage.UsageRepository
import dev.ruka.keyline.domain.home.FrequentApps
import dev.ruka.keyline.domain.home.HomeGridCache
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.nav.ActionRows
import dev.ruka.keyline.domain.nav.Effect
import dev.ruka.keyline.domain.nav.NavContext
import dev.ruka.keyline.domain.nav.NavReducer
import dev.ruka.keyline.domain.nav.NavState
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.domain.nav.SettingsRows
import dev.ruka.keyline.domain.nav.goHome
import dev.ruka.keyline.domain.search.FuzzyRanker
import dev.ruka.keyline.domain.search.PreparedSearch
import dev.ruka.keyline.domain.search.Ranker
import dev.ruka.keyline.domain.search.SearchAutoOpen
import dev.ruka.keyline.domain.search.SettingsIndex
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetChoice
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.domain.widget.WidgetSpan
import dev.ruka.keyline.update.IntentOrNull
import dev.ruka.keyline.update.UpdateBus
import dev.ruka.keyline.update.UpdateCoordinator
import dev.ruka.keyline.update.UpdateNotifier
import dev.ruka.keyline.update.UpdateScheduler
import dev.ruka.keyline.update.UpdateStatus
import dev.ruka.keyline.widget.AllocateResult
import dev.ruka.keyline.widget.WidgetController
import dev.ruka.keyline.widget.WidgetStyle
import dev.ruka.keyline.widget.WidgetViews
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class LauncherViewModel(
    private val app: Application,
    private val repository: InstalledAppsRepository,
    private val preferencesRepository: PreferencesRepository,
    private val actions: AppActions,
    private val widgets: WidgetController = WidgetController(app),
    private val calendar: CalendarRepository = CalendarRepository(app),
    private val usage: UsageRepository = UsageRepository(app),
    private val contacts: ContactsRepository = ContactsRepository(app),
    private val ranker: Ranker = FuzzyRanker,
) : ViewModel(), LauncherActions {
    private val _state = MutableStateFlow(LauncherUiState())
    val state: StateFlow<LauncherUiState> = _state.asStateFlow()

    private val _requests = MutableSharedFlow<HostRequest>(extraBufferCapacity = 4)
    val requests: SharedFlow<HostRequest> = _requests.asSharedFlow()

    val widgetHost get() = widgets.host
    val widgetPreviews get() = widgets.previews

    private var visibleApps: List<AppRecord> = emptyList()
    private var keyOverlay: ((KeyCommand) -> Boolean)? = null

    override fun setKeyOverlay(handler: ((KeyCommand) -> Boolean)?) {
        keyOverlay = handler
    }
    private var allApps: List<AppRecord> = emptyList()
    private var usageMillis: Map<String, Long> = emptyMap()
    private var seedStarted = false
    private var pending: PendingWidget? = null
    private var startChecked = false
    private var installWhenPermitted = false
    private var launchedQuery: String? = null
    private var settingsResolved: Map<String, String> = emptyMap()
    private var settingsLocale: String? = null
    private var settingsLocales: android.os.LocaleList? = null
    private var settingsPrepared: SettingsIndex.Prepared? = null
    private var indexedApps: List<AppRecord>? = null
    private var preparedApps: PreparedSearch? = null
    private var appsByKey: Map<String, AppRecord> = emptyMap()
    private val homeGrid = HomeGridCache()
    private var contactsJob: kotlinx.coroutines.Job? = null
    private var lastContactsQuery: String = ""

    init {
        viewModelScope.launch {
            try {
                combine(repository.observe(), preferencesRepository.preferences) { snapshot, prefs ->
                    snapshot to prefs
                }.collect { (snapshot, prefs) ->
                    try {
                        publish(snapshot, prefs)
                    } catch (_: Throwable) {
                    }
                }
            } catch (_: Throwable) {
            }
        }
        viewModelScope.launch {
            UpdateBus.offer.collect { offer ->
                _state.value = _state.value.copy(updateOffer = offer)
            }
        }
        viewModelScope.launch {
            UpdateBus.status.collect { status ->
                _state.value = _state.value.copy(updateStatus = status)
            }
        }
        viewModelScope.launch {
            val resolved = withContext(Dispatchers.IO) {
                SettingsAvailability.resolve(app.packageManager)
            }
            settingsResolved = resolved
            _state.value = recompute(_state.value)
        }
        viewModelScope.launch {
            dev.ruka.keyline.ui.home.WallpaperPush.results.collect { write ->
                _state.value = _state.value.copy(
                    notice = if (write.ok) Notice.WallpaperApplied else Notice.WallpaperRefused,
                    noticeDetail = write.detail,
                )
            }
        }
    }

    fun onAppStart() {
        if (startChecked) return
        startChecked = true
        refreshNews(force = false)
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = try {
                preferencesRepository.current()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                null
            }
            try {
                val coordinator = UpdateCoordinator(app)
                coordinator.restore()
                if (prefs?.autoUpdateCheck == true) coordinator.check(manual = false)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                UpdateBus.status(UpdateStatus.Idle)
            }
        }
    }

    fun onBackground() {
        val offer = _state.value.updateOffer ?: return
        UpdateNotifier.show(app, offer)
    }

    fun resumeInstallIfPermitted() {
        if (!installWhenPermitted) return
        if (!app.packageManager.canRequestPackageInstalls()) return
        installWhenPermitted = false
        acceptUpdate()
    }

    override fun refresh() {
        repository.refresh()
        refreshSideData()
    }

    fun onBindResult(ok: Boolean) {
        val waiting = pending ?: return
        pending = null
        if (!ok) {
            widgets.delete(waiting.appWidgetId)
            return
        }
        when (val result = widgets.finishBind(waiting.appWidgetId)) {
            is AllocateResult.Ready -> commitPending(waiting.copy(appWidgetId = result.appWidgetId, provider = result.provider))
            is AllocateResult.NeedsConfigure -> {
                pending = waiting.copy(appWidgetId = result.appWidgetId)
                _requests.tryEmit(HostRequest.Configure(result.appWidgetId))
            }
            is AllocateResult.NeedsBind -> widgets.delete(waiting.appWidgetId)
            AllocateResult.Failed -> Unit
        }
    }

    fun onConfigureFailed() {
        val waiting = pending ?: return
        pending = null
        widgets.delete(waiting.appWidgetId)
        _state.value = _state.value.copy(notice = Notice.OpenFailed)
    }

    fun onConfigureResult(ok: Boolean) {
        val waiting = pending ?: return
        pending = null
        if (!ok) {
            widgets.delete(waiting.appWidgetId)
            return
        }
        commitPending(waiting)
    }

    override fun onCommand(command: KeyCommand) {
        if (command is KeyCommand.Unhandled) return
        if (keyOverlay?.invoke(command) == true) return
        val current = _state.value
        val outcome = NavReducer.reduce(current.nav, command, current.navContext())
        when (val effect = outcome.effect) {
            Effect.None -> {
                val next = recompute(current.copy(nav = outcome.state, notice = null))
                val opened = command is KeyCommand.Type && openSingleMatch(current.nav.query, next)
                if (!opened) {
                    if (next.nav.query.isEmpty()) launchedQuery = null
                    _state.value = next
                }
            }
            Effect.ShowActions -> showActions(current, outcome.state)
            is Effect.LaunchPin -> launchAndGoHome(current.homeApps.getOrNull(effect.index))
            is Effect.LaunchShortcut -> launchShortcut(effect.letter)
            is Effect.LaunchResult -> openSearchRow(effect.index)
            is Effect.OpenStory -> {
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                current.articles.getOrNull(effect.index)?.let { openArticle(it.link) }
            }
            is Effect.LaunchGrid -> onGridClick(effect.index)
            is Effect.OpenEvent -> {
                val event = visibleEvents(current).getOrNull(effect.index)
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                if (event != null) runExternal { actions.openEvent(event) }
            }
            Effect.TogglePin -> persist(current, outcome.state) {
                current.actionKey?.let { preferencesRepository.togglePin(it) }
            }
            Effect.Hide -> persist(current, outcome.state) {
                current.actionKey?.let { preferencesRepository.hide(it) }
            }
            is Effect.Unhide -> persist(current, outcome.state) {
                current.hidden.getOrNull(effect.index)?.key?.let { preferencesRepository.unhide(it) }
            }
            Effect.AppInfo -> {
                val packageName = current.actionApp?.packageName
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                if (packageName != null) runExternal { actions.appInfo(packageName) }
            }
            Effect.Uninstall -> {
                val packageName = current.actionApp?.packageName
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                if (packageName != null) runExternal { actions.uninstall(packageName) }
            }
            is Effect.CycleAccent -> persist(current, outcome.state) { preferencesRepository.cycleAccent(effect.delta) }
            is Effect.CycleFont -> persist(current, outcome.state) { preferencesRepository.cycleFont(effect.delta) }
            is Effect.CycleTheme -> persist(current, outcome.state) { preferencesRepository.cycleTheme(effect.delta) }
            is Effect.CycleHomeCount -> {
                val cap = current.homeFit.coerceIn(FrequentApps.MIN_COUNT, FrequentApps.MAX_COUNT)
                persist(current, outcome.state) { preferencesRepository.cycleHomeCount(effect.delta, cap) }
            }
            Effect.ToggleIcons -> persist(current, outcome.state) { preferencesRepository.toggleIcons() }
            Effect.ToggleScrubHaptics -> persist(current, outcome.state) { preferencesRepository.toggleScrubHaptics() }
            Effect.ToggleLaunchOnRelease -> persist(current, outcome.state) { preferencesRepository.toggleLaunchOnRelease() }
            Effect.ToggleAutoOpenSingle -> persist(current, outcome.state) { preferencesRepository.toggleSearchAutoOpenSingle() }
            Effect.ToggleShowSettings -> persist(current, outcome.state) { preferencesRepository.toggleSearchShowSettings() }
            Effect.ToggleShowContacts -> {
                if (!contacts.hasPermission()) {
                    _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                    _requests.tryEmit(HostRequest.Contacts)
                } else {
                    persist(current, outcome.state) { preferencesRepository.toggleSearchShowContacts() }
                }
            }
            Effect.ExportBackup -> exportBackup()
            Effect.ImportBackup -> importBackup()
            Effect.ToggleWallpaper -> persist(current, outcome.state) { preferencesRepository.toggleWallpaper() }
            Effect.ToggleAutoUpdate -> {
                val enabled = !current.preferences.autoUpdateCheck
                if (enabled) UpdateScheduler.ensure(app) else UpdateScheduler.cancel(app)
                persist(current, outcome.state) { preferencesRepository.setAutoUpdateCheck(enabled) }
            }
            Effect.ToggleInstallPing -> {
                val enabled = !current.preferences.installPing
                if (enabled) {
                    dev.ruka.keyline.telemetry.InstallPingScheduler.ensure(app)
                } else {
                    dev.ruka.keyline.telemetry.InstallPingScheduler.cancel(app)
                }
                persist(current, outcome.state) { preferencesRepository.setInstallPing(enabled) }
            }
            Effect.CheckForUpdate -> {
                _state.value = recompute(current.copy(nav = outcome.state, notice = null, updateConsole = UpdateConsoleMode.Check))
                viewModelScope.launch(Dispatchers.IO) { UpdateCoordinator(app).check(manual = true) }
            }
            Effect.ShowUpdateLog -> {
                dev.ruka.keyline.update.UpdateLog.load(app)
                _state.value = current.copy(nav = outcome.state, updateConsole = UpdateConsoleMode.Review)
            }
            is Effect.CycleGridCount -> persist(current, outcome.state) { preferencesRepository.cycleGridCount(effect.delta) }
            is Effect.CycleGesture -> persist(current, outcome.state) {
                preferencesRepository.cycleGesture(outcome.state.gestureRow, effect.delta)
            }
            is Effect.CommitFeed -> {
                val text = effect.text.trim()
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                viewModelScope.launch {
                    if (effect.topic) {
                        if (text.isNotEmpty()) preferencesRepository.addTopic(text)
                    } else {
                        dev.ruka.keyline.domain.news.FeedParser.httpsFeed(text)?.let { preferencesRepository.addFeed(it) }
                    }
                }
            }
            is Effect.RemoveFeed -> persist(current, outcome.state) { preferencesRepository.removeFeed(effect.index) }
            is Effect.ApplyPreset -> {
                val preset = dev.ruka.keyline.domain.theme.ThemePreset.entries.getOrNull(effect.index) ?: return
                val cleared = current.preferences.copy(
                    themePreset = preset.name,
                    iconStyle = "",
                    clockFont = "",
                    uiFont = "",
                    chipShape = "",
                    chipColor = 0L,
                    bgKind = "",
                    bgId = "",
                    accentOverride = 0L,
                    themeDim = -1,
                    themeBlur = -1,
                )
                _state.value = recompute(current.copy(nav = outcome.state, preferences = cleared, notice = null))
                viewModelScope.launch {
                    try {
                        preferencesRepository.saveTheme(cleared)
                        scheduleLockWallpaper(cleared)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Throwable) {
                        _state.value = _state.value.copy(notice = Notice.SaveFailed)
                    }
                }
            }
            is Effect.AdjustTheme -> adjustTheme(current, outcome.state, effect.row, effect.delta)
            Effect.PickWallpaper -> {
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                _requests.tryEmit(HostRequest.PickWallpaper)
            }
            Effect.PushSystemWallpaper -> {
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                scheduleLockWallpaper(current.preferences)
            }
            is Effect.SetCatalogFeed -> {
                val source = dev.ruka.keyline.domain.news.FeedCatalog.sources.getOrNull(effect.index)
                if (source != null) {
                    val disabled = current.preferences.disabledFeeds
                    val enabled = effect.enabled ?: (source.id in disabled)
                    val nextDisabled = if (enabled) disabled - source.id else disabled + source.id
                    _state.value = recompute(
                        current.copy(
                            nav = outcome.state,
                            notice = null,
                            preferences = current.preferences.copy(disabledFeeds = nextDisabled),
                        ),
                    )
                    viewModelScope.launch {
                        try {
                            preferencesRepository.setCatalogEnabled(source.id, enabled)
                            refreshNews(force = true)
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Throwable) {
                            _state.value = _state.value.copy(notice = Notice.SaveFailed)
                        }
                    }
                }
            }
            Effect.OpenUsageAccess -> {
                _state.value = recompute(current.copy(nav = outcome.state, notice = null))
                _requests.tryEmit(HostRequest.Usage)
            }
            is Effect.MoveWidget -> {
                val panel = current.nav.panel
                val next = WidgetLayout.move(current.preferences.deck(panel), effect.index, effect.delta)
                _state.value = recompute(current.copy(nav = outcome.state, notice = null, preferences = current.preferences.withDeck(panel, next)))
                saveDeck(panel, next)
            }
            is Effect.RemoveWidget -> {
                val panel = current.nav.panel
                val removed = current.preferences.deck(panel).getOrNull(effect.index)
                val next = WidgetLayout.remove(current.preferences.deck(panel), effect.index)
                if (removed != null && removed.kind == WidgetKind.App) widgets.delete(removed.appWidgetId)
                _state.value = recompute(current.copy(nav = outcome.state, notice = null, preferences = current.preferences.withDeck(panel, next)))
                saveDeck(panel, next)
            }
            is Effect.ResizeWidget -> {
                val panel = current.nav.panel
                val currentWidget = current.preferences.deck(panel).getOrNull(effect.index)
                if (currentWidget?.kind == WidgetKind.Calendar && !current.calendarGranted) {
                    _requests.tryEmit(HostRequest.Calendar)
                    return
                }
                val next = WidgetLayout.resize(current.preferences.deck(panel), effect.index)
                next.getOrNull(effect.index)?.let { widgets.applySpan(it.appWidgetId, it.span) }
                _state.value = recompute(current.copy(nav = outcome.state, notice = null, preferences = current.preferences.withDeck(panel, next)))
                saveDeck(panel, next)
            }
            is Effect.ReplaceWidget -> openPicker(outcome.state, insert = -1, replace = effect.index)
            is Effect.AddWidget -> openPicker(outcome.state, insert = effect.at, replace = -1)
            is Effect.PickProvider -> pick(current.pickerResults.getOrNull(effect.index))
        }
    }

    override fun showHome() {
        launchedQuery = null
        _state.value = recompute(
            _state.value.copy(nav = _state.value.nav.goHome(), notice = null, actionKey = null, actionApp = null),
        )
    }

    override fun showApps() {
        _state.value = recompute(
            _state.value.copy(
                nav = _state.value.nav.copy(page = Page.Apps, query = "", listSelection = 0),
                notice = null,
            ),
        )
    }

    override fun showSettings() {
        _state.value = recompute(
            _state.value.copy(
                nav = _state.value.nav.copy(page = Page.Settings, settingsRow = 0),
                notice = null,
            ),
        )
    }

    override fun onPinClick(index: Int) {
        launchAndGoHome(_state.value.homeApps.getOrNull(index))
    }

    override fun onHomeSelect(index: Int) {
        val count = _state.value.homeApps.size
        if (count <= 0) return
        _state.value = _state.value.copy(
            nav = _state.value.nav.copy(pinSelection = index.coerceIn(0, count - 1), eventFocus = -1),
        )
    }

    override fun onResultClick(index: Int) {
        openSearchRow(index)
    }

    override fun onResultSelect(index: Int) {
        val count = searchRowCount(_state.value)
        if (count <= 0) return
        _state.value = _state.value.copy(
            nav = _state.value.nav.copy(listSelection = index.coerceIn(0, count - 1)),
        )
    }

    override fun onPinLongClick(index: Int) {
        togglePin(_state.value.homeApps.getOrNull(index)?.key)
    }

    override fun onResultLongClick(index: Int) {
        val app = _state.value.results.getOrNull(index) ?: return
        togglePin(app.key)
    }

    override fun onEventClick(index: Int) {
        val event = visibleEvents(_state.value).getOrNull(index) ?: return
        runExternal { actions.openEvent(event) }
    }

    override fun onHiddenClick(index: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(hiddenSelection = index))
        onCommand(KeyCommand.Confirm)
    }

    override fun onSettingsClick(row: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.Settings, settingsRow = row))
        onCommand(KeyCommand.Confirm)
    }

    override fun onSettingsAdjust(row: Int, delta: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.Settings, settingsRow = row))
        onCommand(if (delta < 0) KeyCommand.Left else KeyCommand.Right)
    }

    override fun onActionClick(index: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(actionSelection = index))
        onCommand(KeyCommand.Confirm)
    }

    override fun onWidgetClick(index: Int) {
        _state.value = _state.value.copy(
            nav = _state.value.nav.copy(page = Page.Widgets, widgetSelection = index),
        )
    }

    override fun onWidgetLongClick(index: Int) {
        // Hold a widget on the home panel to edit it, with that widget already selected.
        onWidgetClick(index)
    }

    private fun openPicker(base: dev.ruka.keyline.domain.nav.NavState, insert: Int, replace: Int) {
        // Load the providers first, then build the picker from the state that holds them.
        refreshProviders()
        widgets.previews.clear()
        _state.value = recompute(
            _state.value.copy(
                nav = base.copy(
                    page = Page.WidgetPicker,
                    pickerQuery = "",
                    pickerSelection = 0,
                    pickerInsert = insert,
                    pickerReplace = replace,
                ),
                notice = null,
            ),
        )
    }

    // Touch controls go through the same reducer path as the keyboard shortcuts.
    private fun selectWidget(index: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.Widgets, widgetSelection = index))
    }

    override fun onWidgetMove(index: Int, delta: Int) {
        selectWidget(index)
        onCommand(KeyCommand.Type(if (delta < 0) "k" else "j"))
    }

    override fun onWidgetReplace(index: Int) {
        selectWidget(index)
        onCommand(KeyCommand.Type("r"))
    }

    override fun onWidgetRemove(index: Int) {
        selectWidget(index)
        onCommand(KeyCommand.Type("x"))
    }

    override fun onWidgetResize(index: Int) {
        selectWidget(index)
        onCommand(KeyCommand.Type("s"))
    }

    override fun onWidgetAdd(at: Int) {
        openPicker(_state.value.nav, insert = at, replace = -1)
    }

    override fun onWidgetPanel(panel: dev.ruka.keyline.domain.nav.HomePanel) {
        val nav = _state.value.nav
        if (nav.panel == panel) return
        _state.value = recompute(_state.value.copy(nav = nav.copy(panel = panel, widgetSelection = 0, pickerInsert = -1)))
    }

    override fun onPickerPlace(delta: Int) {
        onCommand(if (delta < 0) KeyCommand.Left else KeyCommand.Right)
    }

    override fun onCalendarClick() {
        _requests.tryEmit(HostRequest.Calendar)
    }

    override fun acceptUpdate() {
        _state.value = _state.value.copy(updateConsole = UpdateConsoleMode.Install)
        viewModelScope.launch(Dispatchers.IO) {
            when (val result = UpdateCoordinator(app).install()) {
                is IntentOrNull.Settings -> {
                    installWhenPermitted = true
                    _requests.tryEmit(HostRequest.UnknownSources(result.intent))
                }
                IntentOrNull.None -> Unit
            }
        }
    }

    override fun openUpdateCheck() {
        _state.value = _state.value.copy(updateConsole = UpdateConsoleMode.Check)
        viewModelScope.launch(Dispatchers.IO) { UpdateCoordinator(app).check(manual = true) }
    }

    override fun openUpdateLog() {
        dev.ruka.keyline.update.UpdateLog.load(app)
        _state.value = _state.value.copy(updateConsole = UpdateConsoleMode.Review)
    }

    override fun closeUpdateConsole() {
        _state.value = _state.value.copy(updateConsole = null)
    }

    override fun resumeInstallPermission() {
        val installer = dev.ruka.keyline.update.UpdateInstaller(app)
        installWhenPermitted = true
        _requests.tryEmit(HostRequest.UnknownSources(installer.unknownSourcesIntent()))
    }

    override fun retryUpdateConsole() {
        when (_state.value.updateConsole) {
            UpdateConsoleMode.Install -> acceptUpdate()
            UpdateConsoleMode.Review -> openUpdateCheck()
            UpdateConsoleMode.Check, null -> openUpdateCheck()
        }
    }

    override fun deferUpdate() {
        viewModelScope.launch { UpdateCoordinator(app).later() }
    }

    override fun skipUpdate() {
        viewModelScope.launch { UpdateCoordinator(app).skip() }
    }

    override fun showPanel(panel: dev.ruka.keyline.domain.nav.HomePanel) {
        val nav = _state.value.nav
        if (nav.page != Page.Home || nav.panel == panel) return
        _state.value = _state.value.copy(nav = nav.copy(panel = panel))
    }

    override fun onGridClick(index: Int) {
        launchAndGoHome(_state.value.gridApps.getOrNull(index))
    }

    override fun onGridLongClick(index: Int) {
        val app = _state.value.gridApps.getOrNull(index) ?: return
        _state.value = _state.value.copy(
            nav = _state.value.nav.copy(page = Page.Actions, actionOrigin = Page.Home, actionSelection = 0),
            actionKey = app.key,
            actionApp = app,
        )
    }

    override fun openClock() {
        dev.ruka.keyline.gesture.SystemPanels.openClock(app)
    }

    override fun openCalendar() {
        dev.ruka.keyline.gesture.SystemPanels.openCalendar(app)
    }

    override fun performGesture(id: dev.ruka.keyline.domain.gesture.GestureId) {
        val action = _state.value.preferences.gestures[id]?.action ?: return
        val ok = when (action) {
            dev.ruka.keyline.domain.gesture.GestureAction.None -> true
            dev.ruka.keyline.domain.gesture.GestureAction.Notifications -> dev.ruka.keyline.gesture.SystemPanels.notifications(app)
            dev.ruka.keyline.domain.gesture.GestureAction.QuickSettings -> dev.ruka.keyline.gesture.SystemPanels.quickSettings(app)
            dev.ruka.keyline.domain.gesture.GestureAction.AppList -> {
                showApps()
                true
            }
            dev.ruka.keyline.domain.gesture.GestureAction.Lock -> dev.ruka.keyline.gesture.KeylineAccessibilityService.lock()
            dev.ruka.keyline.domain.gesture.GestureAction.Clock -> {
                openClock()
                true
            }
            dev.ruka.keyline.domain.gesture.GestureAction.Calendar -> {
                openCalendar()
                true
            }
        }
        if (!ok) explainGesture()
    }

    override fun openArticle(link: String) {
        if (!link.startsWith("https://")) return
        runExternal {
            app.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    private var newsJob: kotlinx.coroutines.Job? = null

    override fun refreshNews(force: Boolean) {
        val running = newsJob
        if (running?.isActive == true) {
            if (!force) return
            running.cancel()
        }
        _state.value = _state.value.copy(newsLoading = true, newsOffline = false)
        newsJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val repository = dev.ruka.keyline.data.news.FeedRepository(app)
                val prefs = preferencesRepository.current()
                if (_state.value.articles.isEmpty()) {
                    val saved = repository.cached()
                    if (saved.isNotEmpty()) _state.value = _state.value.copy(articles = saved)
                }
                if (!force && repository.isFresh()) {
                    _state.value = _state.value.copy(newsLoading = false, newsOffline = false, newsFailed = 0)
                    return@launch
                }
                val result = repository.load(prefs.disabledFeeds, prefs.feedUrls, prefs.feedTopics) { progress ->
                    _state.value = _state.value.copy(
                        articles = progress.articles.ifEmpty { _state.value.articles },
                        newsLoading = !progress.finished,
                        newsFailed = progress.failed,
                    )
                }
                _state.value = _state.value.copy(
                    articles = result.articles.ifEmpty { _state.value.articles },
                    newsLoading = false,
                    newsFailed = result.failed,
                    newsOffline = result.unreachable,
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                _state.value = _state.value.copy(newsLoading = false, newsOffline = true)
            }
        }
    }

    override fun cycleGesture(index: Int, delta: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.Gestures, gestureRow = index))
        viewModelScope.launch { preferencesRepository.cycleGesture(index, delta) }
    }

    override fun onFeedRow(index: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.Feeds, feedRow = index))
        onCommand(dev.ruka.keyline.domain.input.KeyCommand.Confirm)
    }

    override fun showThemes() {
        val preset = dev.ruka.keyline.domain.theme.ThemePresets.resolve(_state.value.preferences).preset
        _state.value = _state.value.copy(
            nav = _state.value.nav.copy(page = Page.Themes, themeIndex = preset.ordinal, themeCustomFocus = false),
        )
    }

    override fun showThemeCustom() {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.ThemeCustom, themeRow = 0))
    }

    override fun onThemeFocused(index: Int) {
        if (_state.value.nav.themeIndex == index) return
        _state.value = _state.value.copy(nav = _state.value.nav.copy(themeIndex = index))
    }

    override fun applyTheme(index: Int) {
        if (_state.value.nav.page == Page.Themes) {
            val preset = dev.ruka.keyline.domain.theme.ThemePreset.entries.getOrNull(index) ?: return
            val cleared = _state.value.preferences.copy(
                themePreset = preset.name,
                iconStyle = "",
                clockFont = "",
                uiFont = "",
                chipShape = "",
                chipColor = 0L,
                bgKind = "",
                bgId = "",
                accentOverride = 0L,
                themeDim = -1,
                themeBlur = -1,
            )
            _state.value = _state.value.copy(preferences = cleared, nav = _state.value.nav.copy(themeIndex = index))
            viewModelScope.launch {
                runCatching {
                    preferencesRepository.saveTheme(cleared)
                    scheduleLockWallpaper(cleared)
                }
            }
        }
    }

    fun isHomeShortcutReady(): Boolean {
        val nav = _state.value.nav
        return nav.page == Page.Home &&
            nav.panel == dev.ruka.keyline.domain.nav.HomePanel.Home &&
            nav.query.isEmpty() &&
            keyOverlay == null
    }

    fun hasShortcut(letter: Char): Boolean =
        _state.value.preferences.keyboardShortcuts.containsKey(letter)

    override fun showShortcuts() {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.Shortcuts, shortcutRow = 0))
    }

    override fun setKeyboardShortcut(letter: Char, appKey: String?) {
        viewModelScope.launch {
            runCatching { preferencesRepository.setKeyboardShortcut(letter, appKey) }
                .onFailure { _state.value = _state.value.copy(notice = Notice.SaveFailed) }
        }
    }

    private fun launchShortcut(letter: Char) {
        val key = _state.value.preferences.keyboardShortcuts[letter] ?: return
        val record = allApps.firstOrNull { it.key == key } ?: return
        launchAndGoHome(record)
    }

    override fun copyCalcResult() {
        val calc = _state.value.calcResult ?: return
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Calculator", calc.formatted))
        runCatching {
            Toast.makeText(
                app,
                app.getString(R.string.search_calc_copied, calc.formatted),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    override fun callContact(contact: ContactHit) {
        val phone = contact.phone?.takeIf { it.isNotBlank() } ?: return
        runExternal {
            app.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            _state.value = recompute(_state.value.copy(nav = _state.value.nav.goHome(), notice = null))
        }
    }

    override fun smsContact(contact: ContactHit) {
        val phone = contact.phone?.takeIf { it.isNotBlank() } ?: return
        runExternal {
            app.startActivity(
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            _state.value = recompute(_state.value.copy(nav = _state.value.nav.goHome(), notice = null))
        }
    }

    override fun openContact(contact: ContactHit) {
        val uri = if (contact.lookupKey.isNotBlank()) {
            ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
        } else {
            Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, contact.id.toString())
        }
        runExternal {
            app.startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            _state.value = recompute(_state.value.copy(nav = _state.value.nav.goHome(), notice = null))
        }
    }

    fun onContactsPermissionResult(granted: Boolean) {
        viewModelScope.launch {
            if (granted) {
                runCatching { preferencesRepository.setSearchShowContacts(true) }
            }
            _state.value = recompute(_state.value.copy(contactsGranted = granted))
        }
    }

    override fun showBackup() {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.Backup, backupRow = 0))
    }

    override fun exportBackup() {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        _requests.tryEmit(HostRequest.ExportBackup("righetta-backup-$stamp.json"))
    }

    override fun importBackup() {
        _requests.tryEmit(HostRequest.ImportBackup)
    }

    fun onBackupExportUri(uri: Uri) {
        val prefs = _state.value.preferences
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val json = ConfigBackup.encode(prefs, appVersion = BuildConfig.VERSION_NAME)
                val stream = app.contentResolver.openOutputStream(uri)
                    ?: error("Could not open destination file")
                stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            }
            result.fold(
                onSuccess = {
                    _state.value = _state.value.copy(
                        notice = Notice.BackupExported,
                        noticeDetail = app.getString(R.string.notice_backup_exported),
                    )
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        notice = Notice.BackupFailed,
                        noticeDetail = err.message ?: app.getString(R.string.notice_backup_failed),
                    )
                },
            )
        }
    }

    fun onBackupImportUri(uri: Uri) {
        val current = _state.value.preferences
        viewModelScope.launch(Dispatchers.IO) {
            val readResult = runCatching {
                val stream = app.contentResolver.openInputStream(uri)
                    ?: error("Could not open backup file")
                stream.use { input ->
                    val bytes = input.readNBytes(2 * 1024 * 1024)
                    bytes.toString(Charsets.UTF_8)
                }
            }
            val raw = readResult.getOrElse { err ->
                _state.value = _state.value.copy(
                    notice = Notice.BackupFailed,
                    noticeDetail = err.message ?: app.getString(R.string.notice_backup_failed),
                )
                return@launch
            }
            when (val decoded = ConfigBackup.decode(raw, current)) {
                is ConfigBackup.DecodeResult.Error -> {
                    _state.value = _state.value.copy(
                        notice = Notice.BackupFailed,
                        noticeDetail = decoded.reason,
                    )
                }
                is ConfigBackup.DecodeResult.Ok -> {
                    val saved = runCatching {
                        preferencesRepository.restoreBackup(decoded.summary.preferences)
                        scheduleLockWallpaper(decoded.summary.preferences)
                    }
                    saved.fold(
                        onSuccess = {
                            _state.value = recompute(
                                _state.value.copy(
                                    preferences = decoded.summary.preferences,
                                    notice = Notice.BackupRestored,
                                    noticeDetail = decoded.summary.describe(),
                                ),
                            )
                        },
                        onFailure = { err ->
                            _state.value = _state.value.copy(
                                notice = Notice.BackupFailed,
                                noticeDetail = err.message ?: app.getString(R.string.notice_backup_failed),
                            )
                        },
                    )
                }
            }
        }
    }

    private fun scheduleContactsSearch(query: String, enabled: Boolean, granted: Boolean) {
        if (!enabled || !granted || query.length < 2) {
            contactsJob?.cancel()
            lastContactsQuery = ""
            return
        }
        if (query == lastContactsQuery) return
        lastContactsQuery = query
        contactsJob?.cancel()
        contactsJob = viewModelScope.launch(Dispatchers.IO) {
            val hits = contacts.search(query, limit = 3)
            if (_state.value.nav.query == query) {
                _state.value = recompute(_state.value.copy(contactResults = hits))
            }
        }
    }

    override fun onBuiltinWallpaper(id: String) {
        val preset = dev.ruka.keyline.domain.theme.ThemePresets.resolve(_state.value.preferences).preset.name
        val next = _state.value.preferences.copy(
            themePreset = preset,
            bgKind = dev.ruka.keyline.domain.theme.BgKind.BuiltIn.name,
            bgId = id,
        )
        _state.value = _state.value.copy(preferences = next)
        viewModelScope.launch { runCatching { preferencesRepository.saveTheme(next) } }
        scheduleLockWallpaper(next)
    }

    override fun onThemeAdjust(row: Int, delta: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(page = Page.ThemeCustom, themeRow = row))
        adjustTheme(_state.value, _state.value.nav, row, delta)
    }

    private fun adjustTheme(current: LauncherUiState, nav: NavState, row: Int, delta: Int) {
        val look = dev.ruka.keyline.domain.theme.ThemePresets.resolve(current.preferences)
        val packs = current.iconPacks
        var next = current.preferences.copy(themePreset = look.preset.name)
        next = when (row) {
            0 -> {
                val styles = dev.ruka.keyline.domain.theme.IconStyle.entries
                val index = styles.indexOf(look.iconStyle).let { if (it < 0) 0 else it }
                val picked = styles[(index + delta).floorMod(styles.size)]
                val pack = if (picked == dev.ruka.keyline.domain.theme.IconStyle.Pack) {
                    packs.getOrNull(((packs.indexOfFirst { it.packageName == next.iconPack } + delta).floorMod(packs.size.coerceAtLeast(1))))?.packageName.orEmpty()
                } else {
                    ""
                }
                next.copy(iconStyle = picked.name, iconPack = pack)
            }
            1 -> {
                val shapes = dev.ruka.keyline.domain.theme.ChipShape.entries
                val index = shapes.indexOf(look.chipShape).coerceAtLeast(0)
                next.copy(chipShape = shapes[(index + delta).floorMod(shapes.size)].name)
            }
            2 -> next.copy(clockFont = cycleFont(look.clockFont, delta))
            3 -> next.copy(uiFont = cycleFont(look.uiFont, delta))
            4 -> next.copy(clockScale = (current.preferences.clockScale.coerceIn(80, 140) + delta * 5).coerceIn(80, 140))
            5 -> {
                val kinds = dev.ruka.keyline.domain.theme.BgKind.entries
                val index = kinds.indexOf(look.bgKind).coerceAtLeast(0)
                next.copy(bgKind = kinds[(index + delta).floorMod(kinds.size)].name)
            }
            6 -> {
                val ids = dev.ruka.keyline.ui.home.builtinWallpapers
                val index = ids.indexOf(look.wallpaperId).coerceAtLeast(0)
                if (look.bgKind == dev.ruka.keyline.domain.theme.BgKind.Gallery && delta > 0) {
                    _requests.tryEmit(HostRequest.PickWallpaper)
                    next
                } else {
                    next.copy(bgKind = dev.ruka.keyline.domain.theme.BgKind.BuiltIn.name, bgId = ids[(index + delta).floorMod(ids.size)])
                }
            }
            7 -> next.copy(themeDim = ((if (current.preferences.themeDim >= 0) current.preferences.themeDim else (look.dim * 100).toInt()) + delta * 5).coerceIn(0, 80))
            8 -> next.copy(themeBlur = ((if (current.preferences.themeBlur >= 0) current.preferences.themeBlur else look.blur.toInt()) + delta * 4).coerceIn(0, 24))
            9 -> next.copy(autoWallpaper = !look.autoWallpaper)
            10 -> next.copy(systemWallpaper = !look.systemWallpaper)
            else -> {
                val accents = dev.ruka.keyline.domain.model.Accent.entries
                val accentNow = accents.firstOrNull { it.argb == current.preferences.accentOverride } ?: accents.first()
                val picked = accents[(accents.indexOf(accentNow) + delta).floorMod(accents.size)]
                next.copy(accentOverride = picked.argb)
            }
        }
        _state.value = recompute(current.copy(nav = nav, preferences = next, notice = null))
        viewModelScope.launch {
            runCatching { preferencesRepository.saveTheme(next) }
        }
        if (!next.systemWallpaper) {
            dev.ruka.keyline.ui.home.WallpaperPush.cancel()
        } else if (
            !current.preferences.systemWallpaper ||
            wallpaperSignature(current.preferences) != wallpaperSignature(next)
        ) {
            scheduleLockWallpaper(next)
        }
    }

    private fun Int.floorMod(size: Int): Int = if (size <= 0) 0 else ((this % size) + size) % size

    private fun cycleFont(current: dev.ruka.keyline.domain.theme.FontChoice, delta: Int): String {
        val fonts = dev.ruka.keyline.domain.theme.FontChoice.entries
        val index = fonts.indexOf(current).coerceAtLeast(0)
        return fonts[(index + delta).floorMod(fonts.size)].name
    }

    private fun wallpaperSignature(prefs: UserPreferences): String {
        val look = dev.ruka.keyline.domain.theme.ThemePresets.resolve(prefs)
        val night = (app.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val art = if (look.autoWallpaper && look.bgKind == dev.ruka.keyline.domain.theme.BgKind.BuiltIn) {
            if (night) "classic-dark" else "classic-light"
        } else {
            look.wallpaperId
        }
        return "${look.bgKind}|$art|${look.bgColor}|${look.bgColor2}"
    }

    private fun scheduleLockWallpaper(prefs: UserPreferences) {
        dev.ruka.keyline.ui.home.WallpaperPush.schedule(app, prefs, announce = true)
    }

    fun onWallpaperPicked(uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dir = java.io.File(app.filesDir, "wallpapers").apply { mkdirs() }
                val dest = java.io.File(dir, "custom.jpg")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { input.copyTo(it) }
                }
                val next = _state.value.preferences.copy(
                    themePreset = dev.ruka.keyline.domain.theme.ThemePresets.resolve(_state.value.preferences).preset.name,
                    bgKind = dev.ruka.keyline.domain.theme.BgKind.Gallery.name,
                    bgId = "custom",
                )
                preferencesRepository.saveTheme(next)
                _state.value = _state.value.copy(preferences = next)
                scheduleLockWallpaper(next)
            }
        }
    }

    override fun reportHomeFit(count: Int) {
        val fit = count.coerceIn(FrequentApps.MIN_COUNT, FrequentApps.MAX_COUNT)
        if (_state.value.homeFit == fit) return
        _state.value = _state.value.copy(homeFit = fit)
    }

    override fun dismissGestureHint() {
        _state.value = _state.value.copy(gestureHint = false)
    }

    override fun openAccessibilitySettings() {
        _state.value = _state.value.copy(gestureHint = false)
        runExternal {
            app.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    private fun explainGesture() {
        if (_state.value.preferences.gestureExplained) return
        _state.value = _state.value.copy(gestureHint = true)
        viewModelScope.launch { preferencesRepository.setGestureExplained() }
    }

    override fun onPickerClick(index: Int) {
        _state.value = _state.value.copy(nav = _state.value.nav.copy(pickerSelection = index))
        onCommand(KeyCommand.Confirm)
    }

    private fun pick(choice: WidgetChoice?) {
        if (choice == null) return
        val nav = _state.value.nav
        val panel = nav.panel
        val deck = _state.value.preferences.deck(panel)
        val replacing = deck.getOrNull(nav.pickerReplace)
        val insertAt = NavReducer.insertPosition(nav.pickerInsert, deck.size)
        if (choice.kind != WidgetKind.App) {
            val existing = deck.indexOfFirst { it.kind == choice.kind }
            if (existing >= 0) {
                // Clock and Calendar exist once per panel: jump to it instead of adding a twin.
                _state.value = recompute(
                    _state.value.copy(nav = nav.copy(page = Page.Widgets, widgetSelection = existing, pickerQuery = "", pickerReplace = -1, pickerInsert = -1)),
                )
                return
            }
            place(
                PendingWidget(
                    slotId = WidgetLayout.newId(),
                    kind = choice.kind,
                    appWidgetId = WidgetLayout.UNBOUND,
                    provider = choice.provider,
                    span = replacing?.span ?: WidgetSpan.Regular,
                    panel = panel,
                    insertAt = insertAt,
                    replaceSlotId = replacing?.slotId,
                ),
            )
            return
        }
        val span = replacing?.span ?: WidgetSpan.Regular
        fun waiting(id: Int, provider: String) = PendingWidget(
            slotId = WidgetLayout.newId(),
            kind = WidgetKind.App,
            appWidgetId = id,
            provider = provider,
            span = span,
            panel = panel,
            insertAt = insertAt,
            replaceSlotId = replacing?.slotId,
        )
        when (val result = widgets.allocate(choice.provider)) {
            is AllocateResult.Ready -> place(waiting(result.appWidgetId, result.provider))
            is AllocateResult.NeedsBind -> {
                pending = waiting(result.appWidgetId, choice.provider)
                _requests.tryEmit(HostRequest.Bind(result.intent))
            }
            is AllocateResult.NeedsConfigure -> {
                pending = waiting(result.appWidgetId, choice.provider)
                _requests.tryEmit(HostRequest.Configure(result.appWidgetId))
            }
            AllocateResult.Failed -> _state.value = _state.value.copy(notice = Notice.OpenFailed)
        }
    }

    private fun commitPending(waiting: PendingWidget) = place(waiting)

    /**
     * Puts a finished widget in its panel: inserted at the chosen position, or swapped into the exact
     * spot of the one it replaces. The old system widget id is released only now, after the new one
     * is in the list, so a cancelled bind or configure leaves the old widget untouched.
     */
    private fun place(waiting: PendingWidget) {
        if (waiting.appWidgetId >= 0) widgets.applySpan(waiting.appWidgetId, waiting.span)
        val placed = PlacedWidget(
            slotId = waiting.slotId,
            kind = waiting.kind,
            appWidgetId = waiting.appWidgetId,
            provider = waiting.provider,
            span = waiting.span,
        )
        val panel = waiting.panel
        val deck = _state.value.preferences.deck(panel)
        val replaceIndex = waiting.replaceSlotId?.let { id -> deck.indexOfFirst { it.slotId == id } }?.takeIf { it >= 0 }
        val old = replaceIndex?.let { deck[it] }
        val next = if (replaceIndex != null) {
            WidgetLayout.replace(deck, replaceIndex, placed)
        } else {
            WidgetLayout.insert(deck, waiting.insertAt, placed)
        }
        val index = next.indexOfFirst { it.slotId == placed.slotId }
        if (index < 0) {
            // Refused (a duplicate built-in): give the unused system id back.
            if (waiting.kind == WidgetKind.App) widgets.delete(waiting.appWidgetId)
        }
        _state.value = recompute(
            _state.value.copy(
                nav = _state.value.nav.copy(
                    page = Page.Widgets,
                    panel = panel,
                    widgetSelection = index.coerceAtLeast(0),
                    pickerQuery = "",
                    pickerReplace = -1,
                    pickerInsert = -1,
                ),
                preferences = _state.value.preferences.withDeck(panel, next),
                notice = null,
            ),
        )
        saveDeck(panel, next)
        if (index >= 0 && old != null && old.kind == WidgetKind.App) widgets.delete(old.appWidgetId)
    }

    private fun refreshProviders() {
        val installed = runCatching { widgets.providers() }.getOrDefault(emptyList())
        val catalog = WidgetLayout.catalog(installed)
        _state.value = recompute(_state.value.copy(providers = catalog))
    }

    private fun refreshSideData() {
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val granted = calendar.granted()
                val events = if (granted) calendar.upcoming() else emptyList()
                val allowed = usage.granted()
                val usageMap = if (allowed) {
                    usage.foregroundMillis(System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L)
                } else {
                    emptyMap()
                }
                val contactsOk = contacts.hasPermission()
                Pair(Triple(granted, events, allowed to usageMap), contactsOk)
            }
            usageMillis = snapshot.first.third.second
            _state.value = recompute(
                _state.value.copy(
                    calendarGranted = snapshot.first.first,
                    upcoming = snapshot.first.second,
                    usageGranted = snapshot.first.third.first,
                    contactsGranted = snapshot.second,
                ),
            )
            WidgetStyle.setDark(app, _state.value.preferences.theme != ThemeMode.Light)
            WidgetViews.updateAll(app)
        }
    }

    private fun showActions(current: LauncherUiState, nav: NavState) {
        val key = when (current.nav.page) {
            Page.Home, Page.Widgets -> current.homeApps.getOrNull(current.nav.pinSelection)?.key
            Page.Apps -> current.results.getOrNull(current.nav.listSelection)?.key
            else -> null
        }
        if (key == null) return
        _state.value = recompute(
            current.copy(
                nav = nav,
                actionKey = key,
                actionApp = allApps.firstOrNull { it.key == key },
                notice = null,
            ),
        )
    }

    /**
     * A typed character that leaves one app opens it. The query is cleared by
     * [launchAndGoHome], so coming back does not run the same query again.
     * [launchedQuery] blocks a second open while that query is still current.
     */
    private fun openSingleMatch(before: String, next: LauncherUiState): Boolean {
        val query = next.nav.query
        val open = SearchAutoOpen.decide(
            enabled = next.preferences.searchAutoOpenSingle,
            edit = SearchAutoOpen.edit(before, query, fromTyping = true),
            appMatches = next.results.size,
            query = query,
            alreadyLaunched = launchedQuery == query && query.isNotEmpty(),
        )
        if (!open) return false
        val match = next.results.singleOrNull() ?: return false
        launchedQuery = query
        _state.value = next
        launchAndGoHome(match)
        if (_state.value.nav.query.isEmpty()) launchedQuery = null
        return true
    }

    private fun openSearchRow(index: Int) {
        val state = _state.value
        val appCount = state.results.size
        if (index < appCount) {
            launchAndGoHome(state.results.getOrNull(index))
            return
        }
        val calcOffset = if (state.nav.query.isNotEmpty() && state.calcResult != null) 1 else 0
        if (calcOffset == 1 && index == appCount) {
            copyCalcResult()
            return
        }
        val contactStart = appCount + calcOffset
        val contactIndex = index - contactStart
        if (state.nav.query.isNotEmpty() && contactIndex in state.contactResults.indices) {
            openContact(state.contactResults[contactIndex])
            return
        }
        val settingStart = contactStart + if (state.nav.query.isNotEmpty()) state.contactResults.size else 0
        openSetting(state.settingResults.getOrNull(index - settingStart))
    }

    private fun openSetting(match: SettingsIndex.Match?) {
        if (match == null) return
        if (match.id == SettingsIndex.RIGHETTA_ID) {
            launchedQuery = null
            _state.value = recompute(
                _state.value.copy(
                    nav = _state.value.nav.copy(page = Page.Settings, settingsRow = 0, query = ""),
                    notice = null,
                ),
            )
            return
        }
        val action = settingsResolved[match.id]
        if (action.isNullOrEmpty()) {
            _state.value = _state.value.copy(notice = Notice.OpenFailed)
            return
        }
        try {
            app.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            launchedQuery = null
            _state.value = recompute(
                _state.value.copy(nav = _state.value.nav.goHome(), notice = null),
            )
        } catch (error: ActivityNotFoundException) {
            _state.value = _state.value.copy(notice = Notice.OpenFailed)
        } catch (error: SecurityException) {
            _state.value = _state.value.copy(notice = Notice.OpenFailed)
        }
    }

    private fun launchAndGoHome(record: AppRecord?) {
        if (record == null) return
        try {
            actions.launch(record)
            viewModelScope.launch { preferencesRepository.recordLaunch(record.key, System.currentTimeMillis()) }
            _state.value = recompute(
                _state.value.copy(nav = _state.value.nav.goHome(), notice = null, actionKey = null, actionApp = null),
            )
        } catch (error: ActivityNotFoundException) {
            _state.value = _state.value.copy(notice = Notice.OpenFailed)
        } catch (error: SecurityException) {
            _state.value = _state.value.copy(notice = Notice.OpenFailed)
        }
    }

    private fun runExternal(block: () -> Unit) {
        try {
            block()
        } catch (error: ActivityNotFoundException) {
            _state.value = _state.value.copy(notice = Notice.OpenFailed)
        } catch (error: SecurityException) {
            _state.value = _state.value.copy(notice = Notice.OpenFailed)
        }
    }

    /** Deck saves still in flight; while one is, a store emission can be older than what is on screen. */
    private var decksSaving = 0

    private fun saveDeck(panel: dev.ruka.keyline.domain.nav.HomePanel, next: List<dev.ruka.keyline.domain.widget.PlacedWidget>) {
        decksSaving++
        viewModelScope.launch {
            try {
                preferencesRepository.saveDeck(panel, next, seeded = true)
            } finally {
                decksSaving--
            }
        }
    }

    private fun persist(current: LauncherUiState, nav: NavState, block: suspend () -> Unit) {
        _state.value = recompute(current.copy(nav = nav, notice = null))
        viewModelScope.launch {
            try {
                block()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                _state.value = _state.value.copy(notice = Notice.SaveFailed)
            }
        }
    }

    private fun publish(snapshot: AppsSnapshot, storePrefs: UserPreferences) {
        // Quick widget moves save one after another. An earlier save's echo must not put an older
        // order back on screen, so the decks on screen win until every save has landed.
        val prefs = if (decksSaving > 0) {
            val onScreen = _state.value.preferences
            storePrefs.copy(widgets = onScreen.widgets, feedWidgets = onScreen.feedWidgets, appsWidgets = onScreen.appsWidgets)
        } else {
            storePrefs
        }
        when (snapshot) {
            AppsSnapshot.Failed -> _state.value = _state.value.copy(loading = false, loadFailed = true)
            is AppsSnapshot.Ready -> {
                val decorated = decorate(snapshot.apps)
                allApps = decorated
                val installed = decorated.map { it.key }.toSet()
                val byKey = decorated.associateBy { it.key }
                visibleApps = decorated
                    .filter { it.key !in prefs.hidden }
                    .sortedWith(ALPHA)
                val pins = prefs.pinnedOrder.mapNotNull { byKey[it] }.filter { it.key !in prefs.hidden }
                val hidden = prefs.hidden.mapNotNull { byKey[it] }.sortedWith(ALPHA)
                val shown = if (!prefs.widgetsSeeded && prefs.widgets.isEmpty()) {
                    if (!seedStarted) {
                        seedStarted = true
                        val seeded = WidgetLayout.seed()
                        viewModelScope.launch { preferencesRepository.saveLayout(seeded, seeded = true) }
                    }
                    prefs.copy(widgets = WidgetLayout.seed(), widgetsSeeded = true)
                } else {
                    prefs
                }
                WidgetStyle.setDark(app, shown.theme != ThemeMode.Light)
                _state.value = recompute(
                    _state.value.copy(
                        loading = false,
                        loadFailed = false,
                        preferences = shown,
                        pins = pins,
                        hidden = hidden,
                        actionApp = _state.value.actionKey?.let { byKey[it] },
                    ),
                )
                if (installed.isNotEmpty()) {
                    val stalePins = prefs.pinnedOrder.filter { it !in installed }
                    val staleHidden = prefs.hidden.filter { it !in installed }
                    if (stalePins.isNotEmpty() || staleHidden.isNotEmpty()) {
                        viewModelScope.launch {
                            preferencesRepository.removeMissing(stalePins, staleHidden)
                        }
                    }
                }
                refreshSideData()
            }
        }
    }

    private fun recompute(state: LauncherUiState): LauncherUiState {
        val prepared = appSearch()
        val ranked = FuzzyRanker.rank(state.nav.query, prepared)
        val byKey = appsByKey
        val results = ranked.mapNotNull { byKey[it.id] }
        val query = state.nav.query
        val calcResult = if (query.isBlank()) null else QuickCalculator.evaluate(query)
        val contactsActive = query.length >= 2 && state.preferences.searchShowContacts && state.contactsGranted
        scheduleContactsSearch(query, state.preferences.searchShowContacts, state.contactsGranted)
        val contactResults = if (contactsActive && query == lastContactsQuery) state.contactResults else emptyList()
        val settingResults = if (query.isBlank() || !state.preferences.searchShowSettings) {
            emptyList()
        } else {
            SettingsIndex.match(
                query = query,
                prepared = preparedSettings(),
                available = settingsResolved.keys,
                enabled = true,
            )
        }
        val rowCount = results.size + (if (calcResult != null) 1 else 0) + contactResults.size + settingResults.size
        homeGrid.refresh(
            pins = state.preferences.pinnedOrder,
            candidates = prepared.keys,
            history = state.preferences.launches,
            usageMillisByPackage = usageMillis,
            homeCount = state.preferences.homeCount,
            gridCount = state.preferences.gridCount,
            nowMillis = System.currentTimeMillis(),
        )
        val homeApps = homeGrid.home.mapNotNull { byKey[it] }
        val pickerResults = filterProviders(state.nav.pickerQuery, state.providers)
        val nav = state.nav.copy(
            pinSelection = state.nav.pinSelection.clamp(homeApps.size),
            feedFocus = state.nav.feedFocus.clamp(state.articles.size),
            gridFocus = state.nav.gridFocus.clamp(homeGrid.grid.size),
            listSelection = state.nav.listSelection.clamp(rowCount),
            hiddenSelection = state.nav.hiddenSelection.clamp(state.hidden.size),
            settingsRow = state.nav.settingsRow.clamp(SettingsRows.COUNT),
            actionSelection = state.nav.actionSelection.clamp(ActionRows.COUNT),
            widgetSelection = state.nav.widgetSelection.clamp(state.preferences.deck(state.nav.panel).size),
            pickerSelection = state.nav.pickerSelection.clamp(pickerResults.size),
            eventFocus = if (state.nav.eventFocus < 0 || visibleEvents(state).isEmpty()) {
                -1
            } else {
                state.nav.eventFocus.clamp(visibleEvents(state).size)
            },
        )
        return state.copy(
            allApps = visibleApps,
            results = results,
            calcResult = calcResult,
            contactResults = contactResults,
            settingResults = settingResults,
            homeApps = homeApps,
            gridApps = homeGrid.grid.mapNotNull { byKey[it] },
            pickerResults = pickerResults,
            nav = nav,
        )
    }

    private fun filterProviders(query: String, choices: List<WidgetChoice>): List<WidgetChoice> {
        if (query.isBlank()) return choices
        val ranked = ranker.rank(query, choices.map { it.toSearchItem() })
        val byId = choices.associateBy { it.id }
        return ranked.mapNotNull { byId[it.id] }
    }

    private fun WidgetChoice.toSearchItem() = dev.ruka.keyline.domain.model.SearchItem(id, label)

    private fun decorate(apps: List<AppRecord>): List<AppRecord> {
        val counts = apps.groupingBy { it.label.lowercase(Locale.ROOT) }.eachCount()
        return apps.map { app ->
            if ((counts[app.label.lowercase(Locale.ROOT)] ?: 0) > 1) {
                app.copy(subtitle = app.packageName)
            } else {
                app.copy(subtitle = null)
            }
        }
    }

    private fun appSearch(): PreparedSearch {
        val cached = preparedApps
        if (cached != null && indexedApps === visibleApps) return cached
        val prepared = FuzzyRanker.prepare(visibleApps.map { it.toSearchItem() })
        appsByKey = visibleApps.associateBy { it.key }
        indexedApps = visibleApps
        preparedApps = prepared
        return prepared
    }

    private fun preparedSettings(): SettingsIndex.Prepared {
        val locales = app.resources.configuration.locales
        val cached = settingsPrepared
        if (cached != null && locales == settingsLocales) return cached
        val locale = if (locales.isEmpty) "und" else locales[0].toLanguageTag()
        settingsLocales = locales
        if (cached != null && settingsLocale == locale) return cached
        val titles = SettingsIndex.entries.associate { entry ->
            entry.id to app.getString(settingsTitleRes(entry.id))
        }
        settingsLocale = locale
        return SettingsIndex.prepare(titles).also { settingsPrepared = it }
    }

    private fun searchRowCount(state: LauncherUiState): Int =
        state.results.size + if (state.nav.query.isBlank()) {
            0
        } else {
            (if (state.calcResult != null) 1 else 0) + state.contactResults.size + state.settingResults.size
        }

    private fun LauncherUiState.navContext() = NavContext(
        pinCount = homeApps.size,
        resultCount = searchRowCount(this),
        appResultCount = results.size,
        hiddenCount = hidden.size,
        widgetCount = preferences.deck(nav.panel).size,
        feedRowCount = dev.ruka.keyline.domain.news.FeedCatalog.sources.size +
            preferences.feedUrls.size + preferences.feedTopics.size + 2,
        catalogCount = dev.ruka.keyline.domain.news.FeedCatalog.sources.size,
        customFeedCount = preferences.feedUrls.size,
        pickerCount = pickerResults.size,
        eventCount = visibleEvents(this).size,
        storyCount = articles.size,
        gridCount = gridApps.size,
    )

    private fun visibleEvents(state: LauncherUiState): List<dev.ruka.keyline.domain.home.CalendarEvent> {
        if (!state.calendarGranted) return emptyList()
        val span = state.preferences.widgets.firstOrNull { it.kind == dev.ruka.keyline.domain.widget.WidgetKind.Calendar }?.span
            ?: return emptyList()
        val count = if (span == dev.ruka.keyline.domain.widget.WidgetSpan.Compact) 1 else 2
        return state.upcoming.take(count)
    }

    private fun togglePin(key: String?) {
        if (key == null) return
        val willPin = key !in _state.value.preferences.pinnedOrder
        viewModelScope.launch {
            preferencesRepository.togglePin(key)
            _state.value = _state.value.copy(pinFlashPinned = willPin)
            kotlinx.coroutines.delay(1100)
            _state.value = _state.value.copy(pinFlashPinned = null)
        }
    }

    private fun Int.clamp(count: Int): Int = if (count <= 0) 0 else coerceIn(0, count - 1)

    private data class PendingWidget(
        val slotId: String,
        val kind: WidgetKind,
        val appWidgetId: Int,
        val provider: String,
        val span: WidgetSpan,
        val panel: dev.ruka.keyline.domain.nav.HomePanel,
        val insertAt: Int,
        val replaceSlotId: String? = null,
    )

    private companion object {
        val ALPHA = compareBy<AppRecord>({ it.label.lowercase(Locale.ROOT) }, { it.key })
    }
}

class LauncherViewModelFactory(
    private val app: Application,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        if (!modelClass.isAssignableFrom(LauncherViewModel::class.java)) {
            throw IllegalArgumentException("Unknown model ${modelClass.name}")
        }
        @Suppress("UNCHECKED_CAST")
        return LauncherViewModel(
            app = app,
            repository = InstalledAppsRepository(app),
            preferencesRepository = PreferencesRepository(app),
            actions = AppActions(app),
        ) as T
    }
}
