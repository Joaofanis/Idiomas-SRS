package com.example.data.api

import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.security.SecureKeyStoreManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class OpenRouterHttpException(
    val httpCode: Int,
    val detail: String
) : Exception("OpenRouter HTTP $httpCode: $detail")

object GeminiManager {
    private const val TAG = "GeminiManager"

    @Volatile
    private var runtimeOpenRouterKey: String = ""

    fun setRuntimeOpenRouterKey(key: String) {
        runtimeOpenRouterKey = SecureKeyStoreManager.sanitizeApiKey(key)
    }

    // Verifica se a chave válida de OpenRouter está configurada
    fun isApiKeyConfigured(): Boolean = getOpenRouterApiKey().isNotEmpty()

    fun hasOpenRouterKey(): Boolean = getOpenRouterApiKey().isNotEmpty()

    fun hasUserRuntimeOpenRouterKey(): Boolean {
        val rt = SecureKeyStoreManager.sanitizeApiKey(runtimeOpenRouterKey)
        return rt.isNotEmpty() && rt != "MY_OPENROUTER_API_KEY" && !rt.contains("PLACEHOLDER")
    }

    fun hasBuildConfigOpenRouterKey(): Boolean {
        val orKey = SecureKeyStoreManager.sanitizeApiKey(BuildConfig.OPENROUTER_API_KEY)
        return orKey.isNotEmpty() && orKey != "MY_OPENROUTER_API_KEY" && !orKey.contains("PLACEHOLDER")
    }

    fun getBuildConfigOpenRouterKey(): String {
        return if (hasBuildConfigOpenRouterKey()) SecureKeyStoreManager.sanitizeApiKey(BuildConfig.OPENROUTER_API_KEY) else ""
    }

    private fun getOpenRouterApiKey(): String {
        val rt = SecureKeyStoreManager.sanitizeApiKey(runtimeOpenRouterKey)
        if (rt.isNotEmpty() && rt != "MY_OPENROUTER_API_KEY" && !rt.contains("PLACEHOLDER")) {
            return rt
        }
        val orKey = SecureKeyStoreManager.sanitizeApiKey(BuildConfig.OPENROUTER_API_KEY)
        if (orKey.isNotEmpty() && orKey != "MY_OPENROUTER_API_KEY" && !orKey.contains("PLACEHOLDER")) {
            return orKey
        }
        return ""
    }

    internal fun validateKeyFormat(rawKey: String): String? {
        val clean = SecureKeyStoreManager.sanitizeApiKey(rawKey)
        if (clean.isEmpty() || !clean.startsWith("sk-or-v1-")) {
            return "Essa não parece uma chave do OpenRouter. Ela começa com sk-or-v1-. Se começa com AIza, é chave do Gemini."
        }
        return null
    }

    internal fun mapKeyValidationHttpError(code: Int, rawErrorBody: String? = null): String {
        val detail = parseOpenRouterErrorBody(rawErrorBody)
        return when (code) {
            401 -> "Chave inválida ou expirada. Gere uma nova em openrouter.ai/keys."
            403 -> "Falta liberar os modelos gratuitos em openrouter.ai/settings/privacy."
            429 -> "Limite do plano gratuito atingido. Aguarde e tente de novo."
            else -> if (detail.isNotBlank()) "Erro ao testar chave (HTTP $code): $detail"
                    else "Erro ao testar chave no OpenRouter (HTTP $code)."
        }
    }

