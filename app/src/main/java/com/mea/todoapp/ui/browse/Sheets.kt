package com.mea.todoapp.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.SavedFilter
import com.mea.todoapp.domain.DueRange
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Tag
import com.mea.todoapp.domain.TaskFilter
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.ui.components.AppChip
import com.mea.todoapp.ui.components.AppSheet
import com.mea.todoapp.ui.components.ColorPicker
import com.mea.todoapp.ui.components.ConfirmDialog
import com.mea.todoapp.ui.components.EmojiBadge
import com.mea.todoapp.ui.components.EmojiPicker
import com.mea.todoapp.ui.components.NameField
import com.mea.todoapp.ui.components.SheetTitle
import com.mea.todoapp.ui.components.label
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class OrganizeViewModel @Inject constructor(private val organize: OrganizeRepository) : ViewModel() {
    val lists: StateFlow<List<TaskList>> = organize.lists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tags: StateFlow<List<Tag>> = organize.tags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(list: TaskList) = viewModelScope.launch { organize.saveList(list) }
    fun delete(list: TaskList, deleteTasks: Boolean) = viewModelScope.launch { organize.deleteList(list.id, deleteTasks) }
    fun save(tag: Tag, onResult: (Boolean) -> Unit) = viewModelScope.launch { onResult(organize.saveTag(tag)) }
    fun delete(tag: Tag) = viewModelScope.launch { organize.deleteTag(tag) }
    fun saveFilter(name: String, filter: TaskFilter, id: Long) = viewModelScope.launch { organize.saveFilter(name, filter, id) }
    fun deleteFilter(id: Long) = viewModelScope.launch { organize.deleteFilter(id) }
}

@Composable
private fun EditSheet(
    title: Int,
    canSave: Boolean,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) = AppSheet(onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        SheetTitle(stringResource(title))
        Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(16.dp)) { content() }
        Row(Modifier.fillMaxWidth().padding(24.dp)) {
            if (onDelete != null) {
                TextButton(onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.weight(1f))
            Button(onSave, Modifier.height(52.dp), enabled = canSave) { Text(stringResource(R.string.save)) }
        }
    }
}

@Composable
fun ListSheet(initial: TaskList, onDismiss: () -> Unit, viewModel: OrganizeViewModel = hiltViewModel()) {
    var list by remember { mutableStateOf(initial) }
    var deleting by remember { mutableStateOf(false) }
    val isNew = initial.id == 0L
    EditSheet(
        title = if (isNew) R.string.new_list else R.string.edit_list,
        canSave = list.name.isNotBlank(),
        onSave = {
            viewModel.save(list.copy(name = list.name.trim()))
            onDismiss()
        },
        onDelete = { deleting = true }.takeIf { !isNew },
        onDismiss = onDismiss,
    ) {
        NameField(list.name, { list = list.copy(name = it) })
        Box(Modifier.fillMaxWidth(), Alignment.Center) { EmojiBadge(list.emoji, list.color, size = 84.dp) }
        ColorPicker(list.color, { list = list.copy(color = it) })
        EmojiPicker(Palette.listEmojis, list.emoji, { list = list.copy(emoji = it) })
    }
    if (deleting) {
        fun delete(withTasks: Boolean) {
            viewModel.delete(initial, withTasks)
            deleting = false
            onDismiss()
        }
        if (initial.openCount == 0) {
            ConfirmDialog(
                stringResource(R.string.delete_list_title, initial.name), stringResource(R.string.delete_list_empty_text),
                stringResource(R.string.delete), { delete(false) }, { deleting = false },
            )
        } else {
            AlertDialog(
                onDismissRequest = { deleting = false },
                title = { Text(stringResource(R.string.delete_list_title, initial.name)) },
                text = { Text(pluralStringResource(R.plurals.delete_list_text, initial.openCount, initial.openCount)) },
                confirmButton = { TextButton({ delete(false) }) { Text(stringResource(R.string.move_to_inbox)) } },
                dismissButton = {
                    TextButton({ delete(true) }) { Text(stringResource(R.string.delete_tasks_too), color = MaterialTheme.colorScheme.error) }
                },
            )
        }
    }
}

