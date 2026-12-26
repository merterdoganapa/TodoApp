package com.mea.todoapp.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.FakeClock
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.domain.Favor
import com.mea.todoapp.domain.Task
import com.mea.todoapp.inMemoryDatabase
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavorRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val today = LocalDate.of(2026, 7, 15)
    private val clock = FakeClock(today.atTime(10, 0))
    private val scope = CoroutineScope(Dispatchers.Default)
    private val preferences by lazy { PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") } }
    private val store by lazy { FavorStore(preferences) }
    private lateinit var db: AppDatabase
    private lateinit var tasks: TaskRepository
    private lateinit var focus: FocusRepository
    private lateinit var favors: FavorRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        tasks = TaskRepository(db, clock, scope)
        focus = FocusRepository(db.focusDao(), db.taskDao())
        favors = FavorRepository(store, tasks, HabitRepository(db), focus, PlanStore(preferences), BelongingsStore(preferences), clock)
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    @Test
    fun `a favor is rewarded once, and the last one says so`() = runBlocking {
        store.ask(today, listOf(Favor.FINISH_3, Favor.FOCUS))
        val news = Channel<Pair<Set<Favor>, Boolean>>(Channel.UNLIMITED)
        val following = scope.launch { favors.follow(today) { new, isAll -> news.send(new to isAll) } }

        repeat(2) { tasks.setCompleted(tasks.save(Task(title = "$it", dueDate = today)), true) }
        withTimeout(5_000) { favors.favors(today).first { all -> all.any { it.reached == 2 } } }
        val last = tasks.save(Task(title = "last", dueDate = today))
        tasks.setCompleted(last, true)
        assertEquals(setOf(Favor.FINISH_3) to false, withTimeout(5_000) { news.receive() })

        // Taking it back changes nothing about the favor.
        tasks.setCompleted(last, false)
        tasks.setCompleted(last, true)
        focus.record(null, clock.instant(), 25)
        assertEquals(setOf(Favor.FOCUS) to true, withTimeout(5_000) { news.receive() })
        assertTrue(news.tryReceive().isFailure)
        assertEquals(FavorCount(favors = 2, fullDays = 1), store.count.first())
        assertTrue(favors.favors(today).first().all { it.isDone })
        following.cancel()
    }

    @Test
    fun `favors are chosen once a day`() = runBlocking {
        val following = scope.launch { favors.follow(today) { _, _ -> } }
        val asked = withTimeout(5_000) { favors.favors(today).first { it.isNotEmpty() } }
        assertEquals(listOf(Favor.FOCUS), asked.map { it.favor })
        following.cancel()

        store.ask(today, listOf(Favor.PLAN))
        assertEquals(setOf(Favor.FOCUS), store.latest.first()!!.asked)
        store.ask(today.plusDays(1), listOf(Favor.PLAN))
        assertEquals(emptyList<FavorState>(), favors.favors(today).first())
        assertEquals(listOf(Favor.PLAN), favors.favors(today.plusDays(1)).first().map { it.favor })
    }
}
