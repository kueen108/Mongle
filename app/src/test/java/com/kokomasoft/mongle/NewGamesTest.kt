package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Pt
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.ui.Hand
import com.kokomasoft.mongle.ui.MergeGame
import com.kokomasoft.mongle.ui.SledGame
import com.kokomasoft.mongle.ui.SparkGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Drawing fireworks, merging mochis, and the rainbow sled. */
class NewGamesTest {
    private val dt = 1 / 60f
    private val tall = 2.1f

    /** Strings together every ember of one color that is up, the way a patient player would. */
    private fun SparkGame.string() {
        val up = embers.filter { it.age > 1f && it.fade > 0.5f && !it.lit }
        val group = up.filter { it.hue != SparkGame.ANY }.groupBy { it.hue }.values.maxByOrNull { it.size } ?: return
        if (group.size < 2) return
        group.forEachIndexed { i, e -> hand(if (i == 0) Hand.DOWN else Hand.MOVE, e.x, e.y, tall) }
        hand(Hand.UP, 0.5f, 0.5f, tall)
    }

    @Test fun `불씨를 이으면 터지고 끝에는 그린 그림이 불꽃이 된다`() {
        for (seed in 0 until 20) {
            val g = SparkGame(Random(seed)); var t = 0
            while (g.phase == SparkGame.Phase.PLAY && t++ < 60 * 80) { g.step(dt); if (t % 50 == 0) g.string() }
            assertEquals("seed $seed", SparkGame.Phase.DRAW, g.phase)
            assertTrue("seed $seed score ${g.score}", g.score > 30)
            g.hand(Hand.DOWN, 0.3f, 0.3f, tall); for (i in 1..30) g.hand(Hand.MOVE, 0.3f + i * 0.01f, 0.3f, tall); g.hand(Hand.UP, 0.6f, 0.3f, tall)
            val before = g.score
            while (!g.over && t++ < 60 * 120) { g.step(dt); g.bursts.firstOrNull { it.shape == SparkGame.Shape.DRAWN }?.let { b -> assertTrue(b.to.all { abs(it.y) < 0.01f && abs(it.x) <= 1.01f }) } }
            assertTrue("seed $seed", g.over)
            assertEquals(before + SparkGame.PRIZE, g.score)
        }
    }

    @Test fun `다른 색은 이어지지 않고 혼자인 불씨는 터지지 않는다`() {
        val g = SparkGame(Random(5))
        while (g.embers.count { it.age > 1f } < 3) g.step(dt)
        val a = g.embers.first { it.hue != SparkGame.ANY }
        g.hand(Hand.DOWN, a.x, a.y, tall)
        for (e in g.embers.toList()) g.hand(Hand.MOVE, e.x, e.y, tall)
        assertTrue(g.chain.all { it.hue == a.hue || it.hue == SparkGame.ANY })
        g.hand(Hand.UP, 0f, 0f, tall)
        val h = SparkGame(Random(5)); while (h.embers.none { it.age > 1f }) h.step(dt)
        h.embers.first { it.age > 1f }.let { h.hand(Hand.DOWN, it.x, it.y, tall) }; h.hand(Hand.UP, 0f, 0f, tall)
        h.step(dt); assertEquals(0, h.score); assertTrue(h.embers.none { it.lit || it.linked })
    }

    @Test fun `그림은 크기와 자리를 맞추고 비어 있으면 하트가 된다`() {
        val circle = List(50) { val a = it / 49f * 2 * PI.toFloat(); Pt(0.2f + 0.1f * cos(a), 1.5f + 0.1f * sin(a)) }
        val p = SparkGame.spread(listOf(circle))
        assertTrue("${p.size}", p.size in 200..260)
        assertTrue(p.all { abs(hypot(it.x, it.y) - 1f) < 0.05f })
        for (empty in listOf(emptyList(), listOf(listOf(Pt(0.5f, 0.5f))))) assertTrue(SparkGame.spread(empty).size > 100)
        for (s in Species.entries) SparkGame.points(SparkGame.Shape.FACE, s, Random(1)).let { f -> assertTrue(f.size in 90..170 && f.all { abs(it.x) < 1.15f && abs(it.y) < 1.15f }) }
    }

