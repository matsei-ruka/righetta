package dev.ruka.keyline.ui

import android.content.Intent

sealed interface HostRequest {
    data object Calendar : HostRequest
    data object Contacts : HostRequest
    data object Usage : HostRequest
    data class Bind(val intent: Intent) : HostRequest
    data class Configure(val appWidgetId: Int) : HostRequest
    data class UnknownSources(val intent: Intent) : HostRequest
    data object PickWallpaper : HostRequest
    data class ExportBackup(val suggestedName: String) : HostRequest
    data object ImportBackup : HostRequest
}
