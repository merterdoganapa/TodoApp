package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.LocalDateTime

/** An entry of the phone's calendar. It belongs to another app and is only shown here. */
data class Event(
    val id: Long,
    val title: String,
    val start: LocalDateTime,
    /** Exclusive. A whole day ends with the midnight after it. */
    val end: LocalDateTime,
    val isAllDay: Boolean,
    val color: Int,
    val location: String = "",
    /** Marked as leaving the time to other things. */
    val isFree: Boolean = false,
) : DayItem {
    fun isOn(day: LocalDate): Boolean {
        val midnight = day.atStartOfDay()
        return start < midnight.plusDays(1) && (end > midnight || start >= midnight)
    }

    /** The part of it that lies on [day], or null if that is all of the day or nothing. */
    fun stretch(day: LocalDate): Stretch? {
        if (isAllDay || !isOn(day)) return null
        val from = if (start.toLocalDate() < day) 0 else start.toLocalTime().toMinuteOfDay()
        val to = if (end.toLocalDate() > day) MINUTES_PER_DAY else end.toLocalTime().toMinuteOfDay()
        return Stretch(from, to).takeIf { it.minutes < MINUTES_PER_DAY }
    }
}

/** What is on each day from [first] to [last], whole days before hours. Days without anything are absent. */
fun List<Event>.byDay(first: LocalDate, last: LocalDate): Map<LocalDate, List<Event>> {
    val sorted = sortedWith(compareByDescending<Event> { it.isAllDay }.thenBy { it.start }.thenBy { it.title })
    return generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }
        .associateWith { day -> sorted.filter { it.isOn(day) } }
        .filterValues { it.isNotEmpty() }
}

/** A calendar on the phone, such as the one for work. */
data class PhoneCalendar(val id: Long, val name: String, val account: String, val color: Int)
