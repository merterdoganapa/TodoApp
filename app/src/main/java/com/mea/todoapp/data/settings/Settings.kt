package com.mea.todoapp.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.mea.todoapp.domain.Chatter
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.minuteOfDay
import com.mea.todoapp.domain.toMinuteOfDay
import com.mea.todoapp.sound.Ambience
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class Accent { PINE, OCEAN, PLUM, CORAL, AMBER, GRAPHITE }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val accent: Accent = Accent.PINE,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    /** When reminders of tasks without a time are counted from. */
    val allDayTime: LocalTime = LocalTime.of(9, 0),
    /** Minutes before due, added to new tasks that have a time. Null adds none. */
    val defaultReminder: Int? = 0,
    val digestEnabled: Boolean = false,
    val digestTime: LocalTime = LocalTime.of(8, 30),
    /** Speaks up in the evening of a day that would end a streak. */
    val streakAlert: Boolean = true,
    val dailyGoal: Int = 5,
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val roundsBeforeLongBreak: Int = 4,
    val autoStartNext: Boolean = false,
    val showCompletedToday: Boolean = true,
    val mascot: Boolean = true,
    val chatter: Chatter = Chatter.SOMETIMES,
    val sounds: Boolean = true,
    /** What to listen to while focusing, if anything. */
    val ambience: Ambience? = null,
    /** Shows what is in the phone's calendar. */
    val events: Boolean = false,
    val hiddenCalendars: Set<Long> = emptySet(),
    /** Whether [events] may still be offered. */
    val offersEvents: Boolean = true,
) {
    /** Whether the mascot may add a word to notifications. */
    val mascotSpeaks: Boolean get() = mascot && chatter != Chatter.NEVER
}

