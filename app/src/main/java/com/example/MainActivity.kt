package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.ui.MiraScreen
import com.example.ui.MiraViewModel
import com.example.ui.theme.MiraTheme
import com.example.voice.MiraAction
import com.example.voice.MiraCommandParser
import com.example.voice.MiraVoiceCallbacks
import com.example.voice.MiraVoiceController
import com.example.voice.MiraWakeWordService
import com.example.voice.WakeWordCoordinator
import com.example.voice.WakeWordEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MiraViewModel by viewModels {
        MiraViewModel.Factory(applicationContext)
    }

    private lateinit var voiceController: MiraVoiceController
    private var lastHandledWakeTimestamp: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        voiceController = MiraVoiceController(
            context = this,
            callbacks = object : MiraVoiceCallbacks {
                override fun onListeningStateChanged(listening: Boolean) {
                    viewModel.onListeningChanged(listening)
                }

                override fun onStatusTextChanged(status: String) {
                    viewModel.onStatusChanged(status)
                }

                override fun onPartialSpeech(partial: String) {
                    viewModel.onPartialTranscriptChanged(partial)
                }

                override fun onAudioRmsChanged(normalizedLevel: Float) {
                    viewModel.onCommandAudioLevelChanged(normalizedLevel)
                }

                override fun onFinalSpeechRecognized(phrase: String) {
                    executeVoicePhrase(phrase)
                }
            }
        )

        // Observe live wake-word events while MainActivity is active
        lifecycleScope.launch {
            WakeWordCoordinator.events.collect { event ->
                when (event) {
                    is WakeWordEvent.WakeWordDetected -> {
                        if (event.timestampMs > lastHandledWakeTimestamp) {
                            lastHandledWakeTimestamp = event.timestampMs
                            handleWakeWordTrigger(event.trailingCommand)
                        }
                    }
                }
            }
        }

        handleWakeIntent(intent)

        setContent {
            MiraTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                var pendingPermissionAction by remember { mutableStateOf<PendingPermissionAction?>(null) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val audioGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
                        hasAudioPermission()
                    if (audioGranted) {
                        when (pendingPermissionAction) {
                            PendingPermissionAction.START_LISTEN -> {
                                voiceController.startListening()
                            }

                            PendingPermissionAction.START_WAKE_SERVICE -> {
                                viewModel.setWakeWordEnabled(true)
                                MiraWakeWordService.start(this@MainActivity)
                                voiceController.speak(getString(R.string.status_permission_granted))
                            }

                            null -> {
                                voiceController.speak(getString(R.string.status_permission_granted))
                            }
                        }
                    } else {
                        viewModel.onStatusChanged(getString(R.string.status_permission_required))
                        if (pendingPermissionAction == PendingPermissionAction.START_WAKE_SERVICE) {
                            viewModel.setWakeWordEnabled(false)
                        }
                    }
                    pendingPermissionAction = null
                }

                // Auto-restore wake-word background service if user previously enabled it and permission is granted
                LaunchedEffect(uiState.wakeWordEnabledPref) {
                    if (uiState.wakeWordEnabledPref &&
                        hasAudioPermission() &&
                        WakeWordCoordinator.serviceStatus.value == com.example.voice.WakeWordServiceStatus.OFF
                    ) {
                        MiraWakeWordService.start(this@MainActivity)
                    }
                }

                MiraScreen(
                    uiState = uiState,
                    onToggleListen = {
                        if (voiceController.isListening) {
                            voiceController.stopListening()
                        } else if (hasAudioPermission()) {
                            voiceController.startListening()
                        } else {
                            pendingPermissionAction = PendingPermissionAction.START_LISTEN
                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        }
                    },
                    onTypedCommandChange = viewModel::onTypedCommandChanged,
                    onSubmitTypedCommand = {
                        val phrase = uiState.typedCommand.trim()
                        if (phrase.isNotEmpty()) {
                            viewModel.clearTypedCommand()
                            executeVoicePhrase(phrase)
                        }
                    },
                    onToggleWakeWord = { enable ->
                        if (enable) {
                            val neededPermissions = buildList {
                                if (!hasAudioPermission()) {
                                    add(Manifest.permission.RECORD_AUDIO)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (neededPermissions.isEmpty()) {
                                viewModel.setWakeWordEnabled(true)
                                MiraWakeWordService.start(this@MainActivity)
                            } else {
                                pendingPermissionAction = PendingPermissionAction.START_WAKE_SERVICE
                                permissionLauncher.launch(neededPermissions.toTypedArray())
                            }
                        } else {
                            viewModel.setWakeWordEnabled(false)
                            MiraWakeWordService.stop(this@MainActivity)
                        }
                    },
                    onSelectSensitivity = viewModel::setSensitivity,
                    onSelectWakePhrase = viewModel::setWakePhrasePreset,
                    onOpenGemini = { voiceController.openGemini() },
                    onTellTime = {
                        val msg = voiceController.executeAction(MiraAction.TellTime)
                        viewModel.recordCommandHistory(getString(R.string.example_cmd_time), msg)
                    },
                    onOpenWifi = {
                        val msg = voiceController.executeAction(MiraAction.OpenWifiSettings)
                        viewModel.recordCommandHistory(getString(R.string.action_wifi_settings), msg)
                    },
                    onOpenBluetooth = {
                        val msg = voiceController.executeAction(MiraAction.OpenBluetoothSettings)
                        viewModel.recordCommandHistory(getString(R.string.example_cmd_bluetooth), msg)
                    },
                    onOpenSettings = {
                        val msg = voiceController.executeAction(MiraAction.OpenDeviceSettings)
                        viewModel.recordCommandHistory(getString(R.string.action_open_settings), msg)
                    },
                    onPhoneChange = viewModel::onPhoneNumberChanged,
                    onMessageChange = viewModel::onWhatsAppMessageChanged,
                    onSendWhatsApp = {
                        voiceController.sendWhatsAppMessage(
                            rawPhone = uiState.phoneNumber,
                            rawMessage = uiState.whatsappMessage
                        )
                    },
                    onDialPhone = {
                        voiceController.dialPhoneNumber(uiState.phoneNumber)
                    },
                    onRunCommand = { phrase -> executeVoicePhrase(phrase) },
                    onClearHistory = viewModel::clearHistory
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeIntent(intent)
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(MiraWakeWordService.EXTRA_WAKE_WORD_TRIGGERED, false) == true) {
            intent.removeExtra(MiraWakeWordService.EXTRA_WAKE_WORD_TRIGGERED)
            val trailingCommand = intent.getStringExtra(MiraWakeWordService.EXTRA_TRAILING_COMMAND).orEmpty()
            intent.removeExtra(MiraWakeWordService.EXTRA_TRAILING_COMMAND)
            val now = System.currentTimeMillis()
            if (now - lastHandledWakeTimestamp > 1_200L) {
                lastHandledWakeTimestamp = now
                handleWakeWordTrigger(trailingCommand)
            }
        }
    }

    private fun handleWakeWordTrigger(trailingCommand: String) {
        if (!hasAudioPermission()) return

        if (trailingCommand.isNotBlank()) {
            executeVoicePhrase(trailingCommand)
        } else {
            // Pause AudioRecord VAD, acknowledge hands-free trigger, then start command SpeechRecognizer
            WakeWordCoordinator.setPausedForCommand(true)
            voiceController.speak(getString(R.string.wake_word_ack_speech))
            lifecycleScope.launch {
                delay(750L)
                if (!voiceController.isListening) {
                    voiceController.startListening()
                }
            }
        }
    }

    private fun executeVoicePhrase(phrase: String) {
        val action = MiraCommandParser.parse(
            rawInput = phrase,
            fallbackPhoneBox = viewModel.uiState.value.phoneNumber
        )
        val response = voiceController.executeAction(action)
        viewModel.recordCommandHistory(phrase = phrase, response = response)
    }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        if (::voiceController.isInitialized) {
            voiceController.release()
        }
        super.onDestroy()
    }

    private enum class PendingPermissionAction {
        START_LISTEN,
        START_WAKE_SERVICE
    }
}
