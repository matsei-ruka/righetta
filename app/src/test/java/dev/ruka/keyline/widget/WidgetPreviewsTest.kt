package dev.ruka.keyline.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import dev.ruka.keyline.R
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetPreviewsTest {
    private val app get() = RuntimeEnvironment.getApplication()

    private fun provider(cls: String, label: String, previewImage: Int = 0, icon: Int = 0) =
        AppWidgetProviderInfo().apply {
            provider = ComponentName(app.packageName, cls)
            org.robolectric.util.ReflectionHelpers.setField(
                this,
                "providerInfo",
                android.content.pm.ActivityInfo().apply {
                    packageName = app.packageName
                    name = cls
                    applicationInfo = app.applicationInfo
                },
            )
            widgetCategory = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
            this.label = label
            this.previewImage = previewImage
            this.icon = icon
        }

    private fun install(vararg infos: AppWidgetProviderInfo) {
        // Robolectric needs the resource registered for a package lookup of another resource id.
        val drawable = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xFF7AA2F7.toInt())
            setSize(240, 160)
        }
        shadowOf(app.packageManager).addDrawableResolution(app.packageName, R.drawable.ic_launcher_foreground, drawable)
        val shadow = shadowOf(AppWidgetManager.getInstance(app))
        infos.forEach { shadow.addInstalledProvider(it) }
    }

    @Test
    fun aWidgetThatShipsAPreviewImageShowsIt() = runBlocking {
        val info = provider("dev.ruka.test.WithPreview", "With preview", previewImage = R.drawable.ic_launcher_foreground)
        install(info)
        val loader = SystemWidgetPreviews(app)
        assertNull(loader.cached(info.provider.flattenToString()))
        val preview = loader.load(info.provider.flattenToString())
        assertEquals(WidgetPreview.Source.Image, preview.source)
        assertNotNull(preview.image)
        assertTrue(preview.image!!.width > 0 && preview.image!!.height > 0)
    }

    @Test
    fun aWidgetWithoutAnyPreviewFallsBackToItsIconAndNeverEndsUpBlank() = runBlocking {
        val info = provider("dev.ruka.test.Bare", "Bare", icon = R.drawable.ic_launcher_foreground)
        install(info)
        val preview = SystemWidgetPreviews(app).load(info.provider.flattenToString())
        assertEquals(WidgetPreview.Source.Icon, preview.source)
        assertNotNull(preview.icon)
        assertNull(preview.image)
    }

    @Test
    fun anUnknownProviderGivesAnEmptyPreviewInsteadOfThrowing() = runBlocking {
        val preview = SystemWidgetPreviews(app).load("nobody/nobody.Nothing")
        assertEquals(WidgetPreview.Source.None, preview.source)
        assertNull(preview.image)
        assertNull(preview.icon)
    }

    @Test
    fun aLoadedPreviewIsServedFromMemoryUntilCleared() = runBlocking {
        val info = provider("dev.ruka.test.Cached", "Cached", previewImage = R.drawable.ic_launcher_foreground)
        install(info)
        val loader = SystemWidgetPreviews(app)
        val key = info.provider.flattenToString()
        val first = loader.load(key)
        assertSame(first, loader.cached(key))
        assertSame(first, loader.load(key))
        loader.clear()
        assertNull(loader.cached(key))
    }
}
