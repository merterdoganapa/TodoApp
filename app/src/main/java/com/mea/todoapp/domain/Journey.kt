package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.ZoneId

/** Where the mascot passes by, in meters from home. It sends a postcard from each. Names are stored, so they must not change. */
enum class Stop(val meters: Int) {
    GATE(100),
    BUS_STOP(400),
    PARK(1_000),
    POND(2_000),
    COAST(4_000),
    BRIDGE(7_000),
    BALLOONS(12_000),
    MOUNTAIN(20_000),
    CAMP(32_000),
    ISLAND(48_000),
}

/** The mascot's walk. It moves for as long as the user is focused, at the top speed of a sloth. */
data class Journey(val minutes: Int) {
    val meters: Int = minutes * SPEED

    /** In the order in which it came by. */
    val reached: List<Stop> = Stop.entries.filter { meters >= it.meters }
    val next: Stop? = Stop.entries.getOrNull(reached.size)

    /** How much of the way from the last stop to the next is done, from 0 to 1. */
    val leg: Float
        get() {
            val from = reached.lastOrNull()?.meters ?: 0
            return next?.let { (meters - from).toFloat() / (it.meters - from) } ?: 0f
        }

    /** Minutes of focus until the next stop. */
    val minutesLeft: Int get() = next?.let { (it.meters - meters + SPEED - 1) / SPEED } ?: 0

    companion object {
        /** Meters a minute. */
        const val SPEED = 4
    }
}

/** The day on which each stop was reached. */
fun arrivals(sessions: List<FocusSession>, zone: ZoneId): Map<Stop, LocalDate> = buildMap {
    var minutes = 0
    sessions.sortedBy { it.startedAt }.forEach { session ->
        minutes += session.minutes
        Journey(minutes).reached.filter { it !in this }.forEach { put(it, session.startedAt.atZone(zone).toLocalDate()) }
    }
}
