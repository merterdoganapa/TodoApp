package com.mea.todoapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import com.mea.todoapp.R
import com.mea.todoapp.domain.Favor
import com.mea.todoapp.ui.achievements.AchievementsScreen
import com.mea.todoapp.ui.achievements.Celebration
import com.mea.todoapp.ui.browse.BrowseScreen
import com.mea.todoapp.ui.calendar.CalendarScreen
import com.mea.todoapp.ui.calendar.FlowRequest
import com.mea.todoapp.ui.components.FitText
import com.mea.todoapp.ui.editor.LocalQuickAdd
import com.mea.todoapp.ui.editor.QuickAddController
import com.mea.todoapp.ui.editor.QuickAddSheet
import com.mea.todoapp.ui.editor.TaskEditorScreen
import com.mea.todoapp.ui.focus.FocusScreen
import com.mea.todoapp.ui.habits.HabitsScreen
import com.mea.todoapp.ui.journey.JourneyScreen
import com.mea.todoapp.ui.mascot.Confetti
import com.mea.todoapp.ui.mascot.LeafFlights
import com.mea.todoapp.ui.mascot.LocalMascotStage
import com.mea.todoapp.ui.mascot.LocalOutfits
import com.mea.todoapp.ui.mascot.MascotAction
import com.mea.todoapp.ui.mascot.MascotPopup
import com.mea.todoapp.ui.mascot.MascotStage
import com.mea.todoapp.ui.mascot.MascotViewModel
import com.mea.todoapp.ui.mascot.RoomScreen
import com.mea.todoapp.ui.matrix.MatrixScreen
import com.mea.todoapp.ui.nav.AchievementsRoute
import com.mea.todoapp.ui.nav.BrowseRoute
import com.mea.todoapp.ui.nav.CalendarRoute
import com.mea.todoapp.ui.nav.CompletedRoute
import com.mea.todoapp.ui.nav.EditorRoute
import com.mea.todoapp.ui.nav.FocusRoute
import com.mea.todoapp.ui.nav.HabitsRoute
import com.mea.todoapp.ui.nav.JourneyRoute
import com.mea.todoapp.ui.nav.ListKind
import com.mea.todoapp.ui.nav.MatrixRoute
import com.mea.todoapp.ui.nav.PlanRoute
import com.mea.todoapp.ui.nav.RoomRoute
import com.mea.todoapp.ui.nav.SearchRoute
import com.mea.todoapp.ui.nav.SettingsRoute
import com.mea.todoapp.ui.nav.StatsRoute
import com.mea.todoapp.ui.nav.StoryRoute
import com.mea.todoapp.ui.nav.TaskListRoute
import com.mea.todoapp.ui.nav.TemplatesRoute
import com.mea.todoapp.ui.nav.TodayRoute
import com.mea.todoapp.ui.nav.TrashRoute
import com.mea.todoapp.ui.plan.PlanScreen
import com.mea.todoapp.ui.search.SearchScreen
import com.mea.todoapp.ui.settings.SettingsScreen
import com.mea.todoapp.ui.stats.StatsScreen
import com.mea.todoapp.ui.story.StoryScreen
import com.mea.todoapp.ui.tasks.CompletedScreen
import com.mea.todoapp.ui.tasks.TaskListScreen
import com.mea.todoapp.ui.tasks.TodayScreen
import com.mea.todoapp.ui.tasks.TrashScreen
import com.mea.todoapp.ui.templates.TemplatesScreen
import com.mea.todoapp.ui.theme.ColoredTheme
import com.mea.todoapp.ui.theme.card
import com.mea.todoapp.ui.theme.isDark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

private enum class Tab(val route: Any, val label: Int, val icon: ImageVector) {
    TODAY(TodayRoute, R.string.today, Icons.Rounded.WbSunny),
    CALENDAR(CalendarRoute, R.string.calendar, Icons.Rounded.CalendarMonth),
    LISTS(BrowseRoute, R.string.lists, Icons.Rounded.Checklist),
    HABITS(HabitsRoute, R.string.habits, Icons.Rounded.Repeat),
    FOCUS(FocusRoute, R.string.focus, Icons.Rounded.Timer),
}

