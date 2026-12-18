package com.pico.cookassistant.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.pico.cookassistant.data.remote.HttpJsonHelper
import com.pico.cookassistant.domain.model.AiSettingsConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import org.json.JSONObject

enum class VoiceCommand(val displayLabel: String, val triggerExample: String) {
    NEXT_STEP("下一步", "「下一步」"),
    PREV_STEP("上一步", "「上一步」"),
    START_TIMER("开始计时", "「开始计时」"),
    ADD_ONE_MINUTE("加一分钟", "「加一分钟」"),
    PAUSE_VIDEO("暂停视频", "「暂停视频」"),
    REPLAY_STEP("重播这一步", "「重播这一步」"),
    DISMISS_ALARM("关闭闹钟", "「知道了」"),
}

object VoiceCommandParser {
    fun parse(rawTranscript: String): VoiceCommand? {
        val text = rawTranscript.trim().lowercase()
        if (text.isEmpty()) return null
        return when {
            text.contains("知道了") || text.contains("关闭闹钟") || text.contains("关闹钟") ||
                text.contains("停铃") || text.contains("停止响铃") || text.contains("关闭提醒") ->
                VoiceCommand.DISMISS_ALARM

            text.contains("加一分") || text.contains("加1分") || text.contains("延一分") ||
                text.contains("延1分") || text.contains("再延") || text.contains("加六十秒") ->
                VoiceCommand.ADD_ONE_MINUTE

            text.contains("开始计时") || text.contains("启动计时") || text.contains("打开计时") ||
                text.contains("帮我计时") ->
                VoiceCommand.START_TIMER

            text.contains("重播") || text.contains("再看一遍") || text.contains("重新播放") ||
                text.contains("回放这一步") ->
                VoiceCommand.REPLAY_STEP

            text.contains("暂停视频") || text.contains("暂停播放") || text.contains("停止视频") ||
                text.contains("暂停教学") ->
                VoiceCommand.PAUSE_VIDEO

            text.contains("下一步") || text.contains("下一阶段") || text.contains("往后一步") ||
                text.contains("下一个步骤") ->
                VoiceCommand.NEXT_STEP

            text.contains("上一步") || text.contains("前一步") || text.contains("退回上一步") ||
                text.contains("上一个步骤") ->
                VoiceCommand.PREV_STEP

            else -> null
        }
    }
}

/**
 * Phase 1: Hands-Free Kitchen Voice Controller.
 * - Primary path: Android on-device/system [SpeechRecognizer] continuous listening loop.
 * - Fallback / Cloud path: 3.2s PCM WAV capture uploaded to OpenAI Whisper `/audio/transcriptions`.
 */
