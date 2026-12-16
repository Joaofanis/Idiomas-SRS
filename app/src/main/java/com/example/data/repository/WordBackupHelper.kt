package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.api.RetrofitClient
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Types
import java.io.File

@JsonClass(generateAdapter = true)
data class FullAppBackupData(
    val version: Int = 2,
    val timestamp: Long = System.currentTimeMillis(),
    val words: List<WordCard> = emptyList(),
    val reviewLogs: List<ReviewLog> = emptyList(),
    val streakDays: Int = 0,
    val userName: String = "Viajante",
    val dailyGoalTarget: Int = 10,
    val soundEffectsEnabled: Boolean = true
)

object WordBackupHelper {
    private const val TAG = "WordBackupHelper"
    private const val AUTO_BACKUP_FILE_NAME = "idiomas_srs_auto_backup.json"

    private fun getInternalBackupFile(context: Context): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        return File(dir, AUTO_BACKUP_FILE_NAME)
    }

    private fun getExternalBackupFile(context: Context): File? {
        return try {
            val dir = context.getExternalFilesDir("backups")
            if (dir != null) {
                dir.mkdirs()
                File(dir, AUTO_BACKUP_FILE_NAME)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Salva backup completo e atômico (palavras + histórico de revisões + ofensiva)
     * em armazenamento persistente do app (interno e externo do app).
     */
    fun saveAutoBackup(
        context: Context,
        allCards: List<WordCard>,
        allLogs: List<ReviewLog>,
        streakDays: Int = 0,
        userName: String = "Viajante",
        dailyGoalTarget: Int = 10,
        soundEffectsEnabled: Boolean = true
    ): Boolean {
        if (allCards.isEmpty()) return false
        return try {
            val backupData = FullAppBackupData(
                version = 2,
                timestamp = System.currentTimeMillis(),
                words = allCards.map { it.copy(id = 0) },
                reviewLogs = allLogs.map { it.copy(id = 0) },
                streakDays = streakDays,
                userName = userName,
                dailyGoalTarget = dailyGoalTarget,
                soundEffectsEnabled = soundEffectsEnabled
            )

            val adapter = RetrofitClient.manualMoshi.adapter(FullAppBackupData::class.java)
            val jsonText = adapter.toJson(backupData)

            // Grava no armazenamento interno do app
            val internalFile = getInternalBackupFile(context)
            internalFile.writeText(jsonText)

            // Grava no armazenamento externo do app (sobrevive a algumas limpezas de cache)
            getExternalBackupFile(context)?.let { extFile ->
                try {
                    extFile.writeText(jsonText)
                } catch (_: Exception) {}
            }

            Log.d(TAG, "Auto-backup salvo com sucesso (${allCards.size} palavras, ${allLogs.size} logs).")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao gravar auto-backup", e)
            false
        }
    }

    /**
     * Tenta restaurar backup completo automático em caso de reinstalação ou perda de dados.
     */
    fun restoreAutoBackup(context: Context): FullAppBackupData? {
        // Tenta primeiro o arquivo externo (que sobrevive melhor a atualizações manuais), depois o interno
        val filesToCheck = listOfNotNull(
            getExternalBackupFile(context),
            getInternalBackupFile(context)
        )

        for (file in filesToCheck) {
            if (file.exists() && file.length() > 64L) {
                try {
                    val jsonText = file.readText()
                    val parsed = parseFullBackupFromJson(jsonText)
                    if (parsed != null && parsed.words.isNotEmpty()) {
                        Log.d(TAG, "Auto-backup recuperado de ${file.absolutePath} (${parsed.words.size} palavras)")
                        return parsed
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Falha ao ler backup de ${file.absolutePath}: ${e.message}")
                }
            }
        }
        return null
    }

    /**
     * Serializa backup completo ou lista de palavras para exportação manual (JSON).
     */
    fun serializeFullBackupToJson(
        cards: List<WordCard>,
        logs: List<ReviewLog> = emptyList(),
        streakDays: Int = 0,
        userName: String = "Viajante",
        dailyGoalTarget: Int = 10,
        soundEffectsEnabled: Boolean = true
    ): String {
        val backupData = FullAppBackupData(
            version = 2,
            timestamp = System.currentTimeMillis(),
            words = cards.map { it.copy(id = 0) },
            reviewLogs = logs.map { it.copy(id = 0) },
            streakDays = streakDays,
            userName = userName,
            dailyGoalTarget = dailyGoalTarget,
            soundEffectsEnabled = soundEffectsEnabled
        )
        val adapter = RetrofitClient.manualMoshi.adapter(FullAppBackupData::class.java)
        return adapter.toJson(backupData)
    }

    /**
     * Faz o parse flexível de JSON: suporta o novo formato estruturado FullAppBackupData
     * e o formato legado de lista plana de WordCard.
     */
    fun parseFullBackupFromJson(jsonText: String): FullAppBackupData? {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty() || trimmed == "[]" || trimmed == "{}") return null

        // 1. Tenta formato moderno FullAppBackupData
        try {
            val adapter = RetrofitClient.manualMoshi.adapter(FullAppBackupData::class.java)
            val fullData = adapter.fromJson(trimmed)
            if (fullData != null && fullData.words.isNotEmpty()) {
                val sanitizedWords = fullData.words
                    .filter { it.word.isNotBlank() && it.translation.isNotBlank() }
                    .map { card ->
                        card.copy(
                            id = 0,
                            origin = card.origin.ifBlank { "Inglês" },
                            category = card.category.ifBlank { "Geral" }
                        )
                    }
                return fullData.copy(
                    words = sanitizedWords,
                    reviewLogs = fullData.reviewLogs.map { it.copy(id = 0) }
                )
            }
        } catch (_: Exception) {}

        // 2. Fallback: formato legado de lista de WordCard
        try {
            val type = Types.newParameterizedType(List::class.java, WordCard::class.java)
            val adapter = RetrofitClient.manualMoshi.adapter<List<WordCard>>(type)
            val legacyCards = adapter.fromJson(trimmed)
            if (!legacyCards.isNullOrEmpty()) {
                val sanitized = legacyCards
                    .filter { it.word.isNotBlank() && it.translation.isNotBlank() }
                    .map { card ->
                        card.copy(
                            id = 0,
                            origin = card.origin.ifBlank { "Inglês" },
                            category = card.category.ifBlank { "Geral" }
                        )
                    }
                return FullAppBackupData(words = sanitized)
            }
        } catch (_: Exception) {}

        return null
    }

    // Atalho legado para importação simples de lista de palavras
    fun parseBackupFromJson(jsonText: String): List<WordCard> {
        return parseFullBackupFromJson(jsonText)?.words.orEmpty()
    }
}