/** A request from outside the app: a notification, the widget, a shortcut, or shared text. */
sealed interface OpenRequest {
    data class OpenTask(val id: Long) : OpenRequest
    data class AddTask(val text: String) : OpenRequest
    data class OpenTab(val route: Any) : OpenRequest
}

@Composable
fun MainScreen(requests: Flow<OpenRequest>, onContentReady: () -> Unit, mascot: MascotViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val quickAdd = remember { QuickAddController() }
    val flow = remember { FlowRequest() }
    val today = LocalNow.current.toLocalDate()
    val openFlow = {
        flow.day = today
        nav.openTab(CalendarRoute)
    }
    val snackbars = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val actions = LocalTaskActions.current

    LaunchedEffect(resources) {
        actions.messages.collectLatest { message ->
            val text = when (message) {
                is Message.Text -> resources.getString(message.text)
                is Message.Count -> resources.getQuantityString(message.text, message.count, message.count)
            }
            val undo = message.undo
            val result = snackbars.showSnackbar(
                text, actionLabel = undo?.let { resources.getString(R.string.undo) }, duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) undo?.invoke()
        }
    }
    LaunchedEffect(Unit) {
        requests.collect { request ->
            when (request) {
                is OpenRequest.OpenTask -> nav.navigate(EditorRoute(request.id)) { launchSingleTop = true }
                is OpenRequest.AddTask -> quickAdd.open(request.text)
                is OpenRequest.OpenTab -> nav.openTab(request.route)
            }
        }
    }

    // Asked for when the first reminder is set, when it is clear what it is for.
    val permission = rememberLauncherForActivityResult(RequestPermission()) {}
    val onReminderSet = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val entry by nav.currentBackStackEntryAsState()
    // A notification or shortcut can open another screen right away. That one is not waited for.
    LaunchedEffect(entry) { if (entry?.destination?.hasRoute(TodayRoute::class) == false) onContentReady() }
    val currentTab = Tab.entries.firstOrNull { tab -> entry?.destination?.hasRoute(tab.route::class) == true }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val showBottomBar = !wide && currentTab != null
    // The bottom bar keeps what floats above it clear of the system's navigation bar.
    val floating = if (showBottomBar) Modifier else Modifier.navigationBarsPadding()

    val speech by mascot.speech.collectAsStateWithLifecycle()
    val unlocked by mascot.unlocked.collectAsStateWithLifecycle()
    val outfits by mascot.outfits.collectAsStateWithLifecycle()
    val party by mascot.party.collectAsStateWithLifecycle()
    val stage = remember { MascotStage(mascot::poke) }
    // Where a leaf starts. Nothing has to be drawn anew for it, so it is not a state.
    val lastTouch = remember { arrayOf(Offset.Zero) }
    // It keeps quiet over the editor, the search and the add sheet.
    val isWelcome = currentTab != null && quickAdd.openWith == null
    LaunchedEffect(isWelcome) { mascot.setWelcome(isWelcome) }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { mascot.live() } }

    CompositionLocalProvider(LocalQuickAdd provides quickAdd, LocalMascotStage provides stage, LocalOutfits provides outfits) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        lastTouch[0] = awaitPointerEvent(PointerEventPass.Initial).changes.first().position
                        mascot.touched()
                    }
                }
            },
        ) {
            Row(Modifier.fillMaxSize()) {
                if (wide && currentTab != null) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.background) {
                        Spacer(Modifier.weight(1f))
                        Tab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = tab == currentTab,
                                onClick = { nav.openTab(tab.route) },
                                icon = { Icon(tab.icon, null) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    contentWindowInsets = WindowInsets(0),
                    snackbarHost = {
                        SnackbarHost(snackbars, floating.padding(horizontal = 4.dp)) { Snackbar(it, shape = MaterialTheme.shapes.medium) }
                    },
                    floatingActionButton = {
                        val other = quickAdd.other
                        AnimatedVisibility(
                            quickAdd.defaults != null || other != null, floating,
                            enter = scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(), exit = scaleOut() + fadeOut(),
                        ) {
                            ColoredTheme(quickAdd.color) {
                                FloatingActionButton(
                                    { if (other != null) other.onClick() else quickAdd.open() },
                                    Modifier.size(64.dp),
                                    shape = MaterialTheme.shapes.large,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                ) { Icon(Icons.Rounded.Add, stringResource(other?.label ?: R.string.add_task), Modifier.size(30.dp)) }
                            }
                        }
                    },
                    bottomBar = { if (showBottomBar) FloatingTabs(currentTab) { nav.openTab(it.route) } },
                ) { padding ->
                    // Room to scroll the last row out from under the add button.
                    val content = PaddingValues(top = 4.dp, bottom = padding.calculateBottomPadding() + 96.dp)
                    Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
                        // Rows that span a whole tablet are hard to follow from one end to the other.
                        AppNavHost(nav, flow, openFlow, content, onReminderSet, onContentReady, Modifier.widthIn(max = 840.dp))
                    }
                }
            }
            MascotPopup(
                speech,
                onAction = { action ->
                    mascot.act(action)
                    when (action) {
                        MascotAction.OPEN_PLAN -> nav.navigate(PlanRoute)
                        MascotAction.OPEN_FLOW -> openFlow()
                        MascotAction.OPEN_ROOM -> nav.navigate(RoomRoute)
                        MascotAction.ADD_TASK -> quickAdd.open()
                        MascotAction.OPEN_HABITS -> nav.openTab(HabitsRoute)
                        MascotAction.OPEN_FOCUS -> nav.openTab(FocusRoute)
                        MascotAction.OPEN_ACHIEVEMENTS -> nav.navigate(AchievementsRoute)
                        MascotAction.OPEN_STORY -> nav.navigate(StoryRoute)
                        MascotAction.OPEN_JOURNEY -> nav.navigate(JourneyRoute)
                        MascotAction.OPEN_STATS -> nav.navigate(StatsRoute)
                        MascotAction.OPEN_SETTINGS -> nav.navigate(SettingsRoute)
                        else -> Unit
                    }
                },
                onDone = mascot::hush,
                Modifier.align(Alignment.TopCenter),
            )
            if (LocalSettings.current.mascot) LeafFlights(LocalTaskActions.current.events, mascot.gifts, { lastTouch[0] })
            Confetti(party, onDone = mascot::partyOver)
        }
        if (unlocked.isNotEmpty()) {
            Celebration(unlocked, mascot::celebrated) {
                mascot.celebrated()
                nav.navigate(AchievementsRoute) { launchSingleTop = true }
            }
        }
        quickAdd.openWith?.let { request ->
            QuickAddSheet(request, { quickAdd.openWith = null }, onReminderSet)
        }
    }
}

