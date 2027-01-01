package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 크레용으로 그은 한 획. 좌표와 굵기는 그림의 긴 쪽을 1000으로 본 값이고 [pts]에는 x, y가 번갈아 들어간다. */
class Dab(val color: Int, val wide: Float, val pts: FloatArray)

/**
 * 펫이 사진을 보고 그린 그림. 사진은 남기지 않고 그은 획만 짧은 글자로 적어 둔다.
 * 그은 차례대로 적혀 있어서 그리는 모습을 언제든 다시 볼 수 있다.
 */
@Serializable
data class Drawing(val day: String, val w: Int, val h: Int, val colors: List<Int>, val art: String) {
    fun dabs(): List<Dab> = Painter.read(this)
}

/**
 * 사진을 보고 크레용 그림을 그린다. 굵은 크레용으로 바탕을 칠하고, 점점 가는 크레용으로 사진과 많이 다른 곳을 덧칠하고, 끝으로 윤곽선을 긋는다.
 * 사람이 그리는 차례와 같다. 모두 폰 안에서 셈하고 AI는 쓰지 않는다.
 */
object Painter {
    /** 간직하는 그림 수. 넘으면 오래된 것부터 떼어 낸다. */
    const val KEEP = 5
    /** 사진을 줄여서 보는 크기(긴 쪽). */
    private const val SIDE = 208
    private const val CRAYONS = 30
    private val PAPER = floatArrayOf(253f, 249f, 240f)

    private class Layer(val r: Float, val blur: Float, val off: Float, val long: Int, val most: Int)
    private val LAYERS = listOf(Layer(11f, 6f, 26f, 9, 170), Layer(5.6f, 2.9f, 28f, 9, 330), Layer(2.8f, 1.3f, 29f, 8, 640), Layer(1.3f, 0.5f, 31f, 7, 940))

    /** [px]는 불투명한 ARGB. 길쭉한 사진은 가운데를 잘라 도화지에 알맞게 한다. 세로 사진의 얼굴은 대개 가운데보다 위에 있다. */
    fun paint(px: IntArray, w: Int, h: Int, day: String): Drawing {
        val cw = min(w, max(1, (h * 1.25f).roundToInt())); val ch = min(h, max(1, (w * 1.25f).roundToInt()))
        if (cw < w || ch < h) {
            val x = (w - cw) / 2; val y = ((h - ch) * 0.42f).roundToInt()
            return paint(IntArray(cw * ch) { px[(y + it / cw) * w + x + it % cw] }, cw, ch, day)
        }
        val k = min(1f, SIDE.toFloat() / max(w, h))
        val sw = max(4, (w * k).roundToInt()); val sh = max(4, (h * k).roundToInt())
        val photo = vivid(shrink(px, w, h, sw, sh))
        val crayons = palette(photo, sw * sh)
        val out = ArrayList<Dab>()
        val canvas = FloatArray(photo.size) { PAPER[it % 3] }
        val unit = 1000f / max(sw, sh)
        for (l in LAYERS) {
            val goal = blur(photo, sw, sh, l.blur)
            val strokes = strokes(goal, canvas, sw, sh, l, crayons)
            for (s in tidy(strokes)) { stamp(canvas, sw, sh, s, l.r, crayons); out += Dab(s.color, l.r * 2 * unit, FloatArray(s.p.size) { s.p[it] * unit }) }
        }
        for ((c, p) in lines(photo, sw, sh, crayons)) out += Dab(c, 1.5f * unit, FloatArray(p.size) { p[it] * unit })
        val colors = crayons.map { rgb(it[0], it[1], it[2]) }
        val long = max(sw, sh)
        // 선은 칠한 색보다 짙은 크레용으로 긋는다.
        return Drawing(day, 1000 * sw / long, 1000 * sh / long, colors + colors.map { dark(it) }, write(out))
    }

    // ---- 사진 읽기 ----

