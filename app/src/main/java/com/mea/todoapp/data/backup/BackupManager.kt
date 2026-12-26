package com.mea.todoapp.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.FavorCount
import com.mea.todoapp.data.FavorStore
import com.mea.todoapp.data.MascotStore
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.db.FilterEntity
import com.mea.todoapp.data.db.FocusSessionEntity
import com.mea.todoapp.data.db.HabitEntity
import com.mea.todoapp.data.db.HabitLogEntity
import com.mea.todoapp.data.db.ListEntity
import com.mea.todoapp.data.db.ReminderEntity
import com.mea.todoapp.data.db.SectionEntity
import com.mea.todoapp.data.db.SubtaskEntity
import com.mea.todoapp.data.db.TagEntity
import com.mea.todoapp.data.db.TaskEntity
import com.mea.todoapp.data.db.TaskTagEntity
import com.mea.todoapp.data.db.TemplateEntity
import com.mea.todoapp.data.toDecor
import com.mea.todoapp.data.toOutfits
import com.mea.todoapp.data.toStops
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.Belongings
import com.mea.todoapp.domain.Rank
import com.mea.todoapp.domain.minuteOfDay
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Backup(
    val version: Int,
    val createdAt: Long,
    val lists: List<ListEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val subtasks: List<SubtaskEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val taskTags: List<TaskTagEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val filters: List<FilterEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    // Missing in older files.
    val sections: List<SectionEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val mascot: MascotBackup? = null,
) {
    companion object {
        const val VERSION = 1
    }
}

