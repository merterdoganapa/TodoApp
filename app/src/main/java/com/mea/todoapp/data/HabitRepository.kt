package com.mea.todoapp.data

import androidx.room.withTransaction
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.db.HabitLogEntity
import com.mea.todoapp.data.db.toDomain
import com.mea.todoapp.data.db.toEntity
import com.mea.todoapp.domain.Habit
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class HabitRepository @Inject constructor(private val db: AppDatabase) {
    private val dao = db.habitDao()

    val habits: Flow<List<Habit>> = dao.observe().map { rows -> rows.map { it.toDomain() } }

    suspend fun habitsNow(): List<Habit> = dao.all().map { it.toDomain() }

    suspend fun save(habit: Habit) {
        val order = if (habit.id == 0L) dao.all().size else habit.sortOrder
        dao.upsert(habit.toEntity().copy(sortOrder = order))
    }

    suspend fun delete(id: Long) = dao.delete(id)

    /** One more completion; tapping a finished day starts it over. */
    suspend fun advance(habitId: Long, target: Int, day: LocalDate) = db.withTransaction {
        val epochDay = day.toEpochDay()
        val count = dao.count(habitId, epochDay) ?: 0
        if (count >= target) {
            dao.deleteLog(habitId, epochDay)
        } else {
            dao.upsertLog(HabitLogEntity(habitId, epochDay, count + 1))
        }
    }
}
