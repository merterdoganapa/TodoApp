package com.mea.todoapp.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Instances
import android.util.Log
import androidx.core.content.ContextCompat
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.Event
import com.mea.todoapp.domain.PhoneCalendar
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withContext

/** Reads the phone's calendar if that is wanted and allowed. Never writes to it. */
@Singleton
class EventRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    private val resolver = context.contentResolver

    /** Changes when access was given, which the system does not announce. */
    private val access = MutableStateFlow(0)

    private val isAllowed: Boolean
        get() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Everything that touches a day from [first] to [last], kept up to date. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun events(first: LocalDate, last: LocalDate): Flow<List<Event>> = combine(settings.settings, access) { settings, access ->
        settings.hiddenCalendars.takeIf { settings.events } to access
    }
        .distinctUntilChanged()
        .flatMapLatest { (hidden, _) ->
            if (hidden == null || !isAllowed) flowOf(emptyList()) else changes().map { read(first, last, hidden) }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    /** Shows the calendar from now on. To be called once it may be read. */
    suspend fun connect() {
        settings.update { it.copy(events = true, offersEvents = false) }
        access.value++
    }

    /** The calendars that are not hidden in the calendar app itself. */
    suspend fun calendars(): List<PhoneCalendar> = withContext(Dispatchers.IO) {
        if (!isAllowed) return@withContext emptyList()
        val columns = arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.CALENDAR_COLOR)
        query(Calendars.CONTENT_URI, columns, "${Calendars.VISIBLE} = 1", Calendars.CALENDAR_DISPLAY_NAME) {
            PhoneCalendar(it.getLong(0), it.getString(1).orEmpty(), it.getString(2).orEmpty(), it.getInt(3))
        }
    }

    /** Now, and whenever a calendar has changed. A sync reports many changes at once, so there is a pause after each. */
    private fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        send(Unit)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.conflate().transform {
        emit(Unit)
        delay(PAUSE_MILLIS)
    }

    private fun read(first: LocalDate, last: LocalDate, hidden: Set<Long>): List<Event> {
        val zone = clock.zone
        // Whole days are stored in UTC, so a day more on each side makes sure that none is missed.
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, first.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            ContentUris.appendId(it, last.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli())
        }.build()
        val columns = arrayOf(
            Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY,
            Instances.DISPLAY_COLOR, Instances.EVENT_LOCATION, Instances.AVAILABILITY, Instances.CALENDAR_ID,
        )
        return query(uri, columns, SHOWN, Instances.BEGIN) {
            if (it.getLong(8) in hidden) return@query null
            val isAllDay = it.getInt(4) == 1
            val at = if (isAllDay) ZoneOffset.UTC else zone
            Event(
                id = it.getLong(0),
                title = it.getString(1).orEmpty().trim(),
                start = it.getLong(2).toLocal(at),
                end = it.getLong(3).toLocal(at),
                isAllDay = isAllDay,
                color = it.getInt(5) or OPAQUE,
                location = it.getString(6).orEmpty().trim(),
                isFree = it.getInt(7) == Instances.AVAILABILITY_FREE,
            )
        }
    }

    private fun Long.toLocal(zone: ZoneId) = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone)

    /** Calendar apps differ, and access can be taken back at any time. Neither may bring this app down. */
    private fun <T : Any> query(uri: Uri, columns: Array<String>, where: String, order: String, read: (Cursor) -> T?): List<T> = try {
        resolver.query(uri, columns, where, null, order)?.use { cursor ->
            buildList { while (cursor.moveToNext()) read(cursor)?.let(::add) }
        }.orEmpty()
    } catch (e: RuntimeException) {
        Log.w("Events", "Cannot read the calendar", e)
        emptyList()
    }

    private companion object {
        const val PAUSE_MILLIS = 500L
        const val OPAQUE = 0xFF shl 24

        /** Neither called off nor turned down. */
        const val SHOWN = "${Instances.VISIBLE} = 1 AND (${Instances.STATUS} IS NULL OR ${Instances.STATUS} != ${Instances.STATUS_CANCELED}) " +
            "AND ${Instances.SELF_ATTENDEE_STATUS} != ${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED}"
    }
}
