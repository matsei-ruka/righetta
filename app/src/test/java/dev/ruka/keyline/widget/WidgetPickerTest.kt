package dev.ruka.keyline.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.os.Looper
import androidx.lifecycle.viewmodel.CreationExtras
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.ui.LauncherViewModel
import dev.ruka.keyline.ui.LauncherViewModelFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetPickerTest {
    private fun provider(pkg: String, cls: String, label: String, category: Int = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) =
        AppWidgetProviderInfo().apply {
            provider = ComponentName(pkg, cls)
            widgetCategory = category
            this.label = label
        }

    private fun install(vararg infos: AppWidgetProviderInfo) {
        val app = RuntimeEnvironment.getApplication()
        val shadow = shadowOf(AppWidgetManager.getInstance(app))
        infos.forEach { shadow.addInstalledProvider(it) }
    }

    @Test
    fun controllerListsThirdPartyHomeScreenWidgets() {
        install(
            provider("com.example.weather", "com.example.weather.Forecast", "Forecast"),
            provider("com.example.lock", "com.example.lock.Glance", "Glance", AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD),
        )
        val rows = WidgetController(RuntimeEnvironment.getApplication()).providers()
        assertTrue(rows.any { it.provider == "com.example.weather/com.example.weather.Forecast" })
        assertTrue("a lock screen widget must not be offered", rows.none { it.provider.contains("Glance") })
        assertTrue(rows.all { it.kind == WidgetKind.App })
    }

    @Test
    fun addWidgetOpensAPickerWithRighettasOwnWidgetsAndInstalledOnes() {
        install(provider("com.example.weather", "com.example.weather.Forecast", "Forecast"))
        val app = RuntimeEnvironment.getApplication()
        val model = LauncherViewModelFactory(app).create(LauncherViewModel::class.java, CreationExtras.Empty)
        shadowOf(Looper.getMainLooper()).idle()

        model.onCommand(KeyCommand.EditWidgets)
        shadowOf(Looper.getMainLooper()).idle()
        model.onCommand(KeyCommand.Insert)
        shadowOf(Looper.getMainLooper()).idle()

        val state = model.state.value
        assertEquals(Page.WidgetPicker, state.nav.page)
        val labels = state.pickerResults.map { it.label }
        assertTrue("picker was $labels", labels.contains("Righetta Clock"))
        assertTrue("picker was $labels", labels.contains("Righetta Calendar"))
        assertTrue("picker was $labels", labels.any { it.startsWith("Forecast") })
    }

    @Test
    fun typingFiltersThePickerAndEnterSelectsTheRow() {
        install(provider("com.example.weather", "com.example.weather.Forecast", "Forecast"))
        val app = RuntimeEnvironment.getApplication()
        val model = LauncherViewModelFactory(app).create(LauncherViewModel::class.java, CreationExtras.Empty)
        shadowOf(Looper.getMainLooper()).idle()
        model.onCommand(KeyCommand.EditWidgets)
        model.onCommand(KeyCommand.Insert)
        shadowOf(Looper.getMainLooper()).idle()
        "cal".forEach { model.onCommand(KeyCommand.Type(it.toString())) }
        shadowOf(Looper.getMainLooper()).idle()
        val filtered = model.state.value.pickerResults.map { it.label }
        assertEquals(listOf("Righetta Calendar"), filtered)
        model.onCommand(KeyCommand.Confirm)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(model.state.value.nav.page == Page.WidgetPicker)
    }
}
