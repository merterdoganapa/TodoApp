package com.mea.todoapp.ui.mascot

import androidx.annotation.ArrayRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.mea.todoapp.R
import com.mea.todoapp.domain.Tip
import java.time.DayOfWeek
import java.time.LocalDateTime
import kotlin.random.Random

/** What a button in the speech bubble does. */
enum class MascotAction(@param:StringRes val label: Int) {
    NEXT(R.string.mascot_nice_to_meet_you),
    CLOSE(R.string.mascot_deal),
    MOVE_OVERDUE(R.string.move_to_today),
    OPEN_PLAN(R.string.plan_day),
    OPEN_FLOW(R.string.flow),
    OPEN_ROOM(R.string.mascot_visit),
    ADD_TASK(R.string.mascot_try),
    ADD_WIDGET(R.string.mascot_add_widget),
    OPEN_HABITS(R.string.habits),
    OPEN_FOCUS(R.string.focus),
    OPEN_ACHIEVEMENTS(R.string.achievements),
    OPEN_STATS(R.string.stats),
    OPEN_STORY(R.string.story_open),
    OPEN_JOURNEY(R.string.card_read),
    OPEN_SETTINGS(R.string.settings),
}

sealed interface Words {
    class Line(@param:StringRes val text: Int) : Words
    /** One of several, so that the same occasion does not always sound the same. */
    class Any(@param:ArrayRes val texts: Int, val pick: Int = Random.nextInt(Int.MAX_VALUE)) : Words
    class Count(@param:PluralsRes val text: Int, val count: Int) : Words
    /** A line with a name in it. */
    class Naming(@param:StringRes val text: Int, @param:StringRes val name: Int) : Words
}

@Composable
fun Words.text(): String = when (this) {
    is Words.Line -> stringResource(text)
    is Words.Any -> stringArrayResource(texts).let { it[pick % it.size] }
    is Words.Count -> pluralStringResource(text, count, count)
    is Words.Naming -> stringResource(text, stringResource(name))
}

/** [stays] keeps the bubble open until it is tapped. */
class Speech(val mood: Mood, val words: Words, val action: MascotAction? = null, val stays: Boolean = false)

internal fun speechFor(tip: Tip): Speech {
    fun tip(text: Int, action: MascotAction? = null, mood: Mood = Mood.HANG_WAVE) = Speech(mood, Words.Line(text), action)
    return when (tip) {
        Tip.TYPE_DATES -> tip(R.string.tip_type_dates, MascotAction.ADD_TASK)
        Tip.SWIPE -> tip(R.string.tip_swipe)
        Tip.PLAN -> tip(R.string.tip_plan, MascotAction.OPEN_PLAN)
        Tip.FLOW -> tip(R.string.tip_flow, MascotAction.OPEN_FLOW, Mood.HANG_COOL)
        Tip.EVENTS -> tip(R.string.tip_events, MascotAction.OPEN_SETTINGS, Mood.HANG_NAP)
        Tip.DAY_OFF -> tip(R.string.tip_day_off, MascotAction.OPEN_ROOM, Mood.HANG_NAP)
        Tip.ROOM -> tip(R.string.tip_room, MascotAction.OPEN_ROOM, Mood.HANG_COOL)
        Tip.HABITS -> tip(R.string.tip_habits, MascotAction.OPEN_HABITS)
        Tip.FOCUS -> tip(R.string.tip_focus, MascotAction.OPEN_FOCUS, Mood.HANG_NAP)
        Tip.WIDGET -> tip(R.string.tip_widget, MascotAction.ADD_WIDGET)
        Tip.SELECT_MANY -> tip(R.string.tip_select_many)
        Tip.ACHIEVEMENTS -> tip(R.string.tip_achievements, MascotAction.OPEN_ACHIEVEMENTS, Mood.HANG_COOL)
        Tip.DIGEST -> tip(R.string.tip_digest, MascotAction.OPEN_SETTINGS, Mood.HANG_NAP)
        Tip.STATS -> tip(R.string.tip_stats, MascotAction.OPEN_STATS)
        Tip.BACKUP -> tip(R.string.tip_backup, MascotAction.OPEN_SETTINGS)
    }
}

internal fun greeting(now: LocalDateTime): Speech {
    val weekend = now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY
    return when (now.hour) {
        in 5..10 -> Speech(Mood.HANG_NAP, Words.Any(R.array.mascot_morning))
        in 11..16 -> Speech(Mood.HANG_WAVE, Words.Any(if (weekend) R.array.mascot_weekend else R.array.mascot_noon))
        in 17..21 -> Speech(Mood.HANG_WAVE, Words.Any(R.array.mascot_evening))
        else -> Speech(Mood.HANG_NAP, Words.Any(R.array.mascot_night))
    }
}