    private fun shrink(px: IntArray, w: Int, h: Int, sw: Int, sh: Int): FloatArray {
        val out = FloatArray(sw * sh * 3)
        for (y in 0 until sh) for (x in 0 until sw) {
            val x0 = x * w / sw; val x1 = max(x0 + 1, (x + 1) * w / sw); val y0 = y * h / sh; val y1 = max(y0 + 1, (y + 1) * h / sh)
            var r = 0; var g = 0; var b = 0
            for (v in y0 until y1) for (u in x0 until x1) { val c = px[v * w + u]; r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255 }
            val n = (x1 - x0) * (y1 - y0); val i = (y * sw + x) * 3
            out[i] = r.toFloat() / n; out[i + 1] = g.toFloat() / n; out[i + 2] = b.toFloat() / n
        }
        return out
    }

    private fun light(a: FloatArray, i: Int) = a[i] * 0.30f + a[i + 1] * 0.59f + a[i + 2] * 0.11f

    /** 크레용처럼 밝고 또렷하게. 어두운 사진도 환하게 그린다. */
    private fun vivid(a: FloatArray): FloatArray {
        val n = a.size / 3
        val sorted = FloatArray(n) { light(a, it * 3) }.also { it.sort() }
        val low = min(60f, sorted[n / 50]); val top = max(sorted[n - 1 - n / 50], low + 70f)
        val mid = ((sorted[n / 2] - low) / (top - low)).coerceIn(0.08f, 0.92f)
        // 가운데 밝기를 0.55 둘레로 끌어온다.
        val gamma = (kotlin.math.ln(0.55f) / kotlin.math.ln(mid)).coerceIn(0.55f, 1.25f)
        val out = FloatArray(a.size)
        for (i in 0 until n) {
            val l = light(a, i * 3)
            val t = ((l - low) / (top - low)).coerceIn(0f, 1f).pow(gamma) * 226f + 22f
            val s = if (l < 1f) 1f else t / l
            for (c in 0..2) { val v = a[i * 3 + c] * min(s, 3f); out[i * 3 + c] = (t + (v - t) * 1.38f).coerceIn(0f, 255f) }
        }
        return out
    }

    private fun gap(a: FloatArray, i: Int, b: FloatArray, j: Int): Float {
        val r = a[i] - b[j]; val g = a[i + 1] - b[j + 1]; val l = a[i + 2] - b[j + 2]
        return sqrt(0.30f * r * r + 0.52f * g * g + 0.18f * l * l)
    }

    /** 사진에서 크레용 한 통을 고른다. 같은 사진이면 늘 같은 통이 나온다. */
    private fun palette(a: FloatArray, n: Int): List<FloatArray> {
        val picks = ArrayList<FloatArray>()
        // 서로 가장 먼 색부터 집는다. 넓은 곳의 색이 먼저 뽑히도록 군데군데만 본다.
        val seen = (0 until n step max(1, n / 2_400)).toList()
        val far = FloatArray(seen.size) { Float.MAX_VALUE }
        picks += floatArrayOf(a[seen[seen.size / 2] * 3], a[seen[seen.size / 2] * 3 + 1], a[seen[seen.size / 2] * 3 + 2])
        while (picks.size < CRAYONS) {
            var best = 0
            for (k in seen.indices) { far[k] = min(far[k], gap(a, seen[k] * 3, picks.last(), 0)); if (far[k] > far[best]) best = k }
            if (far[best] < 7f) break
            val i = seen[best] * 3
            picks += floatArrayOf(a[i], a[i + 1], a[i + 2])
        }
        repeat(6) {
            val sum = Array(picks.size) { FloatArray(4) }
            for (k in seen) { val s = sum[near(picks, a, k * 3)]; for (c in 0..2) s[c] += a[k * 3 + c]; s[3] += 1f }
            for ((i, s) in sum.withIndex()) if (s[3] > 0f) for (c in 0..2) picks[i][c] = s[c] / s[3]
        }
        return picks
    }

    private fun near(box: List<FloatArray>, a: FloatArray, i: Int): Int {
        var best = 0; var least = Float.MAX_VALUE
        for (k in box.indices) { val d = gap(a, i, box[k], 0); if (d < least) { least = d; best = k } }
        return best
    }

