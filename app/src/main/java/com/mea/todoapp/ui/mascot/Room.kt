package com.mea.todoapp.ui.mascot

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.FavorRepository
import com.mea.todoapp.data.FavorState
import com.mea.todoapp.domain.Belongings
import com.mea.todoapp.domain.Decor
import com.mea.todoapp.domain.Favor
import com.mea.todoapp.domain.Leaves
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Rank
import com.mea.todoapp.domain.with
import com.mea.todoapp.sound.Sound
import com.mea.todoapp.sound.Sounds
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.components.AppChip
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.components.SettingRow
import com.mea.todoapp.ui.journey.JourneyTile
import com.mea.todoapp.ui.theme.card
import com.mea.todoapp.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@get:StringRes
val Rank.title: Int
    get() = when (this) {
        Rank.TRAINEE -> R.string.rank_trainee
        Rank.NAPPER -> R.string.rank_napper
        Rank.BRANCH -> R.string.rank_branch
        Rank.CONSULTANT -> R.string.rank_consultant
        Rank.BREAKS -> R.string.rank_breaks
        Rank.DELAYS -> R.string.rank_delays
        Rank.VICE -> R.string.rank_vice
        Rank.CHIEF -> R.string.rank_chief
    }

@HiltViewModel
class RoomViewModel @Inject constructor(
    private val store: BelongingsStore,
    favors: FavorRepository,
    private val time: TimeSource,
    private val sounds: Sounds,
    private val widgets: WidgetUpdater,
) : ViewModel() {
    val belongings: StateFlow<Belongings?> = store.belongings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val favors: StateFlow<List<FavorState>?> =
        time.today.flatMapLatest(favors::favors).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun feed() {
        viewModelScope.launch { store.feed(today()) }
        viewModelScope.launch {
            // With the first bite.
            delay(450)
            sounds.play(Sound.MUNCH)
        }
    }

    fun buy(outfit: Outfit) = pay { store.buy(outfit) }
    fun buy(decor: Decor) = pay { store.buy(decor) }
    fun buyPermit() = pay { store.buyPermit() }

    fun toggle(outfit: Outfit) = tick { store.toggle(outfit) }
    fun toggle(decor: Decor) = tick { store.toggle(decor) }
    fun putOnHomeScreen() = viewModelScope.launch { widgets.requestMascotPin() }
    fun rest() = tick { store.rest(listOf(today())) }
    fun cancelRest() = tick { store.cancelRest(today()) }

    private fun today() = time.current().toLocalDate()

    private fun pay(change: suspend () -> Unit) {
        sounds.play(Sound.PURCHASE)
        viewModelScope.launch { change() }
    }

    private fun tick(change: suspend () -> Unit) {
        sounds.play(Sound.HABIT_TICK)
        viewModelScope.launch { change() }
    }
}

