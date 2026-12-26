package com.mea.todoapp.ui.story

import android.view.accessibility.AccessibilityManager
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.FocusRepository
import com.mea.todoapp.data.HabitRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.Journey
import com.mea.todoapp.domain.PartOfDay
import com.mea.todoapp.domain.WeekStory
import com.mea.todoapp.domain.WeekTitle
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.FitText
import com.mea.todoapp.ui.components.keepIn
import com.mea.todoapp.ui.components.share
import com.mea.todoapp.ui.journey.distance
import com.mea.todoapp.ui.mascot.Confetti
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Sloth
import com.mea.todoapp.ui.mascot.SpeechBubble
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.format.TextStyle
import javax.inject.Inject
import kotlin.math.absoluteValue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@HiltViewModel
class StoryViewModel @Inject constructor(
    tasks: TaskRepository, focus: FocusRepository, habits: HabitRepository, settings: SettingsRepository, time: TimeSource, clock: Clock,
) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val story: StateFlow<WeekStory?> = time.today.flatMapLatest { today ->
        // This week, the one that is told about, and the one that it is compared to.
        val since = today.minusWeeks(3).atStartOfDay(clock.zone).toInstant()
        combine(
            tasks.completedTasks(since, limit = 5_000), focus.sessionsSince(since), habits.habits, settings.settings.map { it.weekStart }.distinctUntilChanged(),
        ) { completed, sessions, habits, weekStart ->
            WeekStory.of(
                completed.map { it.completedAt!!.atZone(clock.zone).toLocalDateTime() to it.list },
                sessions.map { it.startedAt.atZone(clock.zone).toLocalDate() to it.minutes },
                habits, today, weekStart,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

private enum class Page(val top: Color, val bottom: Color) {
    INTRO(Color(0xFF0E7C5A), Color(0xFF064B46)),
    TASKS(Color(0xFF2F6BE0), Color(0xFF1B2F86)),
    BEST(Color(0xFFE07A1C), Color(0xFF9C3A2E)),
    FOCUS(Color(0xFF7A4FD8), Color(0xFF3B2178)),
    HABITS(Color(0xFFCB3C80), Color(0xFF711C55)),
    TITLE(Color(0xFF17354A), Color(0xFF0B1722)),
}

private fun WeekStory.pages(): List<Page> = Page.entries.filter {
    when (it) {
        Page.INTRO, Page.TITLE -> true
        Page.TASKS -> done > 0
        Page.BEST -> bestDay != null || topList != null
        Page.FOCUS -> focusMinutes > 0
        Page.HABITS -> habitsDue > 0
    }
}

/** The week, one thing at a time. Goes on by itself, waits while it is held, and a tap on either side turns the page. */
@Composable
fun StoryScreen(onClose: () -> Unit, viewModel: StoryViewModel = hiltViewModel()) {
    val loaded by viewModel.story.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Page.INTRO.bottom)) { loaded?.let { Story(it, onClose) } }
}

@Composable
private fun Story(story: WeekStory, onClose: () -> Unit) {
    val pages = remember(story) { story.pages() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val page = pages[index.coerceAtMost(pages.lastIndex)]
    var isHeld by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    // Whoever has it read aloud decides when to go on.
    val isRead = remember { context.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled }
    LaunchedEffect(index) { progress = 0f }
    LaunchedEffect(index, isHeld) {
        if (isHeld || isRead || index == pages.lastIndex) return@LaunchedEffect
        Animatable(progress).animateTo(1f, tween((PAGE_MILLIS * (1f - progress)).toInt(), easing = LinearEasing)) { progress = value }
        index++
    }
    fun turn(by: Int) {
        if (index + by > pages.lastIndex) return
        index = (index + by).coerceAtLeast(0)
        progress = 0f
    }
    val turnPage by rememberUpdatedState(::turn)
    val next = stringResource(R.string.story_next)
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // A short touch turns the page, a long one only stops the clock.
                    val short = withTimeoutOrNull(TAP_MILLIS) { waitForUpOrCancellation() ?: down }
                    if (short == null) {
                        isHeld = true
                        waitForUpOrCancellation()
                        isHeld = false
                    } else if (short !== down) {
                        turnPage(if (down.position.x < size.width / 3f) -1 else 1)
                    }
                }
            }
            .semantics {
                onClick(next) {
                    turn(1)
                    true
                }
            },
    ) {
        AnimatedContent(
            page, transitionSpec = { fadeIn(tween(260)) + scaleIn(tween(360, easing = FastOutSlowInEasing), 1.06f) togetherWith fadeOut(tween(200)) }, label = "page",
        ) { shown ->
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(shown.top, shown.bottom))).drawBehind { bubbles() }, Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxSize().systemBarsPadding().padding(top = 76.dp, start = 28.dp, end = 28.dp, bottom = 16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    when (shown) {
                        Page.INTRO -> Intro(story)
                        Page.TASKS -> Tasks(story)
                        Page.BEST -> Best(story)
                        Page.FOCUS -> Focus(story)
                        Page.HABITS -> Habits(story)
                        Page.TITLE -> Title(story)
                    }
                }
            }
        }
        if (page == Page.TITLE && !story.isEmpty) Confetti(1)
        Row(Modifier.systemBarsPadding().padding(start = 16.dp, end = 8.dp, top = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            pages.forEachIndexed { i, _ ->
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)).clearAndSetSemantics {}) {
                    val part = if (i < index || index == pages.lastIndex) 1f else if (i == index) progress else 0f
                    Box(Modifier.fillMaxHeight().fillMaxWidth(part).background(Color.White, CircleShape))
                }
            }
            IconButton(onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = Color.White) }
        }
    }
}

