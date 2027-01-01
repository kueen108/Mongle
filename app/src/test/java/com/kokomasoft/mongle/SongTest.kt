package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Ear
import com.kokomasoft.mongle.core.Song
import com.kokomasoft.mongle.core.Songs
import com.kokomasoft.mongle.ui.Synth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class SongTest {
    /** 사람처럼 흔들리고 미끄러지고 숨소리가 섞인 콧노래. 음과 박자. */
    private fun hum(notes: List<Pair<Int, Float>>, off: Float = 0f, beat: Float = 0.5f, rate: Int = 44_100, seed: Int = 1, gap: Float = 0.06f): FloatArray {
        val r = Random(seed); val out = ArrayList<Float>()
        repeat(rate / 3) { out += (r.nextFloat() - 0.5f) * 0.004f }
        var phase = 0.0; var last = notes[0].first.toFloat()
        for ((n, b) in notes) {
            val wrong = (r.nextFloat() - 0.5f) * 0.4f
            val count = (b * beat * rate).toInt()
            for (i in 0 until count) {
                val t = i / rate.toFloat(); val left = (count - i) / rate.toFloat()
                last += (n + off + wrong - last) * 53f / rate
                val note = last + 0.18f * sin(2 * PI * 5.5 * t).toFloat()
                phase += 2 * PI * 440.0 * 2.0.pow((note - 69) / 12.0) / rate
                val env = minOf(1f, t / 0.03f, maxOf(0.12f, (left - gap / 2) / 0.04f))
                out += ((sin(phase) + 0.6 * sin(2 * phase) + 0.35 * sin(3 * phase)).toFloat() * 0.12f * env + (r.nextFloat() - 0.5f) * 0.006f)
            }
        }
        repeat(rate / 2) { out += (r.nextFloat() - 0.5f) * 0.004f }
        return out.toFloatArray()
    }

    private fun write(sound: FloatArray, rate: Int = 44_100): Song? {
        val ear = Ear(rate)
        for (i in sound.indices step 1000) ear.feed(sound.copyOfRange(i, minOf(sound.size, i + 1000)))
        return Songs.write(ear.heard)
    }

    private val star = listOf(60 to 1f, 60 to 1f, 67 to 1f, 67 to 1f, 69 to 1f, 69 to 1f, 67 to 2f, 65 to 1f, 65 to 1f, 64 to 1f, 64 to 1f, 62 to 1f, 62 to 1f, 60 to 2f)

    /** 몇 번째 음부터 얼마나 높은지만 본다. */
    private fun shape(s: Song) = s.tones.map { it.note - s.tones[0].note }

    @Test fun `흥얼거린 노래를 알아듣는다`() {
        for (off in listOf(0f, 0.35f, -0.4f, -12.2f, 5.1f)) for (seed in 1..3) {
            val s = write(hum(star, off, seed = seed))!!
            assertEquals("off $off", star.map { it.first - 60 }, shape(s))
            assertFalse(s.minor)
            assertEquals((60 + off).roundToInt().mod(12), s.root)
        }
    }

    @Test fun `박자를 맞춘다`() {
        for (beat in listOf(0.42f, 0.5f, 0.6f)) {
            val s = write(hum(star, beat = beat))!!
            assertTrue("${s.beat}", abs(s.beat - beat * 1000) < 25)
            assertEquals(star.runningFold(0f) { a, n -> a + n.second * 4 }.dropLast(1).map { it.toInt() }, s.tones.map { it.at })
            assertEquals(4, s.bars)
        }
    }

    @Test fun `폰마다 다른 마이크 빠르기에서도 같은 노래로 듣는다`() {
        for (rate in listOf(22_050, 44_100, 48_000)) assertEquals(star.map { it.first - 60 }, shape(write(hum(star, rate = rate), rate)!!))
    }

    @Test fun `단조를 알아듣는다`() {
        val s = write(hum(listOf(69 to 1f, 71 to 1f, 72 to 1f, 74 to 1f, 76 to 2f, 76 to 1f, 77 to 1f, 76 to 1f, 74 to 1f, 72 to 1f, 71 to 1f, 69 to 2f)))!!
        assertTrue(s.minor); assertEquals(9, s.root)
    }

    @Test fun `조용하거나 시끄럽기만 하면 노래가 아니다`() {
        val r = Random(3)
        assertNull(write(FloatArray(88_200)))
        assertNull(write(FloatArray(88_200) { (r.nextFloat() - 0.5f) * 0.3f }))
    }

    @Test fun `펫이 반주와 함께 부른다`() {
        val s = write(hum(star))!!
        val chords = Songs.chords(s)
        assertEquals(s.bars * 2, chords.size)
        assertEquals(0, chords.first().step); assertEquals(0, chords.last().step)
        val show = Synth.perform(s, 1f, emptyList())
        assertEquals(s.tones.size * 2, show.sung.size)
        assertTrue(show.sung.zipWithNext().all { (a, b) -> a.at < b.at })
        assertTrue(show.sung.last().let { it.at + it.long } < show.long)
        // 소리가 잘려서 지직거리지 않는다.
        val wav = show.wav
        val loud = (44 until wav.size step 2).count { abs((wav[it + 1].toInt() shl 8) or (wav[it].toInt() and 255)) >= 31_990 }
        assertEquals(0, loud)
    }
}
