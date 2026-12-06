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

@Composable
fun UpdateConsole(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val context = LocalContext.current
    val lines by UpdateLog.lines.collectAsState()
    val scroll = rememberScrollState()
    val failed = state.updateStatus == UpdateStatus.Failed ||
        state.updateStatus == UpdateStatus.ChecksumMismatch ||
        state.updateStatus == UpdateStatus.NotKeyline
    val needsPermission = state.updateStatus == UpdateStatus.NeedPermission
    LaunchedEffect(lines.size) {
        scroll.scrollTo(scroll.maxValue)
    }
    DisposableEffect(Unit) {
        actions.setKeyOverlay { command ->
            when (command) {
                KeyCommand.Confirm -> {
                    when {
                        needsPermission -> actions.resumeInstallPermission()
                        failed -> actions.retryUpdateConsole()
                        else -> actions.closeUpdateConsole()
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
            text = androidx.compose.ui.res.stringResource(R.string.update_console_title),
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
        if (failed) {
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = lines.lastOrNull { it.contains("ERROR") } ?: "ERROR",
                style = keylineText(Color(0xFFFF5C5C), 14.sp).copy(fontFamily = FontFamily.Monospace),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            if (failed || state.updateConsole == UpdateConsoleMode.Review) {
                TextAction(androidx.compose.ui.res.stringResource(R.string.update_retry), actions::retryUpdateConsole)
                Spacer(Modifier.weight(1f))
            }
            TextAction(androidx.compose.ui.res.stringResource(R.string.update_copy)) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("update", UpdateLog.text()))
            }
            Spacer(Modifier.weight(1f))
            if (needsPermission) {
                TextAction("Install unknown apps", actions::resumeInstallPermission)
                Spacer(Modifier.weight(1f))
            }
            TextAction(androidx.compose.ui.res.stringResource(R.string.update_close), actions::closeUpdateConsole)
        }
    }
}
