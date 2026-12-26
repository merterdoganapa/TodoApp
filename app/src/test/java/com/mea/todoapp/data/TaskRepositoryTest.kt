package com.mea.todoapp.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.FakeClock
import com.mea.todoapp.data.backup.BackupManager
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.domain.Frequency
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Recurrence
import com.mea.todoapp.domain.Subtask
import com.mea.todoapp.domain.Task
import com.mea.todoapp.inMemoryDatabase
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskRepositoryTest {
    @get:org.junit.Rule val folder = org.junit.rules.TemporaryFolder()

    private val today = LocalDate.of(2026, 7, 15)
    private val clock = FakeClock(today.atTime(10, 0))
    private val scope = CoroutineScope(Dispatchers.Default)
    private lateinit var db: AppDatabase
    private lateinit var tasks: TaskRepository
    private lateinit var organize: OrganizeRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        tasks = TaskRepository(db, clock, scope)
        organize = OrganizeRepository(db, clock)
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private suspend fun completed() = tasks.completedTasks().first()

    @Test
    fun `a task keeps all its details`() = runBlocking {
        val list = organize.resolveList("İş")
        val tags = tasks.resolveTags(listOf("acil", "ev"))
        val task = Task(
            title = "  Rapor ", notes = "taslak", list = list, priority = Priority.HIGH, dueDate = today,
            dueTime = LocalTime.of(15, 0), recurrence = Recurrence(Frequency.DAILY),
            subtasks = listOf(Subtask(title = "bir"), Subtask(title = " "), Subtask(title = "iki", isDone = true)),
            tags = tags, reminders = listOf(0, 10),
        )
        val saved = tasks.task(tasks.save(task))!!
        assertEquals("Rapor", saved.title)
        assertEquals("İş", saved.list?.name)
        assertEquals(listOf("bir" to false, "iki" to true), saved.subtasks.map { it.title to it.isDone })
        assertEquals(listOf("acil", "ev"), saved.tags.map { it.name })
        assertEquals(listOf(0, 10), saved.reminders)
        assertEquals(task.recurrence, saved.recurrence)
        assertEquals(LocalTime.of(15, 0), saved.dueTime)
    }

    @Test
    fun `without a date there is no time, repeat or reminder`() = runBlocking {
        val id = tasks.save(Task(title = "a", dueTime = LocalTime.NOON, recurrence = Recurrence(Frequency.DAILY), reminders = listOf(0)))
        val saved = tasks.task(id)!!
        assertNull(saved.dueTime)
        assertNull(saved.recurrence)
        assertTrue(saved.reminders.isEmpty())
    }

    @Test
    fun `completing a repeating task creates the next one`() = runBlocking {
        val id = tasks.save(
            Task(
                title = "Su", dueDate = today, recurrence = Recurrence(Frequency.WEEKLY),
                subtasks = listOf(Subtask(title = "x", isDone = true)), reminders = listOf(5), tags = tasks.resolveTags(listOf("ev")),
            ),
        )
        tasks.complete(id)
        val next = tasks.openTasksNow().single()
        assertNotEquals(id, next.id)
        assertEquals(today.plusWeeks(1), next.dueDate)
        assertFalse(next.subtasks.single().isDone)
        assertEquals(listOf(5), next.reminders)
        assertEquals("ev", next.tags.single().name)
        assertEquals(id, completed().single().id)
    }

    @Test
    fun `undoing a repeating completion takes the next one back`() = runBlocking {
        val id = tasks.save(Task(title = "Su", dueDate = today, recurrence = Recurrence(Frequency.DAILY)))
        tasks.complete(id)
        tasks.reopen(id)
        val task = tasks.openTasksNow().single()
        assertEquals(id, task.id)
        assertEquals(today, task.dueDate)
        assertEquals(Recurrence(Frequency.DAILY), task.recurrence)
        assertTrue(completed().isEmpty())
    }

    @Test
    fun `reopening an old occurrence does not start a second series`() = runBlocking {
        val first = tasks.save(Task(title = "Su", dueDate = today, recurrence = Recurrence(Frequency.DAILY)))
        tasks.complete(first)
        tasks.complete(tasks.openTasksNow().single().id)
        tasks.reopen(first)
        tasks.complete(first)
        assertEquals(1, tasks.openTasksNow().size)
    }

    @Test
    fun `completing twice counts once`() = runBlocking {
        val id = tasks.save(Task(title = "Su", dueDate = today, recurrence = Recurrence(Frequency.DAILY)))
        tasks.complete(id)
        tasks.complete(id)
        assertEquals(1, tasks.openTasksNow().size)
    }

    @Test
    fun `trash can be restored and expires`() = runBlocking {
        val id = tasks.save(Task(title = "a"))
        tasks.moveToTrash(listOf(id))
        assertTrue(tasks.openTasksNow().isEmpty())
        tasks.restore(listOf(id))
        assertEquals(1, tasks.openTasksNow().size)

        tasks.moveToTrash(listOf(id))
        clock.now = clock.now.plusDays(29)
        tasks.purgeOldTrash()
        assertEquals(1, tasks.trash.first().size)
        clock.now = clock.now.plusDays(2)
        tasks.purgeOldTrash()
        assertTrue(tasks.trash.first().isEmpty())
    }

    @Test
    fun `order can be changed`() = runBlocking {
        val (a, b, c) = listOf("a", "b", "c").map { tasks.save(Task(title = it)) }
        assertEquals(listOf(c, b, a), tasks.openTasksNow().map { it.id })
        tasks.reorder(listOf(a, c, b))
        assertEquals(listOf(a, c, b), tasks.openTasksNow().map { it.id })
    }

    @Test
    fun `moving the date clears a snooze`() = runBlocking {
        val id = tasks.save(Task(title = "a", dueDate = today, reminders = listOf(0)))
        tasks.snooze(id, clock.instant().plusSeconds(600))
        assertEquals(setOf(id), tasks.snoozes().keys)
        tasks.save(tasks.task(id)!!.copy(title = "b"))
        assertEquals(setOf(id), tasks.snoozes().keys)
        tasks.save(tasks.task(id)!!.copy(dueDate = today.plusDays(1)))
        assertTrue(tasks.snoozes().isEmpty())
    }

    @Test
    fun `tags are matched ignoring case`() = runBlocking {
        val first = tasks.resolveTags(listOf("Ev"))
        assertEquals(first, tasks.resolveTags(listOf("ev", "EV")))
        assertFalse(organize.saveTag(first.single().copy(id = 0, name = "EV")))
    }

    @Test
    fun `deleting a list keeps or trashes its tasks`() = runBlocking {
        val keep = organize.resolveList("Ev")
        val drop = organize.resolveList("İş")
        tasks.save(Task(title = "kalan", list = keep))
        tasks.save(Task(title = "giden", list = drop))
        organize.deleteList(keep.id, deleteTasks = false)
        organize.deleteList(drop.id, deleteTasks = true)
        val open = tasks.openTasksNow().single()
        assertEquals("kalan", open.title)
        assertNull(open.list)
        assertEquals("giden", tasks.trash.first().single().title)
    }

    private val preferences by lazy {
        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create { java.io.File(folder.root, "test.preferences_pb") }
    }

    private fun backupManager() =
        BackupManager(androidx.test.core.app.ApplicationProvider.getApplicationContext(), db, clock, MascotStore(preferences), BelongingsStore(preferences), FavorStore(preferences))

    @Test
    fun `what the mascot has comes back with a backup`() = runBlocking {
        val backups = backupManager()
        val mascot = MascotStore(preferences)
        val belongings = BelongingsStore(preferences)
        mascot.unlock(listOf(com.mea.todoapp.domain.Achievement.FIRST_TASK), today)
        belongings.earn(100)
        belongings.buy(com.mea.todoapp.domain.Outfit.SCARF)
        belongings.buy(com.mea.todoapp.domain.Decor.CUSHION)
        val dressed = belongings.rest(listOf(today.minusDays(1)))
        FavorStore(preferences).restore(FavorCount(favors = 5, fullDays = 1))
        val before = backups.snapshot()

        belongings.restore(com.mea.todoapp.domain.Belongings())
        FavorStore(preferences).restore(FavorCount())
        mascot.restore(emptyMap(), 9, emptySet())
        backups.restore(before)
        assertEquals(before, backups.snapshot())
        assertEquals(dressed.copy(announced = com.mea.todoapp.domain.Rank.NAPPER), belongings.belongings.first())

        // A file from before there was a wardrobe leaves it alone.
        backups.restore(before.copy(mascot = null))
        assertEquals(dressed.worn, belongings.belongings.first().worn)
    }

    @Test
    fun `backup round trip`() = runBlocking {
        val backups = backupManager()
        val list = organize.resolveList("Ev")
        val section = organize.addSection(list.id, "Balkon")
        val templates = TemplateRepository(db, tasks, organize)
        val mascot = MascotStore(preferences)
        mascot.open(com.mea.todoapp.domain.Stop.GATE)
        val id = tasks.save(
            Task(title = "Çiçekleri sula", list = list, sectionId = section.id, dueDate = today, recurrence = Recurrence(Frequency.DAILY), tags = tasks.resolveTags(listOf("ev")), reminders = listOf(0)),
        )
        tasks.complete(id)
        templates.saveList(list, "Bahar", withCompleted = true)
        val before = backups.snapshot()
        val text = kotlinx.serialization.json.Json.encodeToString(com.mea.todoapp.data.backup.Backup.serializer(), before)

        tasks.save(Task(title = "sonradan"))
        templates.delete(before.templates.single().id)
        organize.deleteSection(section.id)
        mascot.restore(emptyMap(), 0, emptySet())
        backups.restore(backups.decode(text))
        assertEquals(before, backups.snapshot())
        assertEquals(section.id, tasks.openTasksNow().single().sectionId)
        assertEquals(listOf("Balkon"), organize.sectionsOf(list.id).map { it.name })
        assertEquals(setOf(com.mea.todoapp.domain.Stop.GATE), mascot.opened.first())
        assertEquals("Çiçekleri sula", tasks.openTasksNow().single().title)
        assertThrows(IllegalArgumentException::class.java) { backups.decode("""{"version":99,"createdAt":0}""") }
        assertThrows(IllegalArgumentException::class.java) { backups.decode("not a backup") }
        Unit
    }

    @Test
    fun `csv is quoted and cannot carry formulas`() = runBlocking {
        val backups = backupManager()
        val list = organize.resolveList("İş")
        val section = organize.addSection(list.id, "Yapılıyor")
        tasks.save(Task(title = "=SUM(A1), \"x\"", notes = "iki\nsatır", list = list, sectionId = section.id))
        val csv = backups.toCsv(backups.snapshot())
        assertTrue(csv.lines().first().endsWith(",section"))
        assertTrue(csv.trimEnd().endsWith(",Yapılıyor"))
        assertTrue(csv.contains("\"'=SUM(A1), \"\"x\"\"\",\"iki\nsatır\","))
    }

    @Test
    fun `putting tasks on the day adds a reminder only where there was no time`() = runBlocking {
        val untimed = tasks.save(Task(title = "Untimed", dueDate = today, durationMinutes = 45))
        val timed = tasks.save(Task(title = "Timed", dueDate = today, dueTime = LocalTime.of(9, 0)))
        tasks.setTimes(mapOf(untimed to 615, timed to 660), reminder = 10)
        assertEquals(LocalTime.of(10, 15), tasks.task(untimed)!!.dueTime)
        assertEquals(listOf(10), tasks.task(untimed)!!.reminders)
        assertEquals(45, tasks.task(untimed)!!.durationMinutes)
        assertEquals(LocalTime.of(11, 0), tasks.task(timed)!!.dueTime)
        assertEquals(emptyList<Int>(), tasks.task(timed)!!.reminders)
    }
}
