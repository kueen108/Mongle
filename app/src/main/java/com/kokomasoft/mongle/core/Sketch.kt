package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 스케치북에 그은 한 획. 종이 너비가 1000이고, [at]은 x, y가 번갈아 들어 있다. */
@Serializable
data class Ink(val color: Int, val width: Int, val at: List<Int>) {
    val points get() = List(at.size / 2) { Pt(at[it * 2].toFloat(), at[it * 2 + 1].toFloat()) }
}

/** 생김새가 정하는 움직임. */
enum class Nature(private val ko: String) {
    BOUNCY("통통 튀는 아이"),
    ROLLY("데굴데굴 구르는 아이"),
    SWAYING("흐느적 춤추는 아이"),
    WIGGLY("꿈틀꿈틀 느긋한 아이"),
    ZIPPY("후다닥 달리는 아이"),
    ;

    val label get() = tr(ko)
}

/** 그림에서 태어난 친구. [out]이면 방에 나와 있고, 아니면 스케치북에서 쉰다. */
@Serializable
data class Buddy(val name: String, val ink: List<Ink>, val nature: Nature, val bornAt: Long, val out: Boolean = true, /** 보호자가 무엇을 그렸는지. AI가 알아본 것이라 없을 수 있다. */ val what: String? = null)

object Sketchbook {
    /** 방에 함께 나와 있을 수 있는 수와 스케치북의 쪽수. */
    const val ROOM = 3
    const val PAGES = 12
    /** 저장본이 끝없이 커지지 않게 한 그림에 남기는 점의 수. */
    private const val POINTS = 700
    private const val STROKES = 120

    /** 너무 작거나 점 하나뿐이면 태어나지 못한다. */
    fun enough(ink: List<Ink>): Boolean {
        val all = ink.flatMap { it.points }
        if (all.size < 4) return false
        return max(all.maxOf { it.x } - all.minOf { it.x }, all.maxOf { it.y } - all.minOf { it.y }) >= 140f
    }

    /** 점을 추려 가볍게 한다. 긴 획일수록 많이 남긴다. */
    fun tidy(ink: List<Ink>): List<Ink> {
        val kept = ink.filter { it.at.size >= 2 }.takeLast(STROKES)
        val whole = kept.sumOf { DoodleReader.length(it.points).toDouble() }.toFloat()
        val step = max(9f, whole / POINTS)
        return kept.map { i ->
            val p = i.points
            val long = DoodleReader.length(p)
            if (long < 1f) i.copy(at = i.at.take(2))
            else i.copy(at = DoodleReader.resample(p, false, (long / step).toInt().coerceIn(1, POINTS) + 1).flatMap { listOf(it.x.roundToInt(), it.y.roundToInt()) })
        }
    }

    fun add(s: PetState, b: Buddy): PetState {
        val room = s.buddies.filter { it.out }
        // 방이 꽉 찼으면 제일 오래 놀던 친구가 스케치북으로 쉬러 간다.
        val rest = if (b.out && room.size >= ROOM) s.buddies.map { if (it === room.first()) it.copy(out = false) else it } else s.buddies
        return s.copy(buddies = rest + b)
    }

    fun full(s: PetState) = s.buddies.size >= PAGES

    fun call(s: PetState, b: Buddy, out: Boolean): PetState {
        if (b !in s.buddies || b.out == out) return s
        return add(s.copy(buddies = s.buddies - b), b.copy(out = out))
    }
}

/**
 * 그림을 읽어 만든 몸. 길이는 긴 쪽이 100, 원점은 발밑 가운데, 위로 갈수록 y가 작아진다.
 * 테두리를 한 번 채워 보고 가장 도톰한 자리에 눈을, 아래쪽에 다리를 단다.
 */
