package com.mea.todoapp.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/** Something to listen to while working. Names are stored, so they must not change. */
enum class Ambience { RAIN, FOREST, WAVES, FIRE, SNORE }

internal fun synthFor(ambience: Ambience, rate: Int, seed: Int): Synth = when (ambience) {
    Ambience.RAIN -> Rain(rate, seed)
    Ambience.FOREST -> Forest(rate, seed)
    Ambience.WAVES -> Waves(rate, seed)
    Ambience.FIRE -> Fire(rate, seed)
    Ambience.SNORE -> Snore(rate, seed)
}

/** Makes a sound up as it goes, sample by sample, so that it never repeats and takes no room in the app. */
internal abstract class Synth(protected val rate: Int, seed: Int) {
    private var noise = seed or 1
    private var frame = 0
    protected var left = 0f
    protected var right = 0f

    /** Fills [out] with samples for left and right in turn. */
    fun fill(out: FloatArray) {
        for (i in 0 until out.size - 1 step 2) {
            if (frame++ % STEP == 0) control()
            sample()
            out[i] = soften(left)
            out[i + 1] = soften(right)
        }
    }

    /** What changes slowly, once every [STEP] samples. */
    protected abstract fun control()
    protected abstract fun sample()

    /** Between -1 and 1. */
    protected fun white(): Float {
        noise = noise xor (noise shl 13)
        noise = noise xor (noise ushr 17)
        noise = noise xor (noise shl 5)
        return noise * (1f / 2_147_483_648f)
    }

    /** Between 0 and 1. */
    protected fun chance(): Float = abs(white())
    protected fun between(from: Float, to: Float): Float = from + (to - from) * chance()

    /** Samples until something happens again that happens [perSecond] times on average. */
    protected fun wait(perSecond: Float): Int = (-ln(chance().coerceAtLeast(1e-4f)) * rate / perSecond).toInt() + 1

    private fun soften(x: Float) = if (abs(x) < 0.6f) x else (if (x < 0) -1 else 1) * (1f - 0.4f * exp(-(abs(x) - 0.6f) / 0.4f))

    /** Wanders between 0 and 1, reaching a new place about every [seconds]. One step per [control]. */
    protected inner class Drift(private val seconds: Float) {
        private var from = chance()
        private var to = chance()
        private var at = 0f
        private var speed = STEP / (seconds * rate)

        fun next(): Float {
            at += speed
            if (at >= 1f) {
                at = 0f
                from = to
                to = chance()
                speed = STEP / (seconds * between(0.6f, 1.4f) * rate)
            }
            return from + (to - from) * (0.5f - 0.5f * cos(PI.toFloat() * at))
        }
    }

    protected inner class LowPass(hz: Float) {
        private var y = 0f
        private var a = 0f

        init {
            tune(hz)
        }

        fun tune(hz: Float) {
            a = 1f - exp(-2f * PI.toFloat() * hz / rate)
        }

        fun next(x: Float): Float {
            y += a * (x - y)
            return y
        }
    }

    /** Lets through what is around one pitch. */
    protected inner class Band {
        private var a1 = 0f
        private var a2 = 0f
        private var k = 1f
        private var s1 = 0f
        private var s2 = 0f

        fun tune(hz: Float, q: Float): Band {
            val g = tan(PI.toFloat() * hz.coerceAtMost(rate * 0.45f) / rate)
            k = 1f / q
            a1 = 1f / (1f + g * (g + k))
            a2 = g * a1
            return this
        }

        fun next(x: Float): Float {
            val v3 = x - s2
            val v1 = a1 * s1 + a2 * v3
            val v2 = s2 + a2 * s1 + a2 * a2 / a1 * v3
            s1 = 2 * v1 - s1
            s2 = 2 * v2 - s2
            return v1 * k
        }
    }

    /** Short sounds that die away: drops, sparks. */
    protected inner class Pings(count: Int) {
        private inner class Ping {
            val band = Band()
            var level = 0f
            var fade = 0f
            var pan = 0.5f
        }

        private val all = List(count) { Ping() }
        private var turn = 0
        var left = 0f
        var right = 0f

        fun start(hz: Float, q: Float, seconds: Float, level: Float) = with(all[turn++ % all.size]) {
            band.tune(hz, q)
            this.level = level
            fade = exp(-1f / (seconds * rate))
            pan = between(0.1f, 0.9f)
        }

        fun next() {
            left = 0f
            right = 0f
            for (i in all.indices) {
                val ping = all[i]
                if (ping.level < 1e-4f) continue
                val x = ping.band.next(white()) * ping.level
                ping.level *= ping.fade
                left += x * (1f - ping.pan)
                right += x * ping.pan
            }
        }
    }

