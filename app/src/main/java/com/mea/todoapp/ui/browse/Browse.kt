package com.mea.todoapp.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInbox
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.AchievementRepository
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.SavedFilter
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.domain.Belongings
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Tag
import com.mea.todoapp.domain.TaskFilter
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.achievements.AchievementsTile
import com.mea.todoapp.ui.components.CountPill
import com.mea.todoapp.ui.components.DragHandle
import com.mea.todoapp.ui.components.EmojiBadge
import com.mea.todoapp.ui.components.FitText
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.components.RoundAction
import com.mea.todoapp.ui.components.ScreenHeader
import com.mea.todoapp.ui.components.SectionHeader
import com.mea.todoapp.ui.components.groupRow
import com.mea.todoapp.ui.components.moved
import com.mea.todoapp.ui.components.rememberReorderState
import com.mea.todoapp.ui.components.reorderable
import com.mea.todoapp.ui.editor.QuickAddDefaults
import com.mea.todoapp.ui.editor.QuickAddHere
import com.mea.todoapp.ui.mascot.RoomTile
import com.mea.todoapp.ui.nav.AchievementsRoute
import com.mea.todoapp.ui.nav.CompletedRoute
import com.mea.todoapp.ui.nav.ListKind
import com.mea.todoapp.ui.nav.MatrixRoute
import com.mea.todoapp.ui.nav.RoomRoute
import com.mea.todoapp.ui.nav.SearchRoute
import com.mea.todoapp.ui.nav.SettingsRoute
import com.mea.todoapp.ui.nav.StatsRoute
import com.mea.todoapp.ui.nav.TaskListRoute
import com.mea.todoapp.ui.nav.TemplatesRoute
import com.mea.todoapp.ui.nav.TrashRoute
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BrowseState(
    val lists: List<TaskList> = emptyList(),
    val tags: List<Pair<Tag, Int>> = emptyList(),
    val filters: List<SavedFilter> = emptyList(),
    val inboxCount: Int = 0,
    val allCount: Int = 0,
    val isLoaded: Boolean = false,
)