private const val PAGE_MILLIS = 7_000
private const val TAP_MILLIS = 260L

private fun DrawScope.bubbles() {
    drawCircle(Color.White.copy(alpha = 0.07f), size.width * 0.5f, Offset(size.width * 0.95f, size.height * 0.14f))
    drawCircle(Color.White.copy(alpha = 0.05f), size.width * 0.42f, Offset(size.width * 0.02f, size.height * 0.62f))
}

private val Soft = Color.White.copy(alpha = 0.82f)

/** Whether a page has to do with less height, which large letters use up as well. */
@Composable
private fun isLow(): Boolean = LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale < 680

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, color = Soft)

/** A number that counts up to where it belongs. */
@Composable
private fun Big(value: Int, format: @Composable (Int) -> String = { it.toString() }) {
    val count = remember { Animatable(0f) }
    LaunchedEffect(value) { count.animateTo(value.toFloat(), tween(1_100, 200, FastOutSlowInEasing)) }
    val whole = format(value)
    val size = if (isLow()) 64.sp else 88.sp
    FitText(
        format(count.value.toInt()), MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.1f, fontWeight = FontWeight.Black),
        Modifier.clearAndSetSemantics { contentDescription = whole }, Color.White,
    )
}

@Composable
private fun Headline(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall, color = Color.White)

/** Fills the rest of the page with the mascot and what it makes of all this. */
@Composable
private fun ColumnScope.Comment(@ArrayRes lines: Int, mood: Mood, seed: Int) {
    if (!LocalSettings.current.mascot) return
    val texts = stringArrayResource(lines)
    val low = isLow()
    Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(2.dp), Alignment.Bottom) {
        Sloth(mood, if (low) Modifier.size(96.dp, 115.dp) else Modifier.size(150.dp, 180.dp))
        SpeechBubble(Modifier.weight(1f).padding(bottom = if (low) 24.dp else 72.dp)) {
            Text(
                texts[seed.absoluteValue % texts.size], Modifier.padding(start = 26.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.4.em), autoSize = TextAutoSize.StepBased(11.sp, MaterialTheme.typography.bodyLarge.fontSize, 1.sp),
            )
        }
    }
}

