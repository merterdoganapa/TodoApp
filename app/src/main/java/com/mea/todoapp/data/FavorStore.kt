package com.mea.todoapp.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.mea.todoapp.domain.DayFacts
import com.mea.todoapp.domain.Favor
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The favors of one day and the ones that were done. */
data class FavorDay(val day: LocalDate, val asked: Set<Favor>, val done: Set<Favor>)

/** How often a favor was done, and on how many days all of them were. */
data class FavorCount(val favors: Int = 0, val fullDays: Int = 0)

@Singleton
class FavorStore @Inject constructor(private val store: DataStore<Preferences>) {
    val latest: Flow<FavorDay?> = store.data.map { it.latest() }.distinctUntilChanged()
    val count: Flow<FavorCount> = store.data.map { FavorCount(it[TOTAL] ?: 0, it[FULL_DAYS] ?: 0) }.distinctUntilChanged()

    /** Asks for [favors] on [day]. What was asked for before on the same day stays. */
    suspend fun ask(day: LocalDate, favors: List<Favor>) {
        store.edit { p ->
            if (p.latest()?.day == day) return@edit
            p[DAY] = day.toEpochDay()
            p[ASKED] = favors.map { it.name }.toSet()
            p[DONE] = emptySet()
        }
    }

    /** Notes which favors [facts] have done by now, and returns the new ones. One that is done stays done. */
    suspend fun settle(day: LocalDate, facts: DayFacts): Set<Favor> {
        var new = emptySet<Favor>()
        store.edit { p ->
            val latest = p.latest()?.takeIf { it.day == day } ?: return@edit
            new = latest.asked.filter { it !in latest.done && it.isReached(facts) }.toSet()
            if (new.isEmpty()) return@edit
            val done = latest.done + new
            p[DONE] = done.map { it.name }.toSet()
            p[TOTAL] = (p[TOTAL] ?: 0) + new.size
            if (done == latest.asked) p[FULL_DAYS] = (p[FULL_DAYS] ?: 0) + 1
        }
        return new
    }

    suspend fun restore(count: FavorCount) {
        store.edit { p ->
            p[TOTAL] = count.favors
            p[FULL_DAYS] = count.fullDays
        }
    }

    private fun Preferences.latest(): FavorDay? = this[DAY]?.let { FavorDay(LocalDate.ofEpochDay(it), favors(ASKED), favors(DONE)) }

    private fun Preferences.favors(key: Preferences.Key<Set<String>>) =
        this[key].orEmpty().mapNotNull { name -> Favor.entries.firstOrNull { it.name == name } }.toSet()

    private companion object {
        val DAY = longPreferencesKey("favors_day")
        val ASKED = stringSetPreferencesKey("favors_asked")
        val DONE = stringSetPreferencesKey("favors_done")
        val TOTAL = intPreferencesKey("favors_total")
        val FULL_DAYS = intPreferencesKey("favors_full_days")
    }
}
