package com.mea.todoapp.ui.templates

import androidx.annotation.ArrayRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.TemplateRepository
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.Template
import com.mea.todoapp.domain.TemplateTask
import com.mea.todoapp.domain.parseTemplate
import com.mea.todoapp.sound.Sound
import com.mea.todoapp.sound.Sounds
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.Message
import com.mea.todoapp.ui.TaskActions
import com.mea.todoapp.ui.components.AppSheet
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.ChoiceRow
import com.mea.todoapp.ui.components.ConfirmDialog
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.EmojiBadge
import com.mea.todoapp.ui.components.EmptyRow
import com.mea.todoapp.ui.components.Group
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.components.NameDialog
import com.mea.todoapp.ui.components.NameField
import com.mea.todoapp.ui.components.RescheduleSheet
import com.mea.todoapp.ui.components.SectionHeader
import com.mea.todoapp.ui.components.SettingRow
import com.mea.todoapp.ui.components.SheetTitle
import com.mea.todoapp.ui.components.ValuePill
import com.mea.todoapp.ui.components.groupRow
import com.mea.todoapp.ui.theme.ColoredTheme
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Templates that ship with the app. */
private enum class Ready(@param:ArrayRes val lines: Int, val emoji: String, val color: Int) {
    CLEANING(R.array.template_cleaning, "🧹", 8),
    HOLIDAY(R.array.template_holiday, "🧳", 1),
    EXAM(R.array.template_exam, "🎓", 2),
    TALK(R.array.template_talk, "📊", 4),
    GUESTS(R.array.template_guests, "🫖", 5),
    LAZY(R.array.template_lazy, "🦥", 0),
}

/** Where the tasks of a template go. */
private sealed interface Target {
    data object NewList : Target
    data class Existing(val list: TaskList?) : Target
}

@HiltViewModel
class TemplatesViewModel @Inject constructor(
    private val repository: TemplateRepository,
    private val organize: OrganizeRepository,
    private val actions: TaskActions,
    private val sounds: Sounds,
) : ViewModel() {
    /** Null until they are loaded. */
    val templates: StateFlow<List<Template>?> = repository.templates.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val lists: StateFlow<List<TaskList>> = organize.lists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(list: TaskList, name: String, withCompleted: Boolean) = viewModelScope.launch {
        repository.saveList(list, name.trim(), withCompleted)
        actions.show(Message.Text(R.string.template_saved))
    }

    fun rename(template: Template, name: String) = viewModelScope.launch { repository.save(template.copy(name = name)) }

    fun delete(template: Template) = viewModelScope.launch {
        repository.delete(template.id)
        actions.show(Message.Text(R.string.template_deleted) { repository.save(template) })
    }

    fun use(template: Template, tasks: List<TemplateTask>, list: TaskList?, isNewList: Boolean, start: LocalDate?, onDone: (Long?) -> Unit) = viewModelScope.launch {
        val used = repository.use(template, tasks, list, isNewList, start)
        sounds.play(Sound.HABIT_TICK)
        actions.show(Message.Count(R.plurals.template_used, used.tasks.size) { repository.takeBack(used) })
        onDone(used.listId)
    }
}

