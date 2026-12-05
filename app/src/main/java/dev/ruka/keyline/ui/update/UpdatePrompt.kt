package dev.ruka.keyline.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.update.UpdateManifest
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineText
import dev.ruka.keyline.update.UpdateStatus

@Composable
fun UpdatePrompt(
    manifest: UpdateManifest,
    status: UpdateStatus,
    actions: LauncherActions,
) {
    val colors = LocalKeylineColors.current
    val choices = buildList {
        add(UpdateChoice.Update)
        add(UpdateChoice.Later)
        if (!manifest.mandatory) add(UpdateChoice.Skip)
    }
    val selected = remember { mutableIntStateOf(0) }
    val dismiss = remember { MutableInteractionSource() }
    DisposableEffect(manifest.versionCode, manifest.mandatory) {
        actions.setKeyOverlay { command ->
            when (command) {
                KeyCommand.Up -> {
                    selected.intValue = (selected.intValue - 1).floorMod(choices.size)
                    true
                }
                KeyCommand.Down -> {
                    selected.intValue = (selected.intValue + 1).floorMod(choices.size)
                    true
                }
                KeyCommand.Confirm -> {
                    choose(choices[selected.intValue.coerceIn(0, choices.lastIndex)], actions)
                    true
                }
                KeyCommand.Back -> {
                    if (!manifest.mandatory) actions.deferUpdate()
                    true
                }
                else -> true
            }
        }
        onDispose { actions.setKeyOverlay(null) }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.42f to colors.background.copy(alpha = 0.08f),
                    0.72f to colors.background.copy(alpha = 0.78f),
                    1.00f to colors.background.copy(alpha = 0.92f),
                ),
            )
            .clickable(interactionSource = dismiss, indication = null) {
                if (!manifest.mandatory) actions.deferUpdate()
            },
    ) {
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 28.dp, vertical = 36.dp),
        ) {
            BasicText(
                text = stringResource(R.string.update_version, manifest.versionName),
                style = keylineText(colors.foreground, 32.sp),
            )
            if (manifest.releaseNotes.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                BasicText(
                    text = manifest.releaseNotes,
                    style = keylineText(colors.secondary, 16.sp),
                )
            }
            statusLine(status)?.let { line ->
                Spacer(Modifier.height(12.dp))
                BasicText(text = line, style = keylineText(colors.accent, 14.sp))
            }
            Spacer(Modifier.height(28.dp))
            choices.forEachIndexed { index, choice ->
                if (index > 0) Spacer(Modifier.height(8.dp))
                val label = choice.label()
                BasicText(
                    text = if (index == selected.intValue) "▸  $label" else "    $label",
                    modifier = Modifier
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                            choose(choice, actions)
                        }
                        .semantics {
                            role = Role.Button
                            this.selected = index == selected.intValue
                        }
                        .padding(vertical = 8.dp),
                    style = keylineText(
                        color = if (index == selected.intValue) colors.accent else colors.foreground,
                        size = 22.sp,
                    ),
                )
            }
        }
    }
}

private enum class UpdateChoice { Update, Later, Skip }

@Composable
private fun UpdateChoice.label(): String = when (this) {
    UpdateChoice.Update -> stringResource(R.string.update_action)
    UpdateChoice.Later -> stringResource(R.string.update_later)
    UpdateChoice.Skip -> stringResource(R.string.update_skip)
}

private fun choose(choice: UpdateChoice, actions: LauncherActions) {
    when (choice) {
        UpdateChoice.Update -> actions.acceptUpdate()
        UpdateChoice.Later -> actions.deferUpdate()
        UpdateChoice.Skip -> actions.skipUpdate()
    }
}

@Composable
private fun statusLine(status: UpdateStatus): String? = when (status) {
    UpdateStatus.Checking -> stringResource(R.string.update_checking)
    UpdateStatus.Downloading -> stringResource(R.string.update_downloading)
    UpdateStatus.NeedPermission -> stringResource(R.string.update_permission)
    UpdateStatus.ChecksumMismatch -> stringResource(R.string.update_checksum)
    UpdateStatus.NotKeyline -> stringResource(R.string.update_signature)
    UpdateStatus.Failed -> stringResource(R.string.update_failed)
    UpdateStatus.Idle, UpdateStatus.UpToDate -> null
}

private fun Int.floorMod(size: Int): Int = ((this % size) + size) % size