@Composable
fun TagSheet(initial: Tag, onDismiss: () -> Unit, viewModel: OrganizeViewModel = hiltViewModel()) {
    var tag by remember { mutableStateOf(initial) }
    var taken by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val isNew = initial.id == 0L
    EditSheet(
        title = if (isNew) R.string.new_tag else R.string.edit_tag,
        canSave = tag.name.isNotBlank(),
        onSave = { viewModel.save(tag) { saved -> if (saved) onDismiss() else taken = true } },
        onDelete = { deleting = true }.takeIf { !isNew },
        onDismiss = onDismiss,
    ) {
        NameField(tag.name, {
            // Tags are typed as "#name", which ends at the first space.
            tag = tag.copy(name = it.trimStart('#').replace(' ', '-'))
            taken = false
        }, error = if (taken) stringResource(R.string.name_taken) else null)
        ColorPicker(tag.color, { tag = tag.copy(color = it) })
    }
    if (deleting) {
        ConfirmDialog(
            stringResource(R.string.delete_tag_title, initial.name), stringResource(R.string.delete_tag_text),
            stringResource(R.string.delete),
            {
                viewModel.delete(initial)
                onDismiss()
            },
            { deleting = false },
        )
    }
}

@Composable
fun FilterSheet(initial: TaskFilter, saved: SavedFilter?, onDismiss: () -> Unit, viewModel: OrganizeViewModel = hiltViewModel()) {
    var name by remember { mutableStateOf(saved?.name.orEmpty()) }
    var filter by remember { mutableStateOf(initial) }
    EditSheet(
        title = if (saved == null) R.string.new_filter else R.string.edit_filter,
        canSave = name.isNotBlank() && !filter.isEmpty,
        onSave = {
            viewModel.saveFilter(name.trim(), filter, saved?.id ?: 0)
            onDismiss()
        },
        onDelete = saved?.let {
            {
                viewModel.deleteFilter(it.id)
                onDismiss()
            }
        },
        onDismiss = onDismiss,
    ) {
        NameField(name, { name = it })
        NameField(filter.query, { filter = filter.copy(query = it) }, R.string.contains_text, autoFocus = false)
        FilterCriteria(filter, { filter = it }, viewModel)
    }
}

/** The chips shared by search and saved filters. */
@Composable
fun FilterCriteria(
    filter: TaskFilter,
    onChange: (TaskFilter) -> Unit,
    viewModel: OrganizeViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    fun <T> Set<T>.toggled(item: T) = if (item in this) this - item else this + item

    Column(modifier) {
        Group(R.string.date) {
            DueRange.entries.filter { it != DueRange.ANY }.forEach { range ->
                AppChip(filter.due == range, {
                    onChange(filter.copy(due = if (filter.due == range) DueRange.ANY else range))
                }, { Text(stringResource(range.label)) })
            }
        }
        Group(R.string.priority) {
            Priority.entries.reversed().forEach { priority ->
                AppChip(priority in filter.priorities, {
                    onChange(filter.copy(priorities = filter.priorities.toggled(priority)))
                }, { Text(stringResource(priority.label)) })
            }
        }
        Group(R.string.lists) {
            AppChip(TaskFilter.INBOX in filter.lists, {
                onChange(filter.copy(lists = filter.lists.toggled(TaskFilter.INBOX)))
            }, { Text(stringResource(R.string.inbox)) })
            lists.forEach { list ->
                AppChip(list.id in filter.lists, {
                    onChange(filter.copy(lists = filter.lists.toggled(list.id)))
                }, { Text("${list.emoji} ${list.name}") })
            }
        }
        if (tags.isNotEmpty()) {
            Group(R.string.tags) {
                tags.forEach { tag ->
                    AppChip(tag.id in filter.tags, {
                        onChange(filter.copy(tags = filter.tags.toggled(tag.id)))
                    }, { Text("#${tag.name}") })
                }
            }
        }
    }
}

@Composable
private fun Group(title: Int, content: @Composable () -> Unit) = Column(Modifier.padding(bottom = 8.dp)) {
    Text(
        stringResource(title), Modifier.padding(top = 4.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

private val DueRange.label: Int
    get() = when (this) {
        DueRange.ANY -> R.string.any_date
        DueRange.OVERDUE -> R.string.overdue
        DueRange.TODAY -> R.string.today
        DueRange.WEEK -> R.string.next_seven_days
        DueRange.MONTH -> R.string.next_month_range
        DueRange.NONE -> R.string.no_date
    }