@Composable
fun TemplatesScreen(contentPadding: PaddingValues, onBack: () -> Unit, onOpenList: (Long?) -> Unit, viewModel: TemplatesViewModel = hiltViewModel()) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    var using by remember { mutableStateOf<Template?>(null) }
    val hasMascot = LocalSettings.current.mascot
    val ready = Ready.entries.filter { hasMascot || it != Ready.LAZY }.map { parseTemplate(stringArrayResource(it.lines).toList(), it.emoji, Palette.colors[it.color]) }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.templates), onBack) }) { padding ->
        val own = templates ?: return@Scaffold
        LazyColumn(Modifier.padding(top = padding.calculateTopPadding()), contentPadding = contentPadding) {
            item(key = "own") { SectionHeader(stringResource(R.string.templates_own), count = own.size) }
            if (own.isEmpty()) {
                item(key = "none") { EmptyRow(Icons.Rounded.ContentPaste, stringResource(R.string.templates_empty_title), stringResource(R.string.templates_empty_text)) }
            }
            itemsIndexed(own, key = { _, template -> template.id }) { index, template ->
                Row(
                    Modifier.animateItem().groupRow(index == 0, index == own.lastIndex).clickable { using = template }.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) {
                    EmojiBadge(template.emoji, template.color)
                    Column(Modifier.weight(1f)) {
                        Text(template.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(template.describe(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item(key = "ready") { SectionHeader(stringResource(R.string.templates_ready)) }
            itemsIndexed(ready.chunked(2), key = { index, _ -> "ready:$index" }) { _, pair ->
                // Both as high as the higher one.
                Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp).height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                    pair.forEach { ReadyCard(it, Modifier.weight(1f).fillMaxHeight()) { using = it } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    using?.let { template ->
        val lists by viewModel.lists.collectAsStateWithLifecycle()
        UseTemplateSheet(
            template, lists, { using = null },
            onRename = { viewModel.rename(template, it) },
            onDelete = { viewModel.delete(template) },
        ) { tasks, target, start ->
            viewModel.use(template, tasks, (target as? Target.Existing)?.list, target == Target.NewList, start, onOpenList)
            using = null
        }
    }
}

/** "8 tasks · 1 h 30 min" */
@Composable
private fun Template.describe(): String = listOfNotNull(
    pluralStringResource(R.plurals.tasks_count, tasks.size, tasks.size),
    minutes.takeIf { it > 0 }?.let { DateFormats.duration(LocalContext.current, it) },
).joinToString(" · ")

@Composable
private fun ReadyCard(template: Template, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.card).clickable(onClick = onClick).padding(16.dp),
    Arrangement.spacedBy(4.dp),
) {
    EmojiBadge(template.emoji, template.color, Modifier.padding(bottom = 8.dp), 48.dp)
    Text(template.name, style = MaterialTheme.typography.titleMedium)
    Text(template.describe(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun UseTemplateSheet(
    template: Template,
    lists: List<TaskList>,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onUse: (List<TemplateTask>, Target, LocalDate?) -> Unit,
) {
    val context = LocalContext.current
    val today = LocalNow.current.toLocalDate()
    // By position: a template may have the same task twice.
    val dropped = remember { mutableStateListOf<Int>() }
    var target by remember { mutableStateOf(if (template.tasks.size == 1) Target.Existing(null) else Target.NewList) }
    var start by remember { mutableStateOf<LocalDate?>(today) }
    var choosingStart by remember { mutableStateOf(false) }
    var choosingTarget by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val chosen = template.tasks.filterIndexed { index, _ -> index !in dropped }

    AppSheet(onDismiss) {
        ColoredTheme(template.color) {
            Column(Modifier.navigationBarsPadding()) {
                Row(Modifier.padding(start = 24.dp, end = 12.dp, bottom = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    EmojiBadge(template.emoji, template.color, size = 52.dp)
                    Column(Modifier.weight(1f)) {
                        Text(template.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(template.describe(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (template.id != 0L) {
                        IconButton({ renaming = true }) { Icon(Icons.Rounded.Edit, stringResource(R.string.rename)) }
                        IconButton({ deleting = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
                    }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    template.tasks.withIndex().groupBy { it.value.section }.forEach { (section, tasks) ->
                        if (section != null) {
                            Text(
                                section, Modifier.padding(start = 24.dp, top = 14.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        tasks.forEach { (index, task) ->
                            val isChosen = index !in dropped
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .toggleable(isChosen, role = Role.Checkbox) { if (it) dropped -= index else dropped += index }
                                    .heightIn(min = 44.dp)
                                    .padding(horizontal = 24.dp),
                                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                            ) {
                                Checkbox(isChosen, null)
                                Text(
                                    task.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                                    color = if (isChosen) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val date = task.day?.let { start?.plusDays(it.toLong()) }
                                val facts = listOfNotNull(date?.let { DateFormats.date(context, it, today) }, task.duration?.let { DateFormats.duration(context, it) })
                                Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Group(Modifier.padding(top = 12.dp)) {
                    if (template.hasDates) {
                        SettingRow(
                            stringResource(R.string.template_start), icon = Icons.Rounded.CalendarMonth, onClick = { choosingStart = true },
                            trailing = { ValuePill(start?.let { DateFormats.date(context, it, today) } ?: stringResource(R.string.no_date), MaterialTheme.colorScheme.primary) },
                        )
                    }
                    SettingRow(
                        stringResource(R.string.template_target), icon = Icons.Rounded.FolderOpen, onClick = { choosingTarget = true },
                        trailing = {
                            val list = (target as? Target.Existing)?.list
                            ValuePill(
                                when {
                                    target == Target.NewList -> stringResource(R.string.new_list)
                                    list == null -> stringResource(R.string.inbox)
                                    else -> "${list.emoji} ${list.name}"
                                },
                                list?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary, Modifier.width(IntrinsicSize.Max),
                            )
                        },
                    )
                }
                Button({ onUse(chosen, target, start) }, Modifier.fillMaxWidth().padding(16.dp).height(54.dp), enabled = chosen.isNotEmpty()) {
                    Text(pluralStringResource(R.plurals.add_tasks, chosen.size, chosen.size))
                }
            }
        }
    }
    if (choosingStart) RescheduleSheet(start, { start = it }, { choosingStart = false })
    if (choosingTarget) TargetSheet(template, lists, target, { target = it }, { choosingTarget = false })
    if (renaming) {
        NameDialog(R.string.rename, template.name, { renaming = false }) {
            onRename(it)
            onDismiss()
        }
    }
    if (deleting) {
        ConfirmDialog(
            stringResource(R.string.delete_list_title, template.name), stringResource(R.string.template_delete_text), stringResource(R.string.delete),
            {
                onDelete()
                onDismiss()
            },
            { deleting = false },
        )
    }
}

@Composable
private fun TargetSheet(template: Template, lists: List<TaskList>, current: Target, onSelect: (Target) -> Unit, onDismiss: () -> Unit) = AppSheet(onDismiss) {
    fun pick(target: Target) {
        onSelect(target)
        onDismiss()
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SheetTitle(stringResource(R.string.template_target))
        ChoiceRow(stringResource(R.string.new_list_named, template.name), current == Target.NewList, { pick(Target.NewList) }, leading = { EmojiBadge(template.emoji, template.color, size = 40.dp) })
        ChoiceRow(
            stringResource(R.string.inbox), current == Target.Existing(null), { pick(Target.Existing(null)) },
            leading = { IconBadge(Icons.Rounded.FolderOpen, MaterialTheme.colorScheme.primary) },
        )
        lists.forEach { list ->
            ChoiceRow(list.name, (current as? Target.Existing)?.list?.id == list.id, { pick(Target.Existing(list)) }, leading = { EmojiBadge(list.emoji, list.color, size = 40.dp) })
        }
    }
}

/** Keeps a list to be used again. */
@Composable
fun SaveTemplateSheet(list: TaskList, open: Int, completed: Int, viewModel: TemplatesViewModel = hiltViewModel(), onDismiss: () -> Unit) = AppSheet(onDismiss) {
    var name by remember { mutableStateOf(list.name) }
    // A packing list that is done has nothing else to offer.
    var withCompleted by remember { mutableStateOf(open == 0) }
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        SheetTitle(stringResource(R.string.save_as_template))
        Text(
            stringResource(R.string.template_save_text), Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.padding(horizontal = 24.dp)) { NameField(name, { name = it }) }
        if (completed > 0) {
            Group(Modifier.padding(top = 12.dp)) {
                SettingRow(
                    stringResource(R.string.template_with_completed), icon = Icons.Rounded.TaskAlt, onClick = { withCompleted = !withCompleted },
                    trailing = { Switch(withCompleted, null) },
                )
            }
        }
        Button(
            {
                viewModel.save(list, name, withCompleted)
                onDismiss()
            },
            Modifier.fillMaxWidth().padding(24.dp).height(54.dp), enabled = name.isNotBlank() && (open > 0 || withCompleted && completed > 0),
        ) { Text(stringResource(R.string.save)) }
    }
}
