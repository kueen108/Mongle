package com.kokomasoft.mongle.ui

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** 녹음 파일 없이 만드는 짧은 효과음. 16비트 모노 WAV를 돌려준다. */
object Synth {
    private const val RATE = 22_050

    /** [from]에서 [to]로 미끄러지는 음 하나. */
    private class Note(val at: Float, val seconds: Float, val from: Float, val to: Float, val gain: Float = 0.5f, val noise: Float = 0f)

    private fun notes(s: Sfx): List<Note> = when (s) {
        Sfx.POP -> listOf(Note(0f, 0.09f, 420f, 880f))
        Sfx.MUNCH -> (0..5).map { Note(it * 0.26f + 0.5f, 0.07f, 260f, 150f, 0.35f, 0.35f) }
        Sfx.COIN -> listOf(Note(0f, 0.08f, 988f, 988f, 0.4f), Note(0.08f, 0.28f, 1319f, 1319f, 0.4f))
        Sfx.BUBBLE -> listOf(Note(0f, 0.07f, 500f, 1100f, 0.35f), Note(0.09f, 0.06f, 700f, 1500f, 0.25f))
        Sfx.CHIRP -> listOf(Note(0f, 0.09f, 720f, 980f, 0.42f), Note(0.10f, 0.13f, 900f, 1240f, 0.42f))
        Sfx.SLEEP -> listOf(Note(0f, 0.32f, 659f, 659f, 0.32f), Note(0.28f, 0.32f, 523f, 523f, 0.32f), Note(0.56f, 0.6f, 392f, 392f, 0.32f))
        Sfx.GROW -> listOf(523f, 659f, 784f, 1047f, 1319f).mapIndexed { i, f -> Note(i * 0.11f, if (i == 4) 0.7f else 0.2f, f, f, 0.36f) }
        Sfx.NOPE -> listOf(Note(0f, 0.12f, 340f, 280f, 0.4f), Note(0.15f, 0.2f, 280f, 200f, 0.4f))
        Sfx.CATCH -> listOf(Note(0f, 0.06f, 784f, 1047f, 0.4f), Note(0.06f, 0.12f, 1175f, 1319f, 0.4f))
        Sfx.LIFE -> listOf(Note(0f, 0.5f, 220f, 660f, 0.22f, 0.25f)) + listOf(784f, 988f, 1175f, 1568f, 1976f, 2349f).mapIndexed { i, f -> Note(0.34f + i * 0.07f, 0.5f, f, f, 0.2f) }
        Sfx.SQUISH -> listOf(Note(0f, 0.16f, 300f, 620f, 0.35f, 0.12f), Note(0.10f, 0.14f, 560f, 380f, 0.3f, 0.08f))
        Sfx.DREAM -> listOf(523f, 659f, 988f, 1319f).mapIndexed { i, f -> Note(i * 0.16f, 1.1f, f, f, 0.2f) }
        Sfx.OUCH -> listOf(Note(0f, 0.24f, 520f, 160f, 0.45f, 0.1f))
    }

    /** [pitch]배 빠르게 틀어 그만큼 높은 소리로 만든다. */
    fun wav(s: Sfx, pitch: Float = 1f): ByteArray = pack(render(notes(s)), (RATE * pitch).toInt())

    private fun render(list: List<Note>): FloatArray {
        val out = FloatArray(((list.maxOf { it.at + it.seconds } + 0.03f) * RATE).toInt())
        val random = Random(7)
        for (n in list) {
            val start = (n.at * RATE).toInt()
            val count = (n.seconds * RATE).toInt()
            var phase = 0.0
            for (i in 0 until count) {
                val t = i / count.toFloat()
                phase += 2 * PI * (n.from + (n.to - n.from) * t) / RATE
                val tone = sin(phase) + 0.22 * sin(phase * 2) + 0.08 * sin(phase * 3)
                val env = min(1f, i / (0.006f * RATE)) * exp(-3.2f * t) * min(1f, (count - i) / (0.01f * RATE))
                val v = tone.toFloat() * (1 - n.noise) + (random.nextFloat() * 2 - 1) * n.noise
                out[start + i] += v * env * n.gain
            }
        }
        return out
    }

    /** 오르골 소리로 연주하는 배경 음악. 끝의 여운을 처음에 겹쳐서 끊김 없이 되풀이된다. */
    fun lullaby(): ByteArray {
        val beat = 60f / 76f
        // 한 마디에 화음 하나, 여덟 마디. 숫자는 반음(60이 가운데 도).
        val chords = listOf(listOf(48, 55, 64), listOf(45, 52, 60), listOf(41, 57, 60), listOf(43, 55, 59), listOf(48, 55, 64), listOf(40, 55, 59), listOf(41, 57, 60), listOf(43, 55, 62))
        val melody = listOf(
            0f to 76, 1f to 79, 2f to 84, 3.5f to 83, 4f to 81, 5f to 76, 6f to 79, 8f to 77, 9f to 81, 10f to 84, 11f to 81, 12f to 79, 13.5f to 77, 14f to 74,
            16f to 76, 17f to 79, 18f to 88, 19f to 86, 20f to 83, 21f to 79, 22f to 76, 24f to 77, 24.5f to 79, 25f to 81, 26f to 84, 27f to 81, 28f to 79, 29f to 83, 30f to 84,
        )
        fun hz(n: Int) = 440f * 2.0.pow((n - 69) / 12.0).toFloat()
        val list = ArrayList<Note>()
        chords.forEachIndexed { bar, c -> listOf(0f to 0, 1f to 1, 2f to 2, 3f to 1).forEach { (b, i) -> list += Note((bar * 4 + b) * beat, 1.7f, hz(c[i] + 12), hz(c[i] + 12), 0.10f) } }
        melody.forEach { (b, n) -> list += Note(b * beat, 1.9f, hz(n), hz(n), 0.17f); list += Note(b * beat, 0.5f, hz(n + 12), hz(n + 12), 0.04f) }
        val long = render(list)
        val length = (32 * beat * RATE).toInt()
        val loop = FloatArray(length) { long[it] }
        for (i in length until long.size) loop[i - length] += long[i]
        return pack(loop)
    }

    private fun pack(out: FloatArray, rate: Int = RATE): ByteArray {
        val b = ByteArray(44 + out.size * 2)
        var at = 0
        fun text(t: String) = t.forEach { b[at++] = it.code.toByte() }
        // 낮은 자리부터 적는다.
        fun put(v: Int, size: Int) = repeat(size) { b[at++] = (v shr it * 8).toByte() }
        text("RIFF"); put(36 + out.size * 2, 4); text("WAVEfmt ")
        put(16, 4); put(1, 2); put(1, 2); put(rate, 4); put(rate * 2, 4); put(2, 2); put(16, 2)
        text("data"); put(out.size * 2, 4)
        out.forEach { put((it.coerceIn(-1f, 1f) * 32_000).toInt(), 2) }
        return b
    }
}
