package com.mea.todoapp.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.Tip
import java.io.File
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MascotStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val today = LocalDate.of(2026, 7, 15)
    private val store by lazy { MascotStore(PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") }) }

    @Test
    fun `an achievement is new only once and keeps its day`() = runBlocking {
        assertEquals(listOf(Achievement.FIRST_TASK), store.unlock(listOf(Achievement.FIRST_TASK), today))
        val both = listOf(Achievement.FIRST_TASK, Achievement.TASKS_10)
        assertEquals(listOf(Achievement.TASKS_10), store.unlock(both, today.plusDays(2)))
        assertEquals(emptyList<Achievement>(), store.unlock(both, today.plusDays(3)))
        assertEquals(mapOf(Achievement.FIRST_TASK to today, Achievement.TASKS_10 to today.plusDays(2)), store.unlocked.first())
    }

    @Test
    fun `unlocked achievements stay when there is nothing to show for them any more`() = runBlocking {
        store.unlock(listOf(Achievement.FIRST_TASK), today)
        assertEquals(emptyList<Achievement>(), store.unlock(emptyList(), today))
        assertEquals(setOf(Achievement.FIRST_TASK), store.unlocked.first().keys)
    }

    @Test
    fun `the mascot remembers`() = runBlocking {
        assertEquals(MascotMemory(), store.memory.first())
        val memory = MascotMemory(
            introduced = true, lastVisit = Instant.ofEpochMilli(1_000), naggedOn = today, goalOn = today.minusDays(1),
            tips = setOf(Tip.SWIPE, Tip.BACKUP), pokes = 3,
        )
        store.remember { memory }
        assertEquals(memory, store.memory.first())
    }
}
