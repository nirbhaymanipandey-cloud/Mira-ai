package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.ui.components.ExampleCommandsCard
import com.example.ui.components.GeminiActionCard
import com.example.ui.components.QuickDeviceControlsCard
import com.example.ui.components.RecentCommandsCard
import com.example.ui.components.VoiceStudioHero
import com.example.ui.components.WakeWordControlCard
import com.example.ui.components.WhatsAppQuickMessageCard
import com.example.ui.theme.DeepCosmicSurface
import com.example.ui.theme.MidnightIndigo
import com.example.voice.WakePhrasePreset
import com.example.voice.WakeWordSensitivity

@Composable
fun MiraScreen(
    uiState: MiraUiState,
    onToggleListen: () -> Unit,
    onTypedCommandChange: (String) -> Unit,
    onSubmitTypedCommand: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSelectSensitivity: (WakeWordSensitivity) -> Unit,
    onSelectWakePhrase: (WakePhrasePreset) -> Unit,
    onOpenGemini: () -> Unit,
    onTellTime: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenSettings: () -> Unit,
    onPhoneChange: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onSendWhatsApp: () -> Unit,
    onDialPhone: () -> Unit,
    onRunCommand: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(MidnightIndigo, DeepCosmicSurface, MidnightIndigo)
                    )
                )
                .padding(innerPadding)
        ) {
            val isExpanded = maxWidth >= 840.dp

            if (isExpanded) {
                // Canonical two-pane layout for tablets / foldables
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        VoiceStudioHero(
                            uiState = uiState,
                            onToggleListen = onToggleListen,
                            onTypedCommandChange = onTypedCommandChange,
                            onSubmitTypedCommand = onSubmitTypedCommand
                        )
                        WakeWordControlCard(
                            uiState = uiState,
                            onToggleWakeWord = onToggleWakeWord,
                            onSelectSensitivity = onSelectSensitivity,
                            onSelectWakePhrase = onSelectWakePhrase
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GeminiActionCard(onOpenGemini = onOpenGemini)
                        QuickDeviceControlsCard(
                            onTellTime = onTellTime,
                            onOpenWifi = onOpenWifi,
                            onOpenBluetooth = onOpenBluetooth,
                            onOpenSettings = onOpenSettings
                        )
                        WhatsAppQuickMessageCard(
                            phoneNumber = uiState.phoneNumber,
                            message = uiState.whatsappMessage,
                            onPhoneChange = onPhoneChange,
                            onMessageChange = onMessageChange,
                            onSendWhatsApp = onSendWhatsApp,
                            onDialPhone = onDialPhone
                        )
                        RecentCommandsCard(
                            entries = uiState.recentCommands,
                            onReplayCommand = onRunCommand,
                            onClearHistory = onClearHistory
                        )
                        ExampleCommandsCard(onRunExample = onRunCommand)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            } else {
                // Mobile-first centered scrollable column with max 600.dp width
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        VoiceStudioHero(
                            uiState = uiState,
                            onToggleListen = onToggleListen,
                            onTypedCommandChange = onTypedCommandChange,
                            onSubmitTypedCommand = onSubmitTypedCommand
                        )

                        WakeWordControlCard(
                            uiState = uiState,
                            onToggleWakeWord = onToggleWakeWord,
                            onSelectSensitivity = onSelectSensitivity,
                            onSelectWakePhrase = onSelectWakePhrase
                        )

                        GeminiActionCard(onOpenGemini = onOpenGemini)

                        QuickDeviceControlsCard(
                            onTellTime = onTellTime,
                            onOpenWifi = onOpenWifi,
                            onOpenBluetooth = onOpenBluetooth,
                            onOpenSettings = onOpenSettings
                        )

                        WhatsAppQuickMessageCard(
                            phoneNumber = uiState.phoneNumber,
                            message = uiState.whatsappMessage,
                            onPhoneChange = onPhoneChange,
                            onMessageChange = onMessageChange,
                            onSendWhatsApp = onSendWhatsApp,
                            onDialPhone = onDialPhone
                        )

                        RecentCommandsCard(
                            entries = uiState.recentCommands,
                            onReplayCommand = onRunCommand,
                            onClearHistory = onClearHistory
                        )

                        ExampleCommandsCard(onRunExample = onRunCommand)

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
