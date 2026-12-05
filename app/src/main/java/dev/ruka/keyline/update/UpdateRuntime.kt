package dev.ruka.keyline.update

import dev.ruka.keyline.domain.update.UpdateManifest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UpdateStatus {
    Idle,
    Checking,
    Downloading,
    NeedPermission,
    UpToDate,
    ChecksumMismatch,
    NotKeyline,
    Failed,
}

/** Process-wide offer so a background check and the open activity share one prompt. */
object UpdateBus {
    private val _offer = MutableStateFlow<UpdateManifest?>(null)
    val offer: StateFlow<UpdateManifest?> = _offer.asStateFlow()

    private val _status = MutableStateFlow(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    fun offer(manifest: UpdateManifest?) {
        _offer.value = manifest
    }

    fun status(status: UpdateStatus) {
        _status.value = status
    }
}

object AppVisibility {
    val resumed = AtomicBoolean(false)
}