/** What was reached and bought. All of it goes by name, so that a file can be read by other versions. */
@Serializable
data class MascotBackup(
    val achievements: Map<String, Long> = emptyMap(),
    val pokes: Int = 0,
    val earned: Int = 0,
    val spent: Int = 0,
    val fed: Int = 0,
    val bought: List<String> = emptyList(),
    val worn: List<String> = emptyList(),
    val furniture: List<String> = emptyList(),
    val shown: List<String> = emptyList(),
    val permits: Int = 1,
    val rests: List<Long> = emptyList(),
    val favors: Int = 0,
    val favorDays: Int = 0,
    val postcards: List<String> = emptyList(),
)

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val clock: Clock,
    private val mascot: MascotStore,
    private val belongings: BelongingsStore,
    private val favors: FavorStore,
) {
    private val dao = db.backupDao()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    /** Everything, as it is written to a file. */
    suspend fun text(): String = json.encodeToString(Backup.serializer(), snapshot())

    suspend fun export(uri: Uri) = write(uri, text())

    suspend fun exportCsv(uri: Uri) = write(uri, toCsv(snapshot()))

    /** Reads and checks a file without touching the current data. */
    suspend fun read(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IOException("Cannot open $uri")
        decode(text)
    }

    internal fun decode(text: String): Backup {
        val backup = json.decodeFromString(Backup.serializer(), text)
        require(backup.version <= Backup.VERSION) { "Backup was made by a newer version" }
        return backup
    }

    internal suspend fun snapshot(): Backup = tables().copy(mascot = mascotNow())

    private suspend fun mascotNow(): MascotBackup {
        val owned = belongings.belongings.first()
        val done = favors.count.first()
        return MascotBackup(
            achievements = mascot.unlocked.first().map { (achievement, day) -> achievement.name to day.toEpochDay() }.toMap(),
            pokes = mascot.memory.first().pokes,
            earned = owned.earned,
            spent = owned.spent,
            fed = owned.fed,
            bought = owned.bought.map { it.name },
            worn = owned.worn.map { it.name },
            furniture = owned.furniture.map { it.name },
            shown = owned.shown.map { it.name },
            permits = owned.permits,
            rests = owned.rests.map { it.toEpochDay() },
            favors = done.favors,
            favorDays = done.fullDays,
            postcards = mascot.opened.first().map { it.name },
        )
    }

    private suspend fun tables(): Backup = db.withTransaction {
        Backup(
            version = Backup.VERSION,
            createdAt = clock.millis(),
            lists = dao.lists(),
            sections = dao.sections(),
            templates = dao.templates(),
            tasks = dao.tasks(),
            subtasks = dao.subtasks(),
            tags = dao.tags(),
            taskTags = dao.taskTags(),
            reminders = dao.reminders(),
            filters = dao.filters(),
            habits = dao.habits(),
            habitLogs = dao.habitLogs(),
            focusSessions = dao.focusSessions(),
        )
    }

    /** Replaces everything. */
    suspend fun restore(backup: Backup) {
        restoreTables(backup)
        val saved = backup.mascot ?: return
        val unlocked = saved.achievements.mapNotNull { (name, day) ->
            Achievement.entries.firstOrNull { it.name == name }?.let { it to LocalDate.ofEpochDay(day) }
        }.toMap()
        mascot.restore(unlocked, saved.pokes, saved.postcards.toStops())
        // The rank comes back without a second party for it.
        belongings.restore(
            Belongings(
                earned = saved.earned,
                spent = saved.spent,
                fed = saved.fed,
                bought = saved.bought.toOutfits(),
                worn = saved.worn.toOutfits(),
                furniture = saved.furniture.toDecor(),
                shown = saved.shown.toDecor(),
                permits = saved.permits,
                rests = saved.rests.map(LocalDate::ofEpochDay).toSet(),
                announced = Rank.of(saved.earned),
            ),
        )
        favors.restore(FavorCount(saved.favors, saved.favorDays))
    }

    /** Runs in one transaction, so a bad file leaves the current data in place. */
    private suspend fun restoreTables(backup: Backup) = db.withTransaction {
        dao.clearFocusSessions()
        dao.clearTasks()
        dao.clearLists()
        dao.clearTemplates()
        dao.clearTags()
        dao.clearFilters()
        dao.clearHabits()

        dao.insertLists(backup.lists)
        dao.insertSections(backup.sections)
        dao.insertTemplates(backup.templates)
        dao.insertTasks(backup.tasks)
        dao.insertSubtasks(backup.subtasks)
        dao.insertTags(backup.tags)
        dao.insertTaskTags(backup.taskTags)
        dao.insertReminders(backup.reminders)
        dao.insertFilters(backup.filters)
        dao.insertHabits(backup.habits)
        dao.insertHabitLogs(backup.habitLogs)
        dao.insertFocusSessions(backup.focusSessions)
    }

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        // "wt" truncates: without it, overwriting a longer file leaves its tail behind.
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
        stream.bufferedWriter().use { it.write(text) }
    }

    internal fun toCsv(backup: Backup): String {
        val lists = backup.lists.associate { it.id to it.name }
        val sections = backup.sections.associate { it.id to it.name }
        val tags = backup.tags.associate { it.id to it.name }
        val tagsByTask = backup.taskTags.groupBy({ it.taskId }) { tags[it.tagId] }
        val header = "title,notes,list,priority,due_date,due_time,repeat,tags,completed_at,created_at,section"
        val rows = backup.tasks.filter { it.deletedAt == null }.map { task ->
            listOf(
                task.title,
                task.notes,
                lists[task.listId].orEmpty(),
                task.priority.toString(),
                task.dueDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty(),
                task.dueMinute?.let { minuteOfDay(it).toString() }.orEmpty(),
                task.recurrence.orEmpty(),
                tagsByTask[task.id].orEmpty().filterNotNull().joinToString(" "),
                task.completedAt?.let { Instant.ofEpochMilli(it).toString() }.orEmpty(),
                Instant.ofEpochMilli(task.createdAt).toString(),
                sections[task.sectionId].orEmpty(),
            ).joinToString(",", transform = ::csvCell)
        }
        // The byte order mark makes Excel read Turkish letters correctly.
        return "\uFEFF" + (listOf(header) + rows).joinToString("\r\n") + "\r\n"
    }

    private fun csvCell(value: String): String {
        // A leading =, +, - or @ would run as a formula in spreadsheet apps.
        val safe = if (value.firstOrNull() in FORMULA_STARTS) "'$value" else value
        return if (safe.any { it in "\",\r\n" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private companion object {
        val FORMULA_STARTS = setOf('=', '+', '-', '@')
    }
}
