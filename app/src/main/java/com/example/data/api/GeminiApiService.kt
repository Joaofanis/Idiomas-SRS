package com.example.data.api

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query
import retrofit2.http.Header
import retrofit2.http.Streaming
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface GeminiApiService {
    
    // Conforme o PRD e a skill do Gemini API, usaremos o modelo gemini-1.5-flash na versão v1beta para suporte total a JSON e System Instructions
    @POST("v1beta/models/gemini-1.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse

    // Chamada dinâmica para OpenRouter utilizando endpoints e modelos gratuitos em conformidade com as regras de custo zero
    @POST
    suspend fun generateOpenRouterContent(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @Body request: OpenRouterRequest
    ): OpenRouterResponse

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

    // OpenRouter Speech-to-Text multipart (fish-audio/transcribe-2-pro:free)
    @Multipart
    @POST
    suspend fun transcribeOpenRouterAudio(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @Part file: MultipartBody.Part,
        @Part("model") model: RequestBody,
        @Part("language") language: RequestBody? = null
    ): OpenRouterTranscriptionResponse

    // Fallback multimodal via chat/completions com input_audio base64
    @POST
    suspend fun generateOpenRouterMultimodalContent(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") referer: String = "https://ai.studio/build",
        @Header("X-Title") title: String = "Idiomas AI SRS",
        @Body request: OpenRouterMultimodalRequest
    ): OpenRouterResponse
}

object RetrofitClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val service: GeminiApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        retrofit.create(GeminiApiService::class.java)
    }

    // Helper Moshi instance para parse manual se preciso em alguns fluxos de UI
    val manualMoshi: Moshi = moshi
}
