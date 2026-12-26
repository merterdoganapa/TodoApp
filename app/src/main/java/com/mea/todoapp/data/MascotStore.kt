package com.mea.todoapp.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.Stop
import com.mea.todoapp.domain.Tip
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What the mascot remembers between two visits. */
data class MascotMemory(
    val introduced: Boolean = false,
    val lastVisit: Instant? = null,
    /** The day it last brought up overdue tasks. Once a day is enough. */
    val naggedOn: LocalDate? = null,
    /** The last day the daily goal was celebrated on. */
    val goalOn: LocalDate? = null,
    /** The first day of the week in which it last talked about the week before. */
    val reportedOn: LocalDate? = null,
    val tips: Set<Tip> = emptySet(),
    val pokes: Int = 0,
    /** Postcards that it has already talked about. */
    val mailed: Set<Stop> = emptySet(),
)

/** Keeps the mascot's memory and the achievements that were unlocked, next to the settings. */
@Singleton
class MascotStore @Inject constructor(private val store: DataStore<Preferences>) {
    val memory: Flow<MascotMemory> = store.data.map(::read).distinctUntilChanged()

    val unlocked: Flow<Map<Achievement, LocalDate>> = store.data.map { it.unlocked() }.distinctUntilChanged()

    /** Postcards that were read. */
    val opened: Flow<Set<Stop>> = store.data.map { it[OPENED].orEmpty().toStops() }.distinctUntilChanged()

    suspend fun open(stop: Stop) {
        store.edit { it[OPENED] = it[OPENED].orEmpty() + stop.name }
    }

    suspend fun remember(change: (MascotMemory) -> MascotMemory) {
        store.edit { p ->
            val memory = change(read(p))
            p[INTRODUCED] = memory.introduced
            memory.lastVisit?.let { p[LAST_VISIT] = it.toEpochMilli() }
            memory.naggedOn?.let { p[NAGGED_ON] = it.toEpochDay() }
            memory.goalOn?.let { p[GOAL_ON] = it.toEpochDay() }
            memory.reportedOn?.let { p[REPORTED_ON] = it.toEpochDay() }
            p[TIPS] = memory.tips.map { it.name }.toSet()
            p[POKES] = memory.pokes
            p[MAILED] = memory.mailed.map { it.name }.toSet()
        }
    }

    /** Records those that are new and returns them. An achievement is never taken back. */
    suspend fun unlock(reached: Collection<Achievement>, day: LocalDate): List<Achievement> {
        var new = emptyList<Achievement>()
        store.edit { p ->
            val before = p.unlocked()
            new = reached.filter { it !in before }
            if (new.isNotEmpty()) p[UNLOCKED] = p[UNLOCKED].orEmpty() + new.map { entry(it, day) }
        }
        return new
    }

    /** Takes over what a backup holds in place of what is here. */
    suspend fun restore(unlocked: Map<Achievement, LocalDate>, pokes: Int, opened: Set<Stop>) {
        store.edit { p ->
            p[UNLOCKED] = unlocked.map { (achievement, day) -> entry(achievement, day) }.toSet()
            p[POKES] = pokes
            p[OPENED] = opened.map { it.name }.toSet()
        }
    }

    private fun entry(achievement: Achievement, day: LocalDate) = "${achievement.name}$SEPARATOR${day.toEpochDay()}"

    private fun read(p: Preferences) = MascotMemory(
        introduced = p[INTRODUCED] ?: false,
        lastVisit = p[LAST_VISIT]?.let(Instant::ofEpochMilli),
        naggedOn = p[NAGGED_ON]?.let(LocalDate::ofEpochDay),
        goalOn = p[GOAL_ON]?.let(LocalDate::ofEpochDay),
        reportedOn = p[REPORTED_ON]?.let(LocalDate::ofEpochDay),
        tips = p[TIPS].orEmpty().mapNotNull { name -> Tip.entries.firstOrNull { it.name == name } }.toSet(),
        pokes = p[POKES] ?: 0,
        mailed = p[MAILED].orEmpty().toStops(),
    )

    private fun Preferences.unlocked(): Map<Achievement, LocalDate> = this[UNLOCKED].orEmpty().mapNotNull { entry ->
        val achievement = Achievement.entries.firstOrNull { it.name == entry.substringBefore(SEPARATOR) }
        val day = entry.substringAfter(SEPARATOR).toLongOrNull()
        if (achievement != null && day != null) achievement to LocalDate.ofEpochDay(day) else null
    }.toMap()

    private companion object {
        const val SEPARATOR = '='
        val INTRODUCED = booleanPreferencesKey("mascot_introduced")
        val LAST_VISIT = longPreferencesKey("mascot_last_visit")
        val NAGGED_ON = longPreferencesKey("mascot_nagged_on")
        val GOAL_ON = longPreferencesKey("mascot_goal_on")
        val REPORTED_ON = longPreferencesKey("mascot_reported_on")
        val TIPS = stringSetPreferencesKey("mascot_tips")
        val POKES = intPreferencesKey("mascot_pokes")
        val MAILED = stringSetPreferencesKey("postcards_mailed")
        val OPENED = stringSetPreferencesKey("postcards_opened")
        val UNLOCKED = stringSetPreferencesKey("achievements")
    }
}

internal fun Collection<String>.toStops(): Set<Stop> = mapNotNull { name -> Stop.entries.firstOrNull { it.name == name } }.toSet()
