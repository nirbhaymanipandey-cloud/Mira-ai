package com.example.voice

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WakeWordServiceStatus {
    OFF,
    MONITORING,
    VERIFYING_SPEECH,
    TRIGGERED,
    PAUSED_FOR_COMMAND,
    ERROR
}

sealed class WakeWordEvent {
    data class WakeWordDetected(
        val detectedPhrase: String,
        val trailingCommand: String,
        val timestampMs: Long = System.currentTimeMillis()
    ) : WakeWordEvent()
}

/**
 * Process-scoped coordinator connecting [MiraWakeWordService] and UI/ViewModel without tight coupling.
 * Prevents microphone contention between AudioRecord VAD and active SpeechRecognizer command capture.
 */
object WakeWordCoordinator {

    private val _serviceStatus = MutableStateFlow(WakeWordServiceStatus.OFF)
    val serviceStatus: StateFlow<WakeWordServiceStatus> = _serviceStatus.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isPausedForCommand = MutableStateFlow(false)
    val isPausedForCommand: StateFlow<Boolean> = _isPausedForCommand.asStateFlow()

    private val _sensitivity = MutableStateFlow(WakeWordSensitivity.MEDIUM)
    val sensitivity: StateFlow<WakeWordSensitivity> = _sensitivity.asStateFlow()

    private val _wakePhrasePreset = MutableStateFlow(WakePhrasePreset.HEY_MIRA)
    val wakePhrasePreset: StateFlow<WakePhrasePreset> = _wakePhrasePreset.asStateFlow()

    private val _events = MutableSharedFlow<WakeWordEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<WakeWordEvent> = _events.asSharedFlow()

    fun updateStatus(status: WakeWordServiceStatus, error: String? = null) {
        _serviceStatus.value = status
        _errorMessage.value = error
        if (status == WakeWordServiceStatus.OFF || status == WakeWordServiceStatus.PAUSED_FOR_COMMAND) {
            _audioLevel.value = 0f
        }
    }

    fun updateAudioLevel(normalizedLevel: Float) {
        _audioLevel.value = normalizedLevel.coerceIn(0f, 1f)
    }

    fun setPausedForCommand(paused: Boolean) {
        _isPausedForCommand.value = paused
    }

    fun updateConfig(sensitivity: WakeWordSensitivity, preset: WakePhrasePreset) {
        _sensitivity.value = sensitivity
        _wakePhrasePreset.value = preset
    }

    fun emitWakeWordDetected(detectedPhrase: String, trailingCommand: String) {
        _events.tryEmit(
            WakeWordEvent.WakeWordDetected(
                detectedPhrase = detectedPhrase,
                trailingCommand = trailingCommand
            )
        )
    }
}
