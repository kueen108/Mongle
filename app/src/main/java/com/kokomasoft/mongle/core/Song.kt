package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** 음 하나. [at]과 [long]의 단위는 박자의 4분의 1, [note]는 반음(60이 가운데 도). */
@Serializable
data class SongNote(val at: Int, val long: Int, val note: Int)

/** 보호자가 흥얼거린 가락. 소리는 남기지 않고 음의 높이와 길이만 적어 둔다. [beat]는 한 박의 밀리초, [root]는 으뜸음(0이 도). */
@Serializable
data class Song(val tones: List<SongNote>, val beat: Int, val root: Int, val minor: Boolean, val day: String = "") {
    /** 네 박씩 끊은 마디 수. */
    val bars get() = (tones.maxOf { it.at + it.long } + 15) / 16
}

/** 으뜸음에서 몇 반음 위의 화음인지. */
data class Chord(val step: Int, val minor: Boolean) {
    fun notes(root: Int) = listOf(0, if (minor) 3 else 4, 7).map { (root + step + it) % 12 }
}

/** 마이크로 들은 소리에서 음높이를 따라간다. 소리는 창 하나만큼만 들고 있다가 버린다. */
class Ear(rate: Int) {
    /** 들은 순간 하나. 목소리가 아니면 [note]가 null. */
    class Heard(val note: Float?, val loud: Float)

    // 48kHz처럼 촘촘한 소리는 몇 개씩 묶어 가볍게 한다.
    private val pack = max(1, rate / 20_000)
    private val own = rate / pack.toFloat()
    private val slow = (own / LOWEST).toInt()
    private val fast = (own / HIGHEST).toInt()
    private val window = 560
    private val hop = (own * HOP).toInt()
    private val kept = FloatArray(window + slow + 2)
    private var filled = 0
    private var sum = 0f; private var count = 0
    private var floor = 0.004f
    private val diff = FloatArray(slow + 2)
    val heard = ArrayList<Heard>()

    /** 목소리로 들린 시간과, 마지막 목소리 뒤로 조용했던 시간(초). */
    var voiced = 0f; private set
    var quiet = 0f; private set

    fun feed(sound: FloatArray) {
        for (v in sound) {
            sum += v; if (++count < pack) continue
            kept[filled++] = sum / pack; sum = 0f; count = 0
            if (filled < kept.size) continue
            listen()
            kept.copyInto(kept, 0, hop, filled); filled -= hop
        }
    }

    private fun listen() {
        var mean = 0f; for (v in kept) mean += v; mean /= kept.size
        var power = 0f; for (i in 0 until window) { val v = kept[i] - mean; power += v * v }
        val loud = sqrt(power / window)
        // 방의 소음보다 또렷해야 목소리로 친다.
        floor += (loud - floor) * if (loud < floor) 0.2f else 0.002f
        val note = if (loud > max(0.006f, floor * 2.2f)) pitch() else null
        heard += Heard(note, loud)
        if (note != null) { voiced += HOP; quiet = 0f } else quiet += HOP
    }

    /** YIN: 자신과 가장 닮은 밀림을 찾는다. 배음에 속아 한 옥타브를 틀리지 않도록 처음으로 충분히 닮은 곳을 고른다. */
    private fun pitch(): Float? {
        var run = 0f
        diff[0] = 1f
        for (t in 1..slow + 1) {
            var d = 0f
            for (i in 0 until window) { val e = kept[i] - kept[i + t]; d += e * e }
            run += d
            diff[t] = if (run > 0f) d * t / run else 1f
        }
        var t = fast
        while (t <= slow && diff[t] > 0.16f) t++
        if (t > slow) { t = (fast..slow).minByOrNull { diff[it] } ?: return null; if (diff[t] > 0.28f) return null }
        while (t < slow && diff[t + 1] < diff[t]) t++
        val a = diff[t - 1]; val b = diff[t]; val c = diff[t + 1]
        val bend = a - 2 * b + c
        val lag = t + if (abs(bend) > 1e-6f) (a - c) / (2 * bend) else 0f
        return 69f + 12f * ln(own / lag / 440f) / ln(2f)
    }

    companion object {
        /** 한 번 듣고 다음에 들을 때까지의 초. */
        const val HOP = 0.0116f
        private const val LOWEST = 75f
        private const val HIGHEST = 1100f
    }
}

