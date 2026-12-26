package com.mea.todoapp.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.domain.Task
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.ConfirmDialog
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.EmptyState
import com.mea.todoapp.ui.components.SectionHeader
import com.mea.todoapp.ui.components.TaskRow
import com.mea.todoapp.ui.components.groupRow
import com.mea.todoapp.ui.mascot.Mood
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HistoryViewModel @Inject constructor(private val repository: TaskRepository) : ViewModel() {
    val completed: StateFlow<List<Task>?> =
        repository.completedTasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val trash: StateFlow<List<Task>?> =
        repository.trash.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun restore(task: Task) = viewModelScope.launch { repository.restore(listOf(task.id)) }
    fun deleteForever(tasks: List<Task>) = viewModelScope.launch { repository.deleteForever(tasks.map { it.id }) }
}

@Composable
fun CompletedScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val completed by viewModel.completed.collectAsStateWithLifecycle()
    val actions = LocalTaskActions.current
    val context = LocalContext.current
    val today = LocalNow.current.toLocalDate()
    Scaffold(topBar = { BackTopBar(stringResource(R.string.completed), onBack) }) { padding ->
        val tasks = completed ?: return@Scaffold
        val byDay = remember(tasks) { tasks.groupBy { it.completedAt?.atZone(ZoneId.systemDefault())?.toLocalDate() } }
        LazyColumn(Modifier.padding(top = padding.calculateTopPadding()), contentPadding = contentPadding) {
            if (tasks.isEmpty()) {
                item { EmptyState(Icons.Rounded.TaskAlt, stringResource(R.string.completed_empty_title), stringResource(R.string.completed_empty_text), mascot = Mood.ASLEEP) }
            }
            byDay.forEach { (day, dayTasks) ->
                item(key = "day:$day") {
                    SectionHeader(day?.let { DateFormats.date(context, it, today) }.orEmpty(), Modifier.animateItem(), dayTasks.size)
                }
                itemsIndexed(dayTasks, key = { _, task -> task.id }) { index, task ->
                    TaskRow(
                        task, { actions.toggle(task) }, { onOpenTask(task.id) },
                        Modifier.animateItem().groupRow(index == 0, index == dayTasks.lastIndex), showDate = false,
                    )
                }
            }
        }
    }
}

@Composable
fun TrashScreen(contentPadding: PaddingValues, onBack: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val trash by viewModel.trash.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<List<Task>?>(null) }
    Scaffold(
        topBar = {
            BackTopBar(stringResource(R.string.trash), onBack) {
                if (!trash.isNullOrEmpty()) TextButton({ deleting = trash }) { Text(stringResource(R.string.empty_trash)) }
            }
        },
    ) { padding ->
        val tasks = trash ?: return@Scaffold
        LazyColumn(Modifier.padding(top = padding.calculateTopPadding()), contentPadding = contentPadding) {
            if (tasks.isEmpty()) {
                item { EmptyState(Icons.Rounded.DeleteOutline, stringResource(R.string.trash_empty_title), stringResource(R.string.trash_hint), mascot = Mood.COOL) }
            } else {
                item {
                    Text(
                        stringResource(R.string.trash_hint),
                        Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(tasks, key = { _, task -> task.id }) { index, task ->
                Row(
                    Modifier.fillMaxWidth().animateItem().groupRow(index == 0, index == tasks.lastIndex).padding(start = 18.dp, end = 6.dp),
                    Arrangement.spacedBy(4.dp),
                    Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        Text(task.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        task.list?.let {
                            Text("${it.emoji} ${it.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton({ viewModel.restore(task) }) { Icon(Icons.Rounded.RestoreFromTrash, stringResource(R.string.restore)) }
                    IconButton({ deleting = listOf(task) }) {
                        Icon(Icons.Rounded.DeleteForever, stringResource(R.string.delete_forever), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    deleting?.let { tasks ->
        ConfirmDialog(
            title = stringResource(R.string.delete_forever),
            text = pluralStringResource(R.plurals.delete_forever_text, tasks.size, tasks.size),
            confirm = stringResource(R.string.delete),
            onConfirm = { viewModel.deleteForever(tasks) },
            onDismiss = { deleting = null },
        )
    }
}
