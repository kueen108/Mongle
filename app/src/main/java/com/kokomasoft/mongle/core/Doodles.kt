package com.kokomasoft.mongle.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** 마법 크레용으로 그리면 진짜가 되는 것들. */
enum class Doodle(private val ko: String, private val real: String) {
    LINE("선", "미끄럼틀"),
    CIRCLE("동그라미", "공"),
    HEART("하트", "하트 풍선"),
    SQUARE("네모", "상자"),
    STAR("별", "별똥별"),
    TRIANGLE("세모", "주먹밥"),
    ;

    val label get() = tr(ko)
    val becomes get() = tr(real)
}

data class Pt(val x: Float, val y: Float)

/** 한 획으로 그린 그림을 알아본다. 크기와 가로세로 비율, 그리기 시작한 자리와 방향은 따지지 않는다. */
object DoodleReader {
    private const val N = 48
    /** 평균으로 이만큼(그림 크기의 비율) 넘게 벗어나면 도형으로 보지 않는다. */
    private const val LIMIT = 0.125f
    private val LEANS = listOf(0f, 0.12f, -0.12f, 0.24f, -0.24f)

    fun length(p: List<Pt>): Float = p.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()

    /** 너무 작게 그렸으면 null. 닫히지 않았거나 닮은 도형이 없으면 선이다. */
    fun read(stroke: List<Pt>, smallest: Float): Doodle? {
        if (stroke.size < 3) return null
        val w = stroke.maxOf { it.x } - stroke.minOf { it.x }
        val h = stroke.maxOf { it.y } - stroke.minOf { it.y }
        if (max(w, h) < smallest) return null
        val whole = length(stroke)
        val gap = hypot(stroke.last().x - stroke.first().x, stroke.last().y - stroke.first().y)
        if (gap > whole * 0.2f || min(w, h) < max(w, h) * 0.4f) return Doodle.LINE
        val even = resample(stroke, true)
        // 손으로 그리면 조금씩 기울므로 살짝 돌려 가며 견준다.
        val (best, far) = LEANS.map { fit(turned(even, it)) }.flatMap { drawn -> SHAPES.map { (d, shape) -> d to distance(drawn, shape) } }.minBy { it.second }
        return if (far < LIMIT) best else Doodle.LINE
    }

    fun resample(p: List<Pt>, closed: Boolean, n: Int = N): List<Pt> {
        val path = if (closed) p + p.first() else p
        val step = length(path) / if (closed) n else n - 1
        val out = ArrayList<Pt>(n)
        out += path.first()
        var carried = 0f
        for ((a, b) in path.zipWithNext()) {
            val d = hypot(b.x - a.x, b.y - a.y)
            if (d == 0f) continue
            var at = step - carried
            while (at <= d && out.size < n) {
                out += Pt(a.x + (b.x - a.x) * at / d, a.y + (b.y - a.y) * at / d)
                at += step
            }
            carried = d - (at - step)
        }
        while (out.size < n) out += path.last()
        return out
    }

    private fun turned(p: List<Pt>, a: Float) = p.map { Pt(it.x * cos(a) - it.y * sin(a), it.x * sin(a) + it.y * cos(a)) }

    private fun fit(p: List<Pt>): List<Pt> {
        val l = p.minOf { it.x }; val t = p.minOf { it.y }
        val w = p.maxOf { it.x } - l; val h = p.maxOf { it.y } - t
        return p.map { Pt((it.x - l) / w - 0.5f, (it.y - t) / h - 0.5f) }
    }

    private fun distance(a: List<Pt>, b: List<Pt>): Float {
        var best = Float.MAX_VALUE
        for (way in intArrayOf(1, -1)) for (shift in 0 until N) {
            var sum = 0f
            for (i in 0 until N) {
                val q = b[Math.floorMod(shift + way * i, N)]
                sum += hypot(a[i].x - q.x, a[i].y - q.y)
                if (sum >= best) break
            }
            best = min(best, sum)
        }
        return best / N
    }

    private fun turn(count: Int, step: Int, radius: (Int) -> Float = { 1f }) = List(count) { i ->
        val a = -PI / 2 + 2 * PI * step * i / count
        Pt((cos(a) * radius(i)).toFloat(), (sin(a) * radius(i)).toFloat())
    }

    /** 견본 도형의 꼭짓점. 안내 그림에도 쓴다. */
    fun outline(d: Doodle): List<Pt> = when (d) {
        Doodle.LINE -> List(20) { Pt(it / 19f * 2 - 1, 0.5f * sin(it / 19f * 6f)) }
        Doodle.CIRCLE -> turn(40, 1)
        Doodle.SQUARE -> listOf(Pt(-1f, -1f), Pt(1f, -1f), Pt(1f, 1f), Pt(-1f, 1f))
        Doodle.TRIANGLE -> listOf(Pt(0f, -1f), Pt(1f, 0.8f), Pt(-1f, 0.8f))
        Doodle.STAR -> turn(10, 1) { if (it % 2 == 0) 1f else 0.42f }
        Doodle.HEART -> List(40) {
            val a = 2 * PI * it / 40
            Pt((abs(sin(a)).pow(3) * if (sin(a) < 0) -1 else 1).toFloat(), (-(13 * cos(a) - 5 * cos(2 * a) - 2 * cos(3 * a) - cos(4 * a)) / 16).toFloat())
        }
    }

    private val SHAPES: List<Pair<Doodle, List<Pt>>> =
        (Doodle.entries.filter { it != Doodle.LINE }.map { it to outline(it) } + (Doodle.STAR to turn(5, 2))).map { (d, p) -> d to fit(resample(p, true)) }
}
