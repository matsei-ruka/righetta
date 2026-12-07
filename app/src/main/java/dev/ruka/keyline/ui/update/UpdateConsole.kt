package dev.ruka.keyline.ui.update

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.UpdateConsoleMode
import dev.ruka.keyline.ui.components.TextAction
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText
import dev.ruka.keyline.update.UpdateLog
import dev.ruka.keyline.update.UpdateStatus

internal enum class ConsolePrimary { Install, Retry, Permission, Close }

/** What Confirm does. An available offer in the check log installs; a failure retries; up to date closes. */
internal fun consolePrimary(state: LauncherUiState): ConsolePrimary {
    if (state.updateStatus == UpdateStatus.NeedPermission) return ConsolePrimary.Permission
    if (state.updateStatus == UpdateStatus.Failed ||
        state.updateStatus == UpdateStatus.ChecksumMismatch ||
        state.updateStatus == UpdateStatus.NotKeyline
    ) {
        return ConsolePrimary.Retry
    }
    val busy = state.updateStatus == UpdateStatus.Checking || state.updateStatus == UpdateStatus.Downloading
    val looking = state.updateConsole == UpdateConsoleMode.Check || state.updateConsole == UpdateConsoleMode.Review
    if (state.updateOffer != null && looking && !busy) return ConsolePrimary.Install
    return ConsolePrimary.Close
}

/** Enter closes only when it is not installing or still waiting on the network. */
internal fun consoleConfirmCloses(state: LauncherUiState): Boolean {
    if (consolePrimary(state) != ConsolePrimary.Close) return false
    return state.updateStatus != UpdateStatus.Checking && state.updateStatus != UpdateStatus.Downloading
}

@Composable
fun UpdateConsole(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val context = LocalContext.current
    val lines by UpdateLog.lines.collectAsState()
    val scroll = rememberScrollState()
    val primary = consolePrimary(state)
    LaunchedEffect(lines.size) {
        scroll.scrollTo(scroll.maxValue)
    }
    DisposableEffect(primary) {
        actions.setKeyOverlay { command ->
            when (command) {
                KeyCommand.Confirm -> {
                    when (primary) {
                        ConsolePrimary.Install -> actions.acceptUpdate()
                        ConsolePrimary.Retry -> actions.retryUpdateConsole()
                        ConsolePrimary.Permission -> actions.resumeInstallPermission()
                        ConsolePrimary.Close -> if (consoleConfirmCloses(state)) actions.closeUpdateConsole()
                    }
                    true
                }
                KeyCommand.Back -> {
                    actions.closeUpdateConsole()
                    true
                }
                else -> true
            }
        }
        onDispose { actions.setKeyOverlay(null) }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 20.dp, vertical = 28.dp),
    ) {
        BasicText(
            text = stringResource(R.string.update_console_title),
            style = keylineText(colors.foreground, 28.sp),
        )
        Spacer(Modifier.height(12.dp))
        BasicText(
            text = if (lines.isEmpty()) "…" else lines.joinToString("\n"),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll),
            style = keylineText(colors.foreground, 13.sp).copy(fontFamily = FontFamily.Monospace, lineHeight = 18.sp),
        )
        if (primary == ConsolePrimary.Install) {
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = stringResource(R.string.update_console_available, state.updateOffer?.versionName.orEmpty()),
                style = keylineText(colors.accent, 16.sp),
            )
        } else if (state.updateStatus == UpdateStatus.UpToDate) {
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = stringResource(R.string.update_console_current),
                style = keylineText(colors.accent, 16.sp),
            )
        } else if (primary == ConsolePrimary.Retry) {
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = lines.lastOrNull { it.contains("ERROR") } ?: "ERROR",
                style = keylineText(Color(0xFFFF5C5C), 14.sp).copy(fontFamily = FontFamily.Monospace),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            if (primary == ConsolePrimary.Install) {
                TextAction(stringResource(R.string.update_console_install), actions::acceptUpdate)
                Spacer(Modifier.weight(1f))
            }
            if (primary == ConsolePrimary.Retry ||
                (state.updateConsole == UpdateConsoleMode.Review && primary == ConsolePrimary.Close)
            ) {
                TextAction(stringResource(R.string.update_retry), actions::retryUpdateConsole)
                Spacer(Modifier.weight(1f))
            }
            TextAction(stringResource(R.string.update_copy)) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("update", UpdateLog.text()))
            }
            Spacer(Modifier.weight(1f))
            if (primary == ConsolePrimary.Permission) {
                TextAction(stringResource(R.string.update_console_permission), actions::resumeInstallPermission)
                Spacer(Modifier.weight(1f))
            }
            TextAction(stringResource(R.string.update_close), actions::closeUpdateConsole)
        }
    }
}
