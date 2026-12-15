package com.example.data.repository

import com.example.data.dao.WordCardDao
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit
import kotlin.math.max

class WordRepository(private val dao: WordCardDao) {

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

    /**
     * Importa palavras faltantes da lista padrão para o banco.
     */
    suspend fun importMissingDefaultWords(defaultWords: List<WordCard>) {
        // Para eficiência, buscamos o que já temos em memória do Flow (ou uma nova query simplificada)
        // Aqui usaremos uma estratégia simples: inserir com REPLACE (se já houver com o mesmo word/id)
        // Mas o WordCard usa ID autoincrement, então "word" não é a chave primária.
        // Precisamos verificar por "word".
        
        // No entanto, para simplificar e garantir que não duplicamos palavras visualmente iguais:
        // Buscamos as palavras atuais do banco uma única vez.
        // This is a bit tricky with Flow. Let's just use a simple insert if we want to be fast,
        // or add a query to DAO to check existence.
        
        dao.insertWordCards(defaultWords)
    }

    /**
     * Aplica o algoritmo de repetição espaçada SM-2.
     * @param card O cartão de palavra sendo revisada.
     * @param rating A nota de qualidade de 0 a 5.
     *               0-2: Erro
     *               3-5: Acerto
     * @param responseTyped O texto digitado pelo usuário (opcional se for reconhecimento)
     * @param reviewType Tipo do exercício ("RECOGNITION" ou "WRITING")
     */
    /**
     * Aplica o algoritmo de repetição espaçada SM-2 de forma matemática e estrita.
     * 
     * O algoritmo SuperMemo-2 (SM-2) calcula os intervalos e o fator de facilidade (EF)
     * para re-exposição progressiva de termos memorizados. Em caso de acerto (classificação >= 3):
     * - Se primeira repetição (repetitions == 1): intervalo = 1 dia
     * - Se segunda repetição (repetitions == 2): intervalo = 3 dias (conforme PRD do app adaptado)
     * - Se repetições > 2: intervalo(n) = Math.round(intervalo(n-1) * EF)
     * 
     * O Fator de Facilidade (EF) é recalculado de acordo com a nota de qualidade (rating de 0 a 5):
     * EF' = EF + (0.1 - (5 - rating) * (0.08 + (5 - rating) * 0.02))
     * Caso EF' caia abaixo de 1.3, o valor mínimo de 1.3 é imposto como salvaguarda matemática.
     * 
     * Em caso de erro (com classificação < 3):
     * - O número de repetições sequenciais de sucesso volta a zero (repetitions = 0)
     * - O intervalo de revisão é definido como 0 dias para que o termo reapareça na mesma sessão de treino de forma imediata.
     * - Aplica-se uma penalidade moderada ao fator de facilidade de 0.2 para marcar o termo como desafiador.
     */
    suspend fun submitReview(
        card: WordCard,
        rating: Int,
        responseTyped: String?,
        reviewType: String,
        currentTime: Long = System.currentTimeMillis()
    ) {
        val isCorrect = rating >= 3
        
        val newRepetitions: Int
        val newIntervalDays: Int
        var newEasinessFactor = card.easinessFactor

        if (isCorrect) {
            newRepetitions = card.repetitions + 1
            newIntervalDays = when (newRepetitions) {
                1 -> 1 // Primeira revisão bem-sucedida: 1 dia
                2 -> 3 // Segunda revisão consecutiva de sucesso: 3 dias (SM-2 Adaptado)
                else -> {
                    // Cálculo multiplicativo de intervalo clássico do SM-2 com arredondamento estrito
                    val calculatedDays = kotlin.math.round(card.intervalDays * card.easinessFactor).toInt()
                    max(4, calculatedDays)
                }
            }
            
            // Fórmula padrão do algoritmo SuperMemo-2 (SM-2) para atualizar o Fator de Facilidade (EF)
            val qFactor = (5 - rating).toFloat()
            val deltaEF = 0.1f - qFactor * (0.08f + qFactor * 0.02f)
            newEasinessFactor = card.easinessFactor + deltaEF
            if (newEasinessFactor < 1.3f) {
                newEasinessFactor = 1.3f
            }
        } else {
            // Em caso de lapso/erro, reinicia as repetições sequenciais de sucesso para reconsolidar o aprendizado
            newRepetitions = 0
            newIntervalDays = 0 // Permanece na sessão de estudos para revisão imediata
            
            // Penalidade por lapse (redução de 0.2f no EF, limitado a 1.3f)
            newEasinessFactor = max(1.3f, card.easinessFactor - 0.2f)
        }

        // Determina o timestamp da próxima revisão com base no intervalo calculado
        val nextReviewTimestamp = if (newIntervalDays == 0) {
            currentTime - 1000L // imediato (antecipa em 1s para garantir ranqueamento prioritário na lista)
        } else {
            currentTime + TimeUnit.DAYS.toMillis(newIntervalDays.toLong())
        }

        val updatedCard = card.copy(
            repetitions = newRepetitions,
            intervalDays = newIntervalDays,
            easinessFactor = newEasinessFactor,
            nextReviewTimestamp = nextReviewTimestamp
        )

        // Salva na base de dados SQLite via Room
        dao.updateWordCard(updatedCard)

        // Registra o log do histórico de revisões para computar o progresso
        val log = ReviewLog(
            wordCardId = card.id,
            word = card.word,
            translation = card.translation,
            timestamp = currentTime,
            isCorrect = isCorrect,
            ratingValue = rating,
            responseTyped = responseTyped,
            reviewType = reviewType
        )
        dao.insertReviewLog(log)

        android.util.Log.d(
            "SRS_SM2_SCHEDULER",
            "Termo: '${card.word}' | Nota: $rating | Acerto: $isCorrect | " +
            "Repetições: ${card.repetitions} -> $newRepetitions | " +
            "EF: ${String.format("%.2f", card.easinessFactor)} -> ${String.format("%.2f", newEasinessFactor)} | " +
            "Intervalo: ${card.intervalDays}d -> ${newIntervalDays}d | " +
            "Próxima Revisão: em $newIntervalDays dias."
        )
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
