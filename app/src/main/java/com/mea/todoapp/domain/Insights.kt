package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

enum class PartOfDay {
    MORNING, AFTERNOON, EVENING, NIGHT;

    companion object {
        fun of(hour: Int): PartOfDay = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..21 -> EVENING
            else -> NIGHT
        }
    }
}

/** What stands out in the finished tasks. */
data class Insights(
    /** The last seven days with today, and the seven before. */
    val thisWeek: Int,
    val weekBefore: Int,
    /** When most gets done. Null as long as there is too little to go by. */
    val bestDay: DayOfWeek? = null,
    val bestPart: PartOfDay? = null,
) {
    companion object {
        private const val ENOUGH = 10
        private const val WEEKS = 8L

        fun of(finished: List<LocalDateTime>, today: LocalDate): Insights {
            fun between(first: LocalDate, last: LocalDate) = finished.count { it.toLocalDate() in first..last }
            val recent = finished.filter { it.toLocalDate() > today.minusWeeks(WEEKS) }
            val isEnough = recent.size >= ENOUGH
            return Insights(
                thisWeek = between(today.minusDays(6), today),
                weekBefore = between(today.minusDays(13), today.minusDays(7)),
                bestDay = recent.takeIf { isEnough }?.groupingBy { it.dayOfWeek }?.eachCount()?.leader(),
                bestPart = recent.takeIf { isEnough }?.groupingBy { PartOfDay.of(it.hour) }?.eachCount()?.leader(),
            )
        }

        /** The one with the most, unless it has to share the place. */
        private fun <T> Map<T, Int>.leader(): T? {
            val most = values.max()
            return entries.singleOrNull { it.value == most }?.key
        }
    }
}
