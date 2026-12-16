package com.example.data.api

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

interface OpenRouterApiService {

    // Valida a chave OpenRouter antes de salvar ou via botão "Testar chave"
    @GET("https://openrouter.ai/api/v1/key")
    suspend fun validateOpenRouterKey(
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS"
    ): Response<ResponseBody>

    // Chamada para OpenRouter utilizando endpoints e modelos gratuitos em conformidade com as regras de custo zero
    @POST
    suspend fun generateOpenRouterContent(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @Body request: OpenRouterRequest
    ): Response<OpenRouterResponse>

    // OpenRouter Text-to-Speech (fish-audio/s3-pro:free)
    @POST
    @Streaming
    suspend fun generateOpenRouterSpeech(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @Body request: OpenRouterSpeechRequest
    ): Response<ResponseBody>

    // Download direto caso OpenRouter retorne URL assinada no output_delivery
    @GET
    @Streaming
    suspend fun downloadAudioFile(@Url url: String): Response<ResponseBody>

    // OpenRouter Speech-to-Text JSON com input_audio base64 (/api/v1/audio/transcriptions)
    @POST
    suspend fun transcribeOpenRouterAudioJson(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @Body request: OpenRouterTranscriptionJsonRequest
    ): Response<ResponseBody>

    // OpenRouter Speech-to-Text multipart (fish-audio/transcribe-2-pro:free)
    @Multipart
    @POST
    suspend fun transcribeOpenRouterAudio(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @retrofit2.http.Part file: MultipartBody.Part,
        @retrofit2.http.Part model: MultipartBody.Part,
        @retrofit2.http.Part language: MultipartBody.Part? = null
    ): Response<ResponseBody>

    // Fallback multimodal via chat/completions com input_audio base64
    @POST
    suspend fun generateOpenRouterMultimodalContent(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @Body request: OpenRouterMultimodalRequest
    ): Response<OpenRouterResponse>
}

// Alias de retrocompatibilidade para componentes existentes
typealias GeminiApiService = OpenRouterApiService

object RetrofitClient {
    private const val BASE_URL = "https://openrouter.ai/api/v1/"

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val service: OpenRouterApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        retrofit.create(OpenRouterApiService::class.java)
    }

    val manualMoshi: Moshi = moshi
}
