package com.mea.todoapp.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInbox
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.mea.todoapp.R
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.SavedFilter
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Tag
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.browse.FilterSheet
import com.mea.todoapp.ui.browse.ListSheet
import com.mea.todoapp.ui.browse.TagSheet
import com.mea.todoapp.ui.components.AppMenu
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.EmojiBadge
import com.mea.todoapp.ui.components.EmptyState
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.components.NameDialog
import com.mea.todoapp.ui.components.RoundAction
import com.mea.todoapp.ui.components.SelectionTopBar
import com.mea.todoapp.ui.components.SortMenu
import com.mea.todoapp.ui.components.TaskSection
import com.mea.todoapp.ui.components.TaskSections
import com.mea.todoapp.ui.components.rememberSelection
import com.mea.todoapp.ui.components.toSections
import com.mea.todoapp.ui.editor.LocalQuickAdd
import com.mea.todoapp.ui.editor.QuickAddDefaults
import com.mea.todoapp.ui.editor.QuickAddHere
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.nav.ListKind
import com.mea.todoapp.ui.nav.TaskListRoute
import com.mea.todoapp.ui.templates.SaveTemplateSheet
import com.mea.todoapp.ui.theme.ColoredTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskListState(
    val tasks: List<Task> = emptyList(),
    val completed: List<Task> = emptyList(),
    val sort: SortBy = SortBy.MANUAL,
    val lists: List<TaskList> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val filters: List<SavedFilter> = emptyList(),
    /** Those of the list that is shown. */
    val sections: List<ListSection> = emptyList(),
    val isBoard: Boolean = false,
    val isLoaded: Boolean = false,
)