/** Where the mascot lives: its favors, its career, its meals and its belongings, all of them paid for by the user's work. */
@Composable
fun RoomScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenFavor: (Favor) -> Unit,
    viewModel: RoomViewModel = hiltViewModel(),
) {
    val loaded by viewModel.belongings.collectAsStateWithLifecycle()
    val favors by viewModel.favors.collectAsStateWithLifecycle()
    val now = LocalNow.current
    val hour = now.hour
    val haptics = LocalHapticFeedback.current
    var isFurnishing by rememberSaveable { mutableStateOf(false) }
    // At most one of the two is being tried.
    var outfitTried by rememberSaveable { mutableStateOf<Outfit?>(null) }
    var decorTried by rememberSaveable { mutableStateOf<Decor?>(null) }
    var words by remember { mutableStateOf<Words>(Words.Any(if (hour in NIGHT) R.array.room_night else R.array.room_hello)) }
    var isAwake by remember { mutableStateOf(hour !in NIGHT) }
    var meals by remember { mutableIntStateOf(0) }
    var isEating by remember { mutableStateOf(false) }
    LaunchedEffect(meals) {
        if (meals == 0) return@LaunchedEffect
        isEating = true
        delay(3_100)
        isEating = false
        words = Words.Any(R.array.room_fed)
    }
    fun say(new: Words) {
        isAwake = true
        words = new
    }
    fun putBack() {
        outfitTried = null
        decorTried = null
    }
    fun feed() {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        isAwake = true
        putBack()
        meals++
        viewModel.feed()
    }

    val state = loaded
    Scaffold(
        topBar = {
            BackTopBar(stringResource(R.string.room), onBack) {
                if (state != null) LeafPill(state.leaves, Modifier.padding(end = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
        },
        bottomBar = {
            val trying = outfitTried?.ware ?: decorTried?.ware
            var last by remember { mutableStateOf(Outfit.FLOWER.ware) }
            trying?.let { last = it }
            AnimatedVisibility(trying != null && state != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                if (state != null) {
                    Checkout(last, state.leaves, ::putBack) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        outfitTried?.let(viewModel::buy)
                        decorTried?.let(viewModel::buy)
                        say(Words.Any(if (decorTried != null) R.array.room_furnished else R.array.room_bought))
                        putBack()
                    }
                }
            }
        },
    ) { padding ->
        if (state == null) return@Scaffold
        val scene: @Composable () -> Unit = {
            Scene(
                hour, words,
                mood = if (isEating) Mood.EAT else if (outfitTried != null || decorTried != null) Mood.THINK else if (isAwake) Mood.SIT else Mood.ASLEEP,
                outfits = outfitTried?.let(state.worn::with) ?: state.worn,
                decor = decorTried?.let(state.shown::with) ?: state.shown,
            ) { say(Words.Any(R.array.mascot_poked)) }
        }
        // It stays in sight while things are tried, unless that leaves no room for them.
        val pinned = LocalConfiguration.current.screenHeightDp >= 700
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            if (pinned) Box(Modifier.padding(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding())) { scene() }
            LazyVerticalGrid(
                GridCells.Adaptive(104.dp),
                Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = if (pinned) 10.dp else contentPadding.calculateTopPadding(),
                    bottom = maxOf(contentPadding.calculateBottomPadding(), padding.calculateBottomPadding() + 16.dp),
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!pinned) item(span = { GridItemSpan(maxLineSpan) }) { scene() }
                item(key = "career", span = { GridItemSpan(maxLineSpan) }) {
                    Career(state, canEat = state.leaves >= Belongings.MEAL && !isEating, ::feed)
                }
                favors?.let { asked ->
                    item(key = "favors", span = { GridItemSpan(maxLineSpan) }) {
                        FavorCard(asked, { if (it != Favor.FEED) onOpenFavor(it) else if (!isEating && state.leaves >= Belongings.MEAL) feed() })
                    }
                }
                item(key = "journey", span = { GridItemSpan(maxLineSpan) }) { JourneyTile(onOpenJourney) }
                item(key = "rest", span = { GridItemSpan(maxLineSpan) }) {
                    RestCard(
                        state, isOff = now.toLocalDate() in state.rests,
                        onRest = {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            say(Words.Any(R.array.mascot_day_off))
                            viewModel.rest()
                        },
                        onCancel = viewModel::cancelRest,
                        onBuy = viewModel::buyPermit,
                    )
                }
                item(key = "shop", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
                        AppChip(!isFurnishing, { putBack(); isFurnishing = false }, { Text(stringResource(R.string.wardrobe)) })
                        AppChip(isFurnishing, { putBack(); isFurnishing = true }, { Text(stringResource(R.string.furniture)) })
                    }
                }
                if (isFurnishing) {
                    items(Decor.entries, key = { it.name }) { decor ->
                        val isShown = decor in state.shown
                        val status = stringResource(if (isShown) R.string.decor_shown else R.string.decor_stored).takeIf { decor in state.furniture }
                        WareTile(decor.ware, status, isShown, decor == decorTried, onClick = {
                            say(Words.Line(decor.ware.remark))
                            if (status != null) {
                                putBack()
                                haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                viewModel.toggle(decor)
                            } else {
                                decorTried = decor
                            }
                        }) { DecorPicture(decor, it) }
                    }
                } else {
                    items(Outfit.entries, key = { it.name }) { outfit ->
                        val isWorn = outfit in state.worn
                        val status = stringResource(if (isWorn) R.string.outfit_worn else R.string.outfit_owned).takeIf { state.owns(outfit) }
                        WareTile(outfit.ware, status, isWorn, outfit == outfitTried, onClick = {
                            say(Words.Line(outfit.ware.remark))
                            if (status != null) {
                                putBack()
                                haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                viewModel.toggle(outfit)
                            } else {
                                outfitTried = outfit
                            }
                        }) { OutfitPicture(outfit, it) }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { WhereLeavesGrow() }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.clip(MaterialTheme.shapes.extraLarge)) {
                        SettingRow(
                            stringResource(R.string.mascot_to_home), value = stringResource(R.string.mascot_to_home_text),
                            icon = Icons.Rounded.Widgets, onClick = { viewModel.putOnHomeScreen() },
                        )
                    }
                }
            }
        }
    }
}