    protected companion object {
        const val STEP = 64
    }
}

private class Rain(rate: Int, seed: Int) : Synth(rate, seed) {
    private val low = List(2) { LowPass(700f) }
    private val high = List(2) { LowPass(4_200f) to LowPass(6_000f) }
    private val cut = List(2) { LowPass(450f) }
    private val drift = Drift(7f)
    private val drops = Pings(14)
    private var strength = 1f
    private var untilDrop = 0

    override fun control() {
        strength = 0.75f + 0.5f * drift.next()
    }

    override fun sample() {
        if (untilDrop-- <= 0) {
            untilDrop = wait(26f * strength)
            // Most are far away, few hit the window sill.
            drops.start(between(1_300f, 5_200f), between(4f, 12f), between(0.004f, 0.016f), 0.15f + 1.6f * chance().pow(4))
        }
        drops.next()
        left = channel(0) + drops.left
        right = channel(1) + drops.right
    }

    private fun channel(i: Int): Float {
        val x = white()
        val (first, second) = high[i]
        val hiss = second.next(first.next(x))
        return strength * (0.2f * (hiss - cut[i].next(hiss)) + 0.3f * low[i].next(x))
    }
}

private class Forest(rate: Int, seed: Int) : Synth(rate, seed) {
    private val wind = List(2) { LowPass(400f) }
    private val leaves = List(2) { Band().tune(2_400f, 0.6f) }
    private val gust = Drift(5f)
    private var strength = 0f

    // A bird sings a few notes, then thinks about it.
    private var untilSong = rate * 2
    private var notes = 0
    private var noteAt = 0
    private var noteLength = 1
    private var pitch = 0f
    private var bend = 0f
    private var phase = 0f
    private var pan = 0.5f
    private var loudness = 0f
    private val echo = FloatArray(rate / 5)
    private var echoAt = 0

    override fun control() {
        strength = gust.next()
        wind.forEach { it.tune(180f + 520f * strength) }
    }

    override fun sample() {
        val song = bird()
        val back = echo[echoAt]
        echo[echoAt] = song + back * 0.35f
        echoAt = (echoAt + 1) % echo.size
        left = air(0) + song * (1f - pan) + back * 0.3f
        right = air(1) + song * pan + back * 0.22f
    }

    private fun air(i: Int): Float {
        val x = white()
        return wind[i].next(x) * (0.32f + 0.4f * strength) + leaves[i].next(x) * 0.075f * strength * strength
    }

    private fun bird(): Float {
        if (untilSong > 0) {
            if (--untilSong == 0) {
                notes = between(2f, 7f).toInt()
                pitch = between(2_300f, 4_300f)
                bend = between(-900f, 1_100f)
                noteLength = (between(0.06f, 0.16f) * rate).toInt()
                pan = between(0.1f, 0.9f)
                loudness = between(0.03f, 0.1f)
                noteAt = 0
            }
            return 0f
        }
        val part = noteAt.toFloat() / noteLength
        if (++noteAt > noteLength * 1.7f) {
            noteAt = 0
            pitch += between(-160f, 160f)
            if (--notes <= 0) untilSong = wait(0.16f) + rate
        }
        if (part >= 1f) return 0f
        phase = (phase + (pitch + bend * part + 70f * sin(part * 40f)) / rate) % 1f
        return sin(2 * PI.toFloat() * phase) * sin(PI.toFloat() * part).pow(2) * loudness
    }
}

