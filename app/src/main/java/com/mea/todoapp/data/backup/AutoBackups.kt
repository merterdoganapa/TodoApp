package com.mea.todoapp.data.backup

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mea.todoapp.reminders.Notifier
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class BackupEvery(val days: Int) { DAY(1), WEEK(7) }

/** Backups that are made without being asked for. */
data class AutoBackup(
    /** Where they go, or null if they are off. */
    val folder: String? = null,
    val folderName: String = "",
    val every: BackupEvery = BackupEvery.DAY,
    val lastAt: Instant? = null,
    /** Whether the last attempt came to nothing. */
    val hasFailed: Boolean = false,
) {
    val isOn: Boolean get() = folder != null
}

/** Folders that the user picked, wherever they are. Everything here throws if a folder is out of reach. */
interface BackupFolders {
    /** Asks for access that outlives the app. */
    fun keep(folder: String)
    fun release(folder: String)
    suspend fun nameOf(folder: String): String
    suspend fun files(folder: String): List<String>

    /** Writes a file, over the one of the same name if there is one. */
    suspend fun write(folder: String, file: String, text: String)
    suspend fun delete(folder: String, file: String)
}

/** Wakes the app once a day to see whether a backup is due. */
interface BackupSchedule {
    fun set(isOn: Boolean)
}

@Singleton
class AutoBackups @Inject constructor(
    private val store: DataStore<Preferences>,
    private val backups: BackupManager,
    private val folders: BackupFolders,
    private val schedule: BackupSchedule,
    private val notifier: Notifier,
    private val clock: Clock,
) {
    private val turn = Mutex()

    val state: Flow<AutoBackup> = store.data.map(::read).distinctUntilChanged()

    /** Turns backups on, or moves them to another [folder], and makes the first one at once. False if that failed. */
    suspend fun start(folder: String): Boolean {
        val before = state.first()
        folders.keep(folder)
        val name = folders.nameOf(folder)
        store.edit { p ->
            p[FOLDER] = folder
            p[FOLDER_NAME] = name
            p[SINCE] = LocalDateTime.now(clock).format(STAMP)
            p[FAILED] = false
            p.remove(LAST)
        }
        if (before.folder != null && before.folder != folder) folders.release(before.folder)
        schedule.set(true)
        return run(isAsked = true)
    }

    /** The files stay where they are. */
    suspend fun stop() {
        val folder = state.first().folder ?: return
        schedule.set(false)
        store.edit { p -> listOf(FOLDER, FOLDER_NAME, SINCE, LAST, FAILED).forEach { p.remove(it) } }
        folders.release(folder)
        notifier.cancelBackupFailed()
    }

    suspend fun setEvery(every: BackupEvery) {
        store.edit { it[EVERY] = every.name }
    }

    /** Backs up now if the user asked for it, otherwise only if it is time to. False if that failed. */
    suspend fun run(isAsked: Boolean = false): Boolean = turn.withLock {
        val now = state.first()
        val folder = now.folder ?: return true
        if (!isAsked && !isDue(now)) return true
        val file = PREFIX + LocalDateTime.now(clock).format(STAMP) + SUFFIX
        val isSaved = attempt { folders.write(folder, file, backups.text()) }
        store.edit { p ->
            p[FAILED] = !isSaved
            if (isSaved) p[LAST] = clock.millis()
        }
        if (isSaved) {
            notifier.cancelBackupFailed()
            // Only now that there is a new one. If this fails there is one file too many, nothing worse.
            attempt { outdated(folders.files(folder), store.data.first()[SINCE].orEmpty()).forEach { folders.delete(folder, it) } }
        } else {
            // Half a backup looks like a whole one.
            attempt { folders.delete(folder, file) }
            if (!isAsked && !now.hasFailed) notifier.showBackupFailed()
        }
        isSaved
    }

    private fun isDue(state: AutoBackup): Boolean {
        val last = state.lastAt?.atZone(clock.zone)?.toLocalDate() ?: return true
        // Not less than a day even if the clock was set back.
        return state.hasFailed || ChronoUnit.DAYS.between(last, LocalDate.now(clock)).let { it >= state.every.days || it < 0 }
    }

    /** The folder may be gone, full, or on a card that was taken out. */
    private suspend fun attempt(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Backup", "Automatic backup failed", e)
        false
    }

    private fun read(p: Preferences) = AutoBackup(
        folder = p[FOLDER],
        folderName = p[FOLDER_NAME].orEmpty(),
        every = BackupEvery.entries.firstOrNull { it.name == p[EVERY] } ?: AutoBackup().every,
        lastAt = p[LAST]?.let(Instant::ofEpochMilli),
        hasFailed = p[FAILED] ?: false,
    )

    private companion object {
        val FOLDER = stringPreferencesKey("backup_folder")
        val FOLDER_NAME = stringPreferencesKey("backup_folder_name")
        /** When backups to this folder began, as in the names of the files. */
        val SINCE = stringPreferencesKey("backup_since")
        val EVERY = stringPreferencesKey("backup_every")
        val LAST = longPreferencesKey("backup_last")
        val FAILED = booleanPreferencesKey("backup_failed")
    }
}

private const val PREFIX = "todoapp-auto-"
private const val SUFFIX = ".json"

/** With the time, so that a new installation never writes over what an earlier one left. Sorts by itself. */
private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")
private const val RECENT = 5
private const val MONTHS = 3

/**
 * The files among [names] that are no longer needed: all but the newest few and the last ones of some months,
 * for mistakes that are noticed late. Leaves alone whatever is older than [since] or was not made by the app.
 * That may be all that is left of an earlier phone.
 */
internal fun outdated(names: Collection<String>, since: String): List<String> {
    val dated = names.mapNotNull { name ->
        if (!name.startsWith(PREFIX) || !name.endsWith(SUFFIX)) return@mapNotNull null
        val stamp = name.removePrefix(PREFIX).removeSuffix(SUFFIX)
        if (stamp < since) return@mapNotNull null
        runCatching { LocalDateTime.parse(stamp, STAMP) }.getOrNull()?.let { it to name }
    }.sortedByDescending { it.first }
    val monthly = dated.groupBy { YearMonth.from(it.first) }.values.map { it.first() }.take(MONTHS)
    return (dated - dated.take(RECENT).toSet() - monthly.toSet()).map { it.second }
}
