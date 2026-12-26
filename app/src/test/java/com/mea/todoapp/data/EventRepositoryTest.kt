package com.mea.todoapp.data

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.FakeClock
import com.mea.todoapp.data.settings.SettingsRepository
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class EventRepositoryTest {
    @get:Rule val folder = TemporaryFolder()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val clock = FakeClock(LocalDateTime.of(2026, 7, 15, 9, 0))
    private val today = LocalDate.of(2026, 7, 15)
    private lateinit var settings: SettingsRepository
    private lateinit var events: EventRepository

    @Before
    fun setUp() {
        settings = SettingsRepository(PreferenceDataStoreFactory.create { File(folder.root, "settings.preferences_pb") })
        events = EventRepository(app, settings, clock)
        FakeCalendar.isBroken = false
        Robolectric.setupContentProvider(FakeCalendar::class.java, CalendarContract.AUTHORITY)
    }

    private fun allow() = shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)

    @Test
    fun `nothing is read unless it is wanted and allowed`() = runBlocking {
        allow()
        assertTrue(events.events(today, today).first().isEmpty())
        shadowOf(app).denyPermissions(Manifest.permission.READ_CALENDAR)
        events.connect()
        assertTrue(events.events(today, today).first().isEmpty())
        assertTrue(events.calendars().isEmpty())
    }

    @Test
    fun `whole days stay on their day whatever the time zone`() = runBlocking {
        allow()
        events.connect()
        val (holiday, meeting) = events.events(today, today).first().sortedByDescending { it.isAllDay }
        assertEquals(today.atStartOfDay(), holiday.start)
        assertEquals(today.plusDays(1).atStartOfDay(), holiday.end)
        assertEquals(LocalDateTime.of(2026, 7, 15, 10, 0), meeting.start)
        assertEquals("Meeting", meeting.title)
    }

    @Test
    fun `hidden calendars stay hidden`() = runBlocking {
        allow()
        events.connect()
        settings.update { it.copy(hiddenCalendars = setOf(2)) }
        assertEquals(listOf("Holiday"), events.events(today, today).first().map { it.title })
    }

    @Test
    fun `a broken calendar app does no harm`() = runBlocking {
        allow()
        events.connect()
        FakeCalendar.isBroken = true
        assertTrue(events.events(today, today).first().isEmpty())
    }
}

/** A holiday in calendar 1 and a meeting at ten in calendar 2. */
class FakeCalendar : ContentProvider() {
    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): MatrixCursor {
        check(!isBroken)
        val day = LocalDate.of(2026, 7, 15)
        val rows = listOf(
            mapOf(
                Instances.EVENT_ID to 1L, Instances.TITLE to "Holiday", Instances.ALL_DAY to 1, Instances.CALENDAR_ID to 1L,
                Instances.BEGIN to day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
                Instances.END to day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            ),
            mapOf(
                Instances.EVENT_ID to 2L, Instances.TITLE to " Meeting ", Instances.ALL_DAY to 0, Instances.CALENDAR_ID to 2L,
                Instances.BEGIN to day.atTime(10, 0).toInstant(ZoneOffset.ofHours(3)).toEpochMilli(),
                Instances.END to day.atTime(11, 0).toInstant(ZoneOffset.ofHours(3)).toEpochMilli(),
            ),
        )
        return MatrixCursor(projection!!).apply { rows.forEach { row -> addRow(projection.map { row[it] }) } }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        var isBroken = false
    }
}