class VoiceCommandController(
    context: Context,
    private val onStatusChange: (isListening: Boolean, bubbleText: String) -> Unit,
    private val onCommandRecognized: (VoiceCommand, String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cloudExecutor = Executors.newSingleThreadExecutor()

    private var speechRecognizer: SpeechRecognizer? = null
    @Volatile
    private var continuousListeningDesired = false
    @Volatile
    private var cloudCaptureInFlight = false
    private var lastDispatchedCommandMs = 0L

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startContinuousListening(aiSettings: AiSettingsConfig) {
        if (!hasRecordAudioPermission()) {
            onStatusChange(false, "需授予麦克风权限方可开启免手语音")
            return
        }
        continuousListeningDesired = true
        mainHandler.post {
            if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
                startSystemRecognizerLoop()
            } else if (aiSettings.whisperApiKey.isNotBlank() || aiSettings.apiKey.isNotBlank()) {
                captureSingleWhisperUtterance(aiSettings)
            } else {
                continuousListeningDesired = false
                onStatusChange(false, "当前头显未安装系统语音服务，可在设置页配置 Whisper 接口或点击口令快捷条")
            }
        }
    }

    fun stopListening() {
        continuousListeningDesired = false
        mainHandler.post {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
            onStatusChange(false, "免手语音监听已暂停")
        }
    }

    fun captureSingleWhisperUtterance(aiSettings: AiSettingsConfig) {
        if (!hasRecordAudioPermission()) {
            onStatusChange(false, "请先授予麦克风录音权限")
            return
        }
        val key = aiSettings.whisperApiKey.ifBlank { aiSettings.apiKey }
        if (key.isBlank()) {
            onStatusChange(false, "请先在 AI 设置页配置语音或大模型 API Key")
            return
        }
        if (cloudCaptureInFlight) return
        cloudCaptureInFlight = true
        onStatusChange(true, "正在聆听口令（3秒）…请说「下一步 / 开始计时 / 知道了」")

        cloudExecutor.execute {
            val wavFile = File(appContext.cacheDir, "voice_cmd_capture.wav")
            try {
                recordShortWav(wavFile, durationMs = 3_200L)
                val resp = HttpJsonHelper.postMultipartAudioTranscription(
                    baseUrl = aiSettings.whisperBaseUrl.ifBlank { aiSettings.baseUrl },
                    apiKey = key,
                    model = aiSettings.whisperModel.ifBlank { "whisper-1" },
                    audioFile = wavFile,
                )
                val transcript = JSONObject(resp).optString("text").trim()
                mainHandler.post {
                    handleTranscriptResult(transcript, isFinal = true)
                    if (!continuousListeningDesired) {
                        onStatusChange(false, if (transcript.isBlank()) "未听清口令" else "识别：$transcript")
                    }
                }
            } catch (e: Throwable) {
                mainHandler.post {
                    onStatusChange(false, "云端语音识别异常：${e.message?.take(36)}")
                }
            } finally {
                cloudCaptureInFlight = false
                runCatching { wavFile.delete() }
            }
        }
    }

    private fun startSystemRecognizerLoop() {
        if (!continuousListeningDesired) return
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(
                    object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            onStatusChange(true, "语音免手监听中：可说「下一步」「开始计时」「知道了」")
                        }

                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            if (continuousListeningDesired) {
                                scheduleRestart(350L)
                            }
                        }

                        override fun onError(error: Int) {
                            if (continuousListeningDesired) {
                                scheduleRestart(900L)
                            } else {
                                onStatusChange(false, "语音待机")
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val top = list?.firstOrNull().orEmpty()
                            handleTranscriptResult(top, isFinal = true)
                            if (continuousListeningDesired) {
                                scheduleRestart(350L)
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val top = list?.firstOrNull().orEmpty()
                            if (top.isNotBlank()) {
                                handleTranscriptResult(top, isFinal = false)
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    },
                )
            }
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { speechRecognizer?.startListening(intent) }.onFailure {
            onStatusChange(false, "启动系统语音识别失败：${it.message?.take(30)}")
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.postDelayed(
            {
                if (continuousListeningDesired) {
                    runCatching { speechRecognizer?.cancel() }
                    startSystemRecognizerLoop()
                }
            },
            delayMs,
        )
    }

    private fun handleTranscriptResult(transcript: String, isFinal: Boolean) {
        if (transcript.isBlank()) return
        val cmd = VoiceCommandParser.parse(transcript)
        if (cmd != null) {
            val now = System.currentTimeMillis()
            if (now - lastDispatchedCommandMs >= 1_100L) {
                lastDispatchedCommandMs = now
                onStatusChange(continuousListeningDesired, "已执行口令【${cmd.displayLabel}】 ← \"$transcript\"")
                onCommandRecognized(cmd, transcript)
            }
        } else if (isFinal) {
            onStatusChange(continuousListeningDesired, "听到：\"$transcript\"（未匹配口令）")
        } else {
            onStatusChange(continuousListeningDesired, "聆听中：\"$transcript\"…")
        }
    }

    @Suppress("MissingPermission")
    private fun recordShortWav(outFile: File, durationMs: Long) {
        val sampleRate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf,
        )
        val pcmOut = ByteArrayOutputStream()
        try {
            recorder.startRecording()
            val buf = ByteArray(2048)
            val endAt = System.currentTimeMillis() + durationMs
            while (System.currentTimeMillis() < endAt) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) pcmOut.write(buf, 0, read)
            }
        } finally {
            runCatching {
                recorder.stop()
                recorder.release()
            }
        }
        val pcmBytes = pcmOut.toByteArray()
        outFile.writeBytes(wrapPcm16MonoAsWav(pcmBytes, sampleRate))
    }

    private fun wrapPcm16MonoAsWav(pcmData: ByteArray, sampleRate: Int): ByteArray {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + pcmData.size)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(1) // Mono
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcmData.size)
        return header.array() + pcmData
    }
}
