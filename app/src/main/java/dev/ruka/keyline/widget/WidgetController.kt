package dev.ruka.keyline.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import dev.ruka.keyline.domain.widget.WidgetChoice
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.domain.widget.WidgetProviders
import dev.ruka.keyline.domain.widget.WidgetSpan

sealed interface AllocateResult {
    data class Ready(val appWidgetId: Int, val provider: String) : AllocateResult
    data class NeedsBind(val appWidgetId: Int, val intent: Intent) : AllocateResult
    data class NeedsConfigure(val appWidgetId: Int) : AllocateResult
    data object Failed : AllocateResult
}

/** Binds standard app widgets and keeps a host alive for the home screen. */
class WidgetController(context: Context) {
    private val appContext = context.applicationContext
    private val manager = AppWidgetManager.getInstance(appContext)
    val host: KeylineAppWidgetHost = KeylineAppWidgetHost(appContext)

    /**
     * Every widget the system offers, one pass per provider. A provider whose label cannot be
     * read is still listed under its class name; one bad provider never empties the picker.
     */
    fun providers(): List<WidgetChoice> {
        val pm = appContext.packageManager
        val installed = try {
            manager.installedProviders
        } catch (_: Throwable) {
            emptyList()
        }
        return installed.mapNotNull { info ->
            try {
                val flat = info.provider.flattenToString()
                val label = runCatching { info.loadLabel(pm)?.toString() }.getOrNull()
                val appLabel = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                }.getOrNull()
                WidgetProviders.choice(
                    flat = flat,
                    className = info.provider.className,
                    label = label,
                    appLabel = appLabel,
                    homeScreen = (info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0,
                )
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun allocate(providerFlat: String): AllocateResult {
        val component = ComponentName.unflattenFromString(providerFlat) ?: return AllocateResult.Failed
        val id = host.allocateAppWidgetId()
        val bound = try {
            manager.bindAppWidgetIdIfAllowed(id, component)
        } catch (error: SecurityException) {
            false
        }
        if (!bound) {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, component)
            }
            return AllocateResult.NeedsBind(id, intent)
        }
        return finishBind(id)
    }

    fun finishBind(appWidgetId: Int): AllocateResult {
        val info = manager.getAppWidgetInfo(appWidgetId)
        if (info == null) {
            host.deleteAppWidgetId(appWidgetId)
            return AllocateResult.Failed
        }
        val configure = info.configure
        if (configure != null) {
            return AllocateResult.NeedsConfigure(appWidgetId)
        }
        applySpan(appWidgetId, WidgetSpan.Regular)
        return AllocateResult.Ready(appWidgetId, info.provider.flattenToString())
    }

    fun delete(appWidgetId: Int) {
        if (appWidgetId >= 0) host.deleteAppWidgetId(appWidgetId)
    }

    fun applySpan(appWidgetId: Int, span: WidgetSpan) {
        if (appWidgetId < 0) return
        val height = span.cells * 64
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 360)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height + 32)
            putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        }
        try {
            manager.updateAppWidgetOptions(appWidgetId, options)
        } catch (_: Throwable) {
        }
    }
}
