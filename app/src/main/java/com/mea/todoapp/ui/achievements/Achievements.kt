package com.mea.todoapp.ui.achievements

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.AchievementRepository
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Progress
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.components.AppSheet
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.HeroCard
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.mascot.LocalMascotStage
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.ResidentSloth
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class AchievementsState(val progress: Progress, val unlocked: Map<Achievement, LocalDate>)

@HiltViewModel
class AchievementsViewModel @Inject constructor(repository: AchievementRepository) : ViewModel() {
    val state: StateFlow<AchievementsState?> = combine(repository.progress, repository.unlocked, ::AchievementsState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun AchievementsScreen(contentPadding: PaddingValues, onBack: () -> Unit, viewModel: AchievementsViewModel = hiltViewModel()) {
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    var showing by remember { mutableStateOf<Achievement?>(null) }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.achievements), onBack) }) { padding ->
        val state = loaded ?: return@Scaffold
        // The newest first, then those that are closest.
        val order = remember(state) {
            Achievement.entries.sortedWith(
                compareByDescending<Achievement> { state.unlocked[it] ?: LocalDate.MIN }
                    .thenByDescending { it.reached(state.progress).toFloat() / it.target },
            )
        }
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp),
            Modifier.padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Summary(state.unlocked.size) }
            items(order, key = { it.name }) { achievement ->
                BadgeTile(achievement, achievement.reached(state.progress), achievement in state.unlocked, Modifier.animateItem()) { showing = achievement }
            }
        }
    }
    val state = loaded
    showing?.let { achievement ->
        if (state != null) AppSheet({ showing = null }) { BadgeDetails(achievement, achievement.reached(state.progress), state.unlocked[achievement]) }
    }
}

@Composable
private fun Summary(count: Int) {
    val total = Achievement.entries.size
    HeroCard(
        title = stringResource(R.string.badges_count, count, total),
        text = stringResource(
            when {
                count == 0 -> R.string.badges_none
                count < total / 2 -> R.string.badges_some
                count < total -> R.string.badges_many
                else -> R.string.badges_all
            },
        ),
        progress = count.toFloat() / total,
        margin = 0.dp,
        mascot = { if (count == 0) Mood.HANG_ASLEEP else if (count < total) Mood.HANG_COOL else Mood.HANG_PARTY },
    )
}

@Composable
private fun BadgeTile(achievement: Achievement, reached: Int, isUnlocked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = achievement.look
    val state = if (isUnlocked) stringResource(R.string.unlocked) else stringResource(R.string.badge_progress, reached, achievement.target)
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.card)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = state }
            .heightIn(min = 156.dp)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterHorizontally,
    ) {
        Badge(look, isUnlocked, 68.dp)
        Text(
            stringResource(look.title),
            style = MaterialTheme.typography.labelMedium,
            color = if (isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
        )
        // Keeps the tiles in a row equally high, whether they have a bar or not.
        Box(Modifier.fillMaxWidth(0.7f).height(5.dp)) {
            if (!isUnlocked) BadgeBar(reached.toFloat() / achievement.target, Color(look.color))
        }
    }
}

@Composable
private fun BadgeBar(progress: Float, color: Color) = LinearProgressIndicator(
    { progress }, Modifier.fillMaxWidth().height(5.dp).clearAndSetSemantics {}, color, MaterialTheme.colorScheme.surfaceContainerHighest,
    gapSize = 0.dp, drawStopIndicator = {},
)

@Composable
private fun BadgeDetails(achievement: Achievement, reached: Int, unlockedOn: LocalDate?) {
    val look = achievement.look
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
    ) {
        Badge(look, unlockedOn != null, 124.dp, Modifier.padding(top = 8.dp, bottom = 12.dp))
        Text(stringResource(look.title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(stringResource(look.goal), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        if (unlockedOn != null) {
            Remark(look.remark, Modifier.padding(top = 12.dp))
            Text(
                stringResource(R.string.unlocked_on, DateFormats.full(LocalContext.current, unlockedOn)), Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
            )
        } else {
            Column(Modifier.fillMaxWidth(0.7f).padding(top = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                BadgeBar(reached.toFloat() / achievement.target, Color(look.color))
                Text(stringResource(R.string.badge_progress, reached, achievement.target), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** A quote from the mascot, for as long as it lives here. */
@Composable
internal fun Remark(text: Int, modifier: Modifier = Modifier) {
    if (!LocalSettings.current.mascot) return
    Text(
        stringResource(R.string.mascot_quote, stringResource(text)),
        modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 18.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
    )
}

/** The way in from the lists screen. */
@Composable
fun AchievementsTile(unlocked: Int, onClick: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.card).clickable(onClick = onClick).padding(end = 16.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    IconBadge(Icons.Rounded.EmojiEvents, Color(Palette.colors[6]), Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp), 44.dp)
    Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.achievements), style = MaterialTheme.typography.titleMedium)
            Text("$unlocked/${Achievement.entries.size}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BadgeBar(unlocked.toFloat() / Achievement.entries.size, Color(Palette.colors[6]))
    }
}