/** The user works, the mascot gets promoted. */
@Composable
private fun Career(state: Belongings, canEat: Boolean, onFeed: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.card).padding(20.dp),
    Arrangement.spacedBy(10.dp),
) {
    val colors = MaterialTheme.colorScheme
    val next = state.rank.next
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.rank_label), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(stringResource(state.rank.title), style = MaterialTheme.typography.titleLarge)
        }
        FilledTonalButton(onFeed, enabled = canEat) {
            Icon(Icons.Rounded.Eco, null, Modifier.size(20.dp))
            Text(stringResource(R.string.feed), Modifier.padding(start = 6.dp))
        }
    }
    val progress by animateFloatAsState(state.rankProgress, MaterialTheme.motionScheme.slowSpatialSpec(), label = "career")
    LinearProgressIndicator(
        { progress.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {}, LeafColor, colors.surfaceContainerHighest,
        gapSize = 0.dp, drawStopIndicator = {},
    )
    Text(
        if (next == null) stringResource(R.string.rank_top)
        else (next.from - state.earned).let { pluralStringResource(R.plurals.rank_next, it, it) },
        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
    )
}

@Composable
private fun WhereLeavesGrow() = Column(
    Modifier.padding(top = 10.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.card).padding(20.dp),
    Arrangement.spacedBy(12.dp),
) {
    Text(stringResource(R.string.leaves_title), style = MaterialTheme.typography.titleMedium)
    Source(Icons.Rounded.TaskAlt, Palette.colors[0], stringResource(R.string.leaves_task), Leaves.TASK)
    Source(Icons.Rounded.Repeat, Palette.colors[2], stringResource(R.string.leaves_habit), Leaves.HABIT)
    Source(Icons.Rounded.Timer, Palette.colors[8], stringResource(R.string.leaves_focus, Leaves.FOCUS_MINUTES), 1)
    Source(Icons.Rounded.VolunteerActivism, Palette.colors[3], stringResource(R.string.leaves_favor), Leaves.FAVOR)
    Source(Icons.Rounded.EmojiEvents, Palette.colors[6], stringResource(R.string.leaves_badge), Leaves.BADGE)
}

@Composable
private fun Source(icon: ImageVector, color: Int, text: String, leaves: Int) =
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        IconBadge(icon, Color(color), size = 36.dp)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        LeafPill(leaves)
    }

/** The way in from the lists screen. */
@Composable
fun RoomTile(state: Belongings?, onClick: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.card).clickable(onClick = onClick).padding(end = 16.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    Box(Modifier.padding(start = 12.dp, top = 10.dp).size(64.dp, 74.dp)) { ResidentSloth(Mood.SIT, Modifier.fillMaxSize()) }
    Column(Modifier.weight(1f)) {
        Text(stringResource(R.string.room), style = MaterialTheme.typography.titleMedium)
        Text(state?.let { stringResource(it.rank.title) }.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (state != null) LeafPill(state.leaves)
}
