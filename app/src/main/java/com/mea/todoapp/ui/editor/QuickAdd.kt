package com.mea.todoapp.ui.editor

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.ParsedToken
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.QuickAddParser
import com.mea.todoapp.domain.Tag
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.TokenType
import com.mea.todoapp.domain.folded
import com.mea.todoapp.domain.named
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.components.AppChip
import com.mea.todoapp.ui.components.AppSheet
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.Due
import com.mea.todoapp.ui.components.DueSheet
import com.mea.todoapp.ui.components.DurationSheet
import com.mea.todoapp.ui.components.ListPickerSheet
import com.mea.todoapp.ui.components.PriorityMenu
import com.mea.todoapp.ui.components.label
import com.mea.todoapp.ui.components.readable
import com.mea.todoapp.ui.theme.LocalTaskColors
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** What a new task gets from the screen it is created on. */
data class QuickAddDefaults(
    val date: LocalDate? = null,
    val listId: Long? = null,
    val priority: Priority = Priority.NONE,
    val tag: Tag? = null,
    val time: LocalTime? = null,
    /** Only counts as long as the task stays on the list of the section. */
    val section: ListSection? = null,
)

/** What the add button does on a screen where it does not add a task. */
data class AddAction(val label: Int, val onClick: () -> Unit)

/**
 * Lets screens say what new tasks should look like, and open the sheet.
 * The add button shows while [defaults] or [other] is set, in the color of the list if there is one.
 */
@Stable
class QuickAddController {
    var defaults by mutableStateOf<QuickAddDefaults?>(null)
    var other by mutableStateOf<AddAction?>(null)
    var color by mutableStateOf<Int?>(null)
    var openWith by mutableStateOf<QuickAddRequest?>(null)

    fun open(text: String = "", time: LocalTime? = null) = open((defaults ?: QuickAddDefaults()).copy(time = time), text)

    fun open(defaults: QuickAddDefaults, text: String = "") {
        openWith = QuickAddRequest(defaults, text)
    }
}

data class QuickAddRequest(val defaults: QuickAddDefaults, val text: String)

val LocalQuickAdd = staticCompositionLocalOf<QuickAddController> { error("LocalQuickAdd is not provided") }

/** Shows the add button for as long as the calling screen is visible. */
@Composable
fun QuickAddHere(defaults: QuickAddDefaults, color: Int? = null) {
    val controller = LocalQuickAdd.current
    LifecycleResumeEffect(defaults, color) {
        controller.defaults = defaults
        controller.color = color
        onPauseOrDispose { if (controller.defaults == defaults) controller.defaults = null }
    }
}

