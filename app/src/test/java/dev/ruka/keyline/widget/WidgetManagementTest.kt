package dev.ruka.keyline.widget

import android.app.Application
import android.content.Intent
import android.os.Looper
import dev.ruka.keyline.data.apps.InstalledAppsRepository
import dev.ruka.keyline.data.prefs.PreferencesRepository
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetChoice
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.data.apps.AppActions
import dev.ruka.keyline.ui.LauncherViewModel
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.util.UUID
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A widget controller that hands out ids and records which ones were released. */
private class FakeWidgets(app: Application) : WidgetController(app) {
    val choices = listOf(
        WidgetChoice("w/Forecast", "Forecast · Meteo", WidgetKind.App, "w/Forecast", name = "Forecast", app = "Meteo", cols = 4, rows = 2),
        WidgetChoice("w/Notes", "Notes · Keep", WidgetKind.App, "w/Notes", name = "Notes", app = "Keep", cols = 2, rows = 2),
    )
    var next = 100
    var bindFirst = false
    val deleted = mutableListOf<Int>()
    val allocated = mutableListOf<Int>()

    override fun providers(): List<WidgetChoice> = choices

    override fun allocate(providerFlat: String): AllocateResult {
        val id = next++
        allocated += id
        return if (bindFirst) {
            AllocateResult.NeedsBind(id, Intent("bind"))
        } else {
            AllocateResult.Ready(id, providerFlat)
        }
    }

    override fun finishBind(appWidgetId: Int): AllocateResult = AllocateResult.Ready(appWidgetId, "w/Forecast")

    override fun delete(appWidgetId: Int) {
        if (appWidgetId >= 0) deleted += appWidgetId
    }

    override fun applySpan(appWidgetId: Int, span: dev.ruka.keyline.domain.widget.WidgetSpan) = Unit
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetManagementTest {
    private lateinit var app: Application
    private lateinit var fake: FakeWidgets
    private lateinit var model: LauncherViewModel
    private lateinit var store: PreferencesRepository

    @Before
    fun start() {
        app = RuntimeEnvironment.getApplication()
        fake = FakeWidgets(app)
        // A private store per test: the app-wide one lives for the whole test run.
        store = PreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                produceFile = { File(app.cacheDir, "widgets-${UUID.randomUUID()}.preferences_pb") },
            ),
        )
        model = LauncherViewModel(
            app = app,
            repository = InstalledAppsRepository(app),
            preferencesRepository = store,
            actions = AppActions(app),
            widgets = fake,
        )
        await("first load") { !model.state.value.loading }
        // The preference store outlives one test, so start every test from the same three panels.
        io {
            store.saveDeck(HomePanel.Home, WidgetLayout.seed(), seeded = true)
            store.saveDeck(HomePanel.Feed, emptyList(), seeded = true)
            store.saveDeck(HomePanel.Apps, emptyList(), seeded = true)
        }
        await("seeded deck") {
            model.state.value.preferences.widgets.map { it.kind } == listOf(WidgetKind.Clock, WidgetKind.Calendar) &&
                model.state.value.preferences.feedWidgets.isEmpty()
        }
        model.onCommand(KeyCommand.EditWidgets)
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun await(what: String = "condition", cond: () -> Boolean) {
        val end = System.currentTimeMillis() + 8_000
        while (!cond()) {
            idle()
            if (System.currentTimeMillis() > end) throw AssertionError("timed out waiting for $what")
            Thread.sleep(20)
        }
    }

    private fun deck(panel: HomePanel = HomePanel.Home) = model.state.value.preferences.deck(panel)
    private fun saved(panel: HomePanel = HomePanel.Home): List<PlacedWidget> = io {
        store.preferences.first().deck(panel)
    }

    /** Runs store work off the main thread while the test keeps the main looper turning. */
    private fun <T> io(block: suspend () -> T): T {
        val job = CoroutineScope(Dispatchers.IO).async { block() }
        await("store work") { job.isCompleted }
        return runBlocking { job.await() }
    }