@Composable
private fun ColumnScope.Intro(story: WeekStory) {
    val context = LocalContext.current
    Label(DateFormats.dayAndMonth(context, story.first) + " – " + DateFormats.dayAndMonth(context, story.last))
    Text(stringResource(R.string.story), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, color = Color.White)
    Spacer(Modifier.height(12.dp))
    Headline(stringResource(if (story.isOver) R.string.story_intro else R.string.story_intro_now))
    Comment(R.array.story_intro_lines, Mood.COOL, story.first.dayOfYear)
}

@Composable
private fun ColumnScope.Tasks(story: WeekStory) {
    val context = LocalContext.current
    Label(stringResource(R.string.completed_tasks))
    Big(story.done)
    val change = story.done - story.weekBefore
    Headline(
        when {
            change > 0 -> pluralStringResource(R.plurals.story_more, change, change)
            change < 0 -> pluralStringResource(R.plurals.story_less, -change, -change)
            else -> stringResource(R.string.story_same)
        },
    )
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(900, 350, FastOutSlowInEasing)) }
    val most = story.perDay.max()
    Row(Modifier.padding(top = 24.dp).fillMaxWidth().height(150.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        story.perDay.forEachIndexed { i, count ->
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp, Alignment.Bottom), Alignment.CenterHorizontally) {
                Text(count.toString(), style = MaterialTheme.typography.labelLarge, color = if (count == most) Color.White else Soft)
                Box(
                    Modifier.fillMaxWidth().height((92 * grow.value * count / most).dp.coerceAtLeast(4.dp))
                        .background(Color.White.copy(alpha = if (count == most) 1f else 0.45f), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp)),
                )
                Text(
                    DateFormats.weekday(context, story.first.plusDays(i.toLong()).dayOfWeek, TextStyle.SHORT_STANDALONE),
                    style = MaterialTheme.typography.labelMedium, color = Soft, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
                )
            }
        }
    }
    Comment(if (change > 0) R.array.report_more else if (change < 0) R.array.report_less else R.array.report_same, if (change >= 0) Mood.CHEER else Mood.THINK, story.done)
}

@Composable
private fun ColumnScope.Best(story: WeekStory) {
    val context = LocalContext.current
    story.bestDay?.let { day ->
        Label(stringResource(R.string.story_best_day))
        FitText(
            DateFormats.weekday(context, day), MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Black), color = Color.White,
        )
        val most = story.perDay.max()
        Headline(pluralStringResource(R.plurals.story_that_day, most, most))
        Spacer(Modifier.height(28.dp))
    }
    story.bestPart?.let {
        Label(stringResource(R.string.best_time))
        Headline(stringResource(it.label))
        Spacer(Modifier.height(20.dp))
    }
    story.topList?.let { list ->
        Label(stringResource(R.string.story_top_list))
        Headline("${list.emoji} ${list.name}")
    }
    Comment(R.array.story_best_lines, Mood.THINK, story.done)
}

@get:StringRes
private val PartOfDay.label: Int
    get() = when (this) {
        PartOfDay.MORNING -> R.string.part_morning
        PartOfDay.AFTERNOON -> R.string.part_afternoon
        PartOfDay.EVENING -> R.string.part_evening
        PartOfDay.NIGHT -> R.string.part_night
    }

@Composable
private fun ColumnScope.Focus(story: WeekStory) {
    val context = LocalContext.current
    Label(stringResource(R.string.focus_time))
    Big(story.focusMinutes) { DateFormats.duration(context, it) }
    if (LocalSettings.current.mascot) Headline(stringResource(R.string.story_walked, distance(story.focusMinutes * Journey.SPEED)))
    Comment(R.array.story_focus_lines, Mood.ASLEEP, story.focusMinutes)
}

@Composable
private fun ColumnScope.Habits(story: WeekStory) {
    Label(stringResource(R.string.habits))
    Big(story.habitsDone)
    Headline(pluralStringResource(R.plurals.story_habits, story.habitsDue, story.habitsDue))
    Comment(if (story.habitsDone * 2 >= story.habitsDue) R.array.story_habits_good else R.array.story_habits_poor, if (story.habitsDone * 2 >= story.habitsDue) Mood.CHEER else Mood.EAT, story.habitsDone)
}

