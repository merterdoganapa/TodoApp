package com.mea.todoapp.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat
import com.mea.todoapp.di.AppScope
import com.mea.todoapp.sound.ATTRIBUTES
import com.mea.todoapp.sound.Ambience
import com.mea.todoapp.sound.AmbiencePlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Plays the chosen sound for as long as someone is focusing, and makes way when something else wants to be heard. */
@Singleton
class FocusAmbience @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val player: AmbiencePlayer,
    @param:AppScope private val scope: CoroutineScope,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val _playing = MutableStateFlow<Ambience?>(null)

    /** What accompanies the running round. [AmbienceService] keeps the app going until this is null. */
    val playing: StateFlow<Ambience?> = _playing.asStateFlow()

    /** The timer as of late. */
    @Volatile var focus: FocusState? = null
        private set
    private var chosen: Ambience? = null
    private var preview: Job? = null

    /** Set when something other than the user ended the sound. It stays off for the rest of the round. */
    private var isHushed = false

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(ATTRIBUTES)
        .setOnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> _playing.value?.let(player::play)
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> player.stop()
                AudioManager.AUDIOFOCUS_LOSS -> hush()
            }
        }
        .build()

    /** The headphones came off: nobody else has to hear this. */
    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = hush()
    }
    private var isListening = false

    @Synchronized
    fun follow(state: FocusState, chosen: Ambience?) {
        val isSameRound = focus?.let { it.isRunning && it.startedAt == state.startedAt } == true
        if (!isSameRound || chosen != this.chosen) isHushed = false
        focus = state
        this.chosen = chosen
        val wanted = chosen.takeIf { state.isRunning && state.phase == FocusPhase.FOCUS && !isHushed }
        if (wanted == null) return silence()
        if (wanted == _playing.value) return
        preview?.cancel()
        _playing.value = wanted
        // From the background this is allowed for exact alarms only. Then the round goes on in silence.
        val isAllowed = runCatching { ContextCompat.startForegroundService(context, Intent(context, AmbienceService::class.java)) }.isSuccess
        if (isAllowed) begin(wanted) else silence()
    }

    /** Lets [ambience] be heard for a moment, for whoever is choosing. */
    @Synchronized
    fun preview(ambience: Ambience?) {
        preview?.cancel()
        if (_playing.value != null) return
        if (ambience == null) return player.stop()
        begin(ambience)
        preview = scope.launch {
            delay(PREVIEW_MILLIS)
            silence()
        }
    }

    private fun begin(ambience: Ambience) {
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        if (!isListening) {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            ContextCompat.registerReceiver(context, unplugged, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            isListening = true
        }
        player.play(ambience)
    }

    @Synchronized
    private fun hush() {
        isHushed = true
        silence()
    }

    @Synchronized
    private fun silence() {
        _playing.value = null
        player.stop()
        audio.abandonAudioFocusRequest(request)
        if (isListening) context.unregisterReceiver(unplugged)
        isListening = false
    }

    private companion object {
        const val PREVIEW_MILLIS = 7_000L
    }
}