class Body(
    val outline: List<Pt>,
    val lines: List<Line>,
    val height: Float,
    val halfWidth: Float,
    val eyes: Pair<Pt, Pt>,
    val eyeSize: Float,
    /** 이미 입을 그려 두었으면 null. */
    val mouth: Pt?,
    val hips: Pair<Pt, Pt>,
    val hands: Pair<Pt, Pt>,
    /** 가장 많이 쓴 색. */
    val color: Int,
    val nature: Nature,
    /** 종이에 그렸던 자리로 되돌리는 배율과 원점. */
    val unit: Float,
    val foot: Pt,
) {
    class Line(val color: Int, val width: Float, val points: List<Pt>)

    companion object {
        private const val CELLS = 54
        private const val AROUND = 72

        fun of(ink: List<Ink>): Body {
            val all = ink.flatMap { it.points }
            val l = all.minOf { it.x }; val r = all.maxOf { it.x }; val t = all.minOf { it.y }; val b = all.maxOf { it.y }
            val cell = max(max(r - l, b - t), 60f) / CELLS
            // 획 끝이 살짝 벌어져 있어도 속이 찬 것으로 본다.
            val pad = 5
            val cols = ((r - l) / cell).toInt() + pad * 2 + 1
            val rows = ((b - t) / cell).toInt() + pad * 2 + 1
            fun gx(x: Float) = (x - l) / cell + pad
            fun gy(y: Float) = (y - t) / cell + pad
            val mark = BooleanArray(cols * rows)
            for (i in ink) {
                val reach = i.width / 2f / cell + 1.5f
                val p = i.points
                for (k in p.indices) {
                    val a = p[k]; val z = p[min(k + 1, p.lastIndex)]
                    val n = max(1, (hypot(z.x - a.x, z.y - a.y) / cell * 1.5f).toInt())
                    for (s in 0..n) dab(mark, cols, rows, gx(a.x + (z.x - a.x) * s / n), gy(a.y + (z.y - a.y) * s / n), reach)
                }
            }
            val solid = largest(filled(mark, cols, rows), cols, rows)
            val deep = depth(solid, cols, rows)
            val edge = smooth(trace(solid, cols, rows))

            val scale = 100f / (max(r - l, b - t) + cell * 4)
            val left = edge.minOf { it.x }; val right = edge.maxOf { it.x }; val low = edge.maxOf { it.y }; val high = edge.minOf { it.y }
            val ox = (left + right) / 2
            fun put(x: Float, y: Float) = Pt((x - ox) * cell * scale, (y - low) * cell * scale)
            val outline = DoodleReader.resample(edge, true, AROUND).map { put(it.x, it.y) }
            val h = (low - high) * cell * scale
            val w = (right - left) * cell * scale / 2

            // 가장 도톰하면서 위쪽에 있는 자리가 얼굴이다.
            var face = 0; var best = -1f
            for (i in solid.indices) if (solid[i]) {
                val up = (low - i / cols) / max(1f, low - high)
                if (up < 0.22f) continue
                val aside = abs(i % cols - ox) / max(1f, right - left)
                val score = deep[i] * (0.55f + 0.45f * up) * (1f - 0.12f * aside)
                if (score > best) { best = score; face = i }
            }
            val room = deep[face] * cell * scale
            val mid = put(face % cols + 0f, face / cols + 0f)
            val drawn = drawnEyes(ink) { p -> deep[(gy(p.y).roundToInt().coerceIn(0, rows - 1)) * cols + gx(p.x).roundToInt().coerceIn(0, cols - 1)] }
            val size: Float; val eyes: Pair<Pt, Pt>
            if (drawn != null) {
                val (a, z) = drawn.toList().map { i -> i.points.let { p -> put(gx((p.minOf { it.x } + p.maxOf { it.x }) / 2), gy((p.minOf { it.y } + p.maxOf { it.y }) / 2)) } }.sortedBy { it.x }
                eyes = a to z
                val dot = drawn.toList().maxOf { i -> extent(i) + i.width } * scale
                size = (dot * 0.6f).coerceIn(4.2f, min(10f, (z.x - a.x) * 0.46f).coerceAtLeast(4.2f))
            } else {
                size = (room * 0.30f).coerceIn(4.4f, 9.5f)
                val gap = (room * 0.44f).coerceIn(size * 1.25f, 19f)
                eyes = Pt(mid.x - gap, mid.y) to Pt(mid.x + gap, mid.y)
            }
            val lines = ink.filter { drawn == null || it !== drawn.first && it !== drawn.second }.map { i -> Line(i.color, i.width * scale, i.points.map { put(gx(it.x), gy(it.y)) }) }
            val m = Pt((eyes.first.x + eyes.second.x) / 2, (eyes.first.y + eyes.second.y) / 2 + size * 1.35f)
            // 얼굴을 직접 그렸으면 입도 그렸는지 본다.
            val taken = drawn != null && lines.any { line -> line.points.any { abs(it.x - m.x) < size * 1.4f && it.y - m.y in -size..size * 6f } }

            fun under(x: Float) = outline.minByOrNull { abs(it.x - x) * 3 - it.y }!!
            val hip = max(6f, w * 0.42f).coerceAtMost(20f)
            val shoulder = -h * 0.42f
            fun side(k: Int) = outline.filter { it.x * k > 0 }.minByOrNull { abs(it.y - shoulder) - it.x * k * 0.2f } ?: Pt(k * w, shoulder)
            return Body(
                outline, lines, h, w, eyes, size, m.takeIf { !taken }, under(-hip) to under(hip), side(-1) to side(1),
                ink.groupBy { it.color }.maxByOrNull { (_, v) -> v.sumOf { (DoodleReader.length(it.points) * it.width + 1).toDouble() } }!!.key,
                nature(outline, w, h), scale, Pt((ox - pad) * cell + l, (low - pad) * cell + t),
            )
        }

        private fun extent(i: Ink) = i.points.let { p -> max(p.maxOf { it.x } - p.minOf { it.x }, p.maxOf { it.y } - p.minOf { it.y }) }

        /** 눈을 직접 그렸으면 그 자리에서 눈을 뜬다. 나란한 작은 점이나 동그라미 둘을 찾는다. */
        private fun drawnEyes(ink: List<Ink>, deep: (Pt) -> Float): Pair<Ink, Ink>? {
            if (ink.size < 3) return null
            val all = ink.flatMap { it.points }
            val l = all.minOf { it.x }; val r = all.maxOf { it.x }; val t = all.minOf { it.y }; val b = all.maxOf { it.y }
            val big = max(r - l, b - t)
            fun mid(i: Ink) = i.points.let { p -> Pt((p.minOf { it.x } + p.maxOf { it.x }) / 2, (p.minOf { it.y } + p.maxOf { it.y }) / 2) }
            val small = ink.filter { val m = mid(it); extent(it) < big * 0.15f && m.y < t + (b - t) * 0.72f && deep(m) > 4.5f }
            var best: Pair<Ink, Ink>? = null; var score = Float.MAX_VALUE
            for (i in small.indices) for (j in i + 1 until small.size) {
                val a = mid(small[i]); val z = mid(small[j])
                val across = abs(a.x - z.x); val off = abs(a.y - z.y)
                if (across !in big * 0.08f..big * 0.55f || off > across * 0.35f) continue
                val s = off + abs(extent(small[i]) - extent(small[j])) + (extent(small[i]) + extent(small[j])) * 0.5f + min(a.y, z.y) * 0.05f
                if (s < score) { score = s; best = small[i] to small[j] }
            }
            return best
        }

        private fun nature(p: List<Pt>, w: Float, h: Float): Nature {
            var area = 0f
            for (i in p.indices) { val a = p[i]; val b = p[(i + 1) % p.size]; area += a.x * b.y - b.x * a.y }
            val round = p.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum().let { 4 * PI.toFloat() * abs(area) / 2 / (it * it) }
            val tall = h / (w * 2)
            return when {
                tall > 1.6f -> Nature.SWAYING
                tall < 0.62f -> Nature.WIGGLY
                round > 0.84f -> Nature.ROLLY
                round < 0.5f -> Nature.ZIPPY
                else -> Nature.BOUNCY
            }
        }

        private fun dab(m: BooleanArray, cols: Int, rows: Int, x: Float, y: Float, r: Float) {
            for (cy in max(0, (y - r).toInt())..min(rows - 1, (y + r).toInt() + 1)) for (cx in max(0, (x - r).toInt())..min(cols - 1, (x + r).toInt() + 1))
                if (hypot(cx - x, cy - y) <= r) m[cy * cols + cx] = true
        }

        /** 바깥에서 물을 부어 닿지 않는 곳을 모두 몸으로 친다. */
        private fun filled(m: BooleanArray, cols: Int, rows: Int): BooleanArray {
            val wet = BooleanArray(m.size)
            val todo = ArrayDeque<Int>().apply { add(0) }
            wet[0] = true
            while (todo.isNotEmpty()) {
                val i = todo.removeLast()
                val x = i % cols; val y = i / cols
                for ((dx, dy) in CROSS) {
                    val nx = x + dx; val ny = y + dy
                    if (nx !in 0 until cols || ny !in 0 until rows) continue
                    val n = ny * cols + nx
                    if (!wet[n] && !m[n]) { wet[n] = true; todo.add(n) }
                }
            }
            return BooleanArray(m.size) { !wet[it] }
        }

        /** 떨어져 있는 조각 가운데 가장 큰 것이 몸이 된다. 나머지는 그림으로만 따라다닌다. */
        private fun largest(m: BooleanArray, cols: Int, rows: Int): BooleanArray {
            val seen = BooleanArray(m.size)
            var best: List<Int> = emptyList()
            for (s in m.indices) if (m[s] && !seen[s]) {
                val part = ArrayList<Int>()
                val todo = ArrayDeque<Int>().apply { add(s) }
                seen[s] = true
                while (todo.isNotEmpty()) {
                    val i = todo.removeLast(); part += i
                    val x = i % cols; val y = i / cols
                    for ((dx, dy) in CROSS) {
                        val nx = x + dx; val ny = y + dy
                        if (nx !in 0 until cols || ny !in 0 until rows) continue
                        val n = ny * cols + nx
                        if (m[n] && !seen[n]) { seen[n] = true; todo.add(n) }
                    }
                }
                if (part.size > best.size) best = part
            }
            return BooleanArray(m.size).also { out -> best.forEach { out[it] = true } }
        }

        /** 칸마다 가장자리까지의 거리. */
        private fun depth(m: BooleanArray, cols: Int, rows: Int): FloatArray {
            val d = FloatArray(m.size) { if (m[it]) 1e6f else 0f }
            fun pull(i: Int, x: Int, y: Int, cost: Float) { if (x in 0 until cols && y in 0 until rows) d[i] = min(d[i], d[y * cols + x] + cost) }
            for (y in 0 until rows) for (x in 0 until cols) { val i = y * cols + x; pull(i, x - 1, y, 1f); pull(i, x, y - 1, 1f); pull(i, x - 1, y - 1, 1.41f); pull(i, x + 1, y - 1, 1.41f) }
            for (y in rows - 1 downTo 0) for (x in cols - 1 downTo 0) { val i = y * cols + x; pull(i, x + 1, y, 1f); pull(i, x, y + 1, 1f); pull(i, x + 1, y + 1, 1.41f); pull(i, x - 1, y + 1, 1.41f) }
            return d
        }

        /** 가장자리를 시계 방향으로 한 바퀴 따라간다. */
        private fun trace(m: BooleanArray, cols: Int, rows: Int): List<Pt> {
            fun on(x: Int, y: Int) = x in 0 until cols && y in 0 until rows && m[y * cols + x]
            val start = m.indexOfFirst { it }
            val sx = start % cols; val sy = start / cols
            val out = ArrayList<Pt>()
            var x = sx; var y = sy; var from = 0
            do {
                out += Pt(x.toFloat(), y.toFloat())
                val next = (0 until 8).map { (from + it) % 8 }.firstOrNull { on(x + RING[it].first, y + RING[it].second) } ?: break
                x += RING[next].first; y += RING[next].second
                from = (next + 5) % 8
            } while ((x != sx || y != sy) && out.size < m.size * 2)
            return out
        }

        private fun smooth(p: List<Pt>): List<Pt> {
            if (p.size < 8) return p.firstOrNull()?.let { c -> List(12) { val a = it / 12.0 * 2 * PI; Pt(c.x + 2 * kotlin.math.cos(a).toFloat(), c.y + 2 * kotlin.math.sin(a).toFloat()) } }.orEmpty()
            return p.indices.map { i -> var x = 0f; var y = 0f; for (k in -2..2) { val q = p[Math.floorMod(i + k, p.size)]; x += q.x; y += q.y }; Pt(x / 5, y / 5) }
        }

        private val CROSS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        private val RING = listOf(-1 to -1, 0 to -1, 1 to -1, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0)
    }
}
