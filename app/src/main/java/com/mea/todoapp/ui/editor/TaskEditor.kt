package com.mea.todoapp.ui.editor

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.mea.todoapp.R
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.TemplateRepository
import com.mea.todoapp.di.AppScope
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Subtask
import com.mea.todoapp.domain.Tag
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.templateOf
import com.mea.todoapp.focus.FocusTimer
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.Message
import com.mea.todoapp.ui.TaskActions
import com.mea.todoapp.ui.components.AppCard
import com.mea.todoapp.ui.components.AppChip
import com.mea.todoapp.ui.components.AppMenu
import com.mea.todoapp.ui.components.AppSheet
import com.mea.todoapp.ui.components.AppTextField
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.Due
import com.mea.todoapp.ui.components.DueSheet
import com.mea.todoapp.ui.components.DurationSheet
import com.mea.todoapp.ui.components.Group
import com.mea.todoapp.ui.components.GroupItem
import com.mea.todoapp.ui.components.ListPickerSheet
import com.mea.todoapp.ui.components.PriorityMenu
import com.mea.todoapp.ui.components.RoundAction
import com.mea.todoapp.ui.components.SectionHeader
import com.mea.todoapp.ui.components.SettingRow
import com.mea.todoapp.ui.components.SheetTitle
import com.mea.todoapp.ui.components.TaskCheckbox
import com.mea.todoapp.ui.components.ValuePill
import com.mea.todoapp.ui.components.dueColor
import com.mea.todoapp.ui.components.label
import com.mea.todoapp.ui.nav.EditorRoute
import com.mea.todoapp.ui.theme.ColoredTheme
import com.mea.todoapp.ui.theme.LocalTaskColors
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TaskEditorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val tasks: TaskRepository,
    organize: OrganizeRepository,
    private val focusTimer: FocusTimer,
    private val templates: TemplateRepository,
    private val actions: TaskActions,
    @param:AppScope private val appScope: CoroutineScope,
) : ViewModel() {
    private val taskId = savedState.toRoute<EditorRoute>().taskId
    private var saved: Task? = null

    private val _draft = MutableStateFlow<Task?>(null)
    val draft: StateFlow<Task?> = _draft.asStateFlow()

    /** True once the task turned out not to exist (any more). */
    private val _missing = MutableStateFlow(false)
    val missing: StateFlow<Boolean> = _missing.asStateFlow()

    val lists: StateFlow<List<TaskList>> =
        organize.lists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val sections: StateFlow<List<ListSection>> =
        organize.sections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tags: StateFlow<List<Tag>> =
        organize.tags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            saved = tasks.task(taskId)
            _draft.value = saved
            _missing.value = saved == null
        }
    }

    fun edit(change: (Task) -> Task) = _draft.update { it?.let(change) }

    /** Edits are written when the screen is left; there is no save button. Outlives the screen. */
    fun save() {
        appScope.launch { write() }
    }

    fun addTag(name: String) = viewModelScope.launch {
        val new = tasks.resolveTags(listOf(name))
        edit { task -> task.copy(tags = (task.tags + new).distinctBy { it.id }) }
    }

    fun duplicate(onDone: () -> Unit) = viewModelScope.launch {
        write()
        tasks.duplicate(taskId)
        onDone()
    }

    fun startFocus(onDone: () -> Unit) = viewModelScope.launch {
        write()
        saved?.let { focusTimer.startFor(it.id, it.title) }
        onDone()
    }

    fun saveAsTemplate() = viewModelScope.launch {
        write()
        val task = saved ?: return@launch
        templates.save(templateOf(task.title, task.list?.emoji ?: Palette.listEmojis.first(), task.list?.color ?: Palette.colors.first(), listOf(task)))
        actions.show(Message.Text(R.string.template_saved))
    }

    /** Runs [action] with the task as it now is in the database. */
    fun saveThen(action: (Task) -> Unit) = viewModelScope.launch {
        write()
        saved?.let(action)
    }

    private suspend fun write() {
        val task = _draft.value ?: return
        val original = saved ?: return
        val valid = if (task.title.isBlank()) task.copy(title = original.title) else task
        if (valid == original) return
        saved = valid
        tasks.save(valid)
    }
}