@get:StringRes
private val WeekTitle.label: Int
    get() = when (this) {
        WeekTitle.STEADY -> R.string.week_steady
        WeekTitle.FOCUSED -> R.string.week_focused
        WeekTitle.HABITS -> R.string.week_habits
        WeekTitle.SPRINTER -> R.string.week_sprinter
        WeekTitle.NIGHT_OWL -> R.string.week_owl
        WeekTitle.EARLY_BIRD -> R.string.week_bird
        WeekTitle.RISING -> R.string.week_rising
        WeekTitle.CALM -> R.string.week_calm
        WeekTitle.RESTED -> R.string.week_rested
    }

@get:StringRes
private val WeekTitle.reason: Int
    get() = when (this) {
        WeekTitle.STEADY -> R.string.week_steady_text
        WeekTitle.FOCUSED -> R.string.week_focused_text
        WeekTitle.HABITS -> R.string.week_habits_text
        WeekTitle.SPRINTER -> R.string.week_sprinter_text
        WeekTitle.NIGHT_OWL -> R.string.week_owl_text
        WeekTitle.EARLY_BIRD -> R.string.week_bird_text
        WeekTitle.RISING -> R.string.week_rising_text
        WeekTitle.CALM -> R.string.week_calm_text
        WeekTitle.RESTED -> R.string.week_rested_text
    }

/** The last page is a card to keep or to show around. */
@Composable
private fun ColumnScope.Title(story: WeekStory) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val low = isLow()
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.Center, Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().keepIn(layer)) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Brush.linearGradient(listOf(Color(0xFF1FA97E), Color(0xFF0A5E57)))).drawBehind { bubbles() }
                    .padding(horizontal = 22.dp, vertical = if (low) 14.dp else 26.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.story_title), style = MaterialTheme.typography.titleSmall, color = Soft)
                Text(
                    stringResource(story.title.label), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Color(0xFFFFDC73), textAlign = TextAlign.Center,
                )
                if (LocalSettings.current.mascot) {
                    Sloth(if (story.title == WeekTitle.RESTED) Mood.ASLEEP else Mood.CHEER, Modifier.padding(vertical = 4.dp).size(if (low) 80.dp else 150.dp, if (low) 96.dp else 180.dp))
                }
                Text(stringResource(story.title.reason), style = MaterialTheme.typography.bodyLarge, color = Color.White, textAlign = TextAlign.Center)
                Row(Modifier.padding(top = if (low) 6.dp else 14.dp).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    Fact(Icons.Rounded.TaskAlt, story.done.toString())
                    if (story.focusMinutes > 0) Fact(Icons.Rounded.Timer, DateFormats.duration(context, story.focusMinutes))
                    if (story.habitsDue > 0) Fact(Icons.Rounded.Repeat, "${story.habitsDone}/${story.habitsDue}")
                }
                FitText(
                    DateFormats.dayAndMonth(context, story.first) + " – " + DateFormats.dayAndMonth(context, story.last) + " · " + stringResource(R.string.app_name),
                    MaterialTheme.typography.labelMedium, Modifier.padding(top = if (low) 4.dp else 10.dp), Soft,
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.Center) {
        Button(
            { scope.launch { context.share(layer.toImageBitmap(), "week") } }, Modifier.height(52.dp),
            colors = ButtonDefaults.buttonColors(Color(0xFFFFC93C), Color(0xFF2B2110)),
        ) {
            Icon(Icons.Rounded.Share, null, Modifier.size(20.dp))
            Text(stringResource(R.string.share), Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RowScope.Fact(icon: ImageVector, value: String) = Column(
    Modifier.weight(1f).background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp)).padding(horizontal = 8.dp, vertical = 10.dp),
    Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally,
) {
    Icon(icon, null, Modifier.size(18.dp), tint = Soft)
    FitText(value, MaterialTheme.typography.titleMedium, color = Color.White)
}