/** Gives the add button another meaning for as long as the calling screen is visible. */
@Composable
fun AddHere(label: Int, onClick: () -> Unit) {
    val controller = LocalQuickAdd.current
    val currentOnClick by rememberUpdatedState(onClick)
    LifecycleResumeEffect(label) {
        val action = AddAction(label) { currentOnClick() }
        controller.other = action
        controller.color = null
        onPauseOrDispose { if (controller.other == action) controller.other = null }
    }
}

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val tasks: TaskRepository,
    private val organize: OrganizeRepository,
    private val settings: SettingsRepository,
    private val time: TimeSource,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private var parser = DateFormats.parser(context)

    val lists: StateFlow<List<TaskList>> =
        organize.lists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tags: StateFlow<List<Tag>> =
        organize.tags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun parse(text: String, ignored: Set<String>) = parser.parse(text, time.current(), ignored)

    /** The app's language can change while this stays alive. */
    fun updateLanguage() {
        parser = DateFormats.parser(context, parser)
    }

    /** One task per line. Returns true if any of them has a reminder. */
    suspend fun save(text: String, ignored: Set<String>, picked: Picked, defaults: QuickAddDefaults): Boolean {
        val defaultReminder = settings.current().defaultReminder
        var anyReminder = false
        // Saved bottom up, because every new task goes on top of its list.
        text.lines().map(::withoutBullet).filter { it.isNotBlank() }.asReversed().forEach { line ->
            val parsed = parse(line, ignored)
            val due = picked.due
            val dueTime = parsed.time ?: if (due != null) due.time else defaults.time
            val date = parsed.dateOr(if (due != null) due.date else defaults.date)
            val reminders = when {
                date == null -> emptyList()
                parsed.reminderOffset != null -> listOf(parsed.reminderOffset)
                due != null && due.reminders.isNotEmpty() -> due.reminders
                dueTime != null && due == null -> listOfNotNull(defaultReminder)
                else -> emptyList()
            }
            anyReminder = anyReminder || reminders.isNotEmpty()
            val list = when {
                parsed.listName != null -> organize.resolveList(parsed.listName)
                picked.listChosen -> picked.list
                else -> lists.value.firstOrNull { it.id == defaults.listId }
            }
            val typedTags = tasks.resolveTags(parsed.tags)
            tasks.save(
                Task(
                    // "yarın" alone is still a task called "yarın".
                    title = parsed.title.ifBlank { line.trim() },
                    list = list,
                    priority = parsed.priority ?: picked.priority ?: defaults.priority,
                    dueDate = date,
                    dueTime = dueTime,
                    recurrence = parsed.recurrence ?: due?.recurrence,
                    reminders = reminders,
                    tags = (typedTags + listOfNotNull(defaults.tag)).distinctBy { it.id },
                    durationMinutes = parsed.durationMinutes ?: picked.duration,
                    sectionId = defaults.section?.takeIf { it.listId == list?.id }?.id,
                ),
            )
        }
        return anyReminder
    }

    private fun withoutBullet(line: String) = line.replace(BULLET, "")

    /** Chosen with the buttons rather than typed. */
    data class Picked(
        val due: Due? = null,
        val priority: Priority? = null,
        val listChosen: Boolean = false,
        val list: TaskList? = null,
        val duration: Int? = null,
    )

    private companion object {
        /** So that a pasted checklist does not keep its bullets. */
        val BULLET = Regex("^\\s*(?:[-*•▪◦]|\\[[ xX]?])\\s+(?:\\[[ xX]?]\\s+)?")
    }
}

