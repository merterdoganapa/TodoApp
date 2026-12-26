package com.mea.todoapp.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.BuildConfig
import com.mea.todoapp.R
import com.mea.todoapp.data.EventRepository
import com.mea.todoapp.data.backup.AutoBackup
import com.mea.todoapp.data.backup.AutoBackups
import com.mea.todoapp.data.backup.Backup
import com.mea.todoapp.data.backup.BackupEvery
import com.mea.todoapp.data.backup.BackupManager
import com.mea.todoapp.data.settings.Accent
import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.data.settings.ThemeMode
import com.mea.todoapp.domain.Chatter
import com.mea.todoapp.domain.PhoneCalendar
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.Message
import com.mea.todoapp.ui.TaskActions
import com.mea.todoapp.ui.calendar.canReadCalendar
import com.mea.todoapp.ui.calendar.rememberCalendarAccess
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.ChoiceRow
import com.mea.todoapp.ui.components.ColorDot
import com.mea.todoapp.ui.components.ConfirmDialog
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.Group
import com.mea.todoapp.ui.components.GroupItem
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.components.SectionHeader
import com.mea.todoapp.ui.components.SettingRow
import com.mea.todoapp.ui.components.Stepper
import com.mea.todoapp.ui.components.TimeDialog
import com.mea.todoapp.ui.components.ValuePill
import com.mea.todoapp.ui.theme.accentPreview
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val backups: BackupManager,
    private val autoBackups: AutoBackups,
    private val events: EventRepository,
    private val actions: TaskActions,
) : ViewModel() {
    private val _calendars = MutableStateFlow<List<PhoneCalendar>>(emptyList())
    val calendars: StateFlow<List<PhoneCalendar>> = _calendars.asStateFlow()

    val autoBackup: StateFlow<AutoBackup?> = autoBackups.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun startAutoBackup(folder: Uri) = attempt(R.string.auto_backup_started, R.string.auto_backup_failed) {
        if (!autoBackups.start(folder.toString())) throw IOException("The first backup failed")
    }

    fun stopAutoBackup() = viewModelScope.launch { autoBackups.stop() }

    fun backUpEvery(every: BackupEvery) = viewModelScope.launch { autoBackups.setEvery(every) }

    fun loadCalendars() = viewModelScope.launch { _calendars.value = events.calendars() }

    fun connectEvents() = viewModelScope.launch {
        events.connect()
        loadCalendars()
    }

    fun update(change: (Settings) -> Settings) = viewModelScope.launch { settings.update(change) }

    fun export(uri: Uri) = attempt(R.string.backup_saved, R.string.backup_failed) { backups.export(uri) }

    fun exportCsv(uri: Uri) = attempt(R.string.backup_saved, R.string.backup_failed) { backups.exportCsv(uri) }

    fun read(uri: Uri, onRead: (Backup) -> Unit) = attempt(null, R.string.restore_unreadable) { onRead(backups.read(uri)) }

    fun restore(backup: Backup) = attempt(R.string.restore_done, R.string.restore_failed) { backups.restore(backup) }

    /** Any failure here is about the file the user picked, so it is reported rather than thrown. */
    private fun attempt(success: Int?, failure: Int, block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
            if (success != null) actions.show(Message.Text(success))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("Backup", "Backup operation failed", e)
            actions.show(Message.Text(failure))
        }
    }
}

private enum class SettingsDialog { THEME, LANGUAGE, WEEK_START, DEFAULT_REMINDER, ALL_DAY_TIME, DIGEST_TIME, CHATTER, CALENDARS, BACKUP_EVERY }

