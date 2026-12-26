package com.mea.todoapp.domain

import java.time.LocalTime

/** How long a task takes if nobody has said so. */
const val USUAL_MINUTES = 30
const val MINUTES_PER_DAY = 24 * 60

/** Times on the day are rounded to this. */
const val STEP_MINUTES = 15

/** Midnight, whether it begins the day or ends it. */
fun minuteOfDay(minutes: Int): LocalTime = LocalTime.of(minutes / 60 % 24, minutes % 60)
fun LocalTime.toMinuteOfDay(): Int = hour * 60 + minute

/** A stretch of a day, in minutes since midnight. */
data class Stretch(val start: Int, val end: Int) {
    val minutes: Int get() = end - start
}

/** What can take up a part of the day. */
sealed interface DayItem

/** An item on the day, in one of the [columns] that are needed because items overlap. */
data class Block(val item: DayItem, val stretch: Stretch, val column: Int, val columns: Int)

/** Null for a task without a time. */
fun Task.stretch(): Stretch? = dueTime?.toMinuteOfDay()?.let { start ->
    Stretch(start, (start + (durationMinutes ?: USUAL_MINUTES)).coerceAtMost(MINUTES_PER_DAY))
}

/** Puts items that overlap next to each other. No block counts as shorter than [least], which is what can still be read. */
fun layOut(items: List<Pair<DayItem, Stretch>>, least: Int = STEP_MINUTES): List<Block> {
    val timed = items.sortedWith(compareBy({ it.second.start }, { -it.second.minutes }))
    val blocks = mutableListOf<Block>()
    // Items that hang together share the width; each takes the first column that is free again.
    val group = mutableListOf<Pair<DayItem, Stretch>>()
    val columnOf = mutableListOf<Int>()
    val ends = mutableListOf<Int>()
    fun close() {
        group.forEachIndexed { index, (item, stretch) -> blocks += Block(item, stretch, columnOf[index], ends.size) }
        group.clear()
        columnOf.clear()
        ends.clear()
    }
    for (entry in timed) {
        val (start, end) = entry.second
        if (ends.isNotEmpty() && ends.max() <= start) close()
        val free = ends.indexOfFirst { it <= start }
        val column = if (free >= 0) free else ends.size.also { ends += 0 }
        ends[column] = maxOf(end, start + least)
        group += entry
        columnOf += column
    }
    close()
    return blocks
}

/** What is left of [within] beside [busy], as far as it is at least [atLeast] minutes long. */
fun freeStretches(busy: List<Stretch>, within: Stretch, atLeast: Int = STEP_MINUTES): List<Stretch> {
    val free = mutableListOf<Stretch>()
    var from = within.start
    for (stretch in busy.sortedBy { it.start }) {
        if (stretch.start > from) free += Stretch(from, minOf(stretch.start, within.end))
        from = maxOf(from, stretch.end)
    }
    if (from < within.end) free += Stretch(from, within.end)
    return free.filter { it.minutes >= atLeast }
}

/** The hours in which tasks are put. Today begins now, and late in the evening the night has to do. */
fun workingHours(now: LocalTime?): Stretch {
    val from = maxOf(DAY_START, now?.toMinuteOfDay()?.roundedUp() ?: 0)
    return Stretch(from, if (from + 60 <= DAY_END) DAY_END else MINUTES_PER_DAY)
}

/**
 * Finds a time for each of [tasks] beside [busy], the important ones first, with a pause after each.
 * What finds no place that way is tried again without pauses. Those that still do not fit are missing from the result.
 */
fun fitIn(tasks: List<Task>, busy: List<Stretch>, within: Stretch): Map<Long, Int> {
    val sorted = tasks.sortedWith(compareByDescending<Task> { it.isPinned }.thenByDescending { it.priority })
    val placed = mutableMapOf<Long, Stretch>()
    for (pause in listOf(PAUSE, 0)) {
        for (task in sorted) {
            if (task.id in placed) continue
            val needed = task.durationMinutes ?: USUAL_MINUTES
            val taken = busy + placed.values.map { Stretch(it.start, it.end + pause) }
            val start = freeStretches(taken, within)
                .firstNotNullOfOrNull { free -> free.start.roundedUp().takeIf { it + needed <= free.end } } ?: continue
            placed[task.id] = Stretch(start, start + needed)
        }
    }
    return placed.mapValues { it.value.start }
}

fun Int.roundedUp(step: Int = STEP_MINUTES): Int = (this + step - 1) / step * step

private const val DAY_START = 9 * 60
private const val DAY_END = 21 * 60
private const val PAUSE = 10
