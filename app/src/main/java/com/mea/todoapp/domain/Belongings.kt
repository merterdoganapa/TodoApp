package com.mea.todoapp.domain

import java.time.LocalDate

enum class Slot { HEAD, FACE, NECK }

/** What the mascot can wear, one thing per [slot]. Names are stored, so they must not change. */
enum class Outfit(val slot: Slot, val price: Int) {
    HEADBAND(Slot.HEAD, 0),
    WHISTLE(Slot.NECK, 0),
    FLOWER(Slot.HEAD, 30),
    SCARF(Slot.NECK, 50),
    GLASSES(Slot.FACE, 80),
    BOW_TIE(Slot.NECK, 100),
    CAP(Slot.HEAD, 140),
    BEANIE(Slot.HEAD, 180),
    HEART_GLASSES(Slot.FACE, 220),
    HEADPHONES(Slot.HEAD, 270),
    MEDAL(Slot.NECK, 320),
    MONOCLE(Slot.FACE, 400),
    TOP_HAT(Slot.HEAD, 500),
    CROWN(Slot.HEAD, 800),
    ;

    val isFree: Boolean get() = price == 0
}

/** The mascot's career. It moves up with every leaf that the user earns. */
enum class Rank(val from: Int) {
    TRAINEE(0), NAPPER(60), BRANCH(150), CONSULTANT(300), BREAKS(550), DELAYS(900), VICE(1_400), CHIEF(2_200);

    val next: Rank? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun of(earned: Int): Rank = entries.last { earned >= it.from }
    }
}

/** Everything the mascot has, and what became of the leaves. */
data class Belongings(
    /** All leaves so far, and those that are gone. */
    val earned: Int = 0,
    val spent: Int = 0,
    val fed: Int = 0,
    val fedOn: LocalDate? = null,
    val bought: Set<Outfit> = emptySet(),
    val worn: Set<Outfit> = DEFAULT,
    val furniture: Set<Decor> = emptySet(),
    /** The part of [furniture] that stands around. */
    val shown: Set<Decor> = emptySet(),
    /** Days off that can still be taken without losing the streak. */
    val permits: Int = 1,
    val rests: Set<LocalDate> = emptySet(),
    /** The last rank that was announced. */
    val announced: Rank? = null,
) {
    val leaves: Int get() = (earned - spent).coerceAtLeast(0)
    val rank: Rank get() = Rank.of(earned)

    /** How far it is to the next rank, from 0 to 1. */
    val rankProgress: Float get() = rank.next?.let { (earned - rank.from).toFloat() / (it.from - rank.from) } ?: 1f

    fun owns(outfit: Outfit): Boolean = outfit.isFree || outfit in bought

    companion object {
        val DEFAULT = setOf(Outfit.HEADBAND, Outfit.WHISTLE)
        const val MEAL = 1
        const val PERMIT = 40
        const val MOST_PERMITS = 3
    }
}

/** Puts [outfit] on in place of whatever else is there. */
fun Set<Outfit>.with(outfit: Outfit): Set<Outfit> = filterTo(mutableSetOf()) { it.slot != outfit.slot } + outfit

/** The leaves that are due for everything in [progress] and for so many badges. */
fun leavesFor(progress: Progress, badges: Int): Int =
    progress.completed * Leaves.TASK + progress.habitDays * Leaves.HABIT + progress.focusMinutes / Leaves.FOCUS_MINUTES +
        progress.favors * Leaves.FAVOR + progress.favorDays * Leaves.ALL_FAVORS + badges * Leaves.BADGE

object Leaves {
    const val TASK = 2
    const val HABIT = 1
    const val FAVOR = 4
    /** On top, for a day with every favor done. */
    const val ALL_FAVORS = 8
    const val BADGE = 20
    /** So many minutes of focus are worth one. */
    const val FOCUS_MINUTES = 10
}
