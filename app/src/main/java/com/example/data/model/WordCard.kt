package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass
import java.io.Serializable

@Entity(tableName = "word_cards")
@JsonClass(generateAdapter = true)
data class WordCard(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val word: String,
    val translation: String,
    val pronunciation: String,
    val category: String, // e.g., Natureza, Animais, Rituais
    val origin: String,   // e.g., Tupi, Guarani, Yanomami, Geral
    val culturalContext: String,
    val isUserAdded: Boolean = false,
    val difficulty: Int = 1, // 1: Básico, 2: Intermediário, 3: Avançado
    
    // Spaced Repetition (SRS) fields (SM-2 Algoritmo adaptado)
    val easinessFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewTimestamp: Long = System.currentTimeMillis(),

    // Exemplo em contexto gerado sob demanda (ou editado)
    val exampleSentence: String = "",
    val exampleTranslation: String = ""
) : Serializable