    private fun blur(a: FloatArray, w: Int, h: Int, s: Float, of: Int = 3): FloatArray {
        val r = (s * 2.5f).roundToInt().coerceAtLeast(1)
        val g = FloatArray(r + 1) { kotlin.math.exp(-it * it / (2 * s * s)) }
        val t = FloatArray(a.size); val out = FloatArray(a.size)
        fun pass(from: FloatArray, to: FloatArray, dx: Int, dy: Int) {
            for (y in 0 until h) for (x in 0 until w) for (c in 0 until of) {
                var v = 0f; var n = 0f
                for (d in -r..r) { val u = (x + d * dx).coerceIn(0, w - 1); val q = (y + d * dy).coerceIn(0, h - 1); val k = g[abs(d)]; v += from[(q * w + u) * of + c] * k; n += k }
                to[(y * w + x) * of + c] = v / n
            }
        }
        pass(a, t, 1, 0); pass(t, out, 0, 1)
        return out
    }

    // ---- 칠하기 ----

    private class Line(val color: Int, val p: FloatArray)

    /** 지금 종이와 가장 많이 다른 자리마다 결을 따라 한 획씩. */
    private fun strokes(goal: FloatArray, canvas: FloatArray, w: Int, h: Int, l: Layer, box: List<FloatArray>): List<Line> {
        val step = max(2, (l.r * 0.95f).roundToInt())
        class Spot(val x: Int, val y: Int, val off: Float)
        val spots = ArrayList<Spot>()
        for (gy in 0 until h step step) for (gx in 0 until w step step) {
            var sum = 0f; var n = 0; var most = -1f; var mx = gx; var my = gy
            for (y in gy until min(h, gy + step)) for (x in gx until min(w, gx + step)) {
                val d = gap(goal, (y * w + x) * 3, canvas, (y * w + x) * 3)
                sum += d; n++
                if (d > most) { most = d; mx = x; my = y }
            }
            // 처음 바탕은 종이가 비치지 않게 빠짐없이 칠한다.
            if (sum / n > l.off || l === LAYERS[0]) spots += Spot(mx, my, sum / n)
        }
        // 덜 다른 곳은 건너뛴다.
        val kept = if (spots.size <= l.most) spots else spots.sortedByDescending { it.off }.take(l.most)
        return kept.map { s ->
            val c = near(box, goal, (s.y * w + s.x) * 3)
            val p = ArrayList<Float>()
            var x = s.x.toFloat(); var y = s.y.toFloat(); var dx = 0f; var dy = 0f
            p += x; p += y
            for (i in 1..l.long) {
                val xi = x.roundToInt().coerceIn(1, w - 2); val yi = y.roundToInt().coerceIn(1, h - 2)
                if (w < 3 || h < 3) break
                val at = (yi * w + xi) * 3
                if (i > 2 && gap(goal, at, canvas, at) < gap(goal, at, box[c], 0)) break
                // 밝기가 바뀌는 쪽에 직각으로, 곧 모양의 결을 따라 간다.
                val gx = light(goal, at + 3) - light(goal, at - 3); val gy = light(goal, at + w * 3) - light(goal, at - w * 3)
                var nx = -gy; var ny = gx
                val m = hypot(nx, ny)
                if (m < 1.2f) { if (dx == 0f && dy == 0f) { nx = 0.94f; ny = -0.34f } else { nx = dx; ny = dy } } else { nx /= m; ny /= m }
                if (nx * dx + ny * dy < 0f) { nx = -nx; ny = -ny }
                if (i > 1) { nx = nx * 0.6f + dx * 0.4f; ny = ny * 0.6f + dy * 0.4f; val q = max(0.01f, hypot(nx, ny)); nx /= q; ny /= q }
                x = (x + nx * l.r).coerceIn(0f, w - 1f); y = (y + ny * l.r).coerceIn(0f, h - 1f); dx = nx; dy = ny
                p += x; p += y
            }
            Line(c, p.toFloatArray())
        }
    }

