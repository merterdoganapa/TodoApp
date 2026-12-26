package com.mea.todoapp.ui.search

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskFilter
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.browse.FilterCriteria
import com.mea.todoapp.ui.browse.FilterSheet
import com.mea.todoapp.ui.components.EmptyState
import com.mea.todoapp.ui.components.RoundAction
import com.mea.todoapp.ui.components.SelectionTopBar
import com.mea.todoapp.ui.components.TaskSection
import com.mea.todoapp.ui.components.TaskSections
import com.mea.todoapp.ui.components.pageBarColors
import com.mea.todoapp.ui.components.rememberSelection
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SearchResults(val open: List<Task> = emptyList(), val completed: List<Task> = emptyList(), val lists: List<TaskList> = emptyList())

@HiltViewModel
class SearchViewModel @Inject constructor(tasks: TaskRepository, organize: OrganizeRepository, time: TimeSource) : ViewModel() {
    private val _filter = MutableStateFlow(TaskFilter())
    val filter: StateFlow<TaskFilter> = _filter.asStateFlow()

    val results: StateFlow<SearchResults> =
        combine(_filter, tasks.openTasks, tasks.completedTasks(), organize.lists, time.now) { filter, open, completed, lists, now ->
            if (filter.isEmpty) return@combine SearchResults(lists = lists)
            SearchResults(open.filter { filter.matches(it, now) }.sortedBy(SortBy.DUE), completed.filter { filter.matches(it, now) }.take(100), lists)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

    fun setFilter(filter: TaskFilter) {
        _filter.value = filter
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val selection = rememberSelection()
    var showCriteria by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    var hadFocus by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Not again when coming back from a task: the keyboard would cover the results.
        if (!hadFocus) focus.requestFocus()
        hadFocus = true
    }

    Scaffold(
        topBar = {
            if (selection.isActive) {
                SelectionTopBar(selection, results.open, results.lists)
                return@Scaffold
            }
            TopAppBar(
                navigationIcon = {
                    RoundAction(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack, Modifier.padding(start = 8.dp))
                },
                title = {
                    TextField(
                        filter.query, { viewModel.setFilter(filter.copy(query = it)) },
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp).focusRequester(focus),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        trailingIcon = {
                            if (filter.query.isNotEmpty()) {
                                IconButton({ viewModel.setFilter(filter.copy(query = "")) }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear)) }
                            }
                        },
                        shape = CircleShape,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.card, unfocusedContainerColor = MaterialTheme.colorScheme.card,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                },
                actions = {
                    val active = filter != TaskFilter(query = filter.query)
                    BadgedBox({ if (active) Badge() }, Modifier.padding(end = 8.dp)) {
                        RoundAction(Icons.Rounded.FilterAlt, stringResource(R.string.filters), { showCriteria = !showCriteria })
                    }
                },
                colors = pageBarColors(),
            )
        },
    ) { padding ->
        TaskSections(
            sections = listOf(
                TaskSection("open", null, results.open),
                TaskSection("completed", R.string.completed, results.completed),
            ),
            selection = selection,
            onOpen = onOpenTask,
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            contentPadding = contentPadding,
            empty = {
                if (filter.isEmpty) EmptyState(Icons.Rounded.Search, stringResource(R.string.search_start_title), stringResource(R.string.search_start_text), mascot = Mood.THINK)
                else EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.search_empty_title), stringResource(R.string.search_empty_text), mascot = Mood.ASLEEP)
            },
        ) {
            if (showCriteria) {
                item(key = "criteria") {
                    FilterCriteria(filter, viewModel::setFilter, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
            if (!filter.isEmpty) {
                item(key = "save") {
                    TextButton({ saving = true }, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.save_as_filter)) }
                }
            }
        }
    }
    if (saving) FilterSheet(filter, null, { saving = false })
}