@Composable
fun SettingsScreen(contentPadding: PaddingValues, onBack: () -> Unit, onReminderSet: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings = LocalSettings.current
    val context = LocalContext.current
    val health = rememberReminderHealth()
    val today = LocalNow.current.toLocalDate()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var restoring by remember { mutableStateOf<Backup?>(null) }
    val calendars by viewModel.calendars.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.loadCalendars() }
    val connectEvents = rememberCalendarAccess { viewModel.connectEvents() }
    val autoBackup by viewModel.autoBackup.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(OpenDocumentTree()) { it?.let(viewModel::startAutoBackup) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(viewModel::export) }
    val exportCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { it?.let(viewModel::exportCsv) }
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let { viewModel.read(it) { backup -> restoring = backup } } }

    @Composable
    fun toggle(title: Int, icon: ImageVector, value: Boolean, subtitle: String? = null, change: (Settings, Boolean) -> Settings) = SettingRow(
        stringResource(title), value = subtitle, icon = icon, onClick = { viewModel.update { change(it, !value) } },
        trailing = { Switch(value, null) },
    )

    @Composable
    fun number(title: Int, icon: ImageVector, value: Int, range: IntRange, step: Int = 1, change: (Settings, Int) -> Settings) = GroupItem {
        Row(
            Modifier.heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            IconBadge(icon, MaterialTheme.colorScheme.primary)
            Stepper(stringResource(title), value, range, Modifier.weight(1f), step) { new -> viewModel.update { change(it, new) } }
        }
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.settings), onBack) }) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).verticalScroll(rememberScrollState()).padding(contentPadding)) {
            SectionHeader(stringResource(R.string.appearance))
            Group {
                SettingRow(
                    stringResource(R.string.theme), value = stringResource(settings.theme.label), icon = Icons.Rounded.DarkMode,
                    onClick = { dialog = SettingsDialog.THEME },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    toggle(R.string.dynamic_color, Icons.Rounded.Wallpaper, settings.dynamicColor, stringResource(R.string.dynamic_color_text)) { s, on ->
                        s.copy(dynamicColor = on)
                    }
                }
                if (!settings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    GroupItem { AccentPicker(settings.accent) { accent -> viewModel.update { it.copy(accent = accent) } } }
                }
                SettingRow(
                    stringResource(R.string.language), value = currentLanguage(), icon = Icons.Rounded.Language,
                    onClick = { dialog = SettingsDialog.LANGUAGE },
                )
                SettingRow(
                    stringResource(R.string.week_start), value = DateFormats.weekday(context, settings.weekStart), icon = Icons.Rounded.DateRange,
                    onClick = { dialog = SettingsDialog.WEEK_START },
                )
            }

            SectionHeader(stringResource(R.string.mascot_and_sounds))
            Group {
                toggle(R.string.mascot_name, Icons.Rounded.Pets, settings.mascot, stringResource(R.string.mascot_text)) { s, on -> s.copy(mascot = on) }
                if (settings.mascot) {
                    SettingRow(
                        stringResource(R.string.mascot_chatter), value = stringResource(settings.chatter.label), icon = Icons.Rounded.ChatBubble,
                        onClick = { dialog = SettingsDialog.CHATTER },
                    )
                }
                toggle(R.string.sounds, Icons.Rounded.MusicNote, settings.sounds, stringResource(R.string.sounds_text)) { s, on -> s.copy(sounds = on) }
            }

            SectionHeader(stringResource(R.string.tasks))
            Group {
                number(R.string.daily_goal, Icons.Rounded.EmojiEvents, settings.dailyGoal, 1..50) { s, n -> s.copy(dailyGoal = n) }
                toggle(R.string.show_completed_today, Icons.Rounded.TaskAlt, settings.showCompletedToday) { s, on -> s.copy(showCompletedToday = on) }
            }

            SectionHeader(stringResource(R.string.calendar))
            Group {
                // Access can be taken back in the system's settings.
                val isOn = settings.events && canReadCalendar(context)
                SettingRow(
                    stringResource(R.string.phone_calendar), value = stringResource(R.string.phone_calendar_text), icon = Icons.Rounded.Event,
                    onClick = { if (isOn) viewModel.update { it.copy(events = false) } else connectEvents() },
                    trailing = { Switch(isOn, null) },
                )
                if (isOn && calendars.size > 1) {
                    val hidden = calendars.count { it.id in settings.hiddenCalendars }
                    SettingRow(
                        stringResource(R.string.calendars_shown), icon = Icons.Rounded.Checklist,
                        value = if (hidden == 0) stringResource(R.string.all) else stringResource(R.string.calendars_count, calendars.size - hidden, calendars.size),
                        onClick = { dialog = SettingsDialog.CALENDARS },
                    )
                }
            }

            SectionHeader(stringResource(R.string.reminders))
            if (health != ReminderHealth.GOOD) ReminderHealthBanner(Modifier.padding(bottom = 10.dp))
            Group {
                SettingRow(
                    stringResource(R.string.default_reminder), icon = Icons.Rounded.NotificationsActive,
                    value = settings.defaultReminder?.let { DateFormats.reminder(context, it) } ?: stringResource(R.string.none),
                    onClick = { dialog = SettingsDialog.DEFAULT_REMINDER },
                )
                SettingRow(
                    stringResource(R.string.all_day_time), value = DateFormats.time(context, settings.allDayTime), icon = Icons.Rounded.Alarm,
                    onClick = { dialog = SettingsDialog.ALL_DAY_TIME },
                )
                toggle(R.string.daily_digest, Icons.Rounded.WbTwilight, settings.digestEnabled, stringResource(R.string.daily_digest_text)) { s, on ->
                    if (on) onReminderSet()
                    s.copy(digestEnabled = on)
                }
                if (settings.digestEnabled) {
                    SettingRow(
                        stringResource(R.string.digest_time), value = DateFormats.time(context, settings.digestTime), icon = Icons.Rounded.Schedule,
                        onClick = { dialog = SettingsDialog.DIGEST_TIME },
                    )
                }
                toggle(R.string.streak_alert, Icons.Rounded.LocalFireDepartment, settings.streakAlert, stringResource(R.string.streak_alert_text)) { s, on ->
                    s.copy(streakAlert = on)
                }
            }

            SectionHeader(stringResource(R.string.focus))
            Group {
                number(R.string.focus_length, Icons.Rounded.Timer, settings.focusMinutes, 5..120, 5) { s, n -> s.copy(focusMinutes = n) }
                number(R.string.short_break_length, Icons.Rounded.Coffee, settings.shortBreakMinutes, 1..30) { s, n -> s.copy(shortBreakMinutes = n) }
                number(R.string.long_break_length, Icons.Rounded.Weekend, settings.longBreakMinutes, 5..60, 5) { s, n -> s.copy(longBreakMinutes = n) }
                number(R.string.rounds, Icons.Rounded.Loop, settings.roundsBeforeLongBreak, 2..8) { s, n -> s.copy(roundsBeforeLongBreak = n) }
                toggle(R.string.auto_start_next, Icons.Rounded.AutoMode, settings.autoStartNext) { s, on -> s.copy(autoStartNext = on) }
            }

            SectionHeader(stringResource(R.string.data))
            Text(
                stringResource(R.string.data_text), Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            autoBackup?.let { state ->
                AutoBackupGroup(state, { pickFolder.launch(null) }, { dialog = SettingsDialog.BACKUP_EVERY }, { viewModel.stopAutoBackup() })
            }
            Group {
                SettingRow(stringResource(R.string.create_backup), icon = Icons.Rounded.Backup, onClick = { export.launch("todoapp-$today.json") })
                SettingRow(
                    stringResource(R.string.restore_backup), icon = Icons.Rounded.Restore,
                    onClick = { open.launch(arrayOf("application/json", "application/octet-stream")) },
                )
                SettingRow(stringResource(R.string.export_csv), icon = Icons.Rounded.TableChart, onClick = { exportCsv.launch("todoapp-$today.csv") })
            }

            Text(
                stringResource(R.string.version, BuildConfig.VERSION_NAME), Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val close = { dialog = null }
    when (dialog) {
        SettingsDialog.THEME -> ChoiceDialog(R.string.theme, ThemeMode.entries, settings.theme, { stringResource(it.label) }, close) { theme ->
            viewModel.update { it.copy(theme = theme) }
        }
        SettingsDialog.LANGUAGE -> ChoiceDialog(
            R.string.language, LANGUAGES, currentLanguageTag(), { languageName(it) }, close,
        ) { tag ->
            AppCompatDelegate.setApplicationLocales(tag?.let(LocaleListCompat::forLanguageTags) ?: LocaleListCompat.getEmptyLocaleList())
        }
        SettingsDialog.WEEK_START -> ChoiceDialog(
            R.string.week_start, listOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), settings.weekStart,
            { DateFormats.weekday(context, it) }, close,
        ) { day -> viewModel.update { it.copy(weekStart = day) } }
        SettingsDialog.DEFAULT_REMINDER -> ChoiceDialog(
            R.string.default_reminder, listOf(null, 0, 5, 10, 30, 60), settings.defaultReminder,
            { minutes -> minutes?.let { DateFormats.reminder(context, it) } ?: stringResource(R.string.none) }, close,
        ) { minutes -> viewModel.update { it.copy(defaultReminder = minutes) } }
        SettingsDialog.ALL_DAY_TIME ->
            TimeDialog(settings.allDayTime, { time: LocalTime -> viewModel.update { it.copy(allDayTime = time) } }, close)
        SettingsDialog.DIGEST_TIME ->
            TimeDialog(settings.digestTime, { time: LocalTime -> viewModel.update { it.copy(digestTime = time) } }, close)
        SettingsDialog.CHATTER -> ChoiceDialog(
            R.string.mascot_chatter, Chatter.entries, settings.chatter, { stringResource(it.label) }, close,
        ) { chatter -> viewModel.update { it.copy(chatter = chatter) } }
        SettingsDialog.CALENDARS -> CalendarsDialog(calendars, settings.hiddenCalendars, close) { id ->
            viewModel.update { it.copy(hiddenCalendars = if (id in it.hiddenCalendars) it.hiddenCalendars - id else it.hiddenCalendars + id) }
        }
        SettingsDialog.BACKUP_EVERY -> ChoiceDialog(
            R.string.auto_backup_every, BackupEvery.entries, autoBackup?.every, { it?.let { every -> stringResource(every.label) }.orEmpty() }, close,
        ) { every -> every?.let(viewModel::backUpEvery) }
        null -> Unit
    }

    restoring?.let { backup ->
        val date = Instant.ofEpochMilli(backup.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        ConfirmDialog(
            title = stringResource(R.string.restore_backup),
            text = pluralStringResource(R.plurals.restore_text, backup.tasks.size, DateFormats.date(context, date, today), backup.tasks.size),
            confirm = stringResource(R.string.restore_confirm),
            onConfirm = { viewModel.restore(backup) },
            onDismiss = { restoring = null },
        )
    }
}

private val BackupEvery.label: Int
    get() = when (this) {
        BackupEvery.DAY -> R.string.daily
        BackupEvery.WEEK -> R.string.weekly
    }

@Composable
private fun AutoBackupGroup(state: AutoBackup, onPickFolder: () -> Unit, onPickEvery: () -> Unit, onStop: () -> Unit) = Group(Modifier.padding(bottom = 12.dp)) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val last = state.lastAt?.atZone(ZoneId.systemDefault())?.let { DateFormats.dateTime(context, it.toLocalDate(), it.toLocalTime(), LocalNow.current.toLocalDate()) }
    SettingRow(
        stringResource(R.string.auto_backup),
        value = when {
            !state.isOn -> stringResource(R.string.auto_backup_text)
            state.hasFailed -> stringResource(R.string.auto_backup_failed)
            else -> last?.let { stringResource(R.string.auto_backup_last, it) }
        },
        icon = if (state.hasFailed) Icons.Rounded.SyncProblem else Icons.Rounded.CloudSync,
        color = if (state.hasFailed) colors.error else colors.primary,
        onClick = if (state.isOn) onStop else onPickFolder,
        trailing = { Switch(state.isOn, null) },
    )
    if (state.isOn) {
        SettingRow(stringResource(R.string.auto_backup_folder), value = state.folderName, icon = Icons.Rounded.FolderOpen, onClick = onPickFolder)
        SettingRow(
            stringResource(R.string.auto_backup_every), icon = Icons.Rounded.Repeat, onClick = onPickEvery,
            trailing = { ValuePill(stringResource(state.every.label), colors.primary) },
        )
    }
}

/** In the order of their own names. */
private val LANGUAGES = listOf(null, "id", "de", "en", "es", "fr", "it", "pl", "pt", "ru", "tr")

/** Compared as locales, because Indonesian also goes by its old code "in". */
private fun currentLanguageTag(): String? = AppCompatDelegate.getApplicationLocales()[0]?.let { locale ->
    LANGUAGES.firstOrNull { it != null && Locale.forLanguageTag(it).language == locale.language }
}

@Composable
private fun currentLanguage() = languageName(currentLanguageTag())

@Composable
private fun languageName(tag: String?): String = if (tag == null) {
    stringResource(R.string.system_default)
} else {
    Locale.forLanguageTag(tag).let { locale -> locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) } }
}

