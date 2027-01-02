package com.kokomasoft.mongle.ui

import com.kokomasoft.mongle.core.Chord
import com.kokomasoft.mongle.core.Nature
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Song
import com.kokomasoft.mongle.core.Songs
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.SongNote
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** 목소리의 높낮이. 종과 나이에 따라 다르다. */
fun PetState.voice(): Float {
    val kind = when (species) { Species.CAT -> 1.05f; Species.BUNNY -> 1.18f; Species.BEAR -> 0.78f; Species.DINO -> 0.9f }
    return kind * when (stage) { Stage.EGG, Stage.BABY -> 1.22f; Stage.CHILD -> 1.08f; Stage.ADULT -> 0.96f }
}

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
        Sfx.STRETCH -> listOf(Note(0f, 0.20f, 240f, 470f, 0.22f, 0.06f), Note(0.05f, 0.16f, 300f, 600f, 0.12f))
        // 고무줄이 튕기듯 높낮이가 출렁인다.
        Sfx.BOING -> listOf(Note(0f, 0.09f, 190f, 620f, 0.42f), Note(0.08f, 0.10f, 560f, 330f, 0.34f), Note(0.17f, 0.10f, 330f, 520f, 0.26f), Note(0.26f, 0.12f, 500f, 380f, 0.18f), Note(0.37f, 0.14f, 390f, 450f, 0.10f))
        Sfx.DREAM -> listOf(523f, 659f, 988f, 1319f).mapIndexed { i, f -> Note(i * 0.16f, 1.1f, f, f, 0.2f) }
        // 종이에 크레용이 쓱싹 스치는 소리.
        Sfx.SCRATCH -> listOf(Note(0f, 0.13f, 500f, 700f, 0.13f, 0.96f), Note(0.17f, 0.11f, 700f, 460f, 0.10f, 0.96f))
        // Two soft thumps. High enough for a phone speaker to carry.
        Sfx.HEART -> listOf(Note(0f, 0.13f, 150f, 84f, 0.5f), Note(0.19f, 0.15f, 128f, 72f, 0.36f))
        // A small drum under the song.
        Sfx.TAP -> listOf(Note(0f, 0.10f, 210f, 120f, 0.34f, 0.10f))
        // Mostly noise that falls in pitch, with a few drops after it.
        Sfx.SPLASH -> listOf(Note(0f, 0.34f, 420f, 130f, 0.40f, 0.72f), Note(0.05f, 0.5f, 900f, 300f, 0.14f, 0.94f), Note(0.26f, 0.06f, 620f, 1250f, 0.20f), Note(0.38f, 0.05f, 800f, 1500f, 0.13f))
        // One breath into a balloon; the rubber squeaks a little.
        Sfx.BLOW -> listOf(Note(0f, 0.30f, 300f, 420f, 0.17f, 0.90f), Note(0.04f, 0.24f, 330f, 610f, 0.16f, 0.05f))
        // Air flapping out of the neck of a balloon: short buzzes, lower and further apart as it empties.
        Sfx.WHEEZE -> generateSequence(0f) { it + 0.020f + it * 0.011f }.takeWhile { it < 2.3f }.mapIndexed { i, t -> val f = 330f - 92f * t + 46f * sin(t * 9f); Note(t, 0.034f, f, f * 0.72f, 0.30f * (1f - t / 2.9f), if (i % 3 == 0) 0.5f else 0.22f) }.toList()
        Sfx.TWINKLE -> listOf(1568f, 2093f, 2637f, 3136f).mapIndexed { i, f -> Note(i * 0.06f, 0.5f, f, f, 0.12f) }
        // A rocket climbing away.
        Sfx.LAUNCH -> listOf(Note(0f, 0.85f, 520f, 1750f, 0.15f, 0.16f), Note(0f, 0.5f, 300f, 900f, 0.10f, 0.9f))
        // A firework far overhead: one deep thump, then a shower of crackles.
        Sfx.BOOM -> listOf(Note(0f, 0.34f, 170f, 58f, 0.50f, 0.28f), Note(0.01f, 0.55f, 500f, 160f, 0.18f, 0.94f)) + (0..8).map { Note(0.20f + it * 0.055f, 0.035f, 1500f + it % 3 * 500f, 2600f, 0.085f - it * 0.006f, 0.55f) }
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

    /** (beat, semitone) of the house melody. */
    private val TUNE = listOf(
        0f to 76, 1f to 79, 2f to 84, 3.5f to 83, 4f to 81, 5f to 76, 6f to 79, 8f to 77, 9f to 81, 10f to 84, 11f to 81, 12f to 79, 13.5f to 77, 14f to 74,
        16f to 76, 17f to 79, 18f to 88, 19f to 86, 20f to 83, 21f to 79, 22f to 76, 24f to 77, 24.5f to 79, 25f to 81, 26f to 84, 27f to 81, 28f to 79, 29f to 83, 30f to 84,
    )

    /** 오르골 소리로 연주하는 배경 음악. 끝의 여운을 처음에 겹쳐서 끊김 없이 되풀이된다. */
    fun lullaby(): ByteArray {
        val beat = 60f / 76f
        // 한 마디에 화음 하나, 여덟 마디. 숫자는 반음(60이 가운데 도).
        val melody = TUNE
        val chords = listOf(listOf(48, 55, 64), listOf(45, 52, 60), listOf(41, 57, 60), listOf(43, 55, 59), listOf(48, 55, 64), listOf(40, 55, 59), listOf(41, 57, 60), listOf(43, 55, 62))
        fun hz(n: Int) = hz(n.toFloat())
        val list = ArrayList<Note>()
        chords.forEachIndexed { bar, c -> listOf(0f to 0, 1f to 1, 2f to 2, 3f to 1).forEach { (b, i) -> list += Note((bar * 4 + b) * beat, 1.7f, hz(c[i] + 12), hz(c[i] + 12), 0.10f) } }
        melody.forEach { (b, n) -> list += Note(b * beat, 1.9f, hz(n), hz(n), 0.17f); list += Note(b * beat, 0.5f, hz(n + 12), hz(n + 12), 0.04f) }
        val long = render(list)
        val length = (32 * beat * RATE).toInt()
        val loop = FloatArray(length) { long[it] }
        for (i in length until long.size) loop[i - length] += long[i]
        return pack(loop)
    }

    // ---- 노래 ----

    /** 부르는 음 하나. 때의 단위는 밀리초, [high]는 그 노래에서 낮은 음 0부터 높은 음 1까지. */
    class Sung(val at: Int, val long: Int, val high: Float)

    /** 소리와, 입 모양과 춤을 맞출 악보. */
    class Show(val wav: ByteArray, val sung: List<Sung>, val beat: Int, /** 노래를 시작하는 때. 그 전은 전주다. */ val start: Int, val long: Int, /** 친구들이 함께 부르기 시작하는 때. */ val chorus: Int)

    private fun hz(n: Float) = 440f * 2.0.pow((n - 69) / 12.0).toFloat()

    /** 펫의 목소리로 편한 높이까지 몇 옥타브 옮길지. */
    private fun octave(s: Song, voice: Float): Int {
        val mid = s.tones.sumOf { it.note * it.long } / s.tones.sumOf { it.long }.toFloat()
        val like = 73f + 12f * kotlin.math.log2(voice)
        return ((like - mid) / 12f).roundToInt() * 12
    }

    /** 보호자가 흥얼거린 노래를 펫이 부른다. 한 번은 혼자, 한 번은 친구들과 함께. [band]는 방에 나와 있는 친구들의 성격이다. */
    fun perform(s: Song, voice: Float, band: List<Nature>): Show {
        val beat = s.beat / 1000f; val cell = beat / 4f
        val up = octave(s, voice)
        val chords = Songs.chords(s)
        val whole = s.bars * 4 * beat
        val start = 4 * beat
        val total = start + whole * 2 + 2.6f
        val out = FloatArray((total * RATE).toInt() + RATE)
        val random = Random(11)
        for (pass in 0..1) {
            val from = start + whole * pass
            sing(out, s.tones.map { Triple(from + it.at * cell, it.long * cell, it.note + up) }, voice, if (pass == 0) 0.30f else 0.27f)
            if (pass == 1) sing(out, s.tones.map { Triple(from + it.at * cell + 0.012f, it.long * cell, Songs.under(s, it, chords) + up) }, voice * 1.16f, 0.12f)
        }
        fun low(n: Int, at: Int) = at + (n - at).mod(12)
        // 전주와 두 번의 노래에 반주를 깐다.
        val halves = listOf(Chord(0, s.minor), chords.first().takeIf { it.step != 0 } ?: Chord(7, false)) + chords + chords
        halves.forEachIndexed { h, c ->
            val t = h * 2 * beat; val own = c.notes(s.root); val full = h >= 2 + chords.size
            val root = low(own[0], 43)
            pluck(out, t, root, 0.16f, 1.1f, 0.25f)
            if (Nature.BOUNCY in band) { pluck(out, t + beat, root + 7, 0.20f, 0.5f, 0.5f); pluck(out, t + beat * 1.5f, root + 12, 0.13f, 0.4f, 0.5f) }
            // 오르골이 화음을 하나씩 짚는다.
            val notes = own.map { low(it, 67) }.sorted()
            for (i in 0..3) bell(out, t + i * beat / 2, notes[listOf(0, 1, 2, 1)[i]] + if (full && i == 2) 12 else 0, 0.075f)
            if (Nature.SWAYING in band || full) for (n in own) pad(out, t, 2 * beat, low(n, 55), if (Nature.SWAYING in band) 0.045f else 0.022f)
            if (Nature.WIGGLY in band) for (b in listOf(0.5f, 1.5f)) own.forEachIndexed { i, n -> pluck(out, t + b * beat + i * 0.012f, low(n, 60), 0.07f, 0.32f, 0.9f) }
            if (Nature.ROLLY in band) for (i in 0..7) hiss(out, t + i * beat / 4, if (i % 2 == 0) 0.045f else 0.022f, 0.05f, random)
            if (Nature.ZIPPY in band || full) { knock(out, t + beat, 0.16f, 900f); if (Nature.ZIPPY in band) { knock(out, t + beat * 1.75f, 0.08f, 1300f); hiss(out, t + beat, 0.10f, 0.09f, random) } }
        }
        // 전주 네 박은 따닥따닥 세어 준다.
        for (i in 0..3) knock(out, i * beat, if (i == 3) 0.2f else 0.13f, if (i == 3) 1250f else 950f)
        val end = start + whole * 2
        val last = Chord(0, s.minor).notes(s.root)
        pluck(out, end, low(last[0], 43), 0.25f, 2.2f, 0.25f)
        (last.map { low(it, 67) }.sorted() + (low(last[0], 79))).forEachIndexed { i, n -> bell(out, end + i * 0.07f, n, 0.11f) }
        val sung = (0..1).flatMap { p -> s.tones.map { Sung(((start + whole * p + it.at * cell) * 1000).toInt(), (it.long * cell * 1000).toInt(), high(s, it)) } }
        return Show(finish(out), sung, s.beat, (start * 1000).toInt(), (total * 1000).toInt(), ((start + whole) * 1000).toInt())
    }

    /** 혼자 있을 때 그 노래의 앞부분을 콧노래로 흥얼거린다. */
    fun croon(s: Song, voice: Float): Show {
        val cell = s.beat / 4000f; val up = octave(s, voice)
        val some = s.tones.filter { it.at < 32 }
        val long = some.maxOf { it.at + it.long } * cell + 0.5f
        val out = FloatArray((long * RATE).toInt() + RATE / 2)
        sing(out, some.map { Triple(it.at * cell, it.long * cell, it.note + up) }, voice, 0.2f)
        return Show(finish(out), some.map { Sung((it.at * cell * 1000).toInt(), (it.long * cell * 1000).toInt(), high(s, it)) }, s.beat, 0, (long * 1000).toInt(), Int.MAX_VALUE)
    }

    /** The house melody written down like a hummed one, for a pet that has not been taught a song. */
    internal val LULLABY by lazy {
        val at = TUNE.map { (it.first * 4).toInt() }
        Song(TUNE.mapIndexed { i, (_, n) -> SongNote(at[i], ((at.getOrNull(i + 1) ?: 128) - at[i]).coerceAtMost(8), n) }, 760, 0, false)
    }

    /**
     * Music for the film, [seconds] long: the song the owner hummed, slowed down for a music box. It comes around until the end,
     * grows a little each time, and the pet hums along the last time.
     */
    fun film(own: Song?, voice: Float, seconds: Float): Show {
        val s = own ?: LULLABY
        val beat = (s.beat * 1.18f).coerceIn(560f, 900f) / 1000f; val cell = beat / 4f
        val chords = Songs.chords(s)
        val whole = s.bars * 4 * beat
        val out = FloatArray(((seconds + 1f) * RATE).toInt())
        val random = Random(5)
        fun low(n: Int, at: Int) = at + (n - at).mod(12)
        // The film reel starts to turn.
        for (i in 0 until 44) knock(out, 0.1f + i * 0.085f, 0.030f * (1f - i / 44f), 1500f + 300f * (i % 2))
        for (i in 0 until (seconds / 0.35f).toInt()) hiss(out, i * 0.35f, 0.006f, 0.34f, random)
        // Count back from the end so that the last time ends with the last picture.
        val end = seconds - 3.2f
        // A short film starts in the middle of the song, at the beginning of a phrase, rather than being cut off.
        val phrase = min(4, s.bars) * 4 * beat
        val begin = end - phrase * maxOf(1, ((end - 2.5f) / phrase).toInt())
        val times = ceil((end - begin) / whole - 0.01f).toInt()
        fun from(pass: Int) = end - whole * (times - pass)
        val home = Chord(0, s.minor).notes(s.root)
        // Until the melody comes in, the box only touches the home chord.
        var t = 1.2f; var k = 0
        while (t < begin - beat * 0.5f) { bell(out, t, low(home[k % 3], 67) + if (k % 4 == 3) 12 else 0, 0.06f); if (k % 4 == 0) pad(out, t, beat * 2, low(home[0], 48), 0.03f); t += beat; k++ }
        val mid = s.tones.sumOf { it.note * it.long } / s.tones.sumOf { it.long }.toFloat()
        val up = ((80f - mid) / 12f).roundToInt() * 12
        val hum = octave(s, voice)
        for (pass in 0 until times) {
            val from = from(pass); val last = pass == times - 1
            for (n in s.tones) {
                val at = from + n.at * cell
                if (at < begin - 0.01f) continue
                bell(out, at, n.note + up, 0.15f)
                bell(out, at + 0.006f, n.note + up + 12, 0.035f)
                if (pass % 2 == 1) bell(out, at, Songs.under(s, n, chords) + up, 0.055f)
            }
            chords.forEachIndexed { h, c ->
                val a = from + h * 2 * beat
                if (a < begin - 0.01f) return@forEachIndexed
                val own3 = c.notes(s.root)
                pluck(out, a, low(own3[0], 43), 0.10f, 1.8f, 0.15f)
                val notes = own3.map { low(it, 64) }.sorted()
                for (i in 0..3) bell(out, a + i * beat / 2, notes[listOf(0, 1, 2, 1)[i]], 0.045f)
                if (pass > 0 || last) for (n in own3) pad(out, a, 2 * beat, low(n, 55), 0.018f + 0.006f * min(pass, 3))
            }
            if (last) sing(out, s.tones.filter { from + it.at * cell > begin - 0.01f }.map { Triple(from + it.at * cell, it.long * cell, it.note + hum) }, voice, 0.15f)
        }
        pluck(out, end, low(home[0], 43), 0.16f, 2.8f, 0.15f)
        (home.map { low(it, 67) }.sorted() + low(home[0], 79)).forEachIndexed { i, n -> bell(out, end + i * 0.16f, n, 0.11f) }
        val from = from(times - 1)
        return Show(finish(out), s.tones.filter { from + it.at * cell > begin - 0.01f }.map { Sung(((from + it.at * cell) * 1000).toInt(), (it.long * cell * 1000).toInt(), high(s, it)) }, (beat * 1000).toInt(), (begin * 1000).toInt(), (seconds * 1000).toInt(), Int.MAX_VALUE)
    }

    private fun high(s: Song, t: SongNote): Float { val a = s.tones.minOf { it.note }; val b = s.tones.maxOf { it.note }; return if (a == b) 0.5f else (t.note - a) / (b - a).toFloat() }

    /** 너무 크면 부드럽게 누른다. */
    private fun finish(out: FloatArray): ByteArray { for (i in out.indices) out[i] = kotlin.math.tanh(out[i] * 1.25f) * 0.92f; return pack(out) }

    /** 작은 동물이 "나나나" 하고 부르는 목소리. (언제, 얼마나, 반음)의 차례. */
    private fun sing(out: FloatArray, notes: List<Triple<Float, Float, Int>>, voice: Float, gain: Float) {
        // 몸이 작을수록 입안의 울림이 높다.
        val body = 1.18f * voice.pow(0.5f)
        val vowels = listOf(floatArrayOf(850f, 1350f, 2900f), floatArrayOf(620f, 1750f, 2800f), floatArrayOf(760f, 1250f, 2700f))
        var phase = 0.0; var now = notes.first().third.toFloat(); var until = -1f
        for ((k, n) in notes.withIndex()) {
            val (at, long, note) = n
            val f = hz(note.toFloat())
            val open = wave(f, vowels[k % 3], body); val hum = wave(f, floatArrayOf(280f, 1100f, 2300f), body, 0.35f)
            val joined = at - until < 0.05f
            if (!joined) now = note - 1.2f
            until = at + long
            val stay = long * 0.96f
            val count = ((stay + 0.07f) * RATE).toInt(); val from = (at * RATE).toInt()
            for (i in 0 until count) {
                val t = i / RATE.toFloat()
                // 앞 음에서 미끄러져 들어오고, 길게 끌면 떨린다.
                now += (note - now) * 0.0022f
                val shake = 0.22f * ((t - 0.18f) / 0.25f).coerceIn(0f, 1f) * sin(2 * PI * 5.9 * t).toFloat()
                phase += hz(now + shake) / RATE
                val p = (phase - kotlin.math.floor(phase)) * TABLE
                val a = p.toInt() % TABLE; val b = (a + 1) % TABLE; val m = (p - p.toInt()).toFloat()
                // 콧소리로 시작해 입을 벌린다.
                val mouth = ((t - 0.025f) / 0.05f).coerceIn(0f, 1f)
                val v = (hum[a] + (hum[b] - hum[a]) * m) * (1 - mouth) * 0.7f + (open[a] + (open[b] - open[a]) * m) * mouth
                val env = min(1f, t / 0.018f) * min(1f, (count - i) / (0.07f * RATE)) * (1f - 0.25f * (t / (stay + 0.1f)))
                if (from + i < out.size) out[from + i] += v * env * gain
            }
        }
    }

    private const val TABLE = 1024

    /** 울림을 입힌 한 주기. 크기는 늘 비슷하게 맞춘다. */
    private fun wave(f: Float, formants: FloatArray, body: Float, dark: Float = 1f): FloatArray {
        val w = FloatArray(TABLE)
        var h = 1
        while (h * f < RATE * 0.42f && h <= 24) {
            var g = 0.05f
            formants.forEachIndexed { i, c -> val d = (h * f - c * body) / (110f + 60f * i); g += floatArrayOf(1f, 0.6f, 0.28f)[i] / (1f + d * d) }
            g *= 1f / h.toFloat().pow(0.7f) * if (h > 1) dark else 1f
            if (h == 1) g += 0.35f
            for (i in 0 until TABLE) w[i] += g * sin(2 * PI * h * i / TABLE).toFloat()
            h++
        }
        val rms = kotlin.math.sqrt(w.sumOf { (it * it).toDouble() } / TABLE).toFloat()
        for (i in w.indices) w[i] = w[i] / rms * 0.6f
        return w
    }

    private inline fun lay(out: FloatArray, at: Float, long: Float, tone: (Float, Int) -> Float) {
        val from = (at * RATE).toInt(); val n = (long * RATE).toInt()
        for (i in 0 until n) if (from + i < out.size) out[from + i] += tone(i / RATE.toFloat(), i) * min(1f, (n - i) / 220f)
    }

    private fun pluck(out: FloatArray, at: Float, note: Int, gain: Float, long: Float, bright: Float) {
        val w = 2 * PI * hz(note.toFloat())
        lay(out, at, long) { t, _ -> val d = exp(-3.6f * t / long); gain * d * min(1f, t / 0.004f) * (sin(w * t) + bright * d * sin(2 * w * t) + bright * 0.5 * d * d * sin(3 * w * t)).toFloat() }
    }

    private fun bell(out: FloatArray, at: Float, note: Int, gain: Float) {
        val w = 2 * PI * hz(note.toFloat())
        lay(out, at, 1.2f) { t, _ -> gain * min(1f, t / 0.002f) * (exp(-3.4f * t) * sin(w * t) + 0.3 * exp(-7f * t) * sin(4.02 * w * t)).toFloat() }
    }

    private fun pad(out: FloatArray, at: Float, long: Float, note: Int, gain: Float) {
        val w = 2 * PI * hz(note.toFloat())
        lay(out, at, long + 0.15f) { t, _ -> gain * min(1f, t / 0.12f) * min(1f, (long + 0.15f - t) / 0.15f) * (sin(w * t + 0.4 * sin(2 * PI * 4.6 * t)) + 0.25 * sin(2 * w * t)).toFloat() }
    }

    private fun knock(out: FloatArray, at: Float, gain: Float, f: Float) = lay(out, at, 0.09f) { t, _ -> gain * exp(-55f * t) * (sin(2 * PI * f * t) + 0.4 * sin(2 * PI * f * 2.7 * t)).toFloat() }

    private fun hiss(out: FloatArray, at: Float, gain: Float, long: Float, random: Random) {
        var old = 0f
        lay(out, at, long) { t, _ -> val v = random.nextFloat() * 2 - 1; val y = v - old; old = v; gain * y * exp(-4f * t / long) * min(1f, t / 0.006f) }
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
