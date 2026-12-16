package com.example.data.srs

import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import com.example.ui.viewmodel.StreakStats
import com.example.ui.viewmodel.StudyFocusMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

data class SrsResult(
    val repetitions: Int,
    val intervalDays: Int,
    val easinessFactor: Float,
    val nextReviewTimestamp: Long,
    val isCorrect: Boolean
)

object SrsEngine {
    const val MIN_EASINESS_FACTOR = 1.3f
    const val INITIAL_EASINESS_FACTOR = 2.5f

    /**
     * Aplica o algoritmo de repetição espaçada SM-2 Adaptado (SuperMemo-2).
     * @param card O cartão em estudo.
     * @param rating Nota de qualidade de 0 a 5 (0-2: erro, 3-5: acerto).
     * @param currentTime Timestamp atual em milissegundos.
     */
    fun calculateSm2(
        card: WordCard,
        rating: Int,
        currentTime: Long = System.currentTimeMillis()
    ): SrsResult {
        val isCorrect = rating >= 3
        val newRepetitions: Int
        val newIntervalDays: Int
        var newEasinessFactor = card.easinessFactor

        if (isCorrect) {
            newRepetitions = card.repetitions + 1
            newIntervalDays = when (newRepetitions) {
                1 -> 1 // 1ª revisão bem-sucedida: 1 dia
                2 -> 3 // 2ª revisão consecutiva: 3 dias
                else -> {
                    val calculatedDays = kotlin.math.round(card.intervalDays * card.easinessFactor).toInt()
                    max(4, calculatedDays)
                }
            }

            val qFactor = (5 - rating).toFloat()
            val deltaEF = 0.1f - qFactor * (0.08f + qFactor * 0.02f)
            newEasinessFactor = card.easinessFactor + deltaEF
            if (newEasinessFactor < MIN_EASINESS_FACTOR) {
                newEasinessFactor = MIN_EASINESS_FACTOR
            }
        } else {
            // Em erro, zera repetições e intervalo para retorno imediato na sessão
            newRepetitions = 0
            newIntervalDays = 0
            newEasinessFactor = max(MIN_EASINESS_FACTOR, card.easinessFactor - 0.2f)
        }

        val nextReviewTimestamp = if (newIntervalDays == 0) {
            currentTime - 1000L // 1s no passado para prioridade imediata
        } else {
            currentTime + TimeUnit.DAYS.toMillis(newIntervalDays.toLong())
        }

        return SrsResult(
            repetitions = newRepetitions,
            intervalDays = newIntervalDays,
            easinessFactor = newEasinessFactor,
            nextReviewTimestamp = nextReviewTimestamp,
            isCorrect = isCorrect
        )
    }

    /**
     * Calcula ofensiva consecutiva de dias sem desvios de fuso horário.
     */
    fun calculateStreak(
        logs: List<ReviewLog>,
        currentTime: Long = System.currentTimeMillis(),
        dailyGoalTarget: Int = 10
    ): StreakStats {
        fun toCalendarDayKey(timestamp: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
            return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH)}-${cal.get(Calendar.DAY_OF_MONTH)}"
        }

        val todayKey = toCalendarDayKey(currentTime)

        val calYesterday = Calendar.getInstance().apply {
            timeInMillis = currentTime
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayKey = toCalendarDayKey(calYesterday.timeInMillis)

        val logsByDayKey = logs.groupBy { toCalendarDayKey(it.timestamp) }
        val studiedTodayCount = logsByDayKey[todayKey]?.size ?: 0

        // Contagem regressiva de dias consecutivos
        var currentStreak = 0
        val checkCal = Calendar.getInstance().apply { timeInMillis = currentTime }

        // Se estudou hoje, começa a contar a partir de hoje; se não, verifica ontem
        val startsFromToday = logsByDayKey.containsKey(todayKey)
        val startsFromYesterday = !startsFromToday && logsByDayKey.containsKey(yesterdayKey)

        if (startsFromToday || startsFromYesterday) {
            if (startsFromYesterday) {
                checkCal.add(Calendar.DAY_OF_YEAR, -1)
            }
            while (true) {
                val key = toCalendarDayKey(checkCal.timeInMillis)
                if (logsByDayKey.containsKey(key)) {
                    currentStreak++
                    checkCal.add(Calendar.DAY_OF_YEAR, -1)
                } else {
                    break
                }
            }
        }

        // Recorde histórico
        var longestStreak = currentStreak
        if (logsByDayKey.isNotEmpty()) {
            val uniqueDaysSorted = logs
                .map {
                    Calendar.getInstance().apply {
                        timeInMillis = it.timestamp
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }
                .distinct()
                .sorted()

            var tempRun = 1
            for (i in 1 until uniqueDaysSorted.size) {
                val diffDays = (uniqueDaysSorted[i] - uniqueDaysSorted[i - 1]) / TimeUnit.DAYS.toMillis(1)
                if (diffDays == 1L) {
                    tempRun++
                    if (tempRun > longestStreak) longestStreak = tempRun
                } else if (diffDays > 1L) {
                    tempRun = 1
                }
            }
        }

        val totalCorrect = logs.count { it.isCorrect }
        val xpPerLevel = 10
        val currentLevel = (totalCorrect / xpPerLevel) + 1
        val xpInLevel = totalCorrect % xpPerLevel

        return StreakStats(
            currentStreakDays = currentStreak,
            longestStreakDays = max(longestStreak, currentStreak),
            studiedTodayCount = studiedTodayCount,
            dailyGoalTarget = dailyGoalTarget,
            goalCompletedToday = studiedTodayCount >= dailyGoalTarget,
            currentLevel = currentLevel,
            xpInCurrentLevel = xpInLevel,
            xpPerLevel = xpPerLevel
        )
    }

    /**
     * Calcula a retenção média com base no histórico de revisões.
     */
    fun calculateRetention(logs: List<ReviewLog>): Float {
        if (logs.isEmpty()) return 0f
        val correct = logs.count { it.isCorrect }
        return (correct.toFloat() / logs.size.toFloat()) * 100f
    }
}