    /** 크레용 하나를 쥐면 그 색을 다 칠하고 다음 색으로 바꾼다. 같은 색은 가까운 곳부터 이어 칠한다. */
    private fun tidy(all: List<Line>): List<Line> {
        val out = ArrayList<Line>()
        var x = 0f; var y = 0f
        for ((_, g) in all.groupBy { it.color }.entries.sortedByDescending { it.value.size }) {
            val left = g.toMutableList()
            while (left.isNotEmpty()) {
                var best = 0; var least = Float.MAX_VALUE
                for ((i, s) in left.withIndex()) { val d = abs(s.p[0] - x) + abs(s.p[1] - y); if (d < least) { least = d; best = i } }
                val s = left[best]; left[best] = left.last(); left.removeAt(left.lastIndex)
                out += s; x = s.p[s.p.size - 2]; y = s.p.last()
            }
        }
        return out
    }

    private fun stamp(canvas: FloatArray, w: Int, h: Int, s: Line, r: Float, box: List<FloatArray>) {
        val c = box[s.color]; val R = r.roundToInt().coerceAtLeast(1)
        fun dot(cx: Float, cy: Float) {
            val x0 = cx.roundToInt(); val y0 = cy.roundToInt()
            for (y in max(0, y0 - R)..min(h - 1, y0 + R)) for (x in max(0, x0 - R)..min(w - 1, x0 + R)) {
                if ((x - cx) * (x - cx) + (y - cy) * (y - cy) > r * r + 0.3f) continue
                val i = (y * w + x) * 3
                for (k in 0..2) canvas[i + k] = c[k]
            }
        }
        for (i in 2 until s.p.size step 2) {
            val ax = s.p[i - 2]; val ay = s.p[i - 1]; val n = max(1, (hypot(s.p[i] - ax, s.p[i + 1] - ay) / (r * 0.6f)).roundToInt())
            for (t in 0..n) dot(ax + (s.p[i] - ax) * t / n, ay + (s.p[i + 1] - ay) * t / n)
        }
        if (s.p.size == 2) dot(s.p[0], s.p[1])
    }

    // ---- 윤곽선 ----

