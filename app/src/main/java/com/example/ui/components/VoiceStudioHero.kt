package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.MiraUiState
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepCosmicSurface
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.SaffronGold
import com.example.voice.WakeWordServiceStatus

@Composable
fun VoiceStudioHero(
    uiState: MiraUiState,
    onToggleListen: () -> Unit,
    onTypedCommandChange: (String) -> Unit,
    onSubmitTypedCommand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAudioLevel = if (uiState.isListening) {
        uiState.commandAudioLevel
    } else if (uiState.wakeWordStatus == WakeWordServiceStatus.MONITORING ||
        uiState.wakeWordStatus == WakeWordServiceStatus.VERIFYING_SPEECH
    ) {
        uiState.wakeWordAudioLevel
    } else {
        0f
    }

    val isWakeActive = uiState.wakeWordStatus != WakeWordServiceStatus.OFF &&
        uiState.wakeWordStatus != WakeWordServiceStatus.ERROR

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (uiState.isListening) ElectricViolet else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = 4.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Atmospheric soundwave backdrop
            Image(
                painter = painterResource(id = R.drawable.img_mira_aura_1796415154215),
                contentDescription = stringResource(R.string.cd_mira_aura_backdrop),
                contentScale = ContentScale.Crop,
                alpha = if (uiState.isListening) 0.42f else 0.28f,
                modifier = Modifier.matchParentSize()
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MidnightIndigo.copy(alpha = 0.55f),
                                DeepCosmicSurface.copy(alpha = 0.86f),
                                DeepCosmicSurface.copy(alpha = 0.96f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_brand_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isWakeActive) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = SaffronGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Hey Mira",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Interactive Animated Voice Orb
                AcousticVoiceOrb(
                    isListening = uiState.isListening,
                    isHandsFreeReady = isWakeActive,
                    audioLevel = activeAudioLevel,
                    onClick = onToggleListen
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Status & live partial speech box
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_banner"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isListening) {
                            SaffronGold.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedContent(
                            targetState = uiState.partialTranscript.ifEmpty { uiState.statusText },
                            label = "mira_status_text"
                        ) { displayText ->
                            Text(
                                text = displayText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Primary voice command trigger button
                Button(
                    onClick = onToggleListen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("listen_button"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isListening) CoralError else ElectricViolet,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_microphone_button),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(
                            if (uiState.isListening) R.string.action_listen_stop else R.string.action_listen_start
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick typed Hindi/English command input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.typedCommand,
                        onValueChange = onTypedCommandChange,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("text_command_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.action_type_command_placeholder),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSubmitTypedCommand() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricViolet,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                            focusedContainerColor = MidnightIndigo.copy(alpha = 0.65f),
                            unfocusedContainerColor = MidnightIndigo.copy(alpha = 0.5f)
                        )
                    )

                    IconButton(
                        onClick = onSubmitTypedCommand,
                        enabled = uiState.typedCommand.isNotBlank(),
                        modifier = Modifier
                            .size(52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("run_text_command_button"),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_text_command)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AcousticVoiceOrb(
    isListening: Boolean,
    isHandsFreeReady: Boolean,
    audioLevel: Float,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_orb_pulse")
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_breath"
    )
    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "smooth_audio_level"
    )

    Box(
        modifier = Modifier
            .size(138.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cd_microphone_button),
                onClick = onClick
            )
            .testTag("voice_orb_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            val energyBoost = if (isListening) smoothAudio * 0.24f else smoothAudio * 0.12f

            // Outer ring
            val outerRadius = maxR * (0.76f + idleBreath * 0.08f + energyBoost).coerceAtMost(0.98f)
            drawCircle(
                color = (if (isListening) SaffronGold else ElectricViolet)
                    .copy(alpha = if (isListening) 0.24f else if (isHandsFreeReady) 0.18f else 0.10f),
                radius = outerRadius,
                center = center
            )

            // Mid acoustic ring
            val midRadius = maxR * (0.64f + idleBreath * 0.05f + energyBoost * 0.7f).coerceAtMost(0.90f)
            drawCircle(
                color = (if (isListening) ElectricViolet else SaffronGold)
                    .copy(alpha = if (isListening) 0.45f else 0.25f),
                radius = midRadius,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        // Core glowing orb button
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = if (isListening) {
                            listOf(CoralError, SaffronGold)
                        } else {
                            listOf(ElectricViolet, Color(0xFF4F46E5))
                        }
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.cd_microphone_button),
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}
