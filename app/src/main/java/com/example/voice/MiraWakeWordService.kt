package com.example.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Foreground microphone service that continuously listens for the "Hey Mira" / "हे मीरा" wake word.
 *
 * Two-stage pipeline:
 * 1. Stage 1 ([AudioRecordVadDetector]): Captures 16 kHz PCM audio via Android's [android.media.AudioRecord]
 *    and watches for human speech energy above an adaptive ambient noise floor.
 * 2. Stage 2 ([SpeechRecognizer]): When speech is detected, releases AudioRecord cleanly and runs a
 *    short verification window to match "Hey Mira" / "हे मीरा" (or user-selected wake phrase).
 *    When matched, triggers [MainActivity] / voice command listener hands-free without pressing a button.
 */
class MiraWakeWordService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val vadDetector = AudioRecordVadDetector()
    private var monitorJob: Job? = null
    private var activeRecognizer: SpeechRecognizer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPermission) {
            WakeWordCoordinator.updateStatus(
                WakeWordServiceStatus.ERROR,
                getString(R.string.status_error_permission)
            )
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (ex: Exception) {
            WakeWordCoordinator.updateStatus(
                WakeWordServiceStatus.ERROR,
                ex.message ?: getString(R.string.wake_word_status_error)
            )
            stopSelf()
            return START_NOT_STICKY
        }

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        if (monitorJob?.isActive == true) return

        monitorJob = serviceScope.launch {
            while (isActive) {
                if (WakeWordCoordinator.isPausedForCommand.value) {
                    WakeWordCoordinator.updateStatus(WakeWordServiceStatus.PAUSED_FOR_COMMAND)
                    delay(250)
                    continue
                }

                WakeWordCoordinator.updateStatus(WakeWordServiceStatus.MONITORING)
                val vadResult = withContext(Dispatchers.IO) {
                    vadDetector.waitForSpeech(
                        sensitivityProvider = { WakeWordCoordinator.sensitivity.value },
                        shouldPause = { WakeWordCoordinator.isPausedForCommand.value },
                        onAudioLevel = { level -> WakeWordCoordinator.updateAudioLevel(level) }
                    )
                }

                if (!isActive) break

                when (vadResult) {
                    is AudioRecordVadDetector.Result.Paused -> {
                        WakeWordCoordinator.updateStatus(WakeWordServiceStatus.PAUSED_FOR_COMMAND)
                        delay(250)
                    }

                    is AudioRecordVadDetector.Result.Failure -> {
                        WakeWordCoordinator.updateStatus(
                            WakeWordServiceStatus.ERROR,
                            vadResult.reason
                        )
                        delay(2_000)
                    }

                    is AudioRecordVadDetector.Result.SpeechDetected -> {
                        if (WakeWordCoordinator.isPausedForCommand.value) continue

                        WakeWordCoordinator.updateStatus(WakeWordServiceStatus.VERIFYING_SPEECH)
                        val match = verifyWakeWordWithSpeechRecognizer()

                        if (match.matched) {
                            WakeWordCoordinator.updateStatus(WakeWordServiceStatus.TRIGGERED)
                            WakeWordCoordinator.emitWakeWordDetected(
                                detectedPhrase = match.detectedPhrase,
                                trailingCommand = match.trailingCommand
                            )
                            launchAssistantForCommand(match.trailingCommand)
                            // Allow MainActivity time to take over the microphone cleanly
                            delay(1_800)
                            while (isActive && WakeWordCoordinator.isPausedForCommand.value) {
                                WakeWordCoordinator.updateStatus(WakeWordServiceStatus.PAUSED_FOR_COMMAND)
                                delay(250)
                            }
                        } else {
                            delay(350)
                        }
                    }
                }
            }
        }
    }

    private suspend fun verifyWakeWordWithSpeechRecognizer(): WakeWordMatchResult {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            return WakeWordMatchResult(matched = false)
        }

        val deferred = CompletableDeferred<WakeWordMatchResult>()
        val preset = WakeWordCoordinator.wakePhrasePreset.value

        withContext(Dispatchers.Main) {
            destroyActiveRecognizer()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this@MiraWakeWordService)
            activeRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    WakeWordCoordinator.updateAudioLevel(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (!deferred.isCompleted) {
                        deferred.complete(WakeWordMatchResult(matched = false))
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partials = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        .orEmpty()
                    for (candidate in partials) {
                        val result = WakeWordMatcher.match(candidate, preset)
                        // Trigger immediately if exact wake phrase is heard without waiting for silence
                        if (result.matched && result.trailingCommand.isEmpty()) {
                            // Keep listening briefly in case user says a command right after "Hey Mira"
                            return
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val phrases = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        .orEmpty()
                    var bestMatch = WakeWordMatchResult(matched = false)
                    for (candidate in phrases) {
                        val result = WakeWordMatcher.match(candidate, preset)
                        if (result.matched) {
                            bestMatch = result
                            break
                        }
                    }
                    if (!deferred.isCompleted) {
                        deferred.complete(bestMatch)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    700L
                )
            }

            try {
                recognizer.startListening(intent)
            } catch (_: Exception) {
                if (!deferred.isCompleted) {
                    deferred.complete(WakeWordMatchResult(matched = false))
                }
            }
        }

        val outcome = withTimeoutOrNull(4_500L) {
            deferred.await()
        } ?: WakeWordMatchResult(matched = false)

        withContext(Dispatchers.Main) {
            destroyActiveRecognizer()
        }
        return outcome
    }

    private fun destroyActiveRecognizer() {
        try {
            activeRecognizer?.cancel()
            activeRecognizer?.destroy()
        } catch (_: Exception) {
        }
        activeRecognizer = null
    }

    private fun launchAssistantForCommand(trailingCommand: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WAKE_WORD_TRIGGERED, true)
            putExtra(EXTRA_TRAILING_COMMAND, trailingCommand)
        }
        try {
            startActivity(openIntent)
        } catch (_: Exception) {
            // If OS blocks background activity launch, MainActivity still receives WakeWordCoordinator events when visible
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_notification_channel_desc)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MiraWakeWordService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_notification_title))
            .setContentText(getString(R.string.wake_notification_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                0,
                getString(R.string.wake_notification_stop),
                stopPendingIntent
            )
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        destroyActiveRecognizer()
        serviceScope.cancel()
        WakeWordCoordinator.updateStatus(WakeWordServiceStatus.OFF)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "mira_wake_word_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.example.voice.ACTION_START_WAKE_WORD"
        const val ACTION_STOP = "com.example.voice.ACTION_STOP_WAKE_WORD"
        const val EXTRA_WAKE_WORD_TRIGGERED = "extra_wake_word_triggered"
        const val EXTRA_TRAILING_COMMAND = "extra_trailing_command"

        fun start(context: Context) {
            val intent = Intent(context, MiraWakeWordService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MiraWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
