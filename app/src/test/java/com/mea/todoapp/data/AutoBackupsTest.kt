package com.mea.todoapp.data

import android.app.NotificationManager
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.FakeClock
import com.mea.todoapp.data.backup.AutoBackups
import com.mea.todoapp.data.backup.BackupEvery
import com.mea.todoapp.data.backup.BackupFolders
import com.mea.todoapp.data.backup.BackupManager
import com.mea.todoapp.data.backup.BackupSchedule
import com.mea.todoapp.data.backup.outdated
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.domain.Task
import com.mea.todoapp.inMemoryDatabase
import com.mea.todoapp.reminders.Notifier
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class AutoBackupsTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FakeClock(LocalDate.of(2026, 7, 15).atTime(10, 0))
    private val scope = CoroutineScope(Dispatchers.Default)
    private val folders = FakeFolders()
    private var isScheduled = false
    private lateinit var db: AppDatabase
    private lateinit var manager: BackupManager
    private lateinit var auto: AutoBackups

    private class FakeFolders : BackupFolders {
        val kept = mutableSetOf<String>()
        val files = mutableMapOf<String, String>()
        var isGone = false
        override fun keep(folder: String) { kept += folder }
        override fun release(folder: String) { kept -= folder }
        override suspend fun nameOf(folder: String) = "Yedekler"
        override suspend fun files(folder: String): List<String> = files.keys.toList()
        override suspend fun write(folder: String, file: String, text: String) {
            files[file] = if (isGone) "{" else text
            if (isGone) throw IOException("gone")
        }
        override suspend fun delete(folder: String, file: String) { files -= file }
    }

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        val store = PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") }
        manager = BackupManager(context, db, clock, MascotStore(store), BelongingsStore(store), FavorStore(store))
        auto = AutoBackups(store, manager, folders, object : BackupSchedule { override fun set(isOn: Boolean) { isScheduled = isOn } }, Notifier(context), clock)
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private fun dayPasses(days: Long = 1) {
        clock.now = clock.now.plusDays(days)
    }

    private val warnings get() = shadowOf(context.getSystemService(NotificationManager::class.java)).size()

    @Test
    fun `the first one is made at once and can be read again`() = runBlocking {
        TaskRepository(db, clock, scope).save(Task(title = "Süt al"))
        assertTrue(auto.start("tree"))
        val state = auto.state.first()
        assertTrue(state.isOn && isScheduled)
        assertEquals("Yedekler", state.folderName)
        assertEquals(clock.instant(), state.lastAt)
        assertEquals(setOf("todoapp-auto-2026-07-15-1000.json"), folders.files.keys)
        assertEquals("Süt al", manager.decode(folders.files.values.single()).tasks.single().title)
    }

    @Test
    fun `one a day or one a week`() = runBlocking {
        auto.start("tree")
        auto.run()
        assertEquals(1, folders.files.size)
        dayPasses()
        auto.run()
        assertEquals(2, folders.files.size)
        auto.setEvery(BackupEvery.WEEK)
        dayPasses(6)
        auto.run()
        assertEquals(2, folders.files.size)
        dayPasses()
        auto.run()
        assertEquals(3, folders.files.size)
    }

    @Test
    fun `a folder that is gone is reported once and tried again`() = runBlocking {
        auto.start("tree")
        val last = auto.state.first().lastAt
        folders.isGone = true
        dayPasses()
        assertFalse(auto.run())
        assertTrue(auto.state.first().hasFailed)
        assertEquals(last, auto.state.first().lastAt)
        // Nothing is left of the attempt.
        assertEquals(1, folders.files.size)
        assertFalse(auto.run())
        folders.isGone = false
        assertTrue(auto.run())
        assertFalse(auto.state.first().hasFailed)
        assertEquals(0, warnings)
    }

    @Test
    fun `turning it off keeps the files`() = runBlocking {
        auto.start("tree")
        auto.start("other")
        assertEquals(setOf("other"), folders.kept)
        auto.stop()
        assertEquals(emptySet<String>(), folders.kept)
        assertFalse(isScheduled)
        assertNull(auto.state.first().folder)
        assertEquals(1, folders.files.size)
        dayPasses()
        assertTrue(auto.run())
        assertEquals(1, folders.files.size)
    }

    @Test
    fun `what an earlier installation left is never touched`() = runBlocking {
        val before = (1..9).associate { "todoapp-auto-2026-07-0$it-1000.json" to "eski" } + ("todoapp-auto-2026-07-15-0930.json" to "eski")
        folders.files += before
        auto.start("tree")
        repeat(8) {
            dayPasses()
            auto.run()
        }
        assertEquals(before, folders.files.filterValues { it == "eski" })
        assertEquals((19..23).map { "todoapp-auto-2026-07-$it-1000.json" }.toSet(), folders.files.keys - before.keys)
    }

    @Test
    fun `old files go, but not all of them and never those of others`() {
        fun name(date: String) = "todoapp-auto-$date-0900.json"
        val others = listOf("todoapp-2026-01-01.json", "todoapp-auto-2026-05-01-0900 (1).json", "todoapp-auto-note.json", "resim.jpg")
        val july = (1..15).map { name("2026-07-%02d".format(it)) }
        val older = listOf(name("2026-06-30"), name("2026-06-29"), name("2026-05-31"), name("2026-05-01"), name("2026-04-30"))
        val gone = outdated((others + july + older).shuffled(), since = "2026-04-01-0000")
        // Left: the newest five, and the last ones of June and May.
        assertEquals((july.take(10) + listOf(name("2026-06-29"), name("2026-05-01"), name("2026-04-30"))).toSet(), gone.toSet())
        assertEquals(emptyList<String>(), outdated(july.take(5) + others, since = "2026-04-01-0000"))
        assertEquals(emptyList<String>(), outdated(july, since = "2026-07-11-0900"))
    }
}