private val Chatter.label: Int
    get() = when (this) {
        Chatter.NEVER -> R.string.chatter_never
        Chatter.SOMETIMES -> R.string.chatter_sometimes
        Chatter.OFTEN -> R.string.chatter_often
    }

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.system_default
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

private val Accent.label: Int
    get() = when (this) {
        Accent.PINE -> R.string.accent_pine
        Accent.OCEAN -> R.string.accent_ocean
        Accent.PLUM -> R.string.accent_plum
        Accent.CORAL -> R.string.accent_coral
        Accent.AMBER -> R.string.accent_amber
        Accent.GRAPHITE -> R.string.accent_graphite
    }

@Composable
private fun AccentPicker(selected: Accent, onSelect: (Accent) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.SpaceBetween,
) {
    Accent.entries.forEach { accent ->
        val label = stringResource(accent.label)
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .selectable(accent == selected, role = Role.RadioButton) { onSelect(accent) }
                .semantics { contentDescription = label },
            Alignment.Center,
        ) {
            ColorDot(accentPreview(accent), accent == selected)
        }
    }
}

@Composable
private fun CalendarsDialog(calendars: List<PhoneCalendar>, hidden: Set<Long>, onDismiss: () -> Unit, onToggle: (Long) -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.calendars_shown)) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            calendars.forEach { calendar ->
                val isShown = calendar.id !in hidden
                Row(
                    Modifier.clip(MaterialTheme.shapes.medium).toggleable(isShown, role = Role.Checkbox) { onToggle(calendar.id) }.padding(8.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(14.dp).background(Color(calendar.color or (0xFF shl 24)), CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text(calendar.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        if (calendar.account != calendar.name) {
                            Text(calendar.account, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Checkbox(isShown, null)
                }
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.ok)) } },
)

@Composable
private fun <T> ChoiceDialog(
    title: Int,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(title)) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                ChoiceRow(label(option), option == selected, {
                    onSelect(option)
                    onDismiss()
                })
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)
