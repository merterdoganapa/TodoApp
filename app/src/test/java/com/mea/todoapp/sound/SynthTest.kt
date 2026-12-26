package com.mea.todoapp.sound

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SynthTest {
    private val rate = 48_000

    private fun render(ambience: Ambience, seconds: Int, seed: Int = 7): FloatArray =
        FloatArray(rate * seconds * 2).also { synthFor(ambience, rate, seed).fill(it) }

    @Test
    fun `every sound is audible, never too loud, and about as loud as the others`() {
        val levels = Ambience.entries.associateWith { ambience ->
            val out = render(ambience, 30)
            // For listening to it, or looking at it.
            System.getenv("SYNTH_OUT")?.let { save(out, File(it, "$ambience.f32")) }
            assertTrue("$ambience is broken", out.all { it.isFinite() })
            assertTrue("$ambience is too loud", out.maxOf { abs(it) } < 0.99f)
            assertEquals("$ambience is off center", 0f, out.average().toFloat(), 0.01f)
            sqrt(out.sumOf { it.toDouble() * it } / out.size)
        }
        levels.forEach { (ambience, level) -> assertTrue("$ambience has a level of $level", level in 0.025..0.11) }
    }

    @Test
    fun `it goes on for hours without drifting away`() {
        val synth = synthFor(Ambience.WAVES, 8_000, 3)
        val block = FloatArray(8_000 * 2 * 60)
        repeat(90) { synth.fill(block) }
        assertTrue(block.all { abs(it) < 1f } && block.any { abs(it) > 0.01f })
    }

    @Test
    fun `no two are the same`() {
        assertTrue(!render(Ambience.RAIN, 1, seed = 1).contentEquals(render(Ambience.RAIN, 1, seed = 2)))
    }

    private fun save(samples: FloatArray, file: File) {
        val bytes = ByteBuffer.allocate(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach(bytes::putFloat)
        file.writeBytes(bytes.array())
    }
}
