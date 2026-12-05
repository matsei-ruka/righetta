package dev.ruka.keyline.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import dev.ruka.keyline.domain.widget.WidgetChoice
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.domain.widget.WidgetSpan

sealed interface AllocateResult {
    data class Ready(val appWidgetId: Int, val provider: String) : AllocateResult
    data class NeedsBind(val appWidgetId: Int, val intent: Intent) : AllocateResult
    data class NeedsConfigure(val appWidgetId: Int, val intent: Intent) : AllocateResult
    data object Failed : AllocateResult
}

/** Binds standard app widgets and keeps a host alive for the home screen. */
class WidgetController(context: Context) {
    private val appContext = context.applicationContext
    private val manager = AppWidgetManager.getInstance(appContext)
    val host: KeylineAppWidgetHost = KeylineAppWidgetHost(appContext)

    fun providers(): List<WidgetChoice> {
        return manager.installedProviders.mapNotNull { info ->
            val flat = info.provider.flattenToString()
            if (flat == WidgetLayout.CLOCK_PROVIDER || flat == WidgetLayout.CALENDAR_PROVIDER) return@mapNotNull null
            val label = info.loadLabel(appContext.packageManager)?.toString()?.trim().orEmpty()
                .ifEmpty { info.provider.className.substringAfterLast('.') }
            WidgetChoice(id = flat, label = label, kind = WidgetKind.App, provider = flat)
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
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            return AllocateResult.NeedsConfigure(appWidgetId, intent)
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
        }
        manager.updateAppWidgetOptions(appWidgetId, options)
    }
}
