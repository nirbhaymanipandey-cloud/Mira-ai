package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.MiraUiState
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.WhatsAppEmerald
import com.example.voice.WakePhrasePreset
import com.example.voice.WakeWordSensitivity
import com.example.voice.WakeWordServiceStatus
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WakeWordControlCard(
    uiState: MiraUiState,
    onToggleWakeWord: (Boolean) -> Unit,
    onSelectSensitivity: (WakeWordSensitivity) -> Unit,
    onSelectWakePhrase: (WakePhrasePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val isServiceRunning = uiState.wakeWordStatus != WakeWordServiceStatus.OFF &&
        uiState.wakeWordStatus != WakeWordServiceStatus.ERROR
    val switchCd = stringResource(R.string.cd_wake_word_switch)

    val activePhraseLabel = when (uiState.wakePhrasePreset) {
        WakePhrasePreset.HEY_MIRA -> "Hey Mira"
        WakePhrasePreset.OK_MIRA -> "OK Mira"
    }

    val statusDescription = when (uiState.wakeWordStatus) {
        WakeWordServiceStatus.OFF -> stringResource(R.string.wake_word_status_off)
        WakeWordServiceStatus.MONITORING ->
            stringResource(R.string.wake_word_status_monitoring, activePhraseLabel)

        WakeWordServiceStatus.VERIFYING_SPEECH ->
            stringResource(R.string.wake_word_status_verifying)

        WakeWordServiceStatus.TRIGGERED ->
            stringResource(R.string.wake_word_status_triggered)

        WakeWordServiceStatus.PAUSED_FOR_COMMAND ->
            stringResource(R.string.wake_word_status_paused)

        WakeWordServiceStatus.ERROR ->
            uiState.wakeWordError ?: stringResource(R.string.wake_word_status_error)
    }

    val statusTint = when (uiState.wakeWordStatus) {
        WakeWordServiceStatus.MONITORING -> WhatsAppEmerald
        WakeWordServiceStatus.VERIFYING_SPEECH -> SaffronGold
        WakeWordServiceStatus.TRIGGERED -> ElectricViolet
        WakeWordServiceStatus.PAUSED_FOR_COMMAND -> MaterialTheme.colorScheme.onSurfaceVariant
        WakeWordServiceStatus.ERROR -> CoralError
        WakeWordServiceStatus.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isServiceRunning) SaffronGold.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isServiceRunning) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isServiceRunning) Icons.Rounded.Hearing else Icons.Rounded.MicOff,
                            contentDescription = null,
                            tint = if (isServiceRunning) SaffronGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.wake_word_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.wake_word_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = isServiceRunning,
                    onCheckedChange = onToggleWakeWord,
                    modifier = Modifier
                        .semantics { contentDescription = switchCd }
                        .testTag("wake_word_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = SaffronGold,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            }

            // Live AudioRecord status + equalizer bar strip
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, statusTint.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = statusDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusTint,
                        modifier = Modifier.testTag("wake_word_status_text")
                    )

                    AnimatedVisibility(visible = isServiceRunning) {
                        AudioRecordEqualizerBar(
                            level = uiState.wakeWordAudioLevel,
                            accentColor = statusTint
                        )
                    }
                }
            }

            // Wake Phrase selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.wake_word_phrase_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WakePhraseChip(
                        label = stringResource(R.string.wake_word_phrase_hey_mira),
                        selected = uiState.wakePhrasePreset == WakePhrasePreset.HEY_MIRA,
                        tag = "wake_phrase_hey_mira",
                        onClick = { onSelectWakePhrase(WakePhrasePreset.HEY_MIRA) }
                    )
                    WakePhraseChip(
                        label = stringResource(R.string.wake_word_phrase_ok_mira),
                        selected = uiState.wakePhrasePreset == WakePhrasePreset.OK_MIRA,
                        tag = "wake_phrase_ok_mira",
                        onClick = { onSelectWakePhrase(WakePhrasePreset.OK_MIRA) }
                    )
                }
            }

            // AudioRecord VAD Sensitivity selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.wake_word_sensitivity_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SensitivityChip(
                        label = stringResource(R.string.wake_word_sensitivity_low),
                        selected = uiState.sensitivity == WakeWordSensitivity.LOW,
                        tag = "sensitivity_low",
                        onClick = { onSelectSensitivity(WakeWordSensitivity.LOW) },
                        modifier = Modifier.weight(1f)
                    )
                    SensitivityChip(
                        label = stringResource(R.string.wake_word_sensitivity_medium),
                        selected = uiState.sensitivity == WakeWordSensitivity.MEDIUM,
                        tag = "sensitivity_medium",
                        onClick = { onSelectSensitivity(WakeWordSensitivity.MEDIUM) },
                        modifier = Modifier.weight(1f)
                    )
                    SensitivityChip(
                        label = stringResource(R.string.wake_word_sensitivity_high),
                        selected = uiState.sensitivity == WakeWordSensitivity.HIGH,
                        tag = "sensitivity_high",
                        onClick = { onSelectSensitivity(WakeWordSensitivity.HIGH) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WakePhraseChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        modifier = Modifier.testTag(tag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun SensitivityChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        modifier = modifier.testTag(tag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    )
}

@Composable
private fun AudioRecordEqualizerBar(
    level: Float,
    accentColor: Color
) {
    val animatedLevel by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "vad_eq_level"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val barCount = 18
        val gap = 4.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val midIndex = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val distanceFactor = 1f - (abs(i - midIndex) / (midIndex + 1f)) * 0.65f
            val barFraction = (0.14f + animatedLevel * 0.86f * distanceFactor).coerceIn(0.14f, 1f)
            val barHeight = size.height * barFraction
            val left = i * (barWidth + gap)
            val top = (size.height - barHeight) / 2f

            drawRoundRect(
                color = accentColor.copy(alpha = 0.35f + barFraction * 0.65f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
