package com.example

import com.example.data.api.GeminiManager
import com.example.data.audio.NativeSpeechRecognizer
import com.example.data.audio.VoiceAudioManager
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import com.example.data.repository.GitHubSyncManager
import com.example.data.repository.WordBackupHelper
import com.example.data.security.SecureKeyStoreManager
import com.example.data.srs.SrsEngine
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    private fun createTestCard(
        id: Int = 1,
        word: String = "Apple",
        translation: String = "Maçã",
        repetitions: Int = 0,
        intervalDays: Int = 0,
        easinessFactor: Float = 2.5f
    ): WordCard {
        return WordCard(
            id = id,
            word = word,
            translation = translation,
            pronunciation = "É-pou",
            category = "Alimentos",
            origin = "Inglês",
            culturalContext = "Fruta comum.",
            isUserAdded = false,
            difficulty = 1,
            easinessFactor = easinessFactor,
            intervalDays = intervalDays,
            repetitions = repetitions
        )
    }

    private fun createTestLog(
        wordCardId: Int = 1,
        isCorrect: Boolean = true,
        ratingValue: Int = 4,
        timestamp: Long = System.currentTimeMillis()
    ): ReviewLog {
        return ReviewLog(
            wordCardId = wordCardId,
            word = "Apple",
            translation = "Maçã",
            timestamp = timestamp,
            isCorrect = isCorrect,
            ratingValue = ratingValue,
            responseTyped = "Maçã",
            reviewType = "RECOGNITION"
        )
    }

    @Test
    fun srsEngine_intervalProgressionOnSuccess() {
        val baseTime = 1_700_000_000_000L

        val card0 = createTestCard(id = 1, repetitions = 0, intervalDays = 0, easinessFactor = 2.5f)
        val result0 = SrsEngine.calculateSm2(card0, rating = 4, currentTime = baseTime)
        assertEquals(1, result0.repetitions)
        assertEquals(1, result0.intervalDays)
        assertTrue(result0.easinessFactor >= 2.5f)
        assertEquals(baseTime + 1 * 86_400_000L, result0.nextReviewTimestamp)

        val card1 = card0.copy(repetitions = 1, intervalDays = 1, easinessFactor = 2.5f)
        val result1 = SrsEngine.calculateSm2(card1, rating = 4, currentTime = baseTime)
        assertEquals(2, result1.repetitions)
        assertEquals(3, result1.intervalDays)
        assertEquals(baseTime + 3 * 86_400_000L, result1.nextReviewTimestamp)
    }

    @Test
    fun secureKeyStoreManager_encryptionRoundtrip() {
        val originalKey = "sk-or-v1-testkey123456789-openrouter-free"
        val encrypted = SecureKeyStoreManager.encrypt(originalKey)
        assertNotNull(encrypted)
        assertNotEquals(originalKey, encrypted)

        val decrypted = SecureKeyStoreManager.decrypt(encrypted)
        assertEquals(originalKey, decrypted)
    }

    @Test
    fun nativeSpeechRecognizer_mapsLanguagesToLocalesCorrectly() {
        assertEquals("en-US", NativeSpeechRecognizer.mapLanguageToLocaleTag("Inglês"))
        assertEquals("es-ES", NativeSpeechRecognizer.mapLanguageToLocaleTag("Espanhol"))
        assertEquals("it-IT", NativeSpeechRecognizer.mapLanguageToLocaleTag("Italiano"))
        assertEquals("pt-BR", NativeSpeechRecognizer.mapLanguageToLocaleTag("Português"))
        assertEquals("en-US", NativeSpeechRecognizer.mapLanguageToLocaleTag("unknown"))
    }

    @Test
    fun fullAppBackup_serializesAndDeserializesCardsAndLogs() {
        val testCards = listOf(
            createTestCard(id = 10, word = "Knowledge", translation = "Conhecimento", repetitions = 4, intervalDays = 12, easinessFactor = 2.7f)
        )
        val testLogs = listOf(
            createTestLog(wordCardId = 10, isCorrect = true, ratingValue = 5)
        )

        val json = WordBackupHelper.serializeFullBackupToJson(
            cards = testCards,
            logs = testLogs,
            streakDays = 5
        )
        assertNotNull(json)
        assertTrue(json.contains("Knowledge"))
        assertTrue(json.contains("reviewLogs"))

        val backupData = WordBackupHelper.parseFullBackupFromJson(json)
        assertNotNull(backupData)
        assertEquals(1, backupData!!.words.size)
        assertEquals(1, backupData.reviewLogs.size)
        assertEquals(5, backupData.streakDays)

        val restoredFirst = backupData.words.first { it.word == "Knowledge" }
        assertEquals("Conhecimento", restoredFirst.translation)
        assertEquals(4, restoredFirst.repetitions)
    }
}
