package com.mea.todoapp.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import androidx.annotation.RawRes
import androidx.compose.runtime.getValue
import androidx.core.content.getSystemService
import com.mea.todoapp.R
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.di.AppScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class Sound(@param:RawRes internal val file: Int) {
    TASK_DONE(R.raw.done),
    HABIT_TICK(R.raw.tick),
    ALL_DONE(R.raw.all_done),
    BADGE(R.raw.badge),
    DROP(R.raw.drop),
    HMM(R.raw.hmm),
    YAWN(R.raw.yawn),
    SNORE(R.raw.snore),
    MUNCH(R.raw.munch),
    PURCHASE(R.raw.purchase),
    PROMOTION(R.raw.promotion),
}

/** Plays the app's short sounds, unless they are turned off here or the phone is on silent. */
@Singleton
class Sounds @Inject constructor(
    @param:ApplicationContext private val context: Context,
    settings: SettingsRepository,
    @AppScope scope: CoroutineScope,
) {
    private val enabled = settings.settings.map { it.sounds }.stateIn(scope, SharingStarted.Eagerly, false)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val loaded = ConcurrentHashMap.newKeySet<Int>()
    private var lastDone = 0L
    private var combo = 0

    /** Made on first use, so that opening the app does not wait for it. */
    private val pool by lazy {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build().apply {
            setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded += id }
        }
    }
    private val ids by lazy { Sound.entries.associateWith { pool.load(context, it.file, 1) } }

    /** Reads the files ahead of the first play. */
    fun prepare() {
        ids
    }

    fun play(sound: Sound) {
        if (!enabled.value || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val id = ids.getValue(sound)
        if (id in loaded) pool.play(id, 1f, 1f, 1, 0, if (sound == Sound.TASK_DONE) nextPitch() else 1f)
    }

    /** Finishing one task right after another climbs the scale. */
    private fun nextPitch(): Float {
        val now = SystemClock.uptimeMillis()
        combo = if (now - lastDone < COMBO_MILLIS) (combo + 1).coerceAtMost(STEPS.lastIndex) else 0
        lastDone = now
        return 2f.pow(STEPS[combo] / 12f)
    }

    private companion object {
        const val COMBO_MILLIS = 6_000L
        val STEPS = intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)
    }
}
