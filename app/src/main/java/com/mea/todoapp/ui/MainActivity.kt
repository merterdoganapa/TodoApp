package com.mea.todoapp.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.ui.nav.CalendarRoute
import com.mea.todoapp.ui.nav.FocusRoute
import com.mea.todoapp.ui.nav.HabitsRoute
import com.mea.todoapp.ui.nav.SettingsRoute
import com.mea.todoapp.ui.nav.TodayRoute
import com.mea.todoapp.ui.theme.TodoTheme
import com.mea.todoapp.ui.theme.isDark
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MainViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    /** Null until loaded, so that the app never flashes in the wrong theme. */
    val settings: StateFlow<Settings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Kept here so that a request is handled once, even if the activity is recreated in between. */
    val requests = Channel<OpenRequest>(Channel.BUFFERED)
    val requestFlow = requests.receiveAsFlow()

    /** Set once the first screen has its data. Until then the splash screen stays, instead of an empty page. */
    var isContentReady = false
}

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var actions: TaskActions
    @Inject lateinit var time: TimeSource
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val started = SystemClock.uptimeMillis()
        installSplashScreen().setKeepOnScreenCondition {
            val isWaiting = !viewModel.isContentReady && SystemClock.uptimeMillis() - started < MAX_SPLASH_MILLIS
            viewModel.settings.value == null || isWaiting
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val loaded by viewModel.settings.collectAsStateWithLifecycle()
            val settings = loaded ?: return@setContent
            val now by time.now.collectAsStateWithLifecycle()
            val dark = isDark(settings.theme)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalSettings provides settings, LocalNow provides now, LocalTaskActions provides actions) {
                TodoTheme(settings) { MainScreen(viewModel.requestFlow, onContentReady = { viewModel.isContentReady = true }) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        // Reopening from the recent apps list delivers the old intent again.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val request = when (intent.action) {
            ACTION_OPEN_TASK -> OpenRequest.OpenTask(intent.getLongExtra(EXTRA_TASK_ID, 0))
            ACTION_ADD_TASK -> OpenRequest.AddTask("")
            Intent.ACTION_SEND -> OpenRequest.AddTask(sharedText(intent))
            Intent.ACTION_PROCESS_TEXT -> OpenRequest.AddTask(intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty())
            OPEN_TODAY -> OpenRequest.OpenTab(TodayRoute)
            OPEN_CALENDAR -> OpenRequest.OpenTab(CalendarRoute)
            OPEN_HABITS -> OpenRequest.OpenTab(HabitsRoute)
            OPEN_FOCUS -> OpenRequest.OpenTab(FocusRoute)
            OPEN_SETTINGS -> OpenRequest.OpenTab(SettingsRoute)
            else -> return
        }
        viewModel.requests.trySend(request)
    }

    private fun sharedText(intent: Intent): String {
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        // Browsers share the page title as the subject and the address as the text.
        return if (subject.isEmpty() || subject in text) text else "$subject $text"
    }

    companion object {
        const val ACTION_OPEN_TASK = "com.mea.todoapp.OPEN_TASK"
        const val ACTION_ADD_TASK = "com.mea.todoapp.ADD_TASK"
        const val OPEN_TODAY = "com.mea.todoapp.OPEN_TODAY"
        const val OPEN_CALENDAR = "com.mea.todoapp.OPEN_CALENDAR"
        const val OPEN_HABITS = "com.mea.todoapp.OPEN_HABITS"
        const val OPEN_FOCUS = "com.mea.todoapp.OPEN_FOCUS"
        const val OPEN_SETTINGS = "com.mea.todoapp.OPEN_SETTINGS"
        private const val EXTRA_TASK_ID = "task_id"
        private const val MAX_SPLASH_MILLIS = 1_500

        fun intent(context: Context, action: String): Intent = Intent(context, MainActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        fun taskIntent(context: Context, taskId: Long): Intent = intent(context, ACTION_OPEN_TASK).putExtra(EXTRA_TASK_ID, taskId)
    }
}