    suspend fun testOpenRouterKey(rawKey: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = SecureKeyStoreManager.sanitizeApiKey(rawKey)
        val formatError = validateKeyFormat(clean)
        if (formatError != null) {
            return@withContext Result.failure(IllegalArgumentException(formatError))
        }

        return@withContext try {
            val response = kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                RetrofitClient.service.validateOpenRouterKey(authorization = "Bearer $clean")
            } ?: return@withContext Result.failure(SocketTimeoutException("Sem conexão para testar a chave."))

            if (response.isSuccessful) {
                Result.success("Chave válida e ativa no OpenRouter!")
            } else {
                val errBody = runCatching { response.errorBody()?.string() }.getOrNull()
                val msg = mapKeyValidationHttpError(response.code(), errBody)
                Result.failure(OpenRouterHttpException(response.code(), msg))
            }
        } catch (_: UnknownHostException) {
            Result.failure(IOException("Sem conexão para testar a chave."))
        } catch (_: ConnectException) {
            Result.failure(IOException("Sem conexão para testar a chave."))
        } catch (_: SocketTimeoutException) {
            Result.failure(IOException("Sem conexão para testar a chave."))
        } catch (_: IOException) {
            Result.failure(IOException("Sem conexão para testar a chave."))
        } catch (e: Exception) {
            Result.failure(Exception("Não foi possível testar a chave: ${e.message ?: "erro desconhecido"}"))
        }
    }

    internal fun parseOpenRouterErrorBody(errorJson: String?): String {
        val raw = errorJson?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val parsed = runCatching {
            RetrofitClient.manualMoshi.adapter(OpenRouterErrorEnvelope::class.java).fromJson(raw)
        }.getOrNull()
        val msg = parsed?.error?.message?.trim()
        return if (!msg.isNullOrEmpty()) msg else raw.take(260)
    }

    internal fun stripThinkingTags(raw: String): String {
        return raw
            .replace(Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    /**
     * Intermediação para chamar modelos baseada exclusivamente no OpenRouter (:free).
     */
    private suspend fun callAi(systemInstruction: String, userPrompt: String, useJson: Boolean = false): String {
        val orKey = getOpenRouterApiKey()
        if (orKey.isEmpty()) {
            throw Exception("OPENROUTER_API_KEY_NOT_CONFIGURED")
        }
        return callOpenRouter(systemInstruction, userPrompt, useJson)
    }

    private suspend fun executeOpenRouterRequest(
        modelName: String,
        formattedKey: String,
        systemInstruction: String,
        userPrompt: String,
        useJson: Boolean,
        sendResponseFormat: Boolean
    ): retrofit2.Response<OpenRouterResponse> {
        val messages = buildList {
            if (systemInstruction.isNotBlank()) {
                add(OpenRouterMessage(role = "system", content = systemInstruction))
            }
            add(OpenRouterMessage(role = "user", content = userPrompt))
        }
        return RetrofitClient.service.generateOpenRouterContent(
            url = "https://openrouter.ai/api/v1/chat/completions",
            authorization = formattedKey,
            referer = "https://ai.studio/build",
            title = "Idiomas AI SRS",
            request = OpenRouterRequest(
                model = modelName,
                messages = messages,
                temperature = if (useJson) 0.1f else 0.5f,
                responseFormat = if (useJson && sendResponseFormat) OpenRouterResponseFormat(type = "json_object") else null
            )
        )
    }

    internal val AUTHORIZED_TEXT_FREE_MODELS = listOf(
        "nvidia/nemotron-3.5-lightning:free",
        "~z-ai/glm-latest:free"
    )

    private suspend fun callOpenRouter(systemInstruction: String, userPrompt: String, useJson: Boolean = false): String {
        val key = getOpenRouterApiKey()
        val formattedKey = "Bearer $key"

        // Modelos gratuitos de texto autorizados via OpenRouter (ordem estrita de prioridade do PRD)
        val freeModels = AUTHORIZED_TEXT_FREE_MODELS

        var lastException: Exception? = null

        for (modelName in freeModels) {
            try {
                Log.d(TAG, "Tentando OpenRouter: $modelName")

                // Timeout de 45s adequado também para modelos de raciocínio gratuitos
                val content = kotlinx.coroutines.withTimeoutOrNull(45_000L) {
                    var response = executeOpenRouterRequest(
                        modelName = modelName,
                        formattedKey = formattedKey,
                        systemInstruction = systemInstruction,
                        userPrompt = userPrompt,
                        useJson = useJson,
                        sendResponseFormat = useJson
                    )

                    // Alguns provedores :free rejeitam response_format=json_object com 400, 404 ou 422
                    if (!response.isSuccessful && useJson && response.code() in setOf(400, 404, 422)) {
                        val firstErrBody = response.errorBody()?.string()
                        val firstErrDetail = parseOpenRouterErrorBody(firstErrBody)
                        Log.w(TAG, "HTTP ${response.code()} com response_format no $modelName ($firstErrDetail); tentando sem response_format...")
                        response = executeOpenRouterRequest(
                            modelName = modelName,
                            formattedKey = formattedKey,
                            systemInstruction = systemInstruction,
                            userPrompt = userPrompt,
                            useJson = useJson,
                            sendResponseFormat = false
                        )
                    }

                    if (!response.isSuccessful) {
                        val errDetail = parseOpenRouterErrorBody(response.errorBody()?.string())
                            .ifBlank { response.message().ifBlank { "HTTP ${response.code()}" } }
                        throw OpenRouterHttpException(response.code(), errDetail)
                    }

                    val body = response.body()
                    if (body?.error != null) {
                        throw OpenRouterHttpException(
                            body.error.code ?: 500,
                            body.error.message ?: "Erro interno do provedor OpenRouter"
                        )
                    }

                    val msg = body?.choices?.firstOrNull()?.message
                    val rawText = msg?.content?.takeIf { it.isNotBlank() }
                        ?: msg?.reasoning?.takeIf { it.isNotBlank() }
                        ?: msg?.reasoningContent?.takeIf { it.isNotBlank() }

                    if (rawText.isNullOrBlank()) {
                        throw IllegalStateException("Resposta vazia do modelo $modelName")
                    }

                    if (useJson) rawText else stripThinkingTags(rawText)
                }

                if (content == null) {
                    throw SocketTimeoutException("Timeout (45s) ao aguardar resposta do modelo $modelName")
                }

                if (content.isNotBlank()) {
                    Log.d(TAG, "Sucesso com o modelo: $modelName")
                    return content
                }
            } catch (e: OpenRouterHttpException) {
                lastException = e
                Log.w(TAG, "Falha HTTP ${e.httpCode} no modelo $modelName: ${e.detail}")
                // Chave inválida/expirada ou política de dados não depende do modelo
                if (e.httpCode == 401 || e.httpCode == 402) {
                    throw e
                }
                delay(150)
            } catch (e: Exception) {
                lastException = e
                Log.w(TAG, "Falha no modelo $modelName: ${e.message}")
                delay(150)
            }
        }

        throw lastException ?: Exception("Falha após tentar os modelos gratuitos autorizados")
    }

    /**
     * Traduz uma lista de palavras/termos fornecidos (em português ou no idioma de destino)
     * para o idioma selecionado (origin) e gera os dados complementares de aprendizado
     * (tradução correta para o português, pronúncia figurada, categoria, contexto cultural).
     */
    suspend fun translateAndGenerateWords(
        userWords: String,
        origin: String
    ): Result<List<GeminiGeneratedWord>> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um professor e linguista poliglota que ensina idiomas de forma fascinante.
            O usuário fornecerá uma lista de palavras ou expressões separadas por vírgula.
            Estes termos podem estar em Português do Brasil OU no idioma de destino selecionado pelo usuário: '$origin' (Inglês, Espanhol ou Italiano).
            O usuário pode misturar ou enviar tudo em português, ou tudo em inglês (ou outro idioma selecionado).
            
            Sua missão para cada item na lista fornecida é:
            1. Detectar o idioma do termo.
            2. Se o termo estiver em Português: o seu campo "word" de retorno JSON deve ser a tradução correta no idioma de destino '$origin', e o campo "translation" deve ser o termo original em Português.
            3. Se o termo estiver no idioma de destino '$origin' (ou se assemelhar a ele): o seu campo "word" deve ser esse próprio termo, e o campo "translation" deve ser a tradução oficial dele para o Português do Brasil.
            4. Gerar a pronúncia figurada aproximada no padrão do português brasileiro em colchetes para sabermos como falar no idioma de destino (ex: [rêd], [dóg], [perro], [ál-be-ro]).
            5. Identificar ou sugerir uma categoria relevante e curta para cada termo no idioma de destino (ex: Comida, Objetos, Viagem, Natureza, Sentimentos, etc).
            6. Escrever uma brevidade de contexto cultural ou de uso fascinante de no máximo 1 parágrafo em Português do Brasil detalhando curiosidades, significado legal, etimologia ou papel desse termo na cultura deles.
            
            Retorne o resultado estritamente no seguinte formato JSON estrito, sem qualquer tipo de formatação adicional, tags de código markdown ou texto explicativo:
            {
              "words": [
                {
                  "word": "Palavra final no idioma de destino (ex: 'dog')",
                  "translation": "Tradução oficial em Português (ex: 'cachorro')",
                  "pronunciation": "[pronúncia aproximada]",
                  "category": "Categoria sugerida",
                  "origin": "$origin",
                  "culturalContext": "Explicação fascinante de uso e contextualização em Português."
                }
              ]
            }
        """.trimIndent()

        val userPrompt = "Processe, traduza (se necessário para '$origin' ou para o Português) e contextualize a(s) seguinte(s) palavra(s): $userWords. O idioma de destino para o aprendizado é '$origin'."

        try {
            val jsonText = callAi(systemPrompt, userPrompt, useJson = true)
            val cleanJson = cleanMarkdownJson(jsonText)
            
            val adapter = RetrofitClient.manualMoshi.adapter(GeminiWordListResponse::class.java)
            val parsed = adapter.fromJson(cleanJson)
            if (parsed != null && parsed.words.isNotEmpty()) {
                return@withContext Result.success(parsed.words)
            }
            return@withContext Result.failure(Exception("O formato do retorno recebido da IA é inválido."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na geração via IA ao traduzir palavras", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Gera uma lista de novas palavras baseadas em categoria e etnia indígena no formato JSON estruturado.
     */
    suspend fun generateNewWords(
        category: String,
        origin: String,
        count: Int = 3
    ): Result<List<GeminiGeneratedWord>> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um professor e linguista poliglota que ensina idiomas de forma fascinante.
            Seu objetivo é gerar um vocabulário educacional super interessante no seguinte formato JSON estrito:
            {
              "words": [
                {
                  "word": "Palavra na língua indicada",
                  "translation": "Tradução oficial e correta em Português",
                  "pronunciation": "Pronúncia aproximada em Português para sabermos como falar (ex: [trí], [ár-bol] ou [ál-be-ro])",
                  "category": "A categoria solicitada",
                  "origin": "O idioma ou etnia solicitado (ex: Inglês, Espanhol, Italiano ou Tupi)",
                  "culturalContext": "Uma explicação breve e fascinante (1-2 parágrafos) sobre como essa palavra é usada, curiosidades etimológicas ou papel na cultura desse país/tribo."
                }
              ]
            }
            Não insira nenhuma outra formatação, texto ou blocos de código além do JSON puro. Retorne apenas o JSON.
        """.trimIndent()

        val userPrompt = "Gere exatamente $count palavras reais sobre a categoria '$category', do idioma/etnia '$origin'. Garanta palavras corretas gramaticalmente e com pronúncia figurada descrita."

        try {
            val jsonText = callAi(systemPrompt, userPrompt, useJson = true)
            val cleanJson = cleanMarkdownJson(jsonText)
            
            val adapter = RetrofitClient.manualMoshi.adapter(GeminiWordListResponse::class.java)
            val parsed = adapter.fromJson(cleanJson)
            if (parsed != null && parsed.words.isNotEmpty()) {
                return@withContext Result.success(parsed.words)
            }
            return@withContext Result.failure(Exception("O formato do retorno recebido da IA é inválido."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na geração via IA", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Analisa de forma flexível e inteligente se a resposta de tradução escrita pelo usuário é
     * semanticamente equivalente e correta em relação à tradução oficial cadastrada no cartão.
     */
    suspend fun evaluateAnswer(
        word: String,
        correctTranslation: String,
        userWritten: String
    ): Result<GeminiEvaluationResponse> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um professor de línguas experiente.
            Sua missão é avaliar se a tradução que um estudante escreveu em Português é semanticamente equivalente ou correta em relação à tradução de uma palavra.
            O estudante tentou traduzir a palavra dada. No caso de substantivos, artigos extras ou variações de gênero podem ser aceitos de forma justa se expressarem o mesmo conceito do original.
            
            Você deve retornar um objeto JSON estrito com o seguinte formato:
            {
              "isCorrect": true ou false (true se for um sinônimo justo para aprendizado),
              "score": número de 0 a 5 representando a avaliação de qualidade no método SRS (onde 0-2 são erros e 3-5 são acertos aproximados/perfeitos),
              "feedback": "Um feedback encorajador e educativo explicando o significado exato da palavra e se a sinonímia está correta.",
              "correctTranslation": "A tradução oficial em Português"
            }
            Não insira nenhuma outra formatação de texto além do JSON puro.
        """.trimIndent()

        val userPrompt = """
            Palavra Estudada: "$word"
            Tradução Oficial: "$correctTranslation"
            Resposta Digitada pelo Estudante: "$userWritten"
            Avalie se o estudante acertou a ideia principal de forma justa.
        """.trimIndent()

        try {
            val jsonText = callAi(systemPrompt, userPrompt, useJson = true)
            val cleanJson = cleanMarkdownJson(jsonText)
            
            val adapter = RetrofitClient.manualMoshi.adapter(GeminiEvaluationResponse::class.java)
            val parsed = adapter.fromJson(cleanJson)
            if (parsed != null) {
                return@withContext Result.success(parsed)
            }
            return@withContext Result.failure(Exception("O formato do retorno recebido da IA é inválido para avaliação de resposta."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na avaliação via IA", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Gera uma explicação expandida rica sobre o contexto cultural e histórico de um termo.
     */
    suspend fun explainCulture(
        word: String,
        translation: String,
        context: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val prompt = """
            Atue como um Professor e Linguista que compartilha a sabedoria e curiosidades das línguas.
            Explique com riqueza de detalhes, de forma envolvente, o contexto cultural, etimológico ou de uso por trás do seguinte termo:
            
            Palavra: "$word"
            Tradução: "$translation"
            Resumo inicial: "$context"
            
            Aborde:
            1. Como essa palavra se relaciona com as origens culturais ou o dia a dia do país/povo de origem.
            2. Alguma lenda, história, expressão comum ou curiosidade etimológica interessante.
            3. Como esse termo pode ser lembrado de forma mnemônica fácil pelo estudante brasileiro.
            Escreva de forma poética, educativa e esclarecedora em Português do Brasil.
        """.trimIndent()

        try {
            val text = callAi("", prompt)
            if (text.isNotEmpty()) {
                return@withContext Result.success(text)
            }
            return@withContext Result.failure(Exception("Explicação retornada pela IA está vazia."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na obtenção de explicação via IA", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Avalia uma frase escrita pelo usuário usando uma palavra-alvo (Módulo de Escrita Criativa).
     */
    suspend fun evaluateCreativeWriting(
        word: String,
        translation: String,
        userSentence: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um experiente professor de idiomas.
            O usuário está aprendendo uma palavra e escreveu uma frase para praticar a escrita criativa ativa usando essa palavra.
            Sua tarefa é analisar a frase fornecida ("$userSentence"), verificar se a palavra "$word" (que significa na nossa base "$translation") foi utilizada de forma gramatical, semântica e contextual correta nos conformes da língua correspondente.
            Forneça um feedback amigável, direto, construtivo e motivador em Português do Brasil de 1-2 parágrafos simples.
            Diga se está tudo perfeito, corrija pequenos deslizes e mostre outras formas comuns de usar.
        """.trimIndent()

        val userPrompt = """
            Palavra-Alvo: "$word" (Significado: "$translation")
            Frase Escrita pelo Usuário: "$userSentence"
            Avalie se o contexto e uso estão corretos e dê dicas valiosas em Português do Brasil.
        """.trimIndent()

        try {
            val text = callAi(systemPrompt, userPrompt)
            if (text.isNotEmpty()) {
                return@withContext Result.success(text)
            }
            return@withContext Result.failure(Exception("Resposta de Escrita Criativa retornada pela IA está vazia."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na obtenção de feedback de Escrita Criativa via IA", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Gera um texto curto de leitura baseado em palavras que o usuário já conhece.
     */
    suspend fun generateReadingText(
        knownWords: List<String>,
        language: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um professor de idiomas especializado em ensino por contexto (Comprehensible Input).
            Sua tarefa é criar um texto curto e interessante (3-6 parágrafos) no idioma '$language'.
            Use o máximo possível das palavras que o usuário já conhece: ${knownWords.joinToString(", ")}.
            Tente introduzir apenas 2 ou 3 palavras novas para manter o desafio equilibrado.
            O texto deve ser educativo, natural e focado em situações do dia a dia ou cultura do idioma.
            Retorne apenas o texto gerado no idioma original, sem traduções ou comentários extras.
        """.trimIndent()

        val userPrompt = "Gere um texto de leitura em $language usando as palavras conhecidas: ${knownWords.take(15).joinToString(", ")}."

        try {
            val text = callAi(systemPrompt, userPrompt)
            if (text.isNotEmpty()) {
                return@withContext Result.success(text)
            }
            return@withContext Result.failure(Exception("O texto gerado pela IA está vazio."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na geração de texto de leitura", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Explica um segmento específico de um texto, focando em gramática e vocabulário.
     */
    suspend fun explainTextSegment(
        segment: String,
        language: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um assistente de leitura inteligente para estudantes de idiomas.
            Analise o seguinte trecho de texto em '$language' e explique-o em Português do Brasil.
            Foque em:
            1. Tradução direta e natural.
            2. Estruturas gramaticais interessantes ou peculiares.
            3. Significado de palavras-chave no contexto.
            Seja conciso, didático e encorajador. (Máximo 2 parágrafos curtos).
        """.trimIndent()

        val userPrompt = "Explique este trecho de $language: \"$segment\""

        try {
            val text = callAi(systemPrompt, userPrompt)
            if (text.isNotEmpty()) {
                return@withContext Result.success(text)
            }
            return@withContext Result.failure(Exception("A explicação do trecho está vazia."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na explicação do trecho", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Traduz um texto completo para o Português do Brasil.
     */
    suspend fun translateText(
        text: String,
        fromLanguage: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = "Você é um tradutor literário experiente. Traduza o texto a seguir do '$fromLanguage' para o Português do Brasil de forma natural e fluida. Retorne apenas a tradução."
        val userPrompt = "Traduza este texto: \"$text\""

        try {
            val translated = callAi(systemPrompt, userPrompt)
            if (translated.isNotEmpty()) {
                return@withContext Result.success(translated)
            }
            return@withContext Result.failure(Exception("A tradução retornada pela IA está vazia."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na tradução do texto", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Gera um diálogo estruturado entre dois personagens para a aba Leitura com vozes distintas.
     */
    suspend fun generateReadingDialogue(
        knownWords: List<String>,
        language: String
    ): Result<GeneratedDialogue> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um professor de idiomas criando um diálogo natural e envolvente em '$language' para estudantes brasileiros.
            Crie uma conversa curta entre 2 personagens (ex: 'Sofia' e 'Marco', ou 'Emma' e 'Liam') com 6 a 8 falas alternadas.
            Incorpore naturalmente o máximo possível das palavras conhecidas: ${knownWords.take(15).joinToString(", ")}.
            Para cada fala, defina:
            - "speaker": nome do personagem
            - "voiceRole": "voice_a" para o primeiro personagem e "voice_b" para o segundo
            - "text": a fala no idioma '$language'
            - "translation": tradução natural em Português do Brasil
            
            Retorne estritamente JSON puro neste formato:
            {
              "title": "Título curto em Português",
              "scenario": "Contexto rápido da cena em Português",
              "turns": [
                {
                  "speaker": "Nome",
                  "voiceRole": "voice_a",
                  "text": "Fala em $language",
                  "translation": "Tradução em Português"
                }
              ]
            }
        """.trimIndent()

        val userPrompt = "Gere um diálogo de prática em $language com 2 personagens usando vocabulário do dia a dia."

        try {
            val jsonText = callAi(systemPrompt, userPrompt, useJson = true)
            val cleanJson = cleanMarkdownJson(jsonText)
            val adapter = RetrofitClient.manualMoshi.adapter(GeneratedDialogue::class.java)
            val parsed = adapter.fromJson(cleanJson)
            if (parsed != null && parsed.turns.isNotEmpty()) {
                return@withContext Result.success(parsed)
            }
            return@withContext Result.failure(Exception("Formato inválido de diálogo recebido da IA."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na geração de diálogo", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Continua uma conversa por voz avaliando a fala transcrita do usuário e respondendo no idioma alvo.
     */
    suspend fun continueVoiceConversation(
        contextText: String,
        language: String,
        historySummary: String,
        userSpokenText: String
    ): Result<VoiceConversationReply> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext Result.failure(Exception("API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um tutor amigável de '$language' conversando por voz com um estudante brasileiro sobre um texto/diálogo estudado.
            Analise o que o estudante falou (transcrito por áudio):
            1. Em "correction": dê uma dica breve e gentil em Português do Brasil corrigindo gramática/vocabulário se houver erros, ou elogiando se estiver natural (máximo 2 frases).
            2. Em "tutorReply": responda naturalmente em '$language' continuando a conversa com 1 ou 2 frases curtas e faça uma pergunta simples para manter o diálogo.
            3. Em "tutorTranslation": traduza "tutorReply" para o Português do Brasil.
            
            Retorne estritamente JSON puro:
            {
              "correction": "Feedback curto em Português",
              "tutorReply": "Resposta natural em $language",
              "tutorTranslation": "Tradução da resposta em Português"
            }
        """.trimIndent()

        val userPrompt = """
            Idioma: $language
            Contexto do texto/diálogo: "$contextText"
            Histórico recente: $historySummary
            O que o estudante acabou de falar: "$userSpokenText"
        """.trimIndent()

        try {
            val jsonText = callAi(systemPrompt, userPrompt, useJson = true)
            val cleanJson = cleanMarkdownJson(jsonText)
            val adapter = RetrofitClient.manualMoshi.adapter(VoiceConversationReply::class.java)
            val parsed = adapter.fromJson(cleanJson)
            if (parsed != null && parsed.tutorReply.isNotBlank()) {
                return@withContext Result.success(parsed)
            }
            return@withContext Result.failure(Exception("Resposta inválida na conversação."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha na conversação por voz", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Gera uma frase curta e natural de exemplo contendo a palavra estudada,
     * utilizando exclusivamente os modelos gratuitos autorizados via OpenRouter.
     */
    suspend fun generateExampleSentence(
        word: String,
        translation: String,
        language: String
    ): Result<ExampleSentenceResponse> = withContext(Dispatchers.IO) {
        if (getOpenRouterApiKey().isEmpty()) {
            return@withContext Result.failure(Exception("OPENROUTER_API_KEY_NOT_CONFIGURED"))
        }

        val systemPrompt = """
            Você é um professor de '$language' para estudantes brasileiros.
            Crie 1 frase curta, natural e útil do cotidiano em '$language' usando obrigatoriamente a palavra '$word' (que significa '$translation').
            A frase deve ter entre 5 e 14 palavras e soar natural para o nível do estudante.
            Retorne estritamente JSON puro neste formato:
            {
              "sentence": "Frase curta em $language contendo '$word'",
              "translation": "Tradução natural da frase em Português do Brasil"
            }
        """.trimIndent()

        val userPrompt = "Palavra: '$word' | Significado: '$translation' | Idioma: $language."

        try {
            val jsonText = callOpenRouter(systemPrompt, userPrompt, useJson = true)
            val cleanJson = cleanMarkdownJson(jsonText)
            val adapter = RetrofitClient.manualMoshi.adapter(ExampleSentenceResponse::class.java)
            val parsed = adapter.fromJson(cleanJson)
            if (parsed != null && parsed.sentence.isNotBlank() && parsed.translation.isNotBlank()) {
                return@withContext Result.success(
                    ExampleSentenceResponse(
                        sentence = parsed.sentence.trim(),
                        translation = parsed.translation.trim()
                    )
                )
            }
            return@withContext Result.failure(Exception("Formato inválido de frase recebido da IA."))
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao gerar frase de exemplo para '$word'", e)
            return@withContext Result.failure(e)
        }
    }

    /**
     * Síntese de voz neural via OpenRouter usando o modelo gratuito autorizado fish-audio/s3-pro:free.
     */
    suspend fun synthesizeSpeechWithFishAudio(
        text: String,
        language: String,
        voiceRole: String? = null
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val key = getOpenRouterApiKey()
        if (key.isEmpty()) {
            return@withContext Result.failure(Exception("OPENROUTER_API_KEY_NOT_CONFIGURED"))
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(Exception("Texto vazio para síntese."))
        }
        val formattedKey = if (key.startsWith("Bearer ", ignoreCase = true)) key else "Bearer $key"
        val voiceParam = when (voiceRole) {
            "voice_a" -> "alloy"
            "voice_b" -> "nova"
            else -> null
        }

        suspend fun attemptSpeech(voice: String?): ByteArray? {
            val response = RetrofitClient.service.generateOpenRouterSpeech(
                url = "https://openrouter.ai/api/v1/audio/speech",
                authorization = formattedKey,
                request = OpenRouterSpeechRequest(
                    model = "fish-audio/s3-pro:free",
                    input = cleanText,
                    responseFormat = "mp3",
                    outputDelivery = "stream",
                    voice = voice
                )
            )

            if (!response.isSuccessful) {
                val errBody = response.errorBody()?.string()
                throw Exception("HTTP ${response.code()}: $errBody")
            }

            val body = response.body() ?: throw Exception("Corpo de áudio vazio")
            val contentType = response.headers()["Content-Type"] ?: ""
            val bytes = body.bytes()

            if (contentType.contains("application/json", ignoreCase = true)) {
                val jsonStr = bytes.toString(Charsets.UTF_8)
                val urlObj = RetrofitClient.manualMoshi
                    .adapter(OpenRouterSpeechUrlResponse::class.java)
                    .fromJson(jsonStr)
                val audioUrl = urlObj?.url
                if (!audioUrl.isNullOrBlank()) {
                    val dlResp = RetrofitClient.service.downloadAudioFile(audioUrl)
                    if (dlResp.isSuccessful) {
                        val dlBytes = dlResp.body()?.bytes()
                        if (dlBytes != null && dlBytes.isNotEmpty()) return dlBytes
                    }
                }
                throw Exception("Resposta JSON inesperada do TTS: $jsonStr")
            }

            if (bytes.size < 64) {
                throw Exception("Áudio retornado inválido (${bytes.size} bytes)")
            }
            return bytes
        }

        return@withContext try {
            val bytes = kotlinx.coroutines.withTimeoutOrNull(20000) {
                try {
                    attemptSpeech(voiceParam)
                } catch (e: Exception) {
                    if (voiceParam != null && e.message?.contains("400") == true) {
                        Log.w(TAG, "Fish Audio s3-pro rejeitou voice='$voiceParam', tentando sem parâmetro voice...")
                        attemptSpeech(null)
                    } else {
                        throw e
                    }
                }
            }
            if (bytes != null) {
                Result.success(bytes)
            } else {
                Result.failure(Exception("Não foi possível gerar o áudio neural no tempo limite."))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Falha no Fish Audio S3 Pro ($language): ${e.message}")
            Result.failure(e)
        }
    }

    internal fun parseTranscriptionResponse(rawBody: String?): Result<String> {
        val raw = rawBody?.trim().orEmpty()
        if (raw.isEmpty()) {
            return Result.failure(Exception("Resposta vazia do serviço de transcrição."))
        }

        val parsed = runCatching {
            RetrofitClient.manualMoshi.adapter(OpenRouterTranscriptionResponse::class.java).fromJson(raw)
        }.getOrNull()
        if (parsed?.error != null) {
            return Result.failure(
                OpenRouterHttpException(
                    parsed.error.code ?: 500,
                    parsed.error.message ?: "Erro OpenRouter"
                )
            )
        }
        val primaryText = parsed?.text?.trim()
        if (!primaryText.isNullOrEmpty()) {
            return Result.success(primaryText)
        }

        val jsonMap = runCatching {
            val mapType = com.squareup.moshi.Types.newParameterizedType(
                Map::class.java,
                String::class.java,
                Any::class.java
            )
            RetrofitClient.manualMoshi.adapter<Map<String, Any?>>(mapType).fromJson(raw)
        }.getOrNull()
        if (jsonMap != null) {
            val errObj = jsonMap["error"] as? Map<*, *>
            if (errObj != null) {
                val errMsg = (errObj["message"] as? String)?.trim().orEmpty().ifBlank { "Erro OpenRouter" }
                val errCode = (errObj["code"] as? Number)?.toInt() ?: 500
                return Result.failure(OpenRouterHttpException(errCode, errMsg))
            }

            for (field in listOf("text", "transcript", "transcription", "output_text")) {
                val value = (jsonMap[field] as? String)?.trim()
                if (!value.isNullOrEmpty() && !value.equals("null", ignoreCase = true)) {
                    return Result.success(value)
                }
            }

            val dataObj = jsonMap["data"] as? Map<*, *>
            if (dataObj != null) {
                for (field in listOf("text", "transcript")) {
                    val value = (dataObj[field] as? String)?.trim()
                    if (!value.isNullOrEmpty() && !value.equals("null", ignoreCase = true)) {
                        return Result.success(value)
                    }
                }
            }

            val choices = jsonMap["choices"] as? List<*>
            val firstChoice = choices?.firstOrNull() as? Map<*, *>
            val message = firstChoice?.get("message") as? Map<*, *>
            val choiceText = (message?.get("content") as? String)?.trim()
            if (!choiceText.isNullOrEmpty() && !choiceText.equals("null", ignoreCase = true)) {
                return Result.success(choiceText)
            }

            return Result.failure(Exception("Não foi possível reconhecer fala no áudio."))
        }

        // Caso o endpoint retorne texto puro (response_format=text)
        return if (!raw.startsWith("{") && !raw.startsWith("<")) {
            Result.success(raw)
        } else {
            Result.failure(Exception("Não foi possível interpretar a transcrição recebida."))
        }
    }

    /**
     * Transcrição de áudio (STT) via OpenRouter usando o modelo gratuito autorizado fish-audio/transcribe-2-pro:free
     * exclusivamente no endpoint dedicado /api/v1/audio/transcriptions (JSON input_audio + fallback multipart).
     */
    suspend fun transcribeAudioWithFishAudio(
        audioFile: File,
        language: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val key = getOpenRouterApiKey()
        if (key.isEmpty()) {
            return@withContext Result.failure(Exception("OPENROUTER_API_KEY_NOT_CONFIGURED"))
        }
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext Result.failure(Exception("Arquivo de áudio inválido ou vazio."))
        }

        val sttUrl = "https://openrouter.ai/api/v1/audio/transcriptions"
        val sttModel = "fish-audio/transcribe-2-pro:free"
        val formattedKey = if (key.startsWith("Bearer ", ignoreCase = true)) key else "Bearer $key"
        val langCode = when (language.lowercase().trim()) {
            "inglês", "ingles" -> "en"
            "espanhol", "espanha" -> "es"
            "italiano", "itália", "italia" -> "it"
            "português", "portugues" -> "pt"
            else -> "en"
        }
        val audioExt = audioFile.extension.lowercase().ifBlank { "wav" }
        val mimeType = when (audioExt) {
            "wav" -> "audio/wav"
            "mp3" -> "audio/mpeg"
            else -> "audio/mp4"
        }

        var lastError: Throwable? = null

        // Tentativa 1: JSON com input_audio base64 no endpoint /api/v1/audio/transcriptions (padrão OpenRouter STT)
        try {
            val base64Audio = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)
            var jsonResp = kotlinx.coroutines.withTimeoutOrNull(45_000L) {
                RetrofitClient.service.transcribeOpenRouterAudioJson(
                    url = sttUrl,
                    authorization = formattedKey,
                    request = OpenRouterTranscriptionJsonRequest(
                        model = sttModel,
                        inputAudio = OpenRouterInputAudio(data = base64Audio, format = audioExt),
                        language = langCode
                    )
                )
            } ?: throw SocketTimeoutException("Timeout (45s) ao aguardar transcrição no OpenRouter.")

            if (!jsonResp.isSuccessful && jsonResp.code() in setOf(400, 422)) {
                val firstErr = parseOpenRouterErrorBody(jsonResp.errorBody()?.string())
                Log.w(TAG, "STT JSON com language falhou (HTTP ${jsonResp.code()}: $firstErr); tentando sem language...")
                jsonResp = kotlinx.coroutines.withTimeoutOrNull(45_000L) {
                    RetrofitClient.service.transcribeOpenRouterAudioJson(
                        url = sttUrl,
                        authorization = formattedKey,
                        request = OpenRouterTranscriptionJsonRequest(
                            model = sttModel,
                            inputAudio = OpenRouterInputAudio(data = base64Audio, format = audioExt),
                            language = null
                        )
                    )
                } ?: throw SocketTimeoutException("Timeout (45s) ao aguardar transcrição no OpenRouter.")
            }

            if (jsonResp.isSuccessful) {
                val rawBody = runCatching { jsonResp.body()?.string() }.getOrNull()
                val parsed = parseTranscriptionResponse(rawBody)
                if (parsed.isSuccess) {
                    return@withContext parsed
                }
                lastError = parsed.exceptionOrNull()
            } else {
                val errDetail = parseOpenRouterErrorBody(jsonResp.errorBody()?.string())
                    .ifBlank { jsonResp.message().ifBlank { "HTTP ${jsonResp.code()}" } }
                val httpErr = OpenRouterHttpException(jsonResp.code(), errDetail)
                Log.w(TAG, "STT JSON /audio/transcriptions HTTP ${jsonResp.code()}: $errDetail")
                if (jsonResp.code() in setOf(401, 402, 403)) {
                    return@withContext Result.failure(httpErr)
                }
                lastError = httpErr
            }
        } catch (e: Exception) {
            Log.w(TAG, "STT JSON /audio/transcriptions falhou (${e.message}), tentando multipart...")
            lastError = e
        }

        // Tentativa 2: Multipart no mesmo endpoint /api/v1/audio/transcriptions
        return@withContext try {
            val fileReqBody = audioFile.asRequestBody(mimeType.toMediaType())
            val filePart = MultipartBody.Part.createFormData("file", audioFile.name, fileReqBody)
            val modelPart = MultipartBody.Part.createFormData("model", sttModel)

            val response = kotlinx.coroutines.withTimeoutOrNull(45_000L) {
                RetrofitClient.service.transcribeOpenRouterAudio(
                    url = sttUrl,
                    authorization = formattedKey,
                    file = filePart,
                    model = modelPart,
                    language = null
                )
            } ?: return@withContext Result.failure(
                lastError ?: SocketTimeoutException("Timeout (45s) ao aguardar transcrição no OpenRouter.")
            )

            if (response.isSuccessful) {
                val rawBody = runCatching { response.body()?.string() }.getOrNull()
                val parsed = parseTranscriptionResponse(rawBody)
                if (parsed.isSuccess) {
                    parsed
                } else {
                    Result.failure(lastError ?: parsed.exceptionOrNull() ?: Exception("Não foi possível transcrever o áudio."))
                }
            } else {
                val errDetail = parseOpenRouterErrorBody(response.errorBody()?.string())
                    .ifBlank { response.message().ifBlank { "HTTP ${response.code()}" } }
                Log.e(TAG, "STT Multipart /audio/transcriptions HTTP ${response.code()}: $errDetail")
                Result.failure(OpenRouterHttpException(response.code(), errDetail))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Falha na transcrição Fish Audio", e)
            Result.failure(lastError ?: e)
        }
    }

    /**
     * Extrai e limpa o JSON do texto bruto da IA, lidando com blocos <think>, markdown ou textos extras.
     */
    internal fun cleanMarkdownJson(rawText: String): String {
        var clean = stripThinkingTags(rawText)
        // Se um bloco <think> não tiver sido fechado antes do JSON, tenta cortar após </think> ou último trecho antes de {
        if (clean.startsWith("<think>", ignoreCase = true) && clean.contains("{")) {
            clean = clean.substring(clean.indexOf('{'))
        }

        // Remove blocos de código se existirem (```json ... ``` ou apenas ``` ... ```)
        if (clean.contains("```")) {
            val startIndex = if (clean.indexOf("```json", ignoreCase = true) != -1) {
                clean.indexOf("```json", ignoreCase = true) + 7
            } else {
                clean.indexOf("```") + 3
            }

            val contentAfterStart = clean.substring(startIndex)
            clean = if (contentAfterStart.contains("```")) {
                contentAfterStart.substringBefore("```")
            } else {
                contentAfterStart
            }
        }

        // Tenta encontrar o objeto JSON principal { ... }
        val firstBrace = clean.indexOf('{')
        val lastBrace = clean.lastIndexOf('}')

        if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
            clean = clean.substring(firstBrace, lastBrace + 1)
        }

        return clean.trim()
    }
}
