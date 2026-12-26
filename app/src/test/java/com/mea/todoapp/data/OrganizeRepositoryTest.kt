package com.mea.todoapp.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.FakeClock
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.Subtask
import com.mea.todoapp.domain.Task
import com.mea.todoapp.inMemoryDatabase
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Sections of lists, and templates made from them. */
@RunWith(AndroidJUnit4::class)
class OrganizeRepositoryTest {
    private val today = LocalDate.of(2026, 7, 15)
    private val clock = FakeClock(today.atTime(10, 0))
    private val scope = CoroutineScope(Dispatchers.Default)
    private lateinit var db: AppDatabase
    private lateinit var tasks: TaskRepository
    private lateinit var organize: OrganizeRepository
    private lateinit var templates: TemplateRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        tasks = TaskRepository(db, clock, scope)
        organize = OrganizeRepository(db, clock)
        templates = TemplateRepository(db, tasks, organize)
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private suspend fun names(listId: Long) = organize.sectionsOf(listId).map { it.name }

    private suspend fun titles(section: ListSection) = tasks.openTasksNow().filter { it.sectionId == section.id }.map { it.title }

    @Test
    fun `sections keep the order they are given`() = runBlocking {
        val list = organize.resolveList("İş")
        val (first, second, third) = listOf("A", " B ", "C").map { organize.addSection(list.id, it) }
        assertEquals(listOf("A", "B", "C"), names(list.id))
        organize.moveSection(third, -1)
        assertEquals(listOf("A", "C", "B"), names(list.id))
        organize.moveSection(first, -1)
        organize.moveSection(second, 5)
        assertEquals(listOf("A", "C", "B"), names(list.id))
    }

    @Test
    fun `a card goes where it is put`() = runBlocking {
        val list = organize.resolveList("İş")
        val todo = organize.addSection(list.id, "Yapılacak")
        val doing = organize.addSection(list.id, "Yapılıyor")
        val (a, b, c) = listOf("a", "b", "c").map { tasks.save(Task(title = it, list = list, sectionId = todo.id)) }
        assertEquals(listOf("c", "b", "a"), titles(todo))
        tasks.place(a, doing.id, listOf(a))
        tasks.place(c, doing.id, listOf(a, c))
        assertEquals(listOf("a", "c"), titles(doing))
        assertEquals(listOf("b"), titles(todo))
        tasks.place(c, todo.id, listOf(b, c))
        assertEquals(listOf("b", "c"), titles(todo))
    }

    @Test
    fun `tasks stay when their section goes`() = runBlocking {
        val list = organize.resolveList("İş")
        val section = organize.addSection(list.id, "Yapılacak")
        val id = tasks.save(Task(title = "a", list = list, sectionId = section.id))
        organize.deleteSection(section.id)
        assertEquals("İş", tasks.task(id)!!.list!!.name)
        assertTrue(organize.sections.first().isEmpty())
    }

    @Test
    fun `a section does not follow a task to another list`() = runBlocking {
        val work = organize.resolveList("İş")
        val home = organize.resolveList("Ev")
        val section = organize.addSection(work.id, "Yapılacak")
        val id = tasks.save(Task(title = "a", list = work, sectionId = section.id))
        tasks.moveToList(listOf(id), work.id)
        assertEquals(section.id, tasks.task(id)!!.sectionId)
        tasks.moveToList(listOf(id), home.id)
        assertNull(tasks.task(id)!!.sectionId)
        assertNull(tasks.task(tasks.save(Task(title = "b", sectionId = section.id)))!!.sectionId)
    }

    @Test
    fun `a list comes back from its template on other days`() = runBlocking {
        val list = organize.resolveList("Tatil")
        val bag = organize.addSection(list.id, "Çanta")
        organize.addSection(list.id, "Boş")
        val packed = tasks.save(Task(title = "Şarj aleti", list = list, sectionId = bag.id))
        tasks.save(
            Task(
                title = "Kapıyı kilitle", list = list, dueDate = today.plusDays(2), dueTime = LocalTime.of(9, 0), durationMinutes = 5, reminders = listOf(10),
                subtasks = listOf(Subtask(title = "Pencere", isDone = true)), tags = tasks.resolveTags(listOf("yol")),
            ),
        )
        tasks.save(Task(title = "Bilet al", list = list, dueDate = today))
        tasks.complete(packed)

        templates.saveList(list, "Yolculuk", withCompleted = false)
        assertEquals(2, templates.templates.first().single().tasks.size)
        templates.delete(templates.templates.first().single().id)
        templates.saveList(list, "Yolculuk", withCompleted = true)
        val template = templates.templates.first().single()

        val used = templates.use(template, template.tasks, null, isNewList = true, start = today.plusDays(10))
        assertEquals(listOf("Çanta", "Boş"), names(used.listId!!))
        val made = tasks.openTasksNow().filter { it.list?.id == used.listId }
        assertEquals(template.tasks.map { it.title }, made.map { it.title })
        val lock = made.single { it.title == "Kapıyı kilitle" }
        assertEquals(today.plusDays(12), lock.dueDate)
        assertEquals(LocalTime.of(9, 0), lock.dueTime)
        assertEquals(listOf(10), lock.reminders)
        assertEquals(listOf("yol"), lock.tags.map { it.name })
        assertEquals(listOf(false), lock.subtasks.map { it.isDone })
        assertEquals("Çanta", organize.sectionsOf(used.listId).single { section -> section.id == made.single { it.title == "Şarj aleti" }.sectionId }.name)

        templates.takeBack(used)
        assertEquals(1, organize.lists.first().size)
        assertEquals(2, tasks.openTasksNow().size)
    }

    @Test
    fun `a template can go on a list that is there already`() = runBlocking {
        val list = organize.resolveList("Ev")
        organize.addSection(list.id, "mutfak")
        val template = com.mea.todoapp.domain.parseTemplate(listOf("Temizlik", "#Mutfak", "Tezgâhı sil|10|0", "#Banyo", "Aynayı sil", "#Salon", "Süpür|20|1"), "🧹", 1)
        assertEquals(30, template.minutes)
        val used = templates.use(template, template.tasks.take(2), list, isNewList = false, start = null)
        assertEquals(listOf("mutfak", "Banyo"), names(list.id))
        assertTrue(tasks.openTasksNow().all { it.dueDate == null })
        templates.takeBack(used)
        assertEquals(listOf("mutfak"), names(list.id))
        assertEquals("Ev", organize.lists.first().single().name)

        templates.use(template, template.tasks, null, isNewList = false, start = today)
        assertTrue(tasks.openTasksNow().all { it.list == null && it.sectionId == null })
    }
}
