package com.example.data.dao

import androidx.room.*
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import kotlinx.coroutines.flow.Flow

@Dao
interface WordCardDao {

    // --- WordCard Queries ---
    
    @Query("SELECT COUNT(*) FROM word_cards")
    suspend fun getTotalWordCount(): Int

    @Query("SELECT COUNT(*) FROM word_cards WHERE origin = :lang")
    suspend fun getWordCountByLanguage(lang: String): Int

    @Query("SELECT * FROM word_cards ORDER BY word ASC")
    suspend fun getAllWordCardsSync(): List<WordCard>

    @Query("SELECT * FROM word_cards ORDER BY word ASC")
    fun getAllWordCards(): Flow<List<WordCard>>

    @Query("SELECT * FROM word_cards WHERE id = :id")
    suspend fun getWordCardById(id: Int): WordCard?

    @Query("SELECT * FROM word_cards WHERE nextReviewTimestamp <= :currentTime ORDER BY id ASC")
    fun getWordCardsForReview(currentTime: Long): Flow<List<WordCard>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWordCard(wordCard: WordCard): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWordCards(wordCards: List<WordCard>)

    @Update
    suspend fun updateWordCard(wordCard: WordCard)

    @Delete
    suspend fun deleteWordCard(wordCard: WordCard)

    @Query("DELETE FROM word_cards")
    suspend fun deleteAllWordCards()

    // --- ReviewLog Queries ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviewLog(reviewLog: ReviewLog): Long

    @Query("SELECT * FROM review_logs ORDER BY timestamp DESC")
    fun getAllReviewLogs(): Flow<List<ReviewLog>>

    @Query("SELECT * FROM review_logs ORDER BY timestamp DESC")
    suspend fun getAllReviewLogsSync(): List<ReviewLog>

    @Query("SELECT * FROM review_logs WHERE timestamp >= :startDayTime ORDER BY timestamp DESC")
    fun getReviewLogsSince(startDayTime: Long): Flow<List<ReviewLog>>

    @Query("DELETE FROM review_logs")
    suspend fun deleteAllReviewLogs()
}