/** The tabs as a bar that floats over the page. The current one shows its name. */
@Composable
private fun FloatingTabs(current: Tab?, onSelect: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to colors.background.copy(alpha = 0f), 0.5f to colors.background.copy(alpha = 0.92f), 1f to colors.background))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
        Alignment.Center,
    ) {
        Surface(
            Modifier.widthIn(max = 440.dp),
            shape = CircleShape,
            color = if (colors.isDark) colors.surfaceContainerHigh else colors.card,
            shadowElevation = 10.dp,
        ) {
            Row(Modifier.fillMaxWidth().padding(6.dp).selectableGroup(), Arrangement.SpaceBetween) {
                Tab.entries.forEach { tab ->
                    // The name gets the room that the icons leave, so that no icon is squeezed on a small screen.
                    FloatingTab(tab, tab == current, if (tab == current) Modifier.weight(1f, fill = false) else Modifier) { onSelect(tab) }
                }
            }
        }
    }
}

@Composable
private fun FloatingTab(tab: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val narrow = LocalConfiguration.current.screenWidthDp < 400
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) colors.primaryContainer else colors.primaryContainer.copy(alpha = 0f), label = "tab")
    val content by animateColorAsState(if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant, label = "tab content")
    val label = stringResource(tab.label)
    Row(
        modifier
            .height(52.dp)
            .clip(CircleShape)
            .background(container)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (narrow) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tab.icon, label.takeIf { !selected }, Modifier.size(24.dp), tint = content)
        AnimatedVisibility(
            selected,
            enter = expandHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
            exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(),
        ) {
            FitText(label, MaterialTheme.typography.labelLarge, Modifier.padding(start = if (narrow) 6.dp else 8.dp), content)
        }
    }
}

