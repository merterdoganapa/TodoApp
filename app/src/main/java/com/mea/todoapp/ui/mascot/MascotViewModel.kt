package com.mea.todoapp.ui.mascot

import android.os.SystemClock
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.AchievementRepository
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.FavorRepository
import com.mea.todoapp.data.HabitRepository
import com.mea.todoapp.data.MascotStore
import com.mea.todoapp.data.PlanStore
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.backup.AutoBackups
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.Belongings
import com.mea.todoapp.domain.Chatter
import com.mea.todoapp.domain.Journey
import com.mea.todoapp.domain.Leaves
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.Usage
import com.mea.todoapp.domain.currentStreak
import com.mea.todoapp.domain.leavesFor
import com.mea.todoapp.domain.missedDays
import com.mea.todoapp.domain.nextTip
import com.mea.todoapp.domain.tasksToPlan
import com.mea.todoapp.focus.FocusPhase
import com.mea.todoapp.focus.FocusState
import com.mea.todoapp.focus.FocusTimer
import com.mea.todoapp.sound.Sound
import com.mea.todoapp.sound.Sounds
import com.mea.todoapp.ui.TaskActions
import com.mea.todoapp.ui.TaskEvent
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Decides when the mascot turns up and what it says, and when there is something to celebrate. */
@HiltViewModel
class MascotViewModel @Inject constructor(
    private val store: MascotStore,
    private val settings: SettingsRepository,
    private val achievements: AchievementRepository,
    private val tasks: TaskRepository,
    private val habits: HabitRepository,
    private val timer: FocusTimer,
    private val actions: TaskActions,
    private val widgets: WidgetUpdater,
    private val plan: PlanStore,
    private val belongings: BelongingsStore,
    private val favors: FavorRepository,
    private val autoBackups: AutoBackups,
    private val time: TimeSource,
    private val sounds: Sounds,
    private val clock: Clock,
) : ViewModel() {
    private val _speech = MutableStateFlow<Speech?>(null)
    val speech: StateFlow<Speech?> = _speech.asStateFlow()

    /** Achievements waiting to be shown. */
    private val _unlocked = MutableStateFlow<List<Achievement>>(emptyList())
    val unlocked: StateFlow<List<Achievement>> = _unlocked.asStateFlow()

    val outfits: StateFlow<Set<Outfit>> = belongings.belongings.map { it.worn }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Belongings.DEFAULT)

    /** The number of the party that is going on, or 0. */
    private val _party = MutableStateFlow(0)
    val party: StateFlow<Int> = _party.asStateFlow()
    private var partiesSoFar = 0

    /** Leaves that came for something other than a task or a habit. */
    private val _gifts = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val gifts: SharedFlow<Int> = _gifts.asSharedFlow()

    /** Whether the screen in front can be talked over: no typing, no sheet. */
    private val isWelcome = MutableStateFlow(false)
    private var touchedAt = SystemClock.elapsedRealtime()
    private var spokeAt: Long? = null
    private var arrivedAt = 0L
    private var tipsThisVisit = 0
    private var hasNoticedIdling = false

    fun setWelcome(value: Boolean) {
        isWelcome.value = value
    }

    fun touched() {
        touchedAt = SystemClock.elapsedRealtime()
        hasNoticedIdling = false
    }

    fun poke(asleep: Boolean) {
        sounds.play(if (asleep) Sound.SNORE else Sound.HMM)
        viewModelScope.launch { store.remember { it.copy(pokes = it.pokes + 1) } }
    }

    fun hush() {
        _speech.value = null
    }

    fun partyOver() {
        _party.value = 0
    }

    fun celebrated() {
        _unlocked.value = emptyList()
        // That was enough attention for now.
        spokeAt = SystemClock.elapsedRealtime()
    }

    /** What the bubble's button does here. The ones that open a screen are up to the caller. */
    fun act(action: MascotAction) {
        when (action) {
            MascotAction.NEXT -> _speech.value = Speech(Mood.HANG_COOL, Words.Line(R.string.mascot_intro_2), MascotAction.CLOSE, stays = true)
            MascotAction.MOVE_OVERDUE -> viewModelScope.launch {
                val today = LocalDate.now(clock)
                hush()
                val overdue = tasks.openTasksNow().filter { it.isBefore(today) }
                if (overdue.isNotEmpty()) actions.reschedule(overdue, today)
            }
            MascotAction.ADD_WIDGET -> viewModelScope.launch {
                hush()
                widgets.requestPin()
            }
            else -> hush()
        }
    }

    /** Runs for as long as the app is in front. */
    suspend fun live(): Unit = coroutineScope {
        // The first screen comes first. This can wait until it is there.
        launch(Dispatchers.IO) {
            delay(OPENING_MILLIS)
            sounds.prepare()
        }
        launch {
            delay(OPENING_MILLIS)
            celebrateAchievements()
        }
        launch {
            delay(OPENING_MILLIS)
            countLeaves()
        }
        launch { actions.events.collectLatest(::react) }
        launch { followTimer() }
        launch { followFavors() }
        launch { followMail() }
        touched()
        arrivedAt = SystemClock.elapsedRealtime()
        greet()
        while (true) {
            delay(5_000)
            chat()
        }
    }

    private suspend fun greet() {
        delay(OPENING_MILLIS)
        val memory = store.memory.first()
        val now = LocalDateTime.now(clock)
        val today = now.toLocalDate()
        val away = memory.lastVisit?.let { Duration.between(it, clock.instant()) }
        store.remember { it.copy(lastVisit = clock.instant()) }
        val isNewVisit = away == null || away >= NEW_VISIT
        if (isNewVisit) tipsThisVisit = 0
        if (!settings.current().mascot) return
        if (!memory.introduced) {
            // Nothing else may come before this, so it waits for as long as a celebration takes.
            val intro = Speech(Mood.HANG_WAVE, Words.Line(R.string.mascot_intro_1), MascotAction.NEXT, stays = true)
            val spoke = say(intro, evenIfQuiet = true, patienceMillis = Long.MAX_VALUE)
            if (spoke) store.remember { it.copy(introduced = true) }
            return
        }
        val weekStart = today.with(TemporalAdjusters.previousOrSame(settings.current().weekStart))
        val open = tasks.openTasksNow()
        val overdue = open.count { it.isBefore(today) }
        val due = open.count { it.dueDate == today }
        val rested = belongings.belongings.first()
        val missed = missedDays(activeDays(), rested.rests, today, rested.permits)
        when {
            missed.isNotEmpty() -> {
                belongings.rest(missed)
                say(Speech(Mood.HANG_COOL, Words.Count(R.plurals.mascot_rested, missed.size), MascotAction.OPEN_STATS))
            }
            today in rested.rests -> if (isNewVisit) say(Speech(Mood.HANG_NAP, Words.Any(R.array.mascot_day_off)))
            overdue > 0 && memory.naggedOn != today -> {
                // A few can simply move along. More than that is worth a look.
                val action = if (overdue < WORTH_PLANNING) MascotAction.MOVE_OVERDUE else MascotAction.OPEN_PLAN
                val spoke = say(Speech(Mood.HANG_WAVE, Words.Count(R.plurals.mascot_overdue, overdue), action))
                if (spoke) store.remember { it.copy(naggedOn = today) }
            }
            memory.reportedOn != weekStart && finishedBefore(weekStart) >= WORTH_TELLING -> {
                val spoke = say(Speech(Mood.HANG_COOL, Words.Count(R.plurals.mascot_week, finishedBefore(weekStart)), MascotAction.OPEN_STORY))
                if (spoke) store.remember { it.copy(reportedOn = weekStart) }
            }
            away != null && away >= LONG_GONE -> say(Speech(Mood.HANG_WAVE, Words.Any(R.array.mascot_long_gone)))
            isNewVisit && due >= MANY -> say(Speech(Mood.HANG_NAP, Words.Count(R.plurals.mascot_many, due)))
            isNewVisit -> say(greeting(now))
        }
    }

    /** The days on which something was finished. */
    private suspend fun activeDays(): Set<LocalDate> {
        val since = LocalDate.now(clock).minusMonths(3).atStartOfDay(clock.zone).toInstant()
        return tasks.completedTasks(since).first().map { it.completedAt!!.atZone(clock.zone).toLocalDate() }.toSet()
    }

    private suspend fun followFavors() = combine(time.today, settings.settings) { today, settings ->
        today.takeIf { settings.mascot }
    }.distinctUntilChanged().collectLatest { today ->
        if (today == null) return@collectLatest
        favors.follow(today) { new, isAll ->
            // After the leaves for the task itself.
            delay(700)
            _gifts.emit(new.size * Leaves.FAVOR + if (isAll) Leaves.ALL_FAVORS else 0)
            sounds.play(Sound.PURCHASE)
            if (isAll) say(Speech(Mood.HANG_PARTY, Words.Any(R.array.favors_all_done)), sound = null)
            else remark(R.array.favor_done, chance = 0.5f)
        }
    }

    /** The mascot writes when it gets somewhere. */
    private suspend fun followMail() = combine(achievements.progress, store.opened, store.memory) { progress, opened, memory ->
        (Journey(progress.focusMinutes).reached - opened - memory.mailed).toSet()
    }.distinctUntilChanged().collectLatest { new ->
        if (new.isEmpty()) return@collectLatest
        // The end of a round and any badge for it come first.
        delay(7_000)
        val spoke = say(Speech(Mood.HANG_COOL, Words.Count(R.plurals.mascot_mail, new.size), MascotAction.OPEN_JOURNEY))
        if (spoke) store.remember { it.copy(mailed = it.mailed + new) }
    }

    /** How much was finished in the week before [weekStart]. */
    private suspend fun finishedBefore(weekStart: LocalDate): Int {
        val from = weekStart.minusWeeks(1).atStartOfDay(clock.zone).toInstant()
        val to = weekStart.atStartOfDay(clock.zone).toInstant()
        return tasks.completedTasks(from).first().count { it.completedAt!! < to }
    }

    /** Keeps the leaves up to date. Whoever works for them, the mascot is the one that gets promoted. */
    private suspend fun countLeaves() = combine(achievements.progress, achievements.unlocked) { progress, unlocked -> leavesFor(progress, unlocked.size) }
        .distinctUntilChanged()
        .collectLatest { total ->
            val clothes = belongings.earn(total)
            val announced = clothes.announced
            when {
                announced == null -> belongings.announce(clothes.rank)
                clothes.rank > announced -> {
                    // After whatever there is to say about the task itself.
                    delay(2_500)
                    _unlocked.first { it.isEmpty() }
                    val speech = Speech(Mood.HANG_PARTY, Words.Naming(R.string.mascot_promoted, clothes.rank.title), MascotAction.OPEN_ROOM)
                    if (say(speech, Sound.PROMOTION)) {
                        _party.value = ++partiesSoFar
                        belongings.announce(clothes.rank)
                    }
                }
            }
        }

    /** Out of the blue: a remark about idling, a tip, or just small talk. */
    private suspend fun chat() {
        val now = SystemClock.elapsedRealtime()
        val chatter = settings.current().chatter
        val idle = now - touchedAt
        if (!isWelcome.value || !isRested(chatter.pauseMinutes?.times(60_000L)) || isFocusing()) return
        if (idle > IDLE_MILLIS) {
            if (hasNoticedIdling) return
            hasNoticedIdling = true
            say(Speech(Mood.HANG_NAP, Words.Any(R.array.mascot_idle)))
            return
        }
        // Not in the middle of something, and not the moment the app opens.
        if (idle < 2_500 || now - arrivedAt < SETTLING_MILLIS) return
        val tip = if (tipsThisVisit < if (chatter == Chatter.OFTEN) 4 else 2) nextTip(store.memory.first().tips, usage()) else null
        when {
            tip != null -> if (say(speechFor(tip))) {
                tipsThisVisit++
                store.remember { it.copy(tips = it.tips + tip) }
            }
            else -> say(Speech(listOf(Mood.HANG_WAVE, Mood.HANG_NAP, Mood.HANG_COOL).random(), Words.Any(R.array.mascot_small_talk)))
        }
    }

    private suspend fun react(event: TaskEvent) {
        when (event) {
            TaskEvent.COMPLETED -> {
                // After the row is gone, and after any achievement has had its say.
                delay(1_200)
                val today = LocalDate.now(clock)
                val left = tasks.openTasksNow().count { it.isBefore(today) || it.dueDate == today }
                val done = tasks.completedTasks(today.atStartOfDay(clock.zone).toInstant()).first().size
                // Not a comparison for equality: several tasks can be finished in one go.
                val reachedGoal = done >= settings.current().dailyGoal && store.memory.first().goalOn != today
                if (reachedGoal) store.remember { it.copy(goalOn = today) }
                when {
                    left == 0 && done >= 2 -> party(R.array.mascot_all_done)
                    reachedGoal -> party(R.array.mascot_goal)
                    done == 1 -> remark(R.array.mascot_first, chance = 0.6f)
                    else -> remark(R.array.mascot_done, chance = 0.3f)
                }
            }
            TaskEvent.HABIT_DONE -> {
                delay(1_200)
                val today = LocalDate.now(clock)
                val due = habits.habitsNow().filter { it.isScheduled(today) }
                if (due.size >= 2 && due.all { it.isDone(today) }) party(R.array.mascot_habits_done)
            }
            TaskEvent.POSTPONED -> {
                delay(700)
                remark(R.array.mascot_postponed, chance = 0.6f)
            }
            TaskEvent.TRASHED -> {
                delay(700)
                remark(R.array.mascot_trashed, chance = 0.3f)
            }
        }
    }

    private suspend fun followTimer() {
        var before: FocusState? = null
        timer.state.collect { state ->
            val previous = before
            before = state
            if (previous == null || previous.phase == state.phase) return@collect
            val ended = previous.isRunning && previous.left(clock.millis()) == 0L
            if (!ended) return@collect
            if (previous.phase == FocusPhase.FOCUS) say(Speech(Mood.HANG_PARTY, Words.Any(R.array.mascot_break)))
            else say(Speech(Mood.HANG_NAP, Words.Any(R.array.mascot_break_over)))
        }
    }

    @OptIn(FlowPreview::class)
    private suspend fun celebrateAchievements() = achievements.progress.debounce(800).collect { progress ->
        val new = achievements.unlockNew(progress)
        if (new.isEmpty()) return@collect
        combine(isWelcome, _speech) { welcome, current -> welcome && current?.stays != true }.first { it }
        hush()
        _unlocked.update { it + new }
        sounds.play(Sound.BADGE)
    }

    private suspend fun party(lines: Int) {
        _unlocked.first { it.isEmpty() }
        _party.value = ++partiesSoFar
        sounds.play(Sound.ALL_DONE)
        say(Speech(Mood.HANG_PARTY, Words.Any(lines)), sound = null)
    }

    private suspend fun remark(lines: Int, chance: Float) {
        val pause = settings.current().chatter.pauseMinutes ?: return
        if (Random.nextFloat() < chance && isRested(pause * 20_000L) && !isFocusing()) say(Speech(Mood.HANG_WAVE, Words.Any(lines)))
    }

    /** Waits for a good moment. False if there was none, or if nobody wants to hear it. */
    private suspend fun say(speech: Speech, sound: Sound? = Sound.DROP, evenIfQuiet: Boolean = false, patienceMillis: Long = PATIENCE_MILLIS): Boolean {
        val settings = settings.current()
        if (!settings.mascot || settings.chatter == Chatter.NEVER && !evenIfQuiet) return false
        withTimeoutOrNull(patienceMillis) {
            combine(isWelcome, _unlocked, _speech) { welcome, unlocked, current -> welcome && unlocked.isEmpty() && current == null }.first { it }
        } ?: return false
        _speech.value = speech
        spokeAt = SystemClock.elapsedRealtime()
        sound?.let(sounds::play)
        return true
    }

    private fun isRested(pauseMillis: Long?): Boolean {
        val last = spokeAt ?: return pauseMillis != null
        return pauseMillis != null && _speech.value == null && SystemClock.elapsedRealtime() - last >= pauseMillis
    }

    private suspend fun isFocusing() = timer.state.first().let { it.isRunning && it.phase == FocusPhase.FOCUS }

    private suspend fun usage(): Usage {
        val progress = achievements.progress.first()
        val open = tasks.openTasksNow()
        val owned = belongings.belongings.first()
        val today = LocalDate.now(clock)
        return Usage(
            openTasks = open.size,
            toPlan = tasksToPlan(open, today, plan.someday.first()).size,
            hasPlanned = plan.plannedOn.first() != null,
            untimedToday = open.count { it.dueDate == today && it.dueTime == null },
            streak = currentStreak(activeDays(), owned.rests, today),
            hasRested = owned.rests.isNotEmpty(),
            hasUnspentLeaves = owned.spent == 0 && owned.leaves >= Outfit.FLOWER.price,
            completed = progress.completed,
            hasHabits = habits.habitsNow().isNotEmpty(),
            hasFocused = progress.focusRounds > 0,
            hasWidget = widgets.isOnHomeScreen(),
            hasDigest = settings.current().digestEnabled,
            hasDecidedOnEvents = !settings.current().offersEvents,
            hasAutoBackup = autoBackups.state.first().isOn,
        )
    }

    private fun Task.isBefore(day: LocalDate) = dueDate.let { it != null && it < day }

    private companion object {
        const val OPENING_MILLIS = 1_800L
        const val SETTLING_MILLIS = 20_000L
        const val IDLE_MILLIS = 60_000L
        const val PATIENCE_MILLIS = 20_000L
        const val MANY = 8
        const val WORTH_PLANNING = 3
        const val WORTH_TELLING = 3
        val NEW_VISIT: Duration = Duration.ofHours(4)
        val LONG_GONE: Duration = Duration.ofDays(3)
    }
}
