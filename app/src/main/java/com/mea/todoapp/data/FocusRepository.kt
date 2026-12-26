package com.mea.todoapp.data

import com.mea.todoapp.data.db.FocusDao
import com.mea.todoapp.data.db.FocusSessionEntity
import com.mea.todoapp.data.db.TaskDao
import com.mea.todoapp.data.db.toDomain
import com.mea.todoapp.domain.FocusSession
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class FocusRepository @Inject constructor(
    private val dao: FocusDao,
    private val taskDao: TaskDao,
) {
    fun sessionsSince(since: Instant): Flow<List<FocusSession>> =
        dao.observeSince(since.toEpochMilli()).map { rows -> rows.map { it.toDomain() } }

    suspend fun record(taskId: Long?, startedAt: Instant, minutes: Int) {
        val task = taskId?.let { taskDao.get(it) }
        dao.insert(FocusSessionEntity(0, task?.id, task?.title, startedAt.toEpochMilli(), minutes))
    }
}