/** 들은 음높이를 악보로 옮긴다. 조금 틀리게 불러도 어떤 노래인지 알아듣는다. */
object Songs {
    private class Raw(val from: Int, var to: Int, var note: Float)

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)
    /** 조마다 음이 얼마나 자주 나오는지(Krumhansl과 Kessler). */
    private val MAJOR_FIT = floatArrayOf(6.35f, 2.23f, 3.48f, 2.33f, 4.38f, 4.09f, 2.52f, 5.19f, 2.39f, 3.66f, 2.29f, 2.88f)
    private val MINOR_FIT = floatArrayOf(6.33f, 2.68f, 3.52f, 5.38f, 2.60f, 3.53f, 2.54f, 4.75f, 3.98f, 2.69f, 3.34f, 3.17f)

    /** 노래로 알아들을 수 없으면 null. */
    fun write(heard: List<Ear.Heard>, day: String = ""): Song? {
        val raw = split(heard)
        if (raw.size < 3) return null
        // 악기 없이 부르면 음이 통째로 조금 높거나 낮다. 그 차이를 먼저 걷어 낸다.
        var c = 0.0; var s = 0.0
        for (r in raw) { val a = r.note * 2 * PI; val w = (r.to - r.from).toDouble(); c += cos(a) * w; s += sin(a) * w }
        val off = (atan2(s, c) / (2 * PI)).toFloat()
        for (r in raw) r.note -= off
        val weight = FloatArray(12)
        for (r in raw) weight[r.note.roundToInt().mod(12)] += (r.to - r.from).toFloat()
        // 마지막 음은 으뜸음일 때가 많다.
        weight[raw.last().note.roundToInt().mod(12)] += weight.sum() * 0.12f
        var best = -2f; var root = 0; var minor = false
        for (k in 0 until 12) for (m in listOf(false, true)) {
            val f = fit(weight, if (m) MINOR_FIT else MAJOR_FIT, k)
            if (f > best) { best = f; root = k; minor = m }
        }
        val scale = if (minor) MINOR else MAJOR
        fun settle(n: Float): Int {
            val near = n.roundToInt()
            if ((near - root).mod(12) in scale) return near
            // 조에 없는 음은 바로 옆 음을 덜 맞춘 것일 때가 많다. 또렷하게 불렀으면 그대로 둔다.
            return listOf(near - 1, near + 1).filter { (it - root).mod(12) in scale }.minByOrNull { abs(it - n) }?.takeIf { abs(it - n) < 0.68f } ?: near
        }
        val beat = beat(raw)
        val cell = beat / 4f
        val zero = raw.first().from
        val tones = ArrayList<SongNote>()
        for (r in raw) {
            var at = ((r.from - zero) * MS / cell).roundToInt()
            tones.lastOrNull()?.let { at = max(at, it.at + 1) }
            tones += SongNote(at, max(1, ((r.to - r.from) * MS / cell).roundToInt()), settle(r.note))
        }
        // 숨 쉴 틈이 아니면 다음 음까지 이어 부른다.
        val joined = tones.mapIndexed { i, t ->
            val next = tones.getOrNull(i + 1) ?: return@mapIndexed t.copy(long = max(t.long, 4))
            val gap = next.at - t.at
            t.copy(long = if (gap - t.long <= 2) gap else min(t.long, gap))
        }
        return Song(joined, beat.roundToInt(), root, minor, day)
    }

    private const val MS = Ear.HOP * 1000f

    private fun split(heard: List<Ear.Heard>): List<Raw> {
        val n = heard.size
        // 한두 번 튄 값은 이웃의 가운데 값으로 누른다.
        val line = List(n) { i -> if (heard[i].note == null) null else (i - 3..i + 3).mapNotNull { heard.getOrNull(it)?.note }.sorted().let { it[it.size / 2] } }
        val out = ArrayList<Raw>()
        var i = 0
        while (i < n) {
            val first = line[i]; if (first == null) { i++; continue }
            val from = i
            val seen = ArrayList<Float>().apply { add(first) }
            var peak = heard[i].loud; var odd = 0; var miss = 0; var dip = false
            i++
            while (i < n) {
                val v = line[i]
                if (v == null) { if (++miss > 4) break; i++; continue }
                miss = 0
                val mid = seen.takeLast(24).sorted().let { it[it.size / 2] }
                if (abs(v - mid) > 0.62f) { if (++odd >= 6) { i -= odd - 1; break } } else { odd = 0; seen += v }
                // 같은 음을 다시 소리 내면 그 사이가 잠깐 작아진다.
                val l = heard[i].loud
                if (i - from > 7 && l < peak * 0.48f) dip = true
                else if (dip && l > peak * 0.68f) break
                peak = if (dip) peak else max(peak * 0.995f, l)
                i++
            }
            val to = i - miss
            if (to - from >= 7 && seen.size >= 5) {
                // 소리를 내기 시작할 때와 거둘 때는 음이 미끄러지므로 가운데만 본다.
                val core = seen.drop(seen.size / 5).dropLast(seen.size / 6).sorted()
                out += Raw(from, to, core[core.size / 2])
            } else if (to - from < 7) out.lastOrNull()?.takeIf { from - it.to < 4 }?.let { it.to = to }
        }
        // 다음 음으로 미끄러져 가는 길목은 음이 아니다. 다음 음이 그만큼 일찍 시작한 것으로 본다.
        for (k in out.size - 2 downTo 1) {
            val b = out[k - 1]; val g = out[k]; val n = out[k + 1]
            if (g.to - g.from < 13 && g.from - b.to < 4 && n.from - g.to < 4 && (g.note - b.note) * (n.note - g.note) > 0f) { out[k + 1] = Raw(g.from, n.to, n.note); out.removeAt(k) }
        }
        // 잘못 들은 먼 음 하나는 버린다.
        val mid = out.map { it.note }.sorted().getOrNull(out.size / 2) ?: return out
        return out.filter { abs(it.note - mid) < 17f }
    }

    private fun fit(w: FloatArray, p: FloatArray, k: Int): Float {
        val mw = w.average().toFloat(); val mp = p.average().toFloat()
        var a = 0f; var b = 0f; var c = 0f
        for (i in 0 until 12) { val x = w[(i + k) % 12] - mw; val y = p[i] - mp; a += x * y; b += x * x; c += y * y }
        return if (b <= 0f) -1f else a / sqrt(b * c)
    }

    /** 음이 시작되는 때가 가장 잘 맞아떨어지는 한 박의 길이. 걷는 빠르기에 가까운 쪽을 고른다. */
    private fun beat(raw: List<Raw>): Float {
        val on = raw.map { (it.from - raw.first().from) * MS }
        var best = -9f; var beat = 520f
        var b = 360f
        while (b <= 800f) {
            var s = 0f
            for (t in on) s += cos(2 * PI * t / b).toFloat() * 0.6f + cos(4 * PI * t / b).toFloat() * 0.7f
            val walk = ln(b / 540f)
            val v = s / on.size - walk * walk * 0.9f
            if (v > best) { best = v; beat = b }
            b += 4f
        }
        return beat
    }

    /** 반 마디마다 가락에 어울리는 화음을 고른다. 처음과 끝은 으뜸화음이다. */
    fun chords(s: Song): List<Chord> {
        val all = if (s.minor) listOf(Chord(0, true), Chord(5, true), Chord(7, false), Chord(8, false), Chord(3, false), Chord(10, false))
        else listOf(Chord(0, false), Chord(5, false), Chord(7, false), Chord(9, true), Chord(2, true))
        val liked = floatArrayOf(0.9f, 0.5f, 0.55f, 0.2f, 0f, 0f)
        val n = s.bars * 2
        val out = ArrayList<Chord>()
        for (h in 0 until n) {
            val from = h * 8; val to = from + 8
            val fit = all.mapIndexed { i, c ->
                val own = c.notes(s.root)
                var v = liked[i]
                for (t in s.tones) { val l = min(to, t.at + t.long) - max(from, t.at); if (l > 0) v += l * (if (t.note.mod(12) in own) 1f else -0.6f) * if (t.at == from) 1.5f else 1f }
                if (out.lastOrNull() == c) v += if (h % 2 == 1) 0.8f else -0.3f
                v
            }
            out += all[fit.indices.maxByOrNull { fit[it] }!!]
        }
        out[0] = out[0].takeIf { s.tones.first().note.mod(12) !in all[0].notes(s.root) } ?: all[0]
        if (s.tones.last().note.mod(12) in all[0].notes(s.root)) out[n - 1] = all[0]
        return out
    }

    /** 함께 부르는 목소리. 가락보다 낮은 화음의 음을 고른다. */
    fun under(s: Song, t: SongNote, chords: List<Chord>): Int {
        val own = chords[(t.at / 8).coerceAtMost(chords.size - 1)].notes(s.root)
        return (t.note - 3 downTo t.note - 9).firstOrNull { it.mod(12) in own } ?: (t.note - 12)
    }
}
