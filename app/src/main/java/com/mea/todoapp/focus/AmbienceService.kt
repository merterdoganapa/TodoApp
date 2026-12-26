package com.mea.todoapp.focus

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.mea.todoapp.reminders.Notifier
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the app alive while [FocusAmbience] plays, also with the screen off. It borrows the notification of
 * the running timer, so there is only ever one. It ends itself: whoever stops a service that has not
 * reached the foreground yet brings the app down.
 */
@AndroidEntryPoint
class AmbienceService : Service() {
    @Inject lateinit var ambience: FocusAmbience
    @Inject lateinit var notifier: Notifier

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastStart = 0
    private var isWatching = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        val state = ambience.focus ?: FocusState(totalMillis = 0)
        ServiceCompat.startForeground(
            this, Notifier.FOCUS_ID, notifier.focusRunning(state), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        if (!isWatching) {
            isWatching = true
            scope.launch { ambience.playing.collect { if (it == null) finish() } }
        } else if (ambience.playing.value == null) {
            finish()
        }
        return START_NOT_STICKY
    }

    private fun finish() {
        // The timer may well go on without a sound, and then so does its notification.
        val stays = ambience.focus?.isRunning == true
        ServiceCompat.stopForeground(this, if (stays) ServiceCompat.STOP_FOREGROUND_DETACH else ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(lastStart)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
