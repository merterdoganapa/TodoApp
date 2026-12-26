package com.mea.todoapp.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.mea.todoapp.domain.SOMEDAY_DAYS
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Remembers when the day was planned and what was put off for some day. */
@Singleton
class PlanStore @Inject constructor(private val store: DataStore<Preferences>) {
    val plannedOn: Flow<LocalDate?> = store.data.map { p -> p[PLANNED_ON]?.let(LocalDate::ofEpochDay) }.distinctUntilChanged()

    /** The day each undated task was put off on. */
    val someday: Flow<Map<Long, LocalDate>> = store.data.map { it.someday() }.distinctUntilChanged()

    /** On how many days there was something to plan. */
    val plans: Flow<Int> = store.data.map { it[PLANS] ?: 0 }.distinctUntilChanged()

    /** [decided] tells whether there was anything to decide at all. */
    suspend fun setPlanned(day: LocalDate, decided: Boolean) {
        store.edit { p ->
            p[PLANNED_ON] = day.toEpochDay()
            if (decided && p[LAST_PLAN] != day.toEpochDay()) {
                p[LAST_PLAN] = day.toEpochDay()
                p[PLANS] = (p[PLANS] ?: 0) + 1
            }
        }
    }

    suspend fun putOff(taskId: Long, day: LocalDate) = change(day) { it + (taskId to day) }

    suspend fun bringBack(taskId: Long, day: LocalDate) = change(day) { it - taskId }

    /** Old entries have no effect any more and are dropped on the way. */
    private suspend fun change(today: LocalDate, transform: (Map<Long, LocalDate>) -> Map<Long, LocalDate>) {
        store.edit { p ->
            p[SOMEDAY] = transform(p.someday()).filterValues { it.plusDays(SOMEDAY_DAYS) > today }.map { (id, day) -> "$id=${day.toEpochDay()}" }.toSet()
        }
    }

    private fun Preferences.someday(): Map<Long, LocalDate> = this[SOMEDAY].orEmpty().mapNotNull { entry ->
        val id = entry.substringBefore('=').toLongOrNull()
        val day = entry.substringAfter('=').toLongOrNull()
        if (id != null && day != null) id to LocalDate.ofEpochDay(day) else null
    }.toMap()

    private companion object {
        val PLANNED_ON = longPreferencesKey("planned_on")
        val LAST_PLAN = longPreferencesKey("last_plan")
        val PLANS = intPreferencesKey("plans")
        val SOMEDAY = stringSetPreferencesKey("someday")
    }
}
