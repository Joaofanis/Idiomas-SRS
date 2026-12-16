package com.example.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GenerateContentRequest(
    val contents: List<Content>,
    @Json(name = "generationConfig") val generationConfig: GenerationConfig? = null,
    @Json(name = "systemInstruction") val systemInstruction: Content? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    val text: String? = null
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    @Json(name = "responseMimeType") val responseMimeType: String? = null,
    @Json(name = "temperature") val temperature: Float? = null
)

@JsonClass(generateAdapter = true)
data class GenerateContentResponse(
    val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content?
)

// --- Estruturas de retorno customizadas que pediremos para a IA retornar em formato JSON ---

@JsonClass(generateAdapter = true)
data class OpenRouterRequest(
    val model: String,
    val messages: List<OpenRouterMessage>,
    @Json(name = "response_format") val responseFormat: OpenRouterResponseFormat? = null,
    val temperature: Float? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterMessage(
    val role: String? = null,
    val content: String? = null,
    val reasoning: String? = null,
    @Json(name = "reasoning_content") val reasoningContent: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterMultimodalRequest(
    val model: String,
    val messages: List<OpenRouterMultimodalMessage>,
    val temperature: Float? = 0.1f
)

@JsonClass(generateAdapter = true)
data class OpenRouterMultimodalMessage(
    val role: String,
    val content: List<OpenRouterContentPart>
)

@JsonClass(generateAdapter = true)
data class OpenRouterContentPart(
    val type: String,
    val text: String? = null,
    @Json(name = "input_audio") val inputAudio: OpenRouterInputAudio? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterInputAudio(
    val data: String,
    val format: String
)

@JsonClass(generateAdapter = true)
data class OpenRouterSpeechRequest(
    val model: String,
    val input: String,
    @Json(name = "response_format") val responseFormat: String = "mp3",
    @Json(name = "output_delivery") val outputDelivery: String = "stream",
    val voice: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterSpeechUrlResponse(
    val url: String? = null,
    @Json(name = "media_type") val mediaType: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterTranscriptionJsonRequest(
    val model: String,
    @param:Json(name = "input_audio") val inputAudio: OpenRouterInputAudio,
    val language: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterTranscriptionResponse(
    val text: String? = null,
    val error: OpenRouterApiError? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterResponseFormat(
    val type: String
)

@JsonClass(generateAdapter = true)
data class OpenRouterApiError(
    val message: String? = null,
    val code: Int? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterErrorEnvelope(
    val error: OpenRouterApiError? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterResponse(
    val choices: List<OpenRouterChoice>? = null,
    val error: OpenRouterApiError? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterChoice(
    val message: OpenRouterMessage? = null
)

/**
 * Representa uma nova palavra gerada pelo Gemini / OpenRouter
 */
@JsonClass(generateAdapter = true)
data class GeminiGeneratedWord(
    val word: String,
    val translation: String,
    val pronunciation: String,
    val category: String,
    val origin: String,
    val culturalContext: String
)

/**
 * Lista das palavras retornadas pela IA
 */
@JsonClass(generateAdapter = true)
data class GeminiWordListResponse(
    val words: List<GeminiGeneratedWord>
)

/**
 * Representa a resposta da avaliação inteligente da nossa digitação
 */
@JsonClass(generateAdapter = true)
data class GeminiEvaluationResponse(
    val isCorrect: Boolean,
    val score: Int,         // Nota de 0 a 5 de acordo com a métrica do SRS
    val feedback: String,    // Feedback explicando as nuances da palavra
    val correctTranslation: String
)

@JsonClass(generateAdapter = true)
data class DialogueTurn(
    val speaker: String,
    val voiceRole: String,
    val text: String,
    val translation: String
)

@JsonClass(generateAdapter = true)
data class GeneratedDialogue(
    val title: String,
    val scenario: String,
    val turns: List<DialogueTurn>
)

@JsonClass(generateAdapter = true)
data class VoiceConversationReply(
    val correction: String,
    val tutorReply: String,
    val tutorTranslation: String
)

@JsonClass(generateAdapter = true)
data class ExampleSentenceResponse(
    val sentence: String,
    val translation: String
)
