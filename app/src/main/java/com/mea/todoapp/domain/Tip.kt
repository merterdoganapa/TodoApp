package com.mea.todoapp.domain

/** Things worth knowing about the app, in the order in which they are told. Names are stored, so they must not change. */
enum class Tip { TYPE_DATES, SWIPE, PLAN, FLOW, EVENTS, ROOM, DAY_OFF, HABITS, FOCUS, WIDGET, SELECT_MANY, ACHIEVEMENTS, DIGEST, STATS, BACKUP }

/** What someone already uses, and so need not be told about. */
data class Usage(
    val openTasks: Int = 0,
    /** Tasks that are late or have no day. */
    val toPlan: Int = 0,
    val hasPlanned: Boolean = false,
    /** Tasks for today that have no time. */
    val untimedToday: Int = 0,
    val streak: Int = 0,
    val hasRested: Boolean = false,
    /** Whether the mascot has leaves to spend and never did. */
    val hasUnspentLeaves: Boolean = false,
    val completed: Int = 0,
    val hasHabits: Boolean = false,
    val hasFocused: Boolean = false,
    val hasWidget: Boolean = false,
    val hasDigest: Boolean = false,
    /** Whether the phone's calendar is shown or was turned down. */
    val hasDecidedOnEvents: Boolean = false,
    val hasAutoBackup: Boolean = false,
)

/** The next tip that is new and makes sense by now. */
fun nextTip(told: Set<Tip>, usage: Usage): Tip? = Tip.entries.firstOrNull { tip ->
    tip !in told && when (tip) {
        Tip.TYPE_DATES -> true
        Tip.SWIPE -> usage.openTasks > 0
        Tip.PLAN -> usage.toPlan >= 3 && !usage.hasPlanned
        Tip.FLOW -> usage.untimedToday >= 3
        Tip.EVENTS -> usage.openTasks > 0 && !usage.hasDecidedOnEvents
        Tip.DAY_OFF -> usage.streak >= 4 && !usage.hasRested
        Tip.ROOM -> usage.hasUnspentLeaves
        Tip.HABITS -> !usage.hasHabits
        Tip.FOCUS -> !usage.hasFocused
        Tip.WIDGET -> !usage.hasWidget
        Tip.SELECT_MANY -> usage.openTasks >= 5
        Tip.ACHIEVEMENTS -> usage.completed > 0
        Tip.DIGEST -> !usage.hasDigest
        Tip.STATS -> usage.completed >= 5
        Tip.BACKUP -> usage.completed >= 20 && !usage.hasAutoBackup
    }
}

/** How much the mascot talks without being asked. */
enum class Chatter(val pauseMinutes: Int?) { NEVER(null), SOMETIMES(5), OFTEN(1) }
