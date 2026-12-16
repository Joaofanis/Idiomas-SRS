package com.example.data.repository

import android.os.Environment
import android.util.Log
import com.example.data.api.RetrofitClient
import com.example.data.model.WordCard
import com.squareup.moshi.Types
import java.io.File

object WordBackupHelper {
    private const val TAG = "WordBackupHelper"

    // Saves the JSON backup in the device's public Downloads directory
    // This directory is completely untouched during APK uninstall and re-compilation
    private val backupFile: File
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "yvyra_srs_user_words_backup.json"
        )

    fun saveBackup(userAddedWords: List<WordCard>) {
        try {
            val userWordsToSave = userAddedWords.filter { it.isUserAdded }
            if (userWordsToSave.isEmpty()) {
                // If there are no custom words, we don't necessarily delete the backup,
                // but we can log it. Or if they deleted all, we can empty the file.
                if (backupFile.exists()) {
                    backupFile.writeText("[]")
                }
                return
            }

            val type = Types.newParameterizedType(List::class.java, WordCard::class.java)
            val adapter = RetrofitClient.manualMoshi.adapter<List<WordCard>>(type)
            val jsonText = adapter.toJson(userWordsToSave)

            val parentDir = backupFile.parentFile
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs()
            }

            backupFile.writeText(jsonText)
            Log.d(TAG, "Backup successfully saved to: ${backupFile.absolutePath}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save user words backup", e)
        }
    }

    fun restoreBackup(): List<WordCard> {
        try {
            if (!backupFile.exists()) {
                Log.d(TAG, "No backup file found at: ${backupFile.absolutePath}")
                return emptyList()
            }
            val jsonText = backupFile.readText()
            if (jsonText.trim() == "[]" || jsonText.isBlank()) {
                return emptyList()
            }

            val type = Types.newParameterizedType(List::class.java, WordCard::class.java)
            val adapter = RetrofitClient.manualMoshi.adapter<List<WordCard>>(type)
            val list = adapter.fromJson(jsonText) ?: emptyList()
            
            // Clean the imported card IDs so they can be fresh inserted as auto-generated keys in Room
            val sanitizedList = list.map { card ->
                card.copy(id = 0)
            }
            Log.d(TAG, "Backup successfully restored! ${sanitizedList.size} user words recovered.")
            return sanitizedList
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restore user words backup", e)
            return emptyList()
        }
    }

    fun serializeFullBackupToJson(cards: List<WordCard>): String {
        val type = Types.newParameterizedType(List::class.java, WordCard::class.java)
        val adapter = RetrofitClient.manualMoshi.adapter<List<WordCard>>(type)
        val normalized = cards.map { it.copy(id = 0) }
        return adapter.toJson(normalized)
    }

    fun parseBackupFromJson(jsonText: String): List<WordCard> {
        if (jsonText.isBlank()) return emptyList()
        val trimmed = jsonText.trim()
        if (trimmed == "[]") return emptyList()
        val type = Types.newParameterizedType(List::class.java, WordCard::class.java)
        val adapter = RetrofitClient.manualMoshi.adapter<List<WordCard>>(type)
        val parsed = adapter.fromJson(trimmed) ?: emptyList()
        return parsed
            .filter { it.word.isNotBlank() && it.translation.isNotBlank() }
            .map { card ->
                card.copy(
                    id = 0,
                    origin = card.origin.ifBlank { "Inglês" },
                    category = card.category.ifBlank { "Geral" }
                )
            }
    }
}