private class Waves(rate: Int, seed: Int) : Synth(rate, seed) {
    /** Comes in, breaks, and runs out again. */
    private inner class Swell(private var at: Float) {
        private val water = List(2) { LowPass(400f) }
        private var speed = STEP / (9f * rate)
        private var height = 1f
        private var level = 0f
        private var pan = 0.5f

        fun control() {
            at += speed
            if (at >= 1f) {
                at = 0f
                speed = STEP / (between(8f, 13f) * rate)
                height = between(0.65f, 1f)
                pan = between(0.35f, 0.65f)
            }
            val rise = if (at < CREST) (at / CREST).pow(2.4f) else exp(-(at - CREST) * 4.6f) * (1f - ((at - CREST) / (1f - CREST)).pow(4))
            level = rise * height
            water.forEach { it.tune(260f + 2_600f * level * level) }
        }

        fun next(i: Int) = water[i].next(white()) * level * (if (i == 0) 1f - pan else pan) * 1.2f
    }

    private val swells = listOf(Swell(0.1f), Swell(0.6f))
    private val deep = List(2) { LowPass(140f) }

    override fun control() = swells.forEach { it.control() }

    override fun sample() {
        left = channel(0)
        right = channel(1)
    }

    private fun channel(i: Int) = swells[0].next(i) + swells[1].next(i) + deep[i].next(white()) * 0.35f

    private companion object {
        const val CREST = 0.42f
    }
}

private class Fire(rate: Int, seed: Int) : Synth(rate, seed) {
    private val rumble = List(2) { LowPass(190f) to LowPass(380f) }
    private val hiss = List(2) { LowPass(3_200f) }
    private val flicker = Drift(0.35f)
    private val mood = Drift(4f)
    private val sparks = Pings(12)
    private var strength = 0f
    private var liveliness = 0f
    private var untilSpark = 0

    override fun control() {
        strength = 0.55f + 0.45f * flicker.next()
        liveliness = mood.next()
    }

    override fun sample() {
        if (untilSpark-- <= 0) {
            untilSpark = wait(3f + 15f * liveliness * liveliness)
            if (chance() < 0.07f) sparks.start(between(280f, 800f), 1.6f, between(0.015f, 0.035f), between(0.5f, 1.3f))
            else sparks.start(between(1_100f, 5_600f), between(1.2f, 4f), between(0.0015f, 0.008f), 0.25f + 2.2f * chance().pow(3))
        }
        sparks.next()
        left = channel(0) + sparks.left
        right = channel(1) + sparks.right
    }

    private fun channel(i: Int): Float {
        val x = white()
        val (first, second) = rumble[i]
        return second.next(first.next(x)) * 0.95f * strength + (x - hiss[i].next(x)) * 0.008f * (0.5f + strength)
    }
}

/** The mascot at work. */
private class Snore(rate: Int, seed: Int) : Synth(rate, seed) {
    private val throat = Band().tune(210f, 1.4f)
    private val nose = Band().tune(560f, 2.2f)
    private val lips = Band().tune(900f, 5f)
    private val room = List(2) { LowPass(320f) }
    private var time = 0f
    private var length = 6.4f
    private var depth = 1f
    private var rattle = 0f
    private var whistle = 0f
    private var whistles = false
    private var inhale = 0f
    private var exhale = 0f
    private var tone = 700f

    override fun control() {
        time += STEP.toFloat() / rate
        if (time >= length) {
            time = 0f
            length = between(5.8f, 7.4f)
            depth = between(0.6f, 1f)
            whistles = chance() < 0.4f
        }
        inhale = hump(time / 1.9f) * depth
        exhale = hump((time - 2.5f) / 2.3f)
        val out = ((time - 2.5f) / 2.3f).coerceIn(0f, 1f)
        tone = 980f - 330f * out
        lips.tune(tone, 5f)
    }

    override fun sample() {
        rattle = (rattle + (27f + 11f * inhale) / rate) % 1f
        // The palate opens quickly and falls shut slowly.
        val flap = (1f - rattle).pow(3) * inhale
        val x = white()
        val breath = throat.next(x * flap) * 2.9f + nose.next(x * flap) * 2.6f + lips.next(x) * exhale * 0.32f
        whistle = (whistle + tone / rate) % 1f
        val song = if (whistles) sin(2 * PI.toFloat() * whistle) * exhale * exhale * 0.05f else 0f
        left = breath + song + room[0].next(white()) * 0.06f
        right = breath * 0.86f + song + room[1].next(white()) * 0.06f
    }

    private fun hump(part: Float) = if (part <= 0f || part >= 1f) 0f else sin(PI.toFloat() * part).pow(1.3f)
}