    @Test fun `말랑이는 병을 벗어나거나 겹치지 않고 언젠가는 넘친다`() {
        for (seed in 0 until 6) {
            val r = Random(seed); val g = MergeGame(Random(seed)); var t = 0; var drops = 0
            while (!g.over && t++ < 60 * 600) {
                if (g.ready && t % 30 == 0) { g.hand(Hand.DOWN, r.nextFloat() * MergeGame.WIDE, false); g.hand(Hand.UP, g.aim, false); drops++ }
                g.step(dt)
                for (m in g.all) if (!(m.x in 0f..MergeGame.WIDE && m.y > 0f && m.y < 3f)) throw AssertionError("seed $seed ${m.kind} ${m.x} ${m.y}")
                if (t % 120 == 0) for (a in g.all) for (b in g.all) if (a !== b && a.age > 1f && b.age > 1f) if (hypot(a.x - b.x, a.y - b.y) < (a.r + b.r) * 0.72f) throw AssertionError("seed $seed overlap")
            }
            assertTrue("seed $seed drops $drops score ${g.score} best ${g.best}", g.over && drops > 25 && g.best >= 4)
        }
    }

    @Test fun `마지막 말랑이 둘이 만나면 터지고 병을 흔들면 작은 아이들이 사라진다`() {
        val g = MergeGame(Random(1))
        g.all += MergeGame.Mochi(MergeGame.LAST, 0.21f, 0.21f).apply { age = 1f }; g.all += MergeGame.Mochi(MergeGame.LAST, 0.61f, 0.21f).apply { age = 1f }
        g.step(dt); assertTrue(g.all.isEmpty() && g.score >= 100)
        val h = MergeGame(Random(1))
        repeat(MergeGame.CHARGE) { h.all += MergeGame.Mochi(2, 0.2f, 0.06f).apply { age = 1f }; h.all += MergeGame.Mochi(2, 0.3f, 0.06f).apply { age = 1f }; h.step(dt); h.all.clear() }
        assertEquals(1f, h.charge, 0.01f)
        h.all += MergeGame.Mochi(0, 0.5f, 0.03f); h.all += MergeGame.Mochi(6, 0.2f, 0.12f)
        h.hand(Hand.DOWN, 0.4f, true); h.hand(Hand.UP, 0.4f, true)
        assertEquals(listOf(6), h.all.map { it.kind }); assertEquals(0f, h.charge)
    }

    @Test fun `썰매 길에는 언제나 빈 길이 있고 달에서 끝난다`() {
        for (seed in 0 until 40) {
            val g = SledGame(Random(seed)); var t = 0; var bumps = 0
            while (!g.over && t++ < 60 * 90) {
                // Looks a little ahead: away from clouds first, then towards stars.
                val near = g.things.filter { it.age < 0f && it.at > g.at && it.at < g.at + 12f }
                val clouds = near.filter { it.kind == SledGame.Kind.CLOUD }
                g.target = listOf(-SledGame.LANE, 0f, SledGame.LANE).filter { l -> clouds.none { abs(it.x - l) < 0.3f } }.minByOrNull { l -> near.filter { it.kind == SledGame.Kind.STAR }.minByOrNull { it.at }?.let { abs(it.x - l) } ?: abs(l) }!!
                val was = g.bump
                g.step(dt)
                if (g.bump < was) bumps++
            }
            assertTrue("seed $seed", g.over)
            assertTrue("seed $seed bumps $bumps", bumps <= 1)
            assertTrue("seed $seed stars ${g.stars}", g.stars > 50)
        }
    }

    @Test fun `도약대를 밟으면 머리 위 별을 모두 줍는다`() {
        var flown = 0
        for (seed in 0 until 30) {
            val g = SledGame(Random(seed)); var t = 0
            while (!g.over && t++ < 60 * 60) {
                val ramp = g.things.firstOrNull { it.kind == SledGame.Kind.RAMP && it.age < 0f && it.at > g.at }
                val flight = g.things.firstOrNull { it.kind == SledGame.Kind.RAMP && it.age >= 0f }?.flight
                if (flight != null && g.airborne) { val own = g.things.filter { it.flight == flight && it.kind == SledGame.Kind.STAR }; g.target = own.firstOrNull()?.x ?: g.x; while (g.airborne && g.finish < 0f) g.step(dt); if (g.finish < 0f) { assertTrue("seed $seed", own.all { it.age >= 0f }); flown++ } }
                ramp?.let { if (it.at - g.at < 9f) g.target = it.x }
                g.step(dt)
            }
        }
        assertTrue("$flown", flown > 20)
    }
}
