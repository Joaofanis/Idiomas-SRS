package com.example.data.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.api.GeminiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale

sealed class AudioPlaybackState {
    object Idle : AudioPlaybackState()
    data class Loading(val key: String) : AudioPlaybackState()
    data class Playing(val key: String, val isNeural: Boolean) : AudioPlaybackState()
}

/**
 * Gerencia reprodução de voz neural (Fish Audio S3 Pro) com cache em disco local,
 * fallback automático para TextToSpeech nativo do Android quando offline ou em erro,
 * e gravação de voz temporária via MediaRecorder para transcrição (Fish Audio Transcribe 2 Pro).
 */
class VoiceAudioManager(
    private val context: Context,
    private val scope: CoroutineScope
) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "VoiceAudioManager"
        private const val CACHE_DIR_NAME = "neural_tts_cache"
        private const val MAX_CACHE_BYTES = 25L * 1024L * 1024L // 25 MB
    }

    private val cacheDir = File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var playbackJob: Job? = null

    private val _playbackState = MutableStateFlow<AudioPlaybackState>(AudioPlaybackState.Idle)
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    private val _lastAudioSourceIsNeural = MutableStateFlow<Boolean?>(null)
    val lastAudioSourceIsNeural: StateFlow<Boolean?> = _lastAudioSourceIsNeural.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao inicializar TextToSpeech local", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    _playbackState.value = AudioPlaybackState.Idle
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _playbackState.value = AudioPlaybackState.Idle
                }
            })
        }
    }

    fun speak(
        key: String,
        text: String,
        language: String,
        voiceRole: String? = null,
        speed: Float = 1.0f,
        onComplete: (() -> Unit)? = null
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            onComplete?.invoke()
            return
        }

        stopPlayback()
        playbackJob = scope.launch {
            val cacheFile = getCacheFile(cleanText, language, voiceRole)
            if (cacheFile.exists() && cacheFile.length() > 128L) {
                cacheFile.setLastModified(System.currentTimeMillis())
                _lastAudioSourceIsNeural.value = true
                playAudioFile(key, cacheFile, speed, onComplete)
                return@launch
            }

            if (isOnline() && GeminiManager.isApiKeyConfigured()) {
                _playbackState.value = AudioPlaybackState.Loading(key)
                val result = GeminiManager.synthesizeSpeechWithFishAudio(cleanText, language, voiceRole)
                val bytes = result.getOrNull()
                if (bytes != null && bytes.size > 128) {
                    withContext(Dispatchers.IO) {
                        cacheFile.writeBytes(bytes)
                        pruneCacheIfNeeded()
                    }
                    _lastAudioSourceIsNeural.value = true
                    playAudioFile(key, cacheFile, speed, onComplete)
                    return@launch
                }
            }

            // Fallback transparente para TTS nativo do Android
            _lastAudioSourceIsNeural.value = false
            speakWithLocalTts(key, cleanText, language, speed, onComplete)
        }
    }

    suspend fun speakAndAwait(
        key: String,
        text: String,
        language: String,
        voiceRole: String? = null,
        speed: Float = 1.0f
    ): Boolean = withContext(Dispatchers.Main) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return@withContext false

        val cacheFile = getCacheFile(cleanText, language, voiceRole)
        val fileToPlay = if (cacheFile.exists() && cacheFile.length() > 128L) {
            cacheFile.setLastModified(System.currentTimeMillis())
            _lastAudioSourceIsNeural.value = true
            cacheFile
        } else if (isOnline() && GeminiManager.isApiKeyConfigured()) {
            _playbackState.value = AudioPlaybackState.Loading(key)
            val result = GeminiManager.synthesizeSpeechWithFishAudio(cleanText, language, voiceRole)
            val bytes = result.getOrNull()
            if (bytes != null && bytes.size > 128) {
                withContext(Dispatchers.IO) {
                    cacheFile.writeBytes(bytes)
                    pruneCacheIfNeeded()
                }
                _lastAudioSourceIsNeural.value = true
                cacheFile
            } else {
                null
            }
        } else {
            null
        }

        if (fileToPlay != null) {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                cont.invokeOnCancellation {
                    stopPlayback()
                }
                playAudioFile(key, fileToPlay, speed) {
                    if (cont.isActive) cont.resumeWith(Result.success(true))
                }
            }
        } else {
            _lastAudioSourceIsNeural.value = false
            val started = speakWithLocalTts(key, cleanText, language, speed, null)
            if (started) {
                kotlinx.coroutines.delay((cleanText.length * 65L).coerceIn(1200L, 6500L))
            }
            started
        }
    }

    private fun playAudioFile(
        key: String,
        file: File,
        speed: Float,
        onComplete: (() -> Unit)?
    ) {
        try {
            mediaPlayer?.release()
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
                    try {
                        playbackParams = PlaybackParams().setSpeed(speed)
                    } catch (e: Exception) {
                        Log.w(TAG, "PlaybackParams não suportado neste dispositivo: ${e.message}")
                    }
                }
                setOnCompletionListener {
                    _playbackState.value = AudioPlaybackState.Idle
                    it.release()
                    if (mediaPlayer === it) mediaPlayer = null
                    onComplete?.invoke()
                }
                setOnErrorListener { mp, _, _ ->
                    _playbackState.value = AudioPlaybackState.Idle
                    mp.release()
                    if (mediaPlayer === mp) mediaPlayer = null
                    onComplete?.invoke()
                    true
                }
                start()
            }
            mediaPlayer = player
            _playbackState.value = AudioPlaybackState.Playing(key, isNeural = true)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao reproduzir MP3 cacheado, usando TTS local", e)
            _playbackState.value = AudioPlaybackState.Idle
            onComplete?.invoke()
        }
    }

    private fun speakWithLocalTts(
        key: String,
        text: String,
        language: String,
        speed: Float,
        onComplete: (() -> Unit)?
    ): Boolean {
        if (!isTtsReady || tts == null) {
            _playbackState.value = AudioPlaybackState.Idle
            onComplete?.invoke()
            return false
        }
        val locale = when (language.lowercase().trim()) {
            "inglês", "ingles" -> Locale.US
            "espanhol", "espanha" -> Locale("es", "ES")
            "italiano", "itália", "italia" -> Locale.ITALY
            else -> Locale("pt", "BR")
        }
        tts?.language = locale
        tts?.setSpeechRate((0.85f * speed).coerceIn(0.5f, 1.5f))
        _playbackState.value = AudioPlaybackState.Playing(key, isNeural = false)
        val utteranceId = "utt_${System.currentTimeMillis()}"
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) {
                    _playbackState.value = AudioPlaybackState.Idle
                    onComplete?.invoke()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) {
                    _playbackState.value = AudioPlaybackState.Idle
                    onComplete?.invoke()
                }
            }
        })
        val res = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) ?: TextToSpeech.ERROR
        if (res == TextToSpeech.ERROR) {
            _playbackState.value = AudioPlaybackState.Idle
            onComplete?.invoke()
            return false
        }
        return true
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {}
        mediaPlayer = null
        try {
            tts?.stop()
        } catch (_: Exception) {}
        _playbackState.value = AudioPlaybackState.Idle
    }

    fun startRecording(): Boolean {
        cancelRecording()
        return try {
            val outFile = File(context.cacheDir, "voice_rec_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(64000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            currentRecordingFile = outFile
            true
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao iniciar gravação de áudio", e)
            cancelRecording()
            false
        }
    }

    fun stopRecording(): File? {
        val file = currentRecordingFile
        return try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            currentRecordingFile = null
            if (file != null && file.exists() && file.length() > 128L) file else {
                file?.delete()
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao parar gravação (áudio muito curto?): ${e.message}")
            mediaRecorder?.release()
            mediaRecorder = null
            currentRecordingFile = null
            file?.delete()
            null
        }
    }

    fun cancelRecording() {
        try {
            mediaRecorder?.let {
                try { it.stop() } catch (_: Exception) {}
                it.release()
            }
        } catch (_: Exception) {}
        mediaRecorder = null
        currentRecordingFile?.delete()
        currentRecordingFile = null
    }

    private fun getCacheFile(text: String, language: String, voiceRole: String?): File {
        val rawKey = "${language.lowercase().trim()}|${voiceRole.orEmpty()}|$text"
        val digest = MessageDigest.getInstance("SHA-256").digest(rawKey.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
        return File(cacheDir, "$hex.mp3")
    }

    private fun pruneCacheIfNeeded() {
        val files = cacheDir.listFiles()?.toList().orEmpty()
        var totalSize = files.sumOf { it.length() }
        if (totalSize <= MAX_CACHE_BYTES) return
        val sortedByOldest = files.sortedBy { it.lastModified() }
        for (f in sortedByOldest) {
            val len = f.length()
            if (f.delete()) {
                totalSize -= len
            }
            if (totalSize <= MAX_CACHE_BYTES * 0.8) break
        }
    }

    private fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun release() {
        stopPlayback()
        cancelRecording()
        try {
            tts?.shutdown()
        } catch (_: Exception) {}
        tts = null
    }
}