@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val organize: OrganizeRepository,
    tasks: TaskRepository,
    achievements: AchievementRepository,
    belongings: BelongingsStore,
) : ViewModel() {
    val unlocked: StateFlow<Int> = achievements.unlocked.map { it.size }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val belongings: StateFlow<Belongings?> = belongings.belongings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val state: StateFlow<BrowseState> =
        combine(organize.lists, organize.tags, organize.filters, tasks.openTasks) { lists, tags, filters, open ->
            BrowseState(
                lists = lists,
                tags = tags.map { tag -> tag to open.count { task -> task.tags.any { it.id == tag.id } } },
                filters = filters,
                inboxCount = open.count { it.list == null },
                allCount = open.size,
                isLoaded = true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrowseState())

    fun reorder(ids: List<Long>) = viewModelScope.launch { organize.reorderLists(ids) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(contentPadding: PaddingValues, onNavigate: (Any) -> Unit, viewModel: BrowseViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val unlocked by viewModel.unlocked.collectAsStateWithLifecycle()
    val belongings by viewModel.belongings.collectAsStateWithLifecycle()
    var addingList by remember { mutableStateOf(false) }
    var addingTag by remember { mutableStateOf(false) }
    var addingFilter by remember { mutableStateOf(false) }
    QuickAddHere(QuickAddDefaults())

    val listState = rememberLazyListState()
    var order by remember { mutableStateOf<List<TaskList>?>(null) }
    LaunchedEffect(state.lists) { order = null }
    val lists = order ?: state.lists
    val reorder = rememberReorderState(
        list = listState,
        canMoveTo = { _, key -> lists.any { "list:${it.id}" == key } },
        onMove = { from, to -> order = lists.moved(lists.indexOfFirst { "list:${it.id}" == from }, lists.indexOfFirst { "list:${it.id}" == to }) },
        onDrop = { order?.let { tasks -> viewModel.reorder(tasks.map { it.id }) } },
    )

    Scaffold(
        topBar = {
            ScreenHeader(stringResource(R.string.lists)) {
                RoundAction(Icons.Rounded.Search, stringResource(R.string.search), { onNavigate(SearchRoute) })
                RoundAction(Icons.Rounded.Settings, stringResource(R.string.settings), { onNavigate(SettingsRoute) })
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(top = padding.calculateTopPadding()), listState, contentPadding) {
            item(key = "views") {
                Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigTile(Icons.Rounded.Inbox, Palette.colors[1], R.string.inbox, state.inboxCount, Modifier.weight(1f)) {
                            onNavigate(TaskListRoute(ListKind.INBOX))
                        }
                        BigTile(Icons.Rounded.AllInbox, Palette.colors[0], R.string.all_tasks, state.allCount, Modifier.weight(1f)) {
                            onNavigate(TaskListRoute(ListKind.ALL))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallTile(Icons.Rounded.GridView, Palette.colors[4], R.string.matrix, Modifier.weight(1f)) { onNavigate(MatrixRoute) }
                        SmallTile(Icons.Rounded.BarChart, Palette.colors[2], R.string.stats, Modifier.weight(1f)) { onNavigate(StatsRoute) }
                        SmallTile(Icons.Rounded.TaskAlt, Palette.colors[7], R.string.completed, Modifier.weight(1f)) { onNavigate(CompletedRoute) }
                        SmallTile(Icons.Rounded.DeleteOutline, Palette.colors[9], R.string.trash, Modifier.weight(1f)) { onNavigate(TrashRoute) }
                    }
                    if (LocalSettings.current.mascot) RoomTile(belongings, { onNavigate(RoomRoute) })
                    AchievementsTile(unlocked, { onNavigate(AchievementsRoute) })
                }
            }

            item(key = "lists") { AddableHeader(R.string.my_lists, R.string.new_list) { addingList = true } }
            if (state.isLoaded && lists.isEmpty()) item(key = "no-lists") { Hint(R.string.lists_hint) }
            itemsIndexed(lists, key = { _, list -> "list:${list.id}" }) { index, list ->
                val key = "list:${list.id}"
                val dragging = reorder.draggedKey == key
                BrowseRow(
                    list.name, list.openCount, { onNavigate(TaskListRoute(ListKind.LIST, list.id)) },
                    Modifier
                        .then(if (dragging) Modifier else Modifier.animateItem())
                        .reorderable(reorder, key)
                        .groupRow(dragging || index == 0, dragging),
                    trailing = { DragHandle(reorder, key) },
                ) { EmojiBadge(list.emoji, list.color) }
            }

            item(key = "templates") {
                BrowseRow(
                    stringResource(R.string.templates), 0, { onNavigate(TemplatesRoute) },
                    Modifier.animateItem().groupRow(first = lists.isEmpty() && !state.isLoaded, last = true),
                ) { IconBadge(Icons.Rounded.ContentPaste, MaterialTheme.colorScheme.primary, size = 44.dp) }
            }

            item(key = "filters") { AddableHeader(R.string.filters, R.string.new_filter) { addingFilter = true } }
            if (state.isLoaded && state.filters.isEmpty()) item(key = "no-filters") { Hint(R.string.filters_hint) }
            itemsIndexed(state.filters, key = { _, filter -> "filter:${filter.id}" }) { index, filter ->
                BrowseRow(
                    filter.name, 0, { onNavigate(TaskListRoute(ListKind.FILTER, filter.id)) },
                    Modifier.animateItem().groupRow(index == 0, index == state.filters.lastIndex),
                ) { IconBadge(Icons.Rounded.FilterAlt, MaterialTheme.colorScheme.primary, size = 44.dp) }
            }

            item(key = "tags") { AddableHeader(R.string.tags, R.string.new_tag) { addingTag = true } }
            if (state.isLoaded && state.tags.isEmpty()) item(key = "no-tags") { Hint(R.string.tags_hint) }
            itemsIndexed(state.tags, key = { _, tag -> "tag:${tag.first.id}" }) { index, (tag, count) ->
                BrowseRow(
                    tag.name, count, { onNavigate(TaskListRoute(ListKind.TAG, tag.id)) },
                    Modifier.animateItem().groupRow(index == 0, index == state.tags.lastIndex),
                ) { IconBadge(Icons.AutoMirrored.Rounded.Label, Color(tag.color), size = 44.dp) }
            }
        }
    }
    if (addingList) ListSheet(TaskList(0, "", Palette.colors[lists.size % Palette.colors.size], Palette.listEmojis.first(), 0), { addingList = false })
    if (addingTag) TagSheet(Tag(0, "", Palette.colors.first()), { addingTag = false })
    if (addingFilter) FilterSheet(TaskFilter(), null, { addingFilter = false })
}

@Composable
private fun BigTile(icon: ImageVector, color: Int, title: Int, count: Int, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.card)
        .clickable(onClick = onClick)
        .padding(16.dp),
    Arrangement.spacedBy(12.dp),
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconBadge(icon, Color(color), size = 44.dp)
        Text(count.toString(), style = MaterialTheme.typography.headlineMedium)
    }
    FitText(stringResource(title), MaterialTheme.typography.titleMedium)
}

@Composable
private fun SmallTile(icon: ImageVector, color: Int, title: Int, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.card)
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp, vertical = 14.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterHorizontally,
) {
    IconBadge(icon, Color(color))
    FitText(stringResource(title), MaterialTheme.typography.labelSmall)
}

@Composable
private fun AddableHeader(title: Int, addLabel: Int, onAdd: () -> Unit) = SectionHeader(stringResource(title)) {
    IconButton(onAdd) { Icon(Icons.Rounded.Add, stringResource(addLabel), tint = MaterialTheme.colorScheme.primary) }
}

@Composable
private fun Hint(text: Int) = Text(
    stringResource(text),
    Modifier.fillMaxWidth().groupRow(first = true, last = true).padding(20.dp),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun BrowseRow(
    name: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier,
    trailing: @Composable () -> Unit = { Spacer(Modifier.width(16.dp)) },
    leading: @Composable () -> Unit,
) = Row(
    modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 68.dp).padding(start = 14.dp),
    Arrangement.spacedBy(14.dp),
    Alignment.CenterVertically,
) {
    leading()
    Text(
        name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    CountPill(count)
    trailing()
}
