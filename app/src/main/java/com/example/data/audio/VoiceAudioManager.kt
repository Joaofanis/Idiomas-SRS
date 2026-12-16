package com.example.data.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.api.GeminiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

sealed class AudioPlaybackState {
    object Idle : AudioPlaybackState()
    data class Loading(val key: String) : AudioPlaybackState()
    data class Playing(val key: String, val isNeural: Boolean) : AudioPlaybackState()
}

data class RecordingStopResult(
    val file: File? = null,
    val errorMessage: String? = null
)

/**
 * Gerencia reprodução de voz neural (Fish Audio S3 Pro) com cache em disco local,
 * fallback automático para TextToSpeech nativo do Android quando offline ou em erro,
 * e gravação de voz PCM WAV 16kHz (AudioRecord, com fallback MediaRecorder .m4a)
 * para transcrição (Fish Audio Transcribe 2 Pro).
 */
class VoiceAudioManager(
    private val context: Context,
    private val scope: CoroutineScope
) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "VoiceAudioManager"
        private const val CACHE_DIR_NAME = "neural_tts_cache"
        private const val MAX_CACHE_BYTES = 25L * 1024L * 1024L // 25 MB
        internal const val SAMPLE_RATE_HZ = 16000
        internal const val MIN_PCM_BYTES = 3200L // ~0.1s a 16kHz 16-bit mono
        internal const val MIN_SILENCE_AMPLITUDE = 8

        internal fun buildWavHeader(
            pcmDataSize: Int,
            sampleRate: Int = SAMPLE_RATE_HZ,
            channels: Short = 1,
            bitsPerSample: Short = 16
        ): ByteArray {
            val safePcmSize = pcmDataSize.coerceAtLeast(0)
            val totalDataLen = safePcmSize + 36
            val byteRate = sampleRate * channels * (bitsPerSample / 8)
            val blockAlign = (channels * (bitsPerSample / 8)).toShort()

            return ByteArray(44).apply {
                // RIFF chunk descriptor
                this[0] = 'R'.code.toByte()
                this[1] = 'I'.code.toByte()
                this[2] = 'F'.code.toByte()
                this[3] = 'F'.code.toByte()
                writeIntLe(this, 4, totalDataLen)
                this[8] = 'W'.code.toByte()
                this[9] = 'A'.code.toByte()
                this[10] = 'V'.code.toByte()
                this[11] = 'E'.code.toByte()

                // fmt subchunk
                this[12] = 'f'.code.toByte()
                this[13] = 'm'.code.toByte()
                this[14] = 't'.code.toByte()
                this[15] = ' '.code.toByte()
                writeIntLe(this, 16, 16) // Subchunk1Size (16 para PCM)
                writeShortLe(this, 20, 1.toShort()) // AudioFormat = 1 (PCM)
                writeShortLe(this, 22, channels)
                writeIntLe(this, 24, sampleRate)
                writeIntLe(this, 28, byteRate)
                writeShortLe(this, 32, blockAlign)
                writeShortLe(this, 34, bitsPerSample)

                // data subchunk
                this[36] = 'd'.code.toByte()
                this[37] = 'a'.code.toByte()
                this[38] = 't'.code.toByte()
                this[39] = 'a'.code.toByte()
                writeIntLe(this, 40, safePcmSize)
            }
        }

        private fun writeIntLe(buffer: ByteArray, offset: Int, value: Int) {
            buffer[offset] = (value and 0xff).toByte()
            buffer[offset + 1] = ((value shr 8) and 0xff).toByte()
            buffer[offset + 2] = ((value shr 16) and 0xff).toByte()
            buffer[offset + 3] = ((value shr 24) and 0xff).toByte()
        }

        private fun writeShortLe(buffer: ByteArray, offset: Int, value: Short) {
            val v = value.toInt()
            buffer[offset] = (v and 0xff).toByte()
            buffer[offset + 1] = ((v shr 8) and 0xff).toByte()
        }
    }

    private val cacheDir = File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var audioRecord: AudioRecord? = null
    private var pcmRecordingJob: Job? = null
    private val isPcmRecording = AtomicBoolean(false)
    private val pcmBytesWritten = AtomicLong(0L)
    private val maxAbsAmplitude = AtomicInteger(0)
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
        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) {
            Log.w(TAG, "Permissão RECORD_AUDIO ausente ao tentar gravar")
            return false
        }

        if (startWavRecording()) {
            return true
        }
        return startFallbackMediaRecorder()
    }

    @SuppressLint("MissingPermission")
    private fun startWavRecording(): Boolean {
        return try {
            val minBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) return false
            val bufferSize = (minBuffer * 2).coerceAtLeast(4096)

            var createdRecorder: AudioRecord? = null
            for (source in listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)) {
                val candidate = AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    createdRecorder = candidate
                    break
                } else {
                    candidate.release()
                }
            }
            val recorder = createdRecorder ?: return false

            val outFile = File(context.cacheDir, "voice_rec_${System.currentTimeMillis()}.wav")
            FileOutputStream(outFile).use { fos ->
                fos.write(buildWavHeader(0))
            }

            pcmBytesWritten.set(0L)
            maxAbsAmplitude.set(0)
            isPcmRecording.set(true)
            recorder.startRecording()

            audioRecord = recorder
            currentRecordingFile = outFile

            pcmRecordingJob = scope.launch(Dispatchers.IO) {
                val readBuffer = ByteArray(bufferSize)
                try {
                    BufferedOutputStream(FileOutputStream(outFile, true)).use { bos ->
                        while (isPcmRecording.get()) {
                            val bytesRead = recorder.read(readBuffer, 0, readBuffer.size)
                            if (bytesRead > 0) {
                                bos.write(readBuffer, 0, bytesRead)
                                pcmBytesWritten.addAndGet(bytesRead.toLong())

                                // Verifica amplitude PCM16 little-endian para detectar microfone mudo/silêncio absoluto
                                var localPeak = 0
                                var idx = 0
                                while (idx + 1 < bytesRead) {
                                    val low = readBuffer[idx].toInt() and 0xff
                                    val high = readBuffer[idx + 1].toInt() shl 8
                                    val sample = (high or low).toShort().toInt()
                                    val absSample = abs(sample)
                                    if (absSample > localPeak) localPeak = absSample
                                    idx += 2
                                }
                                var currentMax = maxAbsAmplitude.get()
                                while (localPeak > currentMax && !maxAbsAmplitude.compareAndSet(currentMax, localPeak)) {
                                    currentMax = maxAbsAmplitude.get()
                                }
                            } else if (bytesRead < 0) {
                                break
                            }
                        }
                        bos.flush()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Erro durante escrita PCM WAV: ${e.message}")
                }
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao iniciar AudioRecord WAV, tentando fallback MediaRecorder: ${e.message}")
            cleanupPcmRecorder()
            false
        }
    }

    private fun startFallbackMediaRecorder(): Boolean {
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
                setAudioSamplingRate(SAMPLE_RATE_HZ)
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

    suspend fun stopRecordingResult(): RecordingStopResult {
        val activePcm = audioRecord
        val file = currentRecordingFile
        if (activePcm != null) {
            isPcmRecording.set(false)
            withContext(Dispatchers.IO) {
                try {
                    if (activePcm.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        activePcm.stop()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Erro ao parar AudioRecord: ${e.message}")
                }
                withTimeoutOrNull(1200L) {
                    pcmRecordingJob?.join()
                }
                pcmRecordingJob?.cancel()
                pcmRecordingJob = null
                try {
                    activePcm.release()
                } catch (_: Exception) {}
                audioRecord = null
                currentRecordingFile = null

                if (file != null && file.exists()) {
                    val dataSize = pcmBytesWritten.get().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    try {
                        RandomAccessFile(file, "rw").use { raf ->
                            raf.seek(0)
                            raf.write(buildWavHeader(dataSize))
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Erro ao atualizar cabeçalho WAV: ${e.message}")
                    }
                }
            }

            val totalPcm = pcmBytesWritten.get()
            val peak = maxAbsAmplitude.get()
            return when {
                file == null || !file.exists() || totalPcm < MIN_PCM_BYTES -> {
                    file?.delete()
                    RecordingStopResult(
                        file = null,
                        errorMessage = "Áudio muito curto ou vazio. Fale por pelo menos 1 segundo."
                    )
                }
                peak < MIN_SILENCE_AMPLITUDE -> {
                    file.delete()
                    RecordingStopResult(
                        file = null,
                        errorMessage = "O microfone captou apenas silêncio. Fale mais perto do microfone e tente novamente."
                    )
                }
                else -> RecordingStopResult(file = file)
            }
        }

        // Fallback MediaRecorder (.m4a)
        return withContext(Dispatchers.IO) {
            try {
                mediaRecorder?.apply {
                    stop()
                    release()
                }
                mediaRecorder = null
                currentRecordingFile = null
                if (file != null && file.exists() && file.length() > 256L) {
                    RecordingStopResult(file = file)
                } else {
                    file?.delete()
                    RecordingStopResult(
                        file = null,
                        errorMessage = "Áudio muito curto ou vazio. Fale por pelo menos 1 segundo."
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Falha ao parar gravação (áudio muito curto?): ${e.message}")
                try { mediaRecorder?.release() } catch (_: Exception) {}
                mediaRecorder = null
                currentRecordingFile = null
                file?.delete()
                RecordingStopResult(
                    file = null,
                    errorMessage = "Áudio muito curto ou vazio. Segure ou fale por pelo menos 1 segundo."
                )
            }
        }
    }

    private fun cleanupPcmRecorder() {
        isPcmRecording.set(false)
        pcmRecordingJob?.cancel()
        pcmRecordingJob = null
        try {
            audioRecord?.let {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    try { it.stop() } catch (_: Exception) {}
                }
                it.release()
            }
        } catch (_: Exception) {}
        audioRecord = null
    }

    fun cancelRecording() {
        cleanupPcmRecorder()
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