    /** Edits to the store run in order, so once this write is done every earlier save has landed. */
    private fun flush() {
        idle()
        io { store.saveDeck(HomePanel.Apps, emptyList(), seeded = true) }
    }

    private fun pickByName(name: String) {
        val index = model.state.value.pickerResults.indexOfFirst { it.name == name }
        assertTrue("picker has $name: ${model.state.value.pickerResults.map { it.name }}", index >= 0)
        model.onPickerClick(index)
        idle()
    }

    private fun addForecastAt(position: Int) {
        model.onWidgetAdd(position)
        idle()
        assertEquals(Page.WidgetPicker, model.state.value.nav.page)
        pickByName("Forecast")
    }

    @Test
    fun theEditorSeedsAClockAndACalendarAndOpensOnTheWidgetsPage() {
        assertEquals(Page.Widgets, model.state.value.nav.page)
        assertEquals(listOf(WidgetKind.Clock, WidgetKind.Calendar), deck().map { it.kind })
    }

    @Test
    fun aNewWidgetLandsExactlyWhereThePickerPositionSays() {
        addForecastAt(1)
        assertEquals(listOf(WidgetKind.Clock, WidgetKind.App, WidgetKind.Calendar), deck().map { it.kind })
        assertEquals(100, deck()[1].appWidgetId)
        assertEquals(1, model.state.value.nav.widgetSelection)
        assertEquals(Page.Widgets, model.state.value.nav.page)
        await("saved") { saved().size == 3 }
        assertEquals(deck().map { it.slotId }, saved().map { it.slotId })
    }

    @Test
    fun theTopAndBottomPositionsWork() {
        addForecastAt(0)
        assertEquals(WidgetKind.App, deck().first().kind)
        model.onWidgetAdd(-1)
        idle()
        pickByName("Notes")
        assertEquals(WidgetKind.App, deck().last().kind)
        assertEquals(101, deck().last().appWidgetId)
        assertEquals(4, deck().size)
    }

    @Test
    fun theKeyboardArrowsInThePickerMoveWhereTheWidgetWillGo() {
        model.onWidgetAdd(-1)
        idle()
        model.onCommand(KeyCommand.Left)
        model.onCommand(KeyCommand.Left)
        idle()
        assertEquals(0, model.state.value.nav.pickerInsert)
        pickByName("Forecast")
        assertEquals(WidgetKind.App, deck().first().kind)
    }

    @Test
    fun aWidgetCanBeAddedToAnotherPanel() {
        model.onWidgetPanel(HomePanel.Feed)
        idle()
        addForecastAt(0)
        assertEquals(1, deck(HomePanel.Feed).size)
        assertEquals(2, deck(HomePanel.Home).size)
        await("feed saved") { saved(HomePanel.Feed).size == 1 }
    }

    @Test
    fun moveReordersAndPersists() {
        addForecastAt(2)
        val before = deck().map { it.slotId }
        model.onWidgetMove(2, -1)
        idle()
        assertEquals(listOf(before[0], before[2], before[1]), deck().map { it.slotId })
        assertEquals(1, model.state.value.nav.widgetSelection)
        await("order saved") { saved().map { it.slotId } == deck().map { it.slotId } }
        // The ends do nothing.
        model.onWidgetMove(0, -1)
        idle()
        assertEquals(listOf(before[0], before[2], before[1]), deck().map { it.slotId })
    }

    @Test
    fun quickMovesNeverFlickerBackToAnOlderOrder() {
        addForecastAt(2)
        val start = deck().map { it.slotId }
        model.onWidgetMove(2, -1)
        model.onWidgetMove(1, -1)
        idle()
        val expected = listOf(start[2], start[0], start[1])
        assertEquals(expected, deck().map { it.slotId })
        // Let every save echo back from the store: the screen must keep the newest order throughout.
        val end = System.currentTimeMillis() + 600
        while (System.currentTimeMillis() < end) {
            idle()
            assertEquals(expected, deck().map { it.slotId })
            Thread.sleep(15)
        }
        await("order saved") { saved().map { it.slotId } == expected }
        assertEquals(expected, deck().map { it.slotId })
    }