@Composable
private fun AppNavHost(
    nav: NavHostController, flow: FlowRequest, openFlow: () -> Unit, padding: PaddingValues, onReminderSet: () -> Unit, onTodayLoaded: () -> Unit,
    modifier: Modifier,
) {
    val back: () -> Unit = { nav.popBackStack() }
    val openTask: (Long) -> Unit = { nav.navigate(EditorRoute(it)) { launchSingleTop = true } }
    NavHost(
        nav, TodayRoute, modifier,
        enterTransition = { fadeIn(tween(220, 60)) + scaleIn(tween(260), initialScale = 0.96f) },
        exitTransition = { fadeOut(tween(120)) },
        popEnterTransition = { fadeIn(tween(220, 60)) },
        popExitTransition = { fadeOut(tween(140)) + scaleOut(tween(200), targetScale = 0.96f) },
    ) {
        composable<TodayRoute> { TodayScreen(padding, openTask, { nav.navigate(it) { launchSingleTop = true } }, openFlow, onTodayLoaded) }
        composable<PlanRoute> { PlanScreen(
                back,
                onOpenFlow = {
                    back()
                    openFlow()
                },
            ) }
        composable<CalendarRoute> { CalendarScreen(padding, openTask, flow) }
        composable<BrowseRoute> { BrowseScreen(padding, { nav.navigate(it) }) }
        composable<HabitsRoute> { HabitsScreen(padding, onReminderSet) }
        composable<FocusRoute> { FocusScreen(padding, { nav.navigate(JourneyRoute) }, onReminderSet) }
        composable<TaskListRoute> { TaskListScreen(padding, back, openTask) }
        composable<EditorRoute> { TaskEditorScreen(back, { nav.openTab(FocusRoute) }, onReminderSet) }
        composable<SearchRoute> { SearchScreen(padding, back, openTask) }
        composable<MatrixRoute> { MatrixScreen(back, openTask) }
        composable<CompletedRoute> { CompletedScreen(padding, back, openTask) }
        composable<TrashRoute> { TrashScreen(padding, back) }
        composable<AchievementsRoute> { AchievementsScreen(padding, back) }
        composable<RoomRoute> {
            RoomScreen(
                padding, back,
                onOpenJourney = { nav.navigate(JourneyRoute) },
                onOpenFavor = {
                    when (it) {
                        Favor.FINISH_3, Favor.BEFORE_NOON, Favor.IMPORTANT, Favor.LATE -> nav.openTab(TodayRoute)
                        Favor.FOCUS -> nav.openTab(FocusRoute)
                        Favor.HABIT -> nav.openTab(HabitsRoute)
                        Favor.PLAN -> nav.navigate(PlanRoute)
                        Favor.FEED -> Unit
                    }
                },
            )
        }
        composable<JourneyRoute> { JourneyScreen(padding, back) }
        composable<StatsRoute> { StatsScreen(padding, back, { nav.navigate(StoryRoute) }) }
        // Over everything else, up to the edges of the screen.
        dialog<StoryRoute>(dialogProperties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { StoryScreen(back) }
        composable<TemplatesRoute> {
            TemplatesScreen(padding, back, onOpenList = { listId ->
                nav.navigate(if (listId == null) TaskListRoute(ListKind.INBOX) else TaskListRoute(ListKind.LIST, listId)) { popUpTo<TemplatesRoute> { inclusive = true } }
            })
        }
        composable<SettingsRoute> { SettingsScreen(padding, back, onReminderSet) }
    }
}

private fun NavHostController.openTab(route: Any) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
