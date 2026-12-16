package com.example.data.database

import android.content.Context
import android.util.Log
import com.example.data.api.RetrofitClient
import com.example.data.dao.WordCardDao
import com.example.data.model.WordCard
import com.example.data.repository.GitHubVocabularyCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object VocabularySeedManager {
    private const val TAG = "VocabularySeedManager"
    private const val SEED_VERSION_KEY = "vocabulary_seed_catalog_version"
    private const val CURRENT_SEED_VERSION = 1
    private const val ASSETS_SEED_FILE = "initial_vocabulary.json"

    private val seedMutex = Mutex()

    suspend fun seedInitialVocabularyIfNeeded(context: Context, dao: WordCardDao): Int = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            val prefs = context.getSharedPreferences("yvyra_prefs", Context.MODE_PRIVATE)
            val savedVersion = prefs.getInt(SEED_VERSION_KEY, 0)
            val currentWordCount = dao.getTotalWordCount()

            // Se já semeou a versão atual e o banco possui palavras, não precisa reprocessar
            if (savedVersion >= CURRENT_SEED_VERSION && currentWordCount > 0) {
                return@withLock 0
            }

            try {
                val jsonString = context.assets.open(ASSETS_SEED_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val adapter = RetrofitClient.manualMoshi.adapter(GitHubVocabularyCatalog::class.java)
                val catalog = adapter.fromJson(jsonString) ?: return@withLock 0

                val existingCards = dao.getAllWordCardsSync()
                val existingKeys = existingCards.map {
                    "${it.word.lowercase().trim()}||${it.origin.lowercase().trim()}"
                }.toSet()

                val toInsert = catalog.words
                    .filter { entry ->
                        val key = "${entry.word.lowercase().trim()}||${entry.origin.lowercase().trim()}"
                        entry.word.isNotBlank() && entry.translation.isNotBlank() && !existingKeys.contains(key)
                    }
                    .map { entry ->
                        WordCard(
                            id = 0,
                            word = entry.word.trim(),
                            translation = entry.translation.trim(),
                            pronunciation = entry.pronunciation.trim(),
                            category = entry.category.ifBlank { "Geral" }.trim(),
                            origin = entry.origin.ifBlank { "Inglês" }.trim(),
                            culturalContext = entry.culturalContext.trim(),
                            isUserAdded = false,
                            difficulty = 1,
                            easinessFactor = 2.5f,
                            intervalDays = 0,
                            repetitions = 0,
                            nextReviewTimestamp = System.currentTimeMillis(),
                            exampleSentence = entry.exampleSentence.trim(),
                            exampleTranslation = entry.exampleTranslation.trim()
                        )
                    }

                if (toInsert.isNotEmpty()) {
                    dao.insertWordCards(toInsert)
                    Log.d(TAG, "Semeou ${toInsert.size} palavras iniciais a partir de $ASSETS_SEED_FILE")
                }

                prefs.edit().putInt(SEED_VERSION_KEY, CURRENT_SEED_VERSION).apply()
                toInsert.size
            } catch (e: Exception) {
                Log.e(TAG, "Falha ao semear vocabulário de assets", e)
                0
            }
        }
    }
}