@Composable
fun QuickAddSheet(
    request: QuickAddRequest,
    onDismiss: () -> Unit,
    onReminderSet: () -> Unit,
    viewModel: QuickAddViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    var field by remember { mutableStateOf(TextFieldValue(request.text, TextRange(request.text.length))) }
    var ignored by remember { mutableStateOf(emptySet<String>()) }
    var picked by remember { mutableStateOf(QuickAddViewModel.Picked()) }
    var saving by remember { mutableStateOf(false) }
    var showDue by remember { mutableStateOf(false) }
    var showList by remember { mutableStateOf(false) }
    var showPriority by remember { mutableStateOf(false) }
    var showDuration by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    val lineCount = field.text.lines().count { it.isNotBlank() }
    val languages = LocalConfiguration.current.locales
    val parsed = remember(field.text, ignored, languages) {
        viewModel.updateLanguage()
        viewModel.parse(field.text, ignored)
    }
    val typedList = parsed.listName?.let { name -> lists.named(name) { it.name } }
    val today = com.mea.todoapp.ui.LocalNow.current.toLocalDate()

    fun edit(text: String) {
        field = TextFieldValue(text, TextRange(text.length))
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(saving) {
        if (saving) {
            if (viewModel.save(field.text, ignored, picked, request.defaults)) onReminderSet()
            // Stay open for the next one; keep what was picked by hand.
            edit("")
            ignored = emptySet()
            saving = false
        }
    }
    val submit = { if (lineCount > 0) saving = true }

    val voice = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
            edit((field.text + " " + it).trim())
        }
    }

    AppSheet(onDismiss) {
        Column {
            val highlight = SpanStyle(
                color = MaterialTheme.colorScheme.primary, background = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            )
            TextField(
                value = field,
                onValueChange = { field = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).focusRequester(focus).onPreviewKeyEvent {
                    // A real keyboard has no "done" key. With shift it still starts a new line, for one more task.
                    val isEnter = it.key == Key.Enter && !it.isShiftPressed
                    if (isEnter && it.type == KeyEventType.KeyDown) submit()
                    isEnter
                },
                placeholder = { Text(stringResource(R.string.quick_add_hint), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                visualTransformation = if (lineCount > 1) VisualTransformation.None else TokenHighlight(parsed.tokens, highlight),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                maxLines = 6,
                trailingIcon = {
                    IconButton({
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, with(DateFormats) { context.appLocale.toLanguageTag() })
                        try {
                            voice.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            android.widget.Toast.makeText(context, R.string.voice_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }) { Icon(Icons.Rounded.Mic, stringResource(R.string.voice_input)) }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )

            val cursor = field.selection.start
            val word = field.text.take(cursor).substringAfterLast(' ').substringAfterLast('\n')
            fun replaceWord(new: String) {
                val before = field.text.take(cursor - word.length) + new
                field = TextFieldValue(before + field.text.drop(cursor), TextRange(before.length))
            }
            Suggestions(word, lists, tags, { replaceWord("$it ") }) { list ->
                // Its name has spaces, which the text could not tell from the title.
                replaceWord("")
                picked = picked.copy(listChosen = true, list = list)
            }

            if (lineCount <= 1 && parsed.tokens.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    Arrangement.spacedBy(8.dp),
                ) {
                    parsed.tokens.forEach { token ->
                        AppChip(
                            selected = true,
                            onClick = { ignored = ignored + token.text },
                            label = { Text(token.meaning(parsed, typedList, context, today)) },
                            trailingIcon = { Icon(Icons.Rounded.Close, stringResource(R.string.ignore_token), Modifier.size(18.dp)) },
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(end = 16.dp, top = 12.dp, bottom = 16.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                val accent = MaterialTheme.colorScheme.primary
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(start = 16.dp), Arrangement.spacedBy(8.dp)) {
                    // What was typed wins, as it does when the task is saved.
                    val typed = parsed.takeIf { lineCount <= 1 }
                    val chosen = if (picked.due != null) picked.due?.date else request.defaults.date
                    val date = if (typed != null) typed.dateOr(chosen) else chosen
                    val time = typed?.time ?: if (picked.due != null) picked.due?.time else request.defaults.time
                    PropertyPill(
                        date?.let { DateFormats.dateTime(context, it, time, today) } ?: stringResource(R.string.date),
                        accent.takeIf { date != null }, { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(18.dp)) },
                    ) { showDue = true }
                    Box {
                        val priority = typed?.priority ?: picked.priority ?: request.defaults.priority
                        val color = LocalTaskColors.current.of(priority)
                        PropertyPill(
                            stringResource(if (priority == Priority.NONE) R.string.priority else priority.label),
                            color.takeIf { priority != Priority.NONE }, { Icon(Icons.Rounded.Flag, null, Modifier.size(18.dp)) },
                        ) { showPriority = true }
                        PriorityMenu(showPriority, { showPriority = false }) { picked = picked.copy(priority = it) }
                    }
                    val newList = typed?.listName?.takeIf { typedList == null }
                    val list = when {
                        newList != null -> TaskList(0, newList, Palette.colorFor(newList), Palette.emojiFor(newList), 0)
                        typed?.listName != null -> typedList
                        picked.listChosen -> picked.list
                        else -> lists.firstOrNull { it.id == request.defaults.listId }
                    }
                    PropertyPill(
                        listOfNotNull(list?.name ?: stringResource(R.string.inbox), request.defaults.section?.takeIf { it.listId == list?.id }?.name).joinToString(" · "), list?.let { Color(it.color) },
                        { if (list != null) Text(list.emoji) else Icon(Icons.Rounded.Inbox, null, Modifier.size(18.dp)) },
                    ) { showList = true }
                    val duration = typed?.durationMinutes ?: picked.duration
                    PropertyPill(
                        duration?.let { DateFormats.duration(context, it) } ?: stringResource(R.string.duration),
                        accent.takeIf { duration != null }, { Icon(Icons.Rounded.HourglassEmpty, null, Modifier.size(18.dp)) },
                    ) { showDuration = true }
                    request.defaults.tag?.let { tag ->
                        PropertyPill(tag.name, Color(tag.color), { Icon(Icons.AutoMirrored.Rounded.Label, null, Modifier.size(18.dp)) }) {}
                    }
                }
                val enabled = lineCount > 0 && !saving
                if (lineCount > 1) {
                    Button(submit, Modifier.height(56.dp), enabled) { Text(pluralStringResource(R.plurals.add_tasks, lineCount, lineCount)) }
                } else {
                    FilledIconButton(submit, Modifier.size(56.dp), enabled, MaterialTheme.shapes.medium) {
                        Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.add), Modifier.size(28.dp))
                    }
                }
            }
        }
    }

    if (showDue) {
        DueSheet(
            initial = picked.due ?: Due(date = request.defaults.date, time = request.defaults.time),
            onConfirm = { picked = picked.copy(due = it) },
            onDismiss = { showDue = false },
        )
    }
    if (showDuration) DurationSheet(picked.duration, { picked = picked.copy(duration = it) }, { showDuration = false })
    if (showList) {
        val current = if (picked.listChosen) picked.list?.id else request.defaults.listId
        ListPickerSheet(lists, current, { picked = picked.copy(listChosen = true, list = it) }, { showList = false })
    }
}

/** Something about the new task; tinted once it is set. */
@Composable
private fun PropertyPill(text: String, color: Color?, icon: @Composable () -> Unit, onClick: () -> Unit) {
    val content = color?.let { readable(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick,
        shape = CircleShape,
        color = (color ?: Color.Transparent).copy(alpha = if (color == null) 0f else 0.16f).compositeOver(MaterialTheme.colorScheme.card),
        contentColor = content,
    ) {
        Row(Modifier.height(42.dp).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            icon()
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Known tags after "#", known lists after "@". */
@Composable
private fun Suggestions(word: String, lists: List<TaskList>, tags: List<Tag>, onType: (String) -> Unit, onPickList: (TaskList) -> Unit) {
    val prefix = folded(word.drop(1))
    fun fits(name: String) = folded(name).let { it.startsWith(prefix) && it != prefix }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) {
        when (word.firstOrNull()) {
            // A tag with spaces cannot be typed.
            '#' -> tags.filter { fits(it.name) && ' ' !in it.name }.take(8).forEach { tag ->
                AppChip(false, { onType("#${tag.name}") }, { Text("#${tag.name}") })
            }
            '@' -> lists.filter { fits(it.name) }.take(8).forEach { list ->
                AppChip(
                    false, { if (' ' in list.name) onPickList(list) else onType("@${list.name}") }, { Text(list.name) },
                    leadingIcon = { Text(list.emoji) },
                )
            }
        }
    }
}

private fun ParsedToken.meaning(
    parsed: com.mea.todoapp.domain.ParsedInput,
    list: TaskList?,
    context: android.content.Context,
    today: LocalDate,
): String = when (type) {
    TokenType.DATE -> parsed.date?.let { DateFormats.date(context, it, today) }
    TokenType.TIME -> parsed.time?.let { time ->
        // A range such as "14:00-15:30" is both in one.
        val isRange = parsed.durationMinutes != null && parsed.tokens.none { it.type == TokenType.DURATION }
        if (isRange) DateFormats.timeRange(context, time, parsed.durationMinutes) else DateFormats.time(context, time)
    }
    TokenType.DURATION -> parsed.durationMinutes?.let { DateFormats.duration(context, it) }
    TokenType.REPEAT -> parsed.recurrence?.let { DateFormats.recurrence(context, it) }
    TokenType.PRIORITY -> parsed.priority?.let { context.getString(it.label) }
    TokenType.REMINDER -> parsed.reminderOffset?.let { DateFormats.reminder(context, it) }
    TokenType.LIST -> list?.let { "${it.emoji} ${it.name}" } ?: context.getString(R.string.new_list_named, parsed.listName)
    TokenType.TAG -> text
} ?: text

private class TokenHighlight(private val tokens: List<ParsedToken>, private val style: SpanStyle) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildAnnotatedString {
            append(text)
            tokens.filter { it.range.last < text.length }.forEach { addStyle(style, it.range.first, it.range.last + 1) }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
