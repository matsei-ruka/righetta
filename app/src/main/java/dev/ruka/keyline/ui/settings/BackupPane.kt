package dev.ruka.keyline.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.theme.ThemePresets
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.Notice
import dev.ruka.keyline.ui.components.ChoiceRow
import dev.ruka.keyline.ui.home.label
import androidx.compose.ui.graphics.Color
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.keylineText

@Composable
fun BackupPane(state: LauncherUiState, actions: LauncherActions) {
    val colors = LocalKeylineColors.current
    val chipColor = Color(LocalLook.current.look.chipColor)
    val presetName = ThemePresets.resolve(state.preferences).preset.label()
    val pins = state.preferences.pinnedOrder.size
    val shortcuts = state.preferences.keyboardShortcuts.size
    val hidden = state.preferences.hidden.size
    val selected = state.nav.backupRow.coerceIn(0, 1)

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.backup_title),
            modifier = Modifier.semantics { heading() },
            style = keylineText(colors.foreground, 28.sp, FontWeight.Medium),
        )
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = stringResource(R.string.backup_hint),
            style = keylineText(colors.tertiary, 13.sp),
        )
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(chipColor.copy(alpha = 0.55f))
                .border(1.dp, colors.hairline, RoundedCornerShape(12.dp))
                .padding(14.dp),
        ) {
            BasicText(
                text = stringResource(R.string.backup_current_title),
                style = keylineText(colors.accent, 13.sp, FontWeight.Medium),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = stringResource(R.string.backup_summary_line, presetName, pins, shortcuts, hidden),
                style = keylineText(colors.foreground, 15.sp),
            )
        }
        Spacer(Modifier.height(16.dp))
        ChoiceRow(
            label = stringResource(R.string.backup_export),
            value = "JSON",
            selected = selected == 0,
            onClick = { actions.exportBackup() },
        )
        ChoiceRow(
            label = stringResource(R.string.backup_import),
            value = "JSON",
            selected = selected == 1,
            onClick = { actions.importBackup() },
        )
        if (state.notice == Notice.BackupExported || state.notice == Notice.BackupRestored || state.notice == Notice.BackupFailed) {
            Spacer(Modifier.height(14.dp))
            val msg = state.noticeDetail ?: when (state.notice) {
                Notice.BackupExported -> stringResource(R.string.notice_backup_exported)
                Notice.BackupRestored -> stringResource(R.string.notice_backup_restored)
                else -> stringResource(R.string.notice_backup_failed)
            }
            val color = if (state.notice == Notice.BackupFailed) colors.accent else colors.secondary
            BasicText(text = msg, style = keylineText(color, 14.sp))
        }
    }
}
