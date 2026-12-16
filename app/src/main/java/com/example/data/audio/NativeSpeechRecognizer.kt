package com.example.data.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

sealed class NativeSpeechState {
    object Idle : NativeSpeechState()
    data class Listening(val language: String) : NativeSpeechState()
    data class Processing(val partialText: String = "") : NativeSpeechState()
}

/**
 * Gerencia o reconhecimento de voz nativo do Android (SpeechRecognizer).
 * 100% gratuito, sem depender de créditos de API externos (OpenRouter HTTP 402/429).
 */
class NativeSpeechRecognizer(private val context: Context) {

    companion object {
        private const val TAG = "NativeSpeechRecognizer"

        fun isAvailable(context: Context): Boolean {
            return SpeechRecognizer.isRecognitionAvailable(context)
        }

        fun mapLanguageToLocaleTag(language: String): String {
            return when (language.lowercase().trim()) {
                "inglês", "ingles" -> "en-US"
                "espanhol", "espanha" -> "es-ES"
                "italiano", "itália", "italia" -> "it-IT"
                "português", "portugues" -> "pt-BR"
                else -> "en-US"
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isListening = false

    fun startListening(
        language: String,
        onReady: () -> Unit = {},
        onPartialResult: (String) -> Unit = {},
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            cancelListening()

            if (!isAvailable(context)) {
                onError("Reconhecimento de voz nativo não disponível neste dispositivo Android.")
                return@post
            }

            try {
                val newRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                recognizer = newRecognizer

                val langTag = mapLanguageToLocaleTag(language)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra("android.speech.extra.DICTATION_MODE", true)
                }

                newRecognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        onReady()
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        isListening = false
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        val errorMsg = mapErrorCodeToMessage(error)
                        cleanUpRecognizer()
                        onError(errorMsg)
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val bestMatch = matches?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                        cleanUpRecognizer()

                        if (bestMatch.isNotEmpty()) {
                            onSuccess(bestMatch)
                        } else {
                            onError("Não foi possível reconhecer fala no microfone. Tente falar novamente.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotEmpty()) {
                            onPartialResult(partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                newRecognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Falha ao iniciar SpeechRecognizer nativo", e)
                cleanUpRecognizer()
                onError("Falha ao abrir microfone nativo: ${e.message ?: "erro desconhecido"}")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                if (isListening) {
                    recognizer?.stopListening()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Erro ao parar SpeechRecognizer: ${e.message}")
            }
        }
    }

    fun cancelListening() {
        mainHandler.post {
            isListening = false
            try {
                recognizer?.cancel()
            } catch (_: Exception) {}
            cleanUpRecognizer()
        }
    }

    private fun cleanUpRecognizer() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
        isListening = false
    }

    private fun mapErrorCodeToMessage(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Erro na captura de áudio do microfone."
            SpeechRecognizer.ERROR_CLIENT -> "Erro no serviço de fala do dispositivo."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone negada no Android."
            SpeechRecognizer.ERROR_NETWORK -> "Falha de rede no reconhecimento de voz."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Tempo limite ao conectar com o serviço de voz."
            SpeechRecognizer.ERROR_NO_MATCH -> "Nenhuma palavra compreendida. Tente falar mais claro ou mais perto do microfone."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "O microfone já está sendo usado por outro recurso."
            SpeechRecognizer.ERROR_SERVER -> "Erro no servidor de voz nativo do dispositivo."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Nenhuma fala detectada. Fale logo após acionar o microfone."
            else -> "Erro no reconhecimento de voz nativo ($errorCode)."
        }
    }
}
