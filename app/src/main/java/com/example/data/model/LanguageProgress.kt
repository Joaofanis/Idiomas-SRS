package com.example.data.model

data class LanguageProgress(
    val language: String,
    val totalCount: Int,
    val learnedCount: Int,
    val pendingCount: Int,
    val retentionAverage: Float = 0f,
    val highDifficultyCount: Int = 0
)

data class WordBankProgress(
    val name: String,
    val type: String, // "category" or "difficulty"
    val categoryName: String?,
    val difficultyLevel: Int?,
    val language: String,
    val totalCount: Int,
    val learnedCount: Int,
    val progressPercent: Int,
    val iconEmoji: String
)

