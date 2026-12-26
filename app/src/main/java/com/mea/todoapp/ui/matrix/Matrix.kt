package com.mea.todoapp.ui.matrix

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Quadrant
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.quadrant
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.MetaText
import com.mea.todoapp.ui.components.TaskCheckbox
import com.mea.todoapp.ui.components.dueColor
import com.mea.todoapp.ui.components.readable
import com.mea.todoapp.ui.editor.LocalQuickAdd
import com.mea.todoapp.ui.editor.QuickAddDefaults
import com.mea.todoapp.ui.editor.QuickAddRequest
import com.mea.todoapp.ui.theme.LocalTaskColors
import com.mea.todoapp.ui.theme.card
import com.mea.todoapp.ui.theme.isDark
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MatrixViewModel @Inject constructor(tasks: TaskRepository) : ViewModel() {
    val tasks: StateFlow<List<Task>> = tasks.openTasks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** Eisenhower matrix. Importance comes from the priority, urgency from the due date, so it needs no upkeep. */
@Composable
fun MatrixScreen(
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
    viewModel: MatrixViewModel = hiltViewModel(),
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val today = LocalNow.current.toLocalDate()
    val quadrants = remember(tasks, today) { tasks.sortedBy(SortBy.DUE).groupBy { it.quadrant(today) } }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.matrix), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).navigationBarsPadding().padding(horizontal = 12.dp).padding(bottom = 4.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.matrix_hint),
                Modifier.padding(horizontal = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(Quadrant.DO to Quadrant.SCHEDULE, Quadrant.DELEGATE to Quadrant.DROP).forEach { (left, right) ->
                Row(Modifier.fillMaxWidth().weight(1f).padding(bottom = 4.dp), Arrangement.spacedBy(8.dp)) {
                    QuadrantBox(left, quadrants[left].orEmpty(), today, onOpenTask, Modifier.weight(1f))
                    QuadrantBox(right, quadrants[right].orEmpty(), today, onOpenTask, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuadrantBox(quadrant: Quadrant, tasks: List<Task>, today: LocalDate, onOpenTask: (Long) -> Unit, modifier: Modifier) {
    val priorities = LocalTaskColors.current
    val color = when (quadrant) {
        Quadrant.DO -> priorities.high
        Quadrant.SCHEDULE -> priorities.medium
        Quadrant.DELEGATE -> priorities.low
        Quadrant.DROP -> priorities.none
    }
    val quickAdd = LocalQuickAdd.current
    val actions = LocalTaskActions.current
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(color.copy(alpha = if (MaterialTheme.colorScheme.isDark) 0.16f else 0.1f).compositeOver(MaterialTheme.colorScheme.card)),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).background(color, CircleShape), Alignment.Center) {
                Icon(quadrant.icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.card)
            }
            Spacer(Modifier.weight(1f))
            IconButton({
                val defaults = QuickAddDefaults(
                    date = today.takeIf { quadrant == Quadrant.DO || quadrant == Quadrant.DELEGATE },
                    priority = when (quadrant) {
                        Quadrant.DO -> Priority.HIGH
                        Quadrant.SCHEDULE -> Priority.MEDIUM
                        Quadrant.DELEGATE -> Priority.LOW
                        Quadrant.DROP -> Priority.NONE
                    },
                )
                quickAdd.openWith = QuickAddRequest(defaults, "")
            }) { Icon(Icons.Rounded.Add, stringResource(R.string.add_task), tint = readable(color)) }
        }
        Column(Modifier.padding(start = 14.dp, end = 12.dp, bottom = 8.dp)) {
            Text(
                stringResource(quadrant.title), style = MaterialTheme.typography.titleMedium, color = readable(color),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(quadrant.subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (tasks.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(16.dp), Alignment.Center) {
                Text(
                    stringResource(R.string.matrix_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        LazyColumn {
            items(tasks, key = { it.id }) { task ->
                var checked by remember(task.isCompleted) { mutableStateOf(false) }
                Row(Modifier.animateItem().clickable { onOpenTask(task.id) }.padding(end = 10.dp)) {
                    TaskCheckbox(
                        checked, priorities.of(task.priority), task.priority > Priority.NONE, task.title,
                        {
                            if (!checked) {
                                checked = true
                                actions.toggle(task)
                            }
                        },
                        Modifier.size(44.dp),
                    )
                    Column(Modifier.weight(1f).padding(vertical = 11.dp)) {
                        Text(task.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        task.dueDate?.let {
                            MetaText(DateFormats.dateTime(context, it, task.dueTime, today), dueColor(task, LocalNow.current))
                        }
                    }
                }
            }
        }
    }
}

private val Quadrant.icon: ImageVector
    get() = when (this) {
        Quadrant.DO -> Icons.Rounded.Bolt
        Quadrant.SCHEDULE -> Icons.Rounded.Event
        Quadrant.DELEGATE -> Icons.Rounded.RocketLaunch
        Quadrant.DROP -> Icons.Rounded.HourglassEmpty
    }

private val Quadrant.title: Int
    get() = when (this) {
        Quadrant.DO -> R.string.quadrant_do
        Quadrant.SCHEDULE -> R.string.quadrant_schedule
        Quadrant.DELEGATE -> R.string.quadrant_delegate
        Quadrant.DROP -> R.string.quadrant_drop
    }

private val Quadrant.subtitle: Int
    get() = when (this) {
        Quadrant.DO -> R.string.quadrant_do_text
        Quadrant.SCHEDULE -> R.string.quadrant_schedule_text
        Quadrant.DELEGATE -> R.string.quadrant_delegate_text
        Quadrant.DROP -> R.string.quadrant_drop_text
    }
