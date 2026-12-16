package com.example.data.repository

import android.content.Context
import com.example.data.dao.WordCardDao
import com.example.data.database.VocabularySeedManager
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import com.example.data.srs.SrsEngine
import kotlinx.coroutines.flow.Flow

class WordRepository(val dao: WordCardDao) {

    val allWordCards: Flow<List<WordCard>> = dao.getAllWordCards()
    
    val allReviewLogs: Flow<List<ReviewLog>> = dao.getAllReviewLogs()

    suspend fun getTotalWordCount(): Int = dao.getTotalWordCount()
    
    suspend fun getWordCountByLanguage(lang: String): Int = dao.getWordCountByLanguage(lang)
    
    suspend fun getAllWordCardsSync(): List<WordCard> = dao.getAllWordCardsSync()

    fun getWordCardsForReview(currentTimeShifted: Long): Flow<List<WordCard>> {
        return dao.getWordCardsForReview(currentTimeShifted)
    }

    suspend fun getWordCardById(id: Int): WordCard? {
        return dao.getWordCardById(id)
    }

    suspend fun insertWordCard(wordCard: WordCard): Long {
        return dao.insertWordCard(wordCard)
    }

    suspend fun insertWordCards(wordCards: List<WordCard>) {
        dao.insertWordCards(wordCards)
    }

    suspend fun updateWordCard(wordCard: WordCard) {
        dao.updateWordCard(wordCard)
    }

    suspend fun deleteWordCard(wordCard: WordCard) {
        dao.deleteWordCard(wordCard)
    }

    suspend fun clearAllData() {
        dao.deleteAllWordCards()
        dao.deleteAllReviewLogs()
    }

    suspend fun getAllReviewLogsSync(): List<ReviewLog> = dao.getAllReviewLogsSync()

    suspend fun insertReviewLog(log: ReviewLog): Long = dao.insertReviewLog(log)

    suspend fun insertReviewLogs(logs: List<ReviewLog>) {
        logs.forEach { dao.insertReviewLog(it) }
    }

    suspend fun seedInitialVocabulary(context: Context): Int {
        return VocabularySeedManager.seedInitialVocabularyIfNeeded(context, dao)
    }

    /**
     * Aplica o algoritmo de repetição espaçada SM-2 Adaptado usando o motor isolado SrsEngine.
     */
    suspend fun submitReview(
        card: WordCard,
        rating: Int,
        responseTyped: String?,
        reviewType: String,
        currentTime: Long = System.currentTimeMillis()
    ) {
        val srs = SrsEngine.calculateSm2(card, rating, currentTime)

        val updatedCard = card.copy(
            repetitions = srs.repetitions,
            intervalDays = srs.intervalDays,
            easinessFactor = srs.easinessFactor,
            nextReviewTimestamp = srs.nextReviewTimestamp
        )

        dao.updateWordCard(updatedCard)

        val log = ReviewLog(
            wordCardId = card.id,
            word = card.word,
            translation = card.translation,
            timestamp = currentTime,
            isCorrect = srs.isCorrect,
            ratingValue = rating,
            responseTyped = responseTyped,
            reviewType = reviewType
        )
        dao.insertReviewLog(log)
    }

    /**
     * Reseta as datas de revisão de todas as palavras cadastradas para testar o SRS instantaneamente
     */
    suspend fun resetAllSrsForInstantReview() {
        val cards = dao.getAllWordCardsSync()
        val resetCards = cards.map { card ->
            card.copy(
                repetitions = 0,
                intervalDays = 0,
                easinessFactor = 2.5f,
                nextReviewTimestamp = System.currentTimeMillis() - 1000L
            )
        }
        if (resetCards.isNotEmpty()) {
            dao.insertWordCards(resetCards)
        }
        dao.deleteAllReviewLogs()
    }
}
