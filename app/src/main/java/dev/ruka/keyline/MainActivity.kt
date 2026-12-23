package dev.ruka.keyline

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.input.KeyGesture
import dev.ruka.keyline.domain.input.KeyInterpreter
import dev.ruka.keyline.ui.HostRequest
import dev.ruka.keyline.ui.KeylineApp
import dev.ruka.keyline.ui.LauncherViewModel
import dev.ruka.keyline.ui.LauncherViewModelFactory
import dev.ruka.keyline.update.AppVisibility
import dev.ruka.keyline.update.UpdateNotifier
import dev.ruka.keyline.widget.WidgetViews
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_INSTALL_UPDATE = "dev.ruka.keyline.INSTALL_UPDATE"
        private const val REQUEST_CONFIGURE_WIDGET = 41
    }

    private val viewModel: LauncherViewModel by lazy(LazyThreadSafetyMode.NONE) {
        ViewModelProvider(
            this,
            LauncherViewModelFactory(application),
        )[LauncherViewModel::class.java]
    }

    private val calendarPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refresh()
    }

    private val bindWidget = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        viewModel.onBindResult(result.resultCode == RESULT_OK)
    }


    private val pickWallpaper = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.onWallpaperPicked(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTransparentSystemBars(darkIcons = false)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.requests.collect { request ->
                    when (request) {
                        HostRequest.Calendar -> calendarPermission.launch(Manifest.permission.READ_CALENDAR)
                        HostRequest.Usage -> startActivity(usageAccessIntent())
                        is HostRequest.Bind -> bindWidget.launch(request.intent)
                        is HostRequest.Configure -> startConfigure(request.appWidgetId)
                        is HostRequest.UnknownSources -> startActivity(request.intent)
                        HostRequest.PickWallpaper -> pickWallpaper.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    }
                }
            }
        }
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            KeylineApp(state = state, actions = viewModel, widgetHost = viewModel.widgetHost, widgetPreviews = viewModel.widgetPreviews)
        }
        viewModel.onAppStart()
        handleWidgetIntent(intent)
        if (intent.getBooleanExtra(EXTRA_INSTALL_UPDATE, false)) viewModel.acceptUpdate()
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.resumed.set(true)
        UpdateNotifier.cancel(this)
        viewModel.widgetHost.startListening()
    }

    override fun onStop() {
        AppVisibility.resumed.set(false)
        viewModel.onBackground()
        viewModel.widgetHost.stopListening()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        viewModel.resumeInstallIfPermitted()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.showHome()
        }
        handleWidgetIntent(intent)
        if (intent.getBooleanExtra(EXTRA_INSTALL_UPDATE, false)) viewModel.acceptUpdate()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val command = KeyInterpreter.interpret(
            KeyGesture(
                keyCode = event.keyCode,
                unicodeCodePoint = event.getUnicodeChar(event.metaState),
                ctrl = event.isCtrlPressed,
                alt = event.isAltPressed,
                meta = event.isMetaPressed,
            ),
        )
        if (command is KeyCommand.Unhandled) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) viewModel.onCommand(command)
        return true
    }

    /**
     * The system starts a widget's configuration screen on our behalf. Launching its component
     * directly fails for providers whose screen is not exported.
     */
    private fun startConfigure(appWidgetId: Int) {
        try {
            viewModel.widgetHost.startAppWidgetConfigureActivityForResult(
                this,
                appWidgetId,
                0,
                REQUEST_CONFIGURE_WIDGET,
                null,
            )
        } catch (_: Throwable) {
            viewModel.onConfigureFailed()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            viewModel.onConfigureResult(resultCode == RESULT_OK)
        }
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.getStringExtra(WidgetViews.EXTRA_REQUEST) == WidgetViews.REQUEST_CALENDAR) {
            viewModel.onCalendarClick()
        }
    }

    private fun usageAccessIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = android.net.Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}

/** Transparent status and navigation bars. [darkIcons] is for the light theme. */
fun ComponentActivity.applyTransparentSystemBars(darkIcons: Boolean) {
    val transparent = android.graphics.Color.TRANSPARENT
    val style = if (darkIcons) {
        SystemBarStyle.light(transparent, transparent)
    } else {
        SystemBarStyle.dark(transparent)
    }
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    window.statusBarColor = transparent
    window.navigationBarColor = transparent
    window.navigationBarDividerColor = transparent
    window.isStatusBarContrastEnforced = false
    window.isNavigationBarContrastEnforced = false
}