    @Test
    fun deleteRemovesTheWidgetReleasesItsSystemIdAndStaysGone() {
        addForecastAt(1)
        val id = deck()[1].appWidgetId
        model.onWidgetRemove(1)
        idle()
        assertEquals(listOf(WidgetKind.Clock, WidgetKind.Calendar), deck().map { it.kind })
        assertEquals(listOf(id), fake.deleted)
        flush()
        assertEquals(2, saved().size)
        assertFalse(saved().any { it.appWidgetId == id })
    }

    @Test
    fun replaceSwapsTheNewWidgetIntoTheSamePlaceAndReleasesTheOldId() {
        addForecastAt(1)
        val old = deck()[1]
        model.onWidgetReplace(1)
        idle()
        assertEquals(Page.WidgetPicker, model.state.value.nav.page)
        assertEquals(1, model.state.value.nav.pickerReplace)
        pickByName("Notes")
        assertEquals(3, deck().size)
        assertEquals(WidgetKind.App, deck()[1].kind)
        assertEquals("w/Notes", deck()[1].provider)
        assertEquals(101, deck()[1].appWidgetId)
        assertEquals(old.span, deck()[1].span)
        assertEquals(listOf(old.appWidgetId), fake.deleted)
        assertEquals(-1, model.state.value.nav.pickerReplace)
        assertEquals(1, model.state.value.nav.widgetSelection)
        await("saved") { saved().getOrNull(1)?.appWidgetId == 101 }
    }

    @Test
    fun cancellingAReplaceLeavesTheOldWidgetAlone() {
        addForecastAt(1)
        val old = deck()[1]
        fake.bindFirst = true
        model.onWidgetReplace(1)
        idle()
        pickByName("Notes")
        // The system asks for permission to bind; the user says no.
        model.onBindResult(false)
        idle()
        assertEquals(old, deck()[1])
        assertEquals(3, deck().size)
        // Only the unused new id was given back, never the old widget's.
        assertEquals(listOf(101), fake.deleted)
        assertFalse(fake.deleted.contains(old.appWidgetId))
    }

    @Test
    fun backingOutOfThePickerChangesNothing() {
        addForecastAt(1)
        val before = deck()
        model.onWidgetReplace(1)
        idle()
        model.onCommand(KeyCommand.Back)
        idle()
        assertEquals(Page.Widgets, model.state.value.nav.page)
        assertEquals(before, deck())
        assertTrue(fake.deleted.isEmpty())
    }

    @Test
    fun replacingTheClockWithTheCalendarJumpsToTheExistingCalendarInsteadOfDuplicating() {
        model.onWidgetReplace(0)
        idle()
        val index = model.state.value.pickerResults.indexOfFirst { it.kind == WidgetKind.Calendar }
        model.onPickerClick(index)
        idle()
        assertEquals(listOf(WidgetKind.Clock, WidgetKind.Calendar), deck().map { it.kind })
        assertEquals(1, model.state.value.nav.widgetSelection)
    }

    @Test
    fun theKeyboardShortcutsDriveTheSameActions() {
        addForecastAt(2)
        model.onWidgetClick(2)
        model.onCommand(KeyCommand.Type("k"))
        idle()
        assertEquals(WidgetKind.App, deck()[1].kind)
        model.onCommand(KeyCommand.Type("x"))
        idle()
        assertEquals(2, deck().size)
        assertEquals(1, fake.deleted.size)
    }

    @Test
    fun theSystemIdAllocatedByTheBuilderIsTheOneStored() {
        assertEquals(WidgetLayout.UNBOUND, deck().first().appWidgetId)
        addForecastAt(0)
        assertEquals(fake.allocated.single(), deck().first().appWidgetId)
    }
}
