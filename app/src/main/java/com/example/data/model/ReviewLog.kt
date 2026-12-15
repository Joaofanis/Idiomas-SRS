package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "review_logs")
data class ReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val wordCardId: Int,
    val word: String,
    val translation: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isCorrect: Boolean,
    val ratingValue: Int, // e.g. 0 to 5 (or percentage)
    val responseTyped: String?,
    val reviewType: String // e.g., "RECOGNITION" or "WRITING"
)