@HiltViewModel
class TaskListViewModel @Inject constructor(
    savedState: SavedStateHandle,
    tasks: TaskRepository,
    private val organize: OrganizeRepository,
    time: TimeSource,
    private val settings: SettingsRepository,
) : ViewModel() {
    val route = savedState.toRoute<TaskListRoute>()
    private val sortKey = "${route.kind}_${route.id}"
    private val defaultSort = if (route.kind == ListKind.LIST || route.kind == ListKind.INBOX) SortBy.MANUAL else SortBy.DUE

    /** Everything but the tasks. */
    private val organized = combine(
        organize.lists, organize.tags, organize.filters, organize.sections, settings.isBoard(route.id),
    ) { lists, tags, filters, sections, isBoard ->
        val isList = route.kind == ListKind.LIST
        TaskListState(
            lists = lists,
            tags = tags,
            filters = filters,
            sections = if (isList) sections.filter { it.listId == route.id } else emptyList(),
            isBoard = isList && isBoard,
        )
    }

    val state: StateFlow<TaskListState> = combine(
        tasks.openTasks, tasks.completedTasks(limit = 200), settings.sort(sortKey, defaultSort), organized, time.now,
    ) { open, completed, sort, organized, now ->
        val filter = organized.filters.firstOrNull { it.id == route.id }
        fun belongs(task: Task) = belongs(task, filter, now)
        organized.copy(
            // Cards stand where they were put.
            tasks = open.filter(::belongs).sortedBy(if (organized.isBoard) SortBy.MANUAL else sort),
            completed = if (route.kind == ListKind.ALL) emptyList() else completed.filter(::belongs).take(50),
            sort = sort,
            isLoaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskListState())

    private fun belongs(task: Task, filter: SavedFilter?, now: LocalDateTime): Boolean = when (route.kind) {
        ListKind.INBOX -> task.list == null
        ListKind.ALL -> true
        ListKind.LIST -> task.list?.id == route.id
        ListKind.TAG -> task.tags.any { it.id == route.id }
        ListKind.FILTER -> filter != null && !task.isCompleted && filter.filter.matches(task, now)
    }

    fun setSort(sort: SortBy) = viewModelScope.launch { settings.setSort(sortKey, sort) }

    fun setBoard(isBoard: Boolean) = viewModelScope.launch { settings.setBoard(route.id, isBoard) }

    fun addSections(names: List<String>) = viewModelScope.launch { names.forEach { organize.addSection(route.id, it) } }

    fun rename(section: ListSection, name: String) = viewModelScope.launch { organize.saveSection(section.copy(name = name)) }

    fun move(section: ListSection, by: Int) = viewModelScope.launch { organize.moveSection(section, by) }

    fun delete(section: ListSection) = viewModelScope.launch { organize.deleteSection(section.id) }
}

@Composable
fun TaskListScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
    viewModel: TaskListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val route = viewModel.route
    val list = state.lists.firstOrNull { route.kind == ListKind.LIST && it.id == route.id }
    val tag = state.tags.firstOrNull { route.kind == ListKind.TAG && it.id == route.id }
    val filter = state.filters.firstOrNull { route.kind == ListKind.FILTER && it.id == route.id }
    val selection = rememberSelection()
    val actions = LocalTaskActions.current
    var editing by remember { mutableStateOf(false) }
    var addingSection by remember { mutableStateOf(false) }
    var savingTemplate by remember { mutableStateOf(false) }

    // Deleted from its own edit sheet.
    val isGone = state.isLoaded && route.kind !in listOf(ListKind.INBOX, ListKind.ALL) && list == null && tag == null && filter == null
    LaunchedEffect(isGone) { if (isGone) onBack() }
    val color = list?.color ?: tag?.color
    val board = rememberLazyListState()
    // On a board a new task goes to the column in front.
    val front by remember { derivedStateOf { board.firstVisibleItemIndex } }
    val frontSection = if (!state.isBoard) null else {
        val hasLoose = state.sections.isEmpty() || state.tasks.any { task -> state.sections.none { it.id == task.sectionId } }
        state.sections.getOrNull(if (hasLoose) front - 1 else front)
    }
    val defaults = QuickAddDefaults(listId = list?.id, tag = tag, section = frontSection)
    QuickAddHere(defaults, color)
    val quickAdd = LocalQuickAdd.current
    val sectionMenu: @Composable (ListSection) -> Unit = { section ->
        SectionMenu(
            section, section == state.sections.first(), section == state.sections.last(), state.isBoard,
            { viewModel.rename(section, it) }, { viewModel.move(section, it) }, { viewModel.delete(section) },
        )
    }

    val title = when (route.kind) {
        ListKind.INBOX -> stringResource(R.string.inbox)
        ListKind.ALL -> stringResource(R.string.all_tasks)
        ListKind.LIST -> list?.name.orEmpty()
        ListKind.TAG -> tag?.let { "#${it.name}" }.orEmpty()
        ListKind.FILTER -> filter?.name.orEmpty()
    }
    val listState = rememberLazyListState()
    val titleGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    ColoredTheme(color) {
        Scaffold(
            topBar = {
                if (selection.isActive) {
                    SelectionTopBar(selection, state.tasks, state.lists)
                } else {
                    BackTopBar(if (titleGone || state.isBoard) title else "", onBack) {
                        if (list != null) {
                            RoundAction(
                                if (state.isBoard) Icons.Rounded.ViewAgenda else Icons.Rounded.ViewColumn,
                                stringResource(if (state.isBoard) R.string.show_list else R.string.show_board),
                                { viewModel.setBoard(!state.isBoard) },
                            )
                        }
                        if (!state.isBoard) {
                            SortMenu(state.sort, { viewModel.setSort(it) }) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.sort), Modifier.size(22.dp))
                            }
                        }
                        if (list != null) {
                            ListMenu({ editing = true }, { addingSection = true }, { savingTemplate = true })
                        } else if (tag != null || filter != null) {
                            RoundAction(Icons.Rounded.Edit, stringResource(R.string.edit), { editing = true })
                        }
                    }
                }
            },
        ) { padding ->
            if (!state.isLoaded) return@Scaffold
            if (state.isBoard) {
                val usual = stringArrayResource(R.array.usual_sections).toList()
                Board(
                    state.sections, state.tasks, state.completed, board, contentPadding, onOpenTask,
                    onAdd = { quickAdd.open(defaults.copy(section = it)) },
                    onAddSection = { addingSection = true },
                    onAddUsualSections = { viewModel.addSections(usual) },
                    Modifier.padding(top = padding.calculateTopPadding()),
                    menu = sectionMenu,
                )
                return@Scaffold
            }
            TaskSections(
                sections = state.toSections { section ->
                    IconButton({ quickAdd.open(defaults.copy(section = section)) }) {
                        Icon(Icons.Rounded.Add, stringResource(R.string.add_task), tint = MaterialTheme.colorScheme.primary)
                    }
                    sectionMenu(section)
                } + TaskSection("completed", R.string.completed, state.completed, startCollapsed = true),
                selection = selection,
                onOpen = onOpenTask,
                modifier = Modifier.padding(top = padding.calculateTopPadding()),
                contentPadding = contentPadding,
                listState = listState,
                showList = route.kind != ListKind.LIST && route.kind != ListKind.INBOX,
                onReorder = if (state.sort == SortBy.MANUAL) actions::reorder else null,
                empty = {
                    EmptyState(Icons.Rounded.TaskAlt, stringResource(R.string.list_empty_title), stringResource(R.string.list_empty_text), mascot = Mood.COOL)
                },
            ) {
                item(key = "title") {
                    ListTitle(title, state.tasks.size) {
                        val accent = MaterialTheme.colorScheme.primary
                        when (route.kind) {
                            ListKind.LIST -> list?.let { EmojiBadge(it.emoji, it.color, size = 60.dp) }
                            ListKind.INBOX -> IconBadge(Icons.Rounded.Inbox, accent, size = 60.dp)
                            ListKind.ALL -> IconBadge(Icons.Rounded.AllInbox, accent, size = 60.dp)
                            ListKind.TAG -> IconBadge(Icons.AutoMirrored.Rounded.Label, accent, size = 60.dp)
                            ListKind.FILTER -> IconBadge(Icons.Rounded.FilterAlt, accent, size = 60.dp)
                        }
                    }
                }
            }
        }
    }

    if (addingSection) NameDialog(R.string.add_section, "", { addingSection = false }) { viewModel.addSections(listOf(it)) }
    if (savingTemplate && list != null) SaveTemplateSheet(list, state.tasks.size, state.completed.size) { savingTemplate = false }
    if (editing) {
        val close = { editing = false }
        when {
            list != null -> ListSheet(list, close)
            tag != null -> TagSheet(tag, close)
            filter != null -> FilterSheet(filter.filter, filter, close)
        }
    }
}