/** What the alert scheduler has done so far: alerts up to [shownUntil] are settled, the alarm is set for [next]. */
data class AlertPlan(val shownUntil: Instant?, val next: Instant?)

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {

    val settings: Flow<Settings> = store.data.map(::read).distinctUntilChanged()

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            theme = p.enum(THEME, d.theme),
            dynamicColor = p[DYNAMIC_COLOR] ?: d.dynamicColor,
            accent = p.enum(ACCENT, d.accent),
            weekStart = p.enum(WEEK_START, d.weekStart),
            allDayTime = p[ALL_DAY_TIME]?.let(::minuteOfDay) ?: d.allDayTime,
            defaultReminder = (p[DEFAULT_REMINDER] ?: d.defaultReminder)?.takeIf { it != NO_REMINDER },
            digestEnabled = p[DIGEST_ENABLED] ?: d.digestEnabled,
            digestTime = p[DIGEST_TIME]?.let(::minuteOfDay) ?: d.digestTime,
            streakAlert = p[STREAK_ALERT] ?: d.streakAlert,
            dailyGoal = p[DAILY_GOAL] ?: d.dailyGoal,
            focusMinutes = p[FOCUS] ?: d.focusMinutes,
            shortBreakMinutes = p[SHORT_BREAK] ?: d.shortBreakMinutes,
            longBreakMinutes = p[LONG_BREAK] ?: d.longBreakMinutes,
            roundsBeforeLongBreak = p[ROUNDS] ?: d.roundsBeforeLongBreak,
            autoStartNext = p[AUTO_START] ?: d.autoStartNext,
            showCompletedToday = p[SHOW_COMPLETED] ?: d.showCompletedToday,
            mascot = p[MASCOT] ?: d.mascot,
            chatter = p.enum(CHATTER, d.chatter),
            sounds = p[SOUNDS] ?: d.sounds,
            ambience = p[AMBIENCE]?.let { name -> Ambience.entries.firstOrNull { it.name == name } },
            events = p[EVENTS] ?: d.events,
            hiddenCalendars = p[HIDDEN_CALENDARS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: d.hiddenCalendars,
            offersEvents = p[OFFERS_EVENTS] ?: d.offersEvents,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { p ->
            val s = transform(read(p))
            p[THEME] = s.theme.name
            p[DYNAMIC_COLOR] = s.dynamicColor
            p[ACCENT] = s.accent.name
            p[WEEK_START] = s.weekStart.name
            p[ALL_DAY_TIME] = s.allDayTime.toMinuteOfDay()
            p[DEFAULT_REMINDER] = s.defaultReminder ?: NO_REMINDER
            p[DIGEST_ENABLED] = s.digestEnabled
            p[DIGEST_TIME] = s.digestTime.toMinuteOfDay()
            p[STREAK_ALERT] = s.streakAlert
            p[DAILY_GOAL] = s.dailyGoal
            p[FOCUS] = s.focusMinutes
            p[SHORT_BREAK] = s.shortBreakMinutes
            p[LONG_BREAK] = s.longBreakMinutes
            p[ROUNDS] = s.roundsBeforeLongBreak
            p[AUTO_START] = s.autoStartNext
            p[SHOW_COMPLETED] = s.showCompletedToday
            p[MASCOT] = s.mascot
            p[CHATTER] = s.chatter.name
            p[SOUNDS] = s.sounds
            s.ambience?.let { p[AMBIENCE] = it.name } ?: p.remove(AMBIENCE)
            p[EVENTS] = s.events
            p[HIDDEN_CALENDARS] = s.hiddenCalendars.map { it.toString() }.toSet()
            p[OFFERS_EVENTS] = s.offersEvents
        }
    }

    /** Sort order is remembered separately for each screen or list. */
    fun sort(viewKey: String, default: SortBy): Flow<SortBy> =
        store.data.map { it.enum(stringPreferencesKey("sort_$viewKey"), default) }.distinctUntilChanged()

    suspend fun setSort(viewKey: String, sort: SortBy) {
        store.edit { it[stringPreferencesKey("sort_$viewKey")] = sort.name }
    }

    /** Whether a list is shown as a board. */
    fun isBoard(listId: Long): Flow<Boolean> = store.data.map { it[booleanPreferencesKey("board_$listId")] == true }.distinctUntilChanged()

    suspend fun setBoard(listId: Long, isBoard: Boolean) {
        store.edit { it[booleanPreferencesKey("board_$listId")] = isBoard }
    }

    suspend fun alertPlan(): AlertPlan = store.data.first().let { p ->
        AlertPlan(
            shownUntil = p[ALERTS_SHOWN]?.let(Instant::ofEpochMilli),
            next = p[NEXT_ALERT]?.let(Instant::ofEpochMilli),
        )
    }

    suspend fun setAlertPlan(plan: AlertPlan) {
        store.edit { p ->
            plan.shownUntil?.let { p[ALERTS_SHOWN] = it.toEpochMilli() } ?: p.remove(ALERTS_SHOWN)
            plan.next?.let { p[NEXT_ALERT] = it.toEpochMilli() } ?: p.remove(NEXT_ALERT)
        }
    }

    val focusState: Flow<String?> = store.data.map { it[FOCUS_STATE] }.distinctUntilChanged()

    suspend fun setFocusState(value: String) {
        store.edit { it[FOCUS_STATE] = value }
    }

    private inline fun <reified T : Enum<T>> Preferences.enum(key: Preferences.Key<String>, default: T): T =
        this[key]?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    private companion object {
        const val NO_REMINDER = -1
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCENT = stringPreferencesKey("accent")
        val WEEK_START = stringPreferencesKey("week_start")
        val ALL_DAY_TIME = intPreferencesKey("all_day_time")
        val DEFAULT_REMINDER = intPreferencesKey("default_reminder")
        val DIGEST_ENABLED = booleanPreferencesKey("digest_enabled")
        val DIGEST_TIME = intPreferencesKey("digest_time")
        val STREAK_ALERT = booleanPreferencesKey("streak_alert")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val FOCUS = intPreferencesKey("focus_minutes")
        val SHORT_BREAK = intPreferencesKey("short_break_minutes")
        val LONG_BREAK = intPreferencesKey("long_break_minutes")
        val ROUNDS = intPreferencesKey("rounds_before_long_break")
        val AUTO_START = booleanPreferencesKey("auto_start_next")
        val SHOW_COMPLETED = booleanPreferencesKey("show_completed_today")
        val MASCOT = booleanPreferencesKey("mascot")
        val CHATTER = stringPreferencesKey("mascot_chatter")
        val AMBIENCE = stringPreferencesKey("focus_ambience")
        val SOUNDS = booleanPreferencesKey("sounds")
        val EVENTS = booleanPreferencesKey("events")
        val HIDDEN_CALENDARS = stringSetPreferencesKey("hidden_calendars")
        val OFFERS_EVENTS = booleanPreferencesKey("offers_events")
        val ALERTS_SHOWN = longPreferencesKey("alerts_shown_until")
        val NEXT_ALERT = longPreferencesKey("next_alert")
        val FOCUS_STATE = stringPreferencesKey("focus_state")
    }
}