@Composable
fun TaskEditorScreen(
    onBack: () -> Unit,
    onOpenFocus: () -> Unit,
    onReminderSet: () -> Unit,
    viewModel: TaskEditorViewModel = hiltViewModel(),
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    LaunchedEffect(missing) { if (missing) onBack() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.save() }

    val context = LocalContext.current
    val actions = LocalTaskActions.current
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var showDue by remember { mutableStateOf(false) }
    var showList by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showDuration by remember { mutableStateOf(false) }

    ColoredTheme(draft?.list?.color) {
        Scaffold(
            topBar = {
                BackTopBar("", onBack) {
                    val task = draft ?: return@BackTopBar
                    RoundAction(
                        if (task.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        stringResource(if (task.isPinned) R.string.unpin else R.string.pin),
                        { viewModel.edit { it.copy(isPinned = !it.isPinned) } },
                    )
                    Box {
                        RoundAction(Icons.Rounded.MoreVert, stringResource(R.string.more), { menuOpen = true })
                        AppMenu(menuOpen, { menuOpen = false }) {
                            @Composable
                            fun item(text: Int, icon: ImageVector, action: () -> Unit) = DropdownMenuItem(
                                { Text(stringResource(text)) },
                                {
                                    menuOpen = false
                                    action()
                                },
                                leadingIcon = { Icon(icon, null) },
                            )
                            item(R.string.start_focus, Icons.Rounded.Timer) { viewModel.startFocus(onOpenFocus) }
                            item(R.string.duplicate, Icons.Rounded.ContentCopy) { viewModel.duplicate(onBack) }
                            item(R.string.save_as_template, Icons.Rounded.ContentPaste) { viewModel.saveAsTemplate() }
                            item(R.string.share, Icons.Rounded.Share) { share(context, task) }
                            item(R.string.delete, Icons.Rounded.Delete) {
                                viewModel.saveThen { actions.trash(listOf(it)) }
                                onBack()
                            }
                        }
                    }
                }
            },
        ) { padding ->
            val task = draft ?: return@Scaffold
            Column(
                Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 4.dp, bottom = 16.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                AppCard(Modifier.padding(horizontal = 16.dp)) {
                    Row(Modifier.padding(start = 6.dp, end = 18.dp, top = 10.dp)) {
                        TaskCheckbox(
                            checked = task.isCompleted,
                            color = LocalTaskColors.current.of(task.priority),
                            filled = task.priority > Priority.NONE,
                            label = task.title,
                            onToggle = {
                                viewModel.saveThen { actions.toggle(it) }
                                onBack()
                            },
                        )
                        PlainField(
                            value = task.title,
                            onChange = { text -> viewModel.edit { it.copy(title = text.replace("\n", " ")) } },
                            placeholder = stringResource(R.string.task_name),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                            ),
                            modifier = Modifier.padding(top = 9.dp),
                        )
                    }
                    Row(Modifier.padding(start = 20.dp, end = 18.dp, top = 8.dp, bottom = 20.dp), Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Notes, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        PlainField(
                            value = task.notes,
                            onChange = { text -> viewModel.edit { it.copy(notes = text) } },
                            placeholder = stringResource(R.string.add_notes),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                Properties(
                    task,
                    sections.filter { it.listId == task.list?.id },
                    onDue = { showDue = true },
                    onClearDue = { viewModel.edit { it.copy(dueDate = null, dueTime = null, recurrence = null, reminders = emptyList()) } },
                    onDuration = { showDuration = true },
                    onList = { showList = true },
                    onSection = { section -> viewModel.edit { it.copy(sectionId = section?.id) } },
                    onPriority = { priority -> viewModel.edit { it.copy(priority = priority) } },
                    onTags = { showTags = true },
                )
                Subtasks(task.subtasks) { subtasks -> viewModel.edit { it.copy(subtasks = subtasks) } }
                Text(
                    stringResource(
                        R.string.created_on,
                        DateFormats.date(context, task.createdAt.atZone(ZoneId.systemDefault()).toLocalDate(), LocalNow.current.toLocalDate()),
                    ),
                    Modifier.fillMaxWidth().padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            if (showDue) {
                DueSheet(
                    initial = Due(task.dueDate, task.dueTime, task.recurrence, task.reminders),
                    onConfirm = { due ->
                        viewModel.edit {
                            it.copy(dueDate = due.date, dueTime = due.time, recurrence = due.recurrence, reminders = due.reminders)
                        }
                        if (due.reminders.isNotEmpty()) onReminderSet()
                    },
                    onDismiss = { showDue = false },
                )
            }
            if (showDuration) DurationSheet(task.durationMinutes, { minutes -> viewModel.edit { it.copy(durationMinutes = minutes) } }, { showDuration = false })
            if (showList) {
                ListPickerSheet(lists, task.list?.id, { list -> viewModel.edit { it.copy(list = list, sectionId = it.sectionId.takeIf { _ -> it.list?.id == list?.id }) } }, { showList = false })
            }
            if (showTags) {
                TagSheet(
                    all = tags,
                    selected = task.tags,
                    onToggle = { tag ->
                        viewModel.edit { current ->
                            val has = current.tags.any { it.id == tag.id }
                            current.copy(tags = if (has) current.tags.filter { it.id != tag.id } else current.tags + tag)
                        }
                    },
                    onCreate = { viewModel.addTag(it) },
                    onDismiss = { showTags = false },
                )
            }
        }
    }
}

/** What is known about the task, each with its value on the right. */
@Composable
private fun Properties(
    task: Task,
    sections: List<ListSection>,
    onDue: () -> Unit,
    onClearDue: () -> Unit,
    onDuration: () -> Unit,
    onList: () -> Unit,
    onSection: (ListSection?) -> Unit,
    onPriority: (Priority) -> Unit,
    onTags: () -> Unit,
) = Group {
    val context = LocalContext.current
    val now = LocalNow.current
    val accent = MaterialTheme.colorScheme.primary
    var showPriority by remember { mutableStateOf(false) }
    val add: @Composable () -> Unit = {
        Icon(Icons.Rounded.Add, stringResource(R.string.add), Modifier.padding(end = 8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    SettingRow(
        stringResource(R.string.date),
        value = listOfNotNull(
            task.recurrence?.let { DateFormats.recurrence(context, it) },
            task.reminders.takeIf { it.isNotEmpty() }?.joinToString(", ") { DateFormats.reminder(context, it) },
        ).joinToString("\n").ifEmpty { null },
        icon = Icons.Rounded.CalendarMonth,
        onClick = onDue,
        wrapValue = false,
        trailing = {
            val date = task.dueDate
            if (date == null) {
                add()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ValuePill(
                        DateFormats.dateTime(context, date, task.dueTime, now.toLocalDate()),
                        dueColor(task, now), PillWidth,
                    )
                    IconButton(onClearDue, Modifier.size(40.dp)) { Icon(Icons.Rounded.Close, stringResource(R.string.clear), Modifier.size(20.dp)) }
                }
            }
        },
    )
    SettingRow(
        stringResource(R.string.duration), icon = Icons.Rounded.HourglassEmpty, onClick = onDuration,
        trailing = { task.durationMinutes?.let { ValuePill(DateFormats.duration(context, it), accent, PillWidth) } ?: add() },
    )
    SettingRow(
        stringResource(R.string.list), icon = Icons.Rounded.FolderOpen, onClick = onList,
        trailing = {
            val list = task.list
            if (list == null) ValuePill(stringResource(R.string.inbox), accent, PillWidth, Icons.Rounded.Inbox)
            else ValuePill("${list.emoji} ${list.name}", Color(list.color), PillWidth)
        },
    )
    if (sections.isNotEmpty()) {
        Box {
            var showSections by remember { mutableStateOf(false) }
            val section = sections.firstOrNull { it.id == task.sectionId }
            SettingRow(
                stringResource(R.string.section), icon = Icons.Rounded.ViewColumn, onClick = { showSections = true },
                trailing = { if (section == null) add() else ValuePill(section.name, accent, PillWidth) },
            )
            Box(Modifier.align(Alignment.BottomEnd)) {
                AppMenu(showSections, { showSections = false }) {
                    (listOf(null) + sections).forEach { option ->
                        DropdownMenuItem(
                            { Text(option?.name ?: stringResource(R.string.no_section)) },
                            {
                                onSection(option)
                                showSections = false
                            },
                            leadingIcon = { Icon(Icons.Rounded.Check, null, tint = if (option == section) accent else Color.Transparent) },
                        )
                    }
                }
            }
        }
    }
    Box {
        val color = LocalTaskColors.current.of(task.priority)
        val isSet = task.priority > Priority.NONE
        SettingRow(
            stringResource(R.string.priority), icon = Icons.Rounded.Flag, color = if (isSet) color else accent, onClick = { showPriority = true },
            trailing = { if (isSet) ValuePill(stringResource(task.priority.label), color, PillWidth) else add() },
        )
        // Opens under the value, not under the icon.
        Box(Modifier.align(Alignment.BottomEnd)) { PriorityMenu(showPriority, { showPriority = false }, onPriority) }
    }
    SettingRow(
        stringResource(R.string.tags), icon = Icons.AutoMirrored.Rounded.Label, onClick = onTags,
        trailing = {
            if (task.tags.isEmpty()) {
                add()
            } else {
                FlowRow(PillWidth, Arrangement.spacedBy(6.dp, Alignment.End), Arrangement.spacedBy(6.dp)) {
                    task.tags.forEach { ValuePill("#${it.name}", Color(it.color)) }
                }
            }
        },
    )
}

/** Leaves room for the name of the property. */
private val PillWidth = Modifier.widthIn(max = 200.dp)

@Composable
private fun Subtasks(subtasks: List<Subtask>, onChange: (List<Subtask>) -> Unit) {
    var focusLast by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    fun add() {
        focusLast = true
        onChange(subtasks + Subtask(title = ""))
    }
    LaunchedEffect(subtasks.size) {
        if (focusLast && subtasks.isNotEmpty()) focus.requestFocus()
        focusLast = false
    }

    val done = subtasks.count { it.isDone }
    Column {
        SectionHeader(stringResource(R.string.subtasks) + if (subtasks.isEmpty()) "" else "  $done/${subtasks.size}")
        Group {
            subtasks.forEachIndexed { index, subtask ->
                fun replace(new: Subtask) = onChange(subtasks.toMutableList().also { it[index] = new })
                GroupItem {
                    Row(Modifier.padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        TaskCheckbox(
                            checked = subtask.isDone,
                            color = if (subtask.isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            filled = false,
                            label = subtask.title,
                            square = true,
                            onToggle = { replace(subtask.copy(isDone = !subtask.isDone)) },
                        )
                        PlainField(
                            value = subtask.title,
                            onChange = { replace(subtask.copy(title = it)) },
                            placeholder = stringResource(R.string.subtask),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (subtask.isDone) TextDecoration.LineThrough else null,
                            ),
                            modifier = Modifier.weight(1f).then(if (index == subtasks.lastIndex) Modifier.focusRequester(focus) else Modifier),
                            singleLine = true,
                            onDone = { if (subtask.title.isNotBlank()) add() },
                        )
                        IconButton({ onChange(subtasks.filterIndexed { i, _ -> i != index }) }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.delete), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
            SettingRow(stringResource(R.string.add_subtask), icon = Icons.Rounded.Add, onClick = ::add)
        }
    }
}

@Composable
private fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    val color = MaterialTheme.colorScheme.onSurface
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = style.copy(color = color),
        singleLine = singleLine,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(
            KeyboardCapitalization.Sentences, imeAction = if (onDone != null) ImeAction.Next else ImeAction.Default,
        ),
        keyboardActions = KeyboardActions(onNext = { onDone?.invoke() }),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = MaterialTheme.colorScheme.outline)
                field()
            }
        },
    )
}

@Composable
private fun TagSheet(
    all: List<Tag>,
    selected: List<Tag>,
    onToggle: (Tag) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) = AppSheet(onDismiss) {
    var name by remember { mutableStateOf("") }
    val create = {
        if (name.isNotBlank()) onCreate(name.trim().trimStart('#').replace(' ', '-'))
        name = ""
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SheetTitle(stringResource(R.string.tags))
        FlowRow(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp)) {
            all.forEach { tag ->
                AppChip(selected.any { it.id == tag.id }, { onToggle(tag) }, { Text("#${tag.name}") })
            }
        }
        AppTextField(
            name, { name = it }, stringResource(R.string.new_tag),
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { create() }),
            trailingIcon = { IconButton(create) { Icon(Icons.Rounded.Add, stringResource(R.string.add)) } },
        )
    }
}

private fun share(context: Context, task: Task) {
    val text = buildString {
        append(task.title)
        if (task.notes.isNotBlank()) append("\n\n").append(task.notes)
        task.subtasks.forEach { append(if (it.isDone) "\n[x] " else "\n[ ] ").append(it.title) }
    }
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, null))
}