/** With sections, their headings take the place of those that the sort order brings. */
@Composable
private fun TaskListState.toSections(action: @Composable (ListSection) -> Unit): List<TaskSection> {
    if (sections.isEmpty()) return tasks.toSections(sort, LocalNow.current)
    val known = sections.map { it.id }.toSet()
    val canReorder = sort == SortBy.MANUAL
    return listOf(TaskSection("all", null, tasks.filter { it.sectionId !in known }, canReorder = canReorder)) + sections.map { section ->
        TaskSection(
            "section:${section.id}", null, tasks.filter { it.sectionId == section.id },
            action = { action(section) }, name = section.name, showEmpty = true, canReorder = canReorder,
        )
    }
}

@Composable
private fun ListMenu(onEdit: () -> Unit, onAddSection: () -> Unit, onSaveTemplate: () -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    RoundAction(Icons.Rounded.MoreVert, stringResource(R.string.more), { open = true })
    AppMenu(open, { open = false }) {
        @Composable
        fun item(text: Int, icon: ImageVector, action: () -> Unit) = DropdownMenuItem(
            { Text(stringResource(text)) },
            {
                open = false
                action()
            },
            leadingIcon = { Icon(icon, null) },
        )
        item(R.string.edit_list, Icons.Rounded.Edit, onEdit)
        item(R.string.add_section, Icons.AutoMirrored.Rounded.PlaylistAdd, onAddSection)
        item(R.string.save_as_template, Icons.Rounded.ContentPaste, onSaveTemplate)
    }
}

@Composable
private fun ListTitle(title: String, open: Int, badge: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    badge()
    Column {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            pluralStringResource(R.plurals.tasks_count, open, open),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