    /** 모양이 갈리는 곳을 찾아 이어진 선으로 만든다. 색 번호는 짙은 크레용 쪽이다. */
    private fun lines(a: FloatArray, w: Int, h: Int, box: List<FloatArray>): List<Pair<Int, FloatArray>> {
        val l = blur(FloatArray(w * h) { light(a, it * 3) }, w, h, 1.15f, 1)
        val gx = FloatArray(w * h); val gy = FloatArray(w * h); val m = FloatArray(w * h)
        for (y in 1 until h - 1) for (x in 1 until w - 1) { val i = y * w + x; gx[i] = l[i + 1] - l[i - 1]; gy[i] = l[i + w] - l[i - w]; m[i] = hypot(gx[i], gy[i]) }
        val thin = BooleanArray(w * h)
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            if (m[i] < 9f) continue
            val dx = (gx[i] / m[i]).roundToInt(); val dy = (gy[i] / m[i]).roundToInt()
            thin[i] = m[i] >= m[i + dy * w + dx] && m[i] > m[i - dy * w - dx]
        }
        class Trace(val p: FloatArray, val force: Float, val color: Int)
        val out = ArrayList<Trace>()
        val order = (0 until w * h).filter { thin[it] && m[it] > 20f }.sortedByDescending { m[it] }
        for (start in order) {
            if (!thin[start]) continue
            thin[start] = false
            fun walk(): List<Int> {
                val path = ArrayList<Int>(); var at = start
                while (true) {
                    var next = -1; var top = 0f
                    for (dy in -1..1) for (dx in -1..1) { val j = at + dy * w + dx; if (j in thin.indices && thin[j] && m[j] > top) { top = m[j]; next = j } }
                    if (next < 0) return path
                    // 옆에 겹친 점까지 지워야 같은 선을 두 번 긋지 않는다.
                    for (dy in -1..1) for (dx in -1..1) { val j = at + dy * w + dx; if (j in thin.indices) thin[j] = false }
                    path += next; at = next
                }
            }
            val path = walk().asReversed() + start + walk()
            if (path.size < 7) continue
            val force = path.sumOf { m[it].toDouble() }.toFloat()
            // 선 양쪽 가운데 어두운 쪽 색을 더 짙게.
            val mid = path[path.size / 2]; val n = max(1f, m[mid])
            val x = (mid % w - gx[mid] / n * 2f).roundToInt().coerceIn(0, w - 1); val y = (mid / w - gy[mid] / n * 2f).roundToInt().coerceIn(0, h - 1)
            val pts = ArrayList<Float>()
            for (i in path.indices) if (i % 3 == 0 || i == path.lastIndex) {
                // 한 칸씩 꺾이는 계단을 편다.
                val near = (i - 1..i + 1).filter { it in path.indices }
                pts += near.map { path[it] % w }.average().toFloat(); pts += near.map { path[it] / w }.average().toFloat()
            }
            out += Trace(pts.toFloatArray(), force, box.size + near(box, a, (y * w + x) * 3))
        }
        return tidy(out.sortedByDescending { it.force }.take(210).map { Line(it.color, it.p) }).map { it.color to it.p }
    }

    private fun rgb(r: Float, g: Float, b: Float) = (255 shl 24) or (r.roundToInt().coerceIn(0, 255) shl 16) or (g.roundToInt().coerceIn(0, 255) shl 8) or b.roundToInt().coerceIn(0, 255)
    private fun dark(c: Int) = rgb((c shr 16 and 255) * 0.46f + 14f, (c shr 8 and 255) * 0.42f + 6f, (c and 255) * 0.44f + 8f)

    // ---- 글자로 적기 ----

    private const val SIGNS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    /** 획마다 색, 굵기, 점 수, 첫 점(두 글자씩), 그다음부터는 굵기에 견준 걸음. */
    private fun write(all: List<Dab>): String = buildString {
        for (d in all) {
            val w = d.wide.roundToInt().coerceIn(1, 127) / 2
            val n = min(63, d.pts.size / 2)
            append(SIGNS[d.color]).append(SIGNS[w.coerceIn(1, 63)]).append(SIGNS[n])
            var x = (d.pts[0] * 4).roundToInt().coerceIn(0, 4095); var y = (d.pts[1] * 4).roundToInt().coerceIn(0, 4095)
            append(SIGNS[x / 64]).append(SIGNS[x % 64]).append(SIGNS[y / 64]).append(SIGNS[y % 64])
            val u = unit(w.coerceIn(1, 63))
            for (i in 1 until n) {
                val dx = ((d.pts[i * 2] * 4 - x) / u).roundToInt().coerceIn(-32, 31); val dy = ((d.pts[i * 2 + 1] * 4 - y) / u).roundToInt().coerceIn(-32, 31)
                append(SIGNS[dx + 32]).append(SIGNS[dy + 32])
                x += dx * u; y += dy * u
            }
        }
    }

    /** 걸음 한 눈금(좌표 1/4 단위). */
    private fun unit(w: Int) = max(4, w / 4)

    /** 적힌 글이 상했으면 읽을 수 있는 데까지만 읽는다. */
    internal fun read(d: Drawing): List<Dab> {
        val s = d.art; val out = ArrayList<Dab>()
        var at = 0
        fun next() = if (at < s.length) SIGNS.indexOf(s[at++]) else -1
        while (at < s.length) {
            val c = next(); val w = next(); val n = next()
            if (c !in d.colors.indices || w < 1 || n < 1 || at + 4 + (n - 1) * 2 > s.length) break
            var x = next() * 64 + next(); var y = next() * 64 + next()
            val p = FloatArray(n * 2)
            p[0] = x / 4f; p[1] = y / 4f
            for (i in 1 until n) { x += (next() - 32) * unit(w); y += (next() - 32) * unit(w); p[i * 2] = x / 4f; p[i * 2 + 1] = y / 4f }
            out += Dab(d.colors[c], w * 2f, p)
        }
        return out
    }
}
