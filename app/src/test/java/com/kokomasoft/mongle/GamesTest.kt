package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.ui.BeatGame
import com.kokomasoft.mongle.ui.ChamGame
import com.kokomasoft.mongle.ui.SeekGame
import com.kokomasoft.mongle.ui.Synth
import com.kokomasoft.mongle.ui.TowerGame
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Hide-and-seek, drumming, cham cham cham, the hopping tower, and the game of the day. */
class GamesTest {
    private val dt = 1 / 60f
    private val pet = PetEngine.hatch("몽이", Species.CAT, 0, "2027-01-01")

    @Test fun `숨은 펫은 언제나 스스로 얼굴을 내밀고 찾으면 다음 판으로 간다`() {
        for (seed in 0 until 40) {
            val g = SeekGame(Random(seed), 4)
            var waited = 0f
            var steps = 0
            while (!g.over && g.round < 14 && steps++ < 60_000) {
                g.step(dt)
                waited = if (g.phase == SeekGame.Phase.LOOK) waited + dt else 0f
                assertTrue("seed $seed waited $waited", waited < 7f)
                if (g.peek?.who == -1) { assertEquals(g.hider, g.peek!!.spot); assertNotNull(g.look(g.hider)) }
            }
            assertTrue("seed $seed round ${g.round}", g.round >= 6)
            assertTrue(g.score > 40)
        }
    }

    @Test fun `숨는 자리는 누르는 자리와 맞고 엉뚱한 곳을 봐도 점수를 잃지 않는다`() {
        val g = SeekGame(Random(3))
        assertNull(g.look(g.hider))
        while (g.phase != SeekGame.Phase.LOOK) g.step(dt)
        val before = g.score; val left = g.left
        val wrong = g.spots.indices.first { it != g.hider }
        assertNotNull(g.look(wrong))
        assertTrue(g.score >= before); assertEquals(left, g.left)
        assertNull(g.look(wrong))
        // A touch on the thing itself finds it on a tall phone and on an unfolded one.
        for (tall in listOf(2.1f, 1.62f)) for (seed in 0 until 20) {
            val h = SeekGame(Random(seed)); while (h.phase != SeekGame.Phase.LOOK) h.step(dt)
            val s = h.spots[h.hider]
            h.tap(s.x, s.y - 0.09f / tall, tall)
            assertEquals("$seed $tall", SeekGame.Phase.FOUND, h.phase)
        }
    }

    @Test fun `숨바꼭질은 아무것도 안 하면 시간이 다 되어 끝난다`() {
        val g = SeekGame(Random(1)); var t = 0f
        while (!g.over) { g.step(dt); t += dt; assertTrue(t < 60f) }
        assertEquals(0, g.score)
    }

    @Test fun `음을 제때 치면 백 점이고 놓쳐도 끝까지 간다`() {
        val show = Synth.perform(Synth.LULLABY, 1f, emptyList())
        val g = BeatGame(show)
        assertTrue("${g.notes.size}", g.notes.size > 30)
        assertTrue(g.notes.zipWithNext().all { (a, b) -> b.at - a.at >= BeatGame.GAP })
        assertEquals(setOf(0, 1, 2), g.notes.map { it.lane }.toSet())
        // The first note must be seen falling all the way.
        assertTrue(g.notes.first().at > BeatGame.FALL)
        while (!g.over) { g.step(dt, -1); g.notes.firstOrNull { it.mark == 0 && it.at <= g.now }?.let { g.hit(it.lane) } }
        assertEquals(100, g.score)
        assertEquals(g.notes.size, g.best)
        val idle = BeatGame(show)
        while (!idle.over) idle.step(dt, -1)
        assertEquals(0, idle.score)
        val late = BeatGame(show)
        while (!late.over) { late.step(dt, -1); late.notes.firstOrNull { it.mark == 0 && late.now - it.at > 120 }?.let { late.hit(it.lane) } }
        assertEquals(50, late.score)
    }

    @Test fun `박자 시계는 띄엄띄엄 오는 노래 자리를 따라간다`() {
        val g = BeatGame(Synth.perform(Synth.LULLABY, 1f, emptyList()))
        var real = 0f
        repeat(900) { real += dt * 1000f; g.step(dt, ((real - 40f) / 50).toInt().coerceAtLeast(0) * 50) }
        assertTrue("${g.now} $real", abs(g.now - real) < 90f)
        g.step(dt, 20_000)
        assertEquals(20_000f, g.now, 1f)
        // A player that stops telling its place does not hold the notes still.
        repeat(120) { g.step(dt, 20_000) }
        assertEquals(20_000f + 120 * dt * 1000f, g.now, 5f)
    }

    @Test fun `참참참은 눈치를 보면 이기고 가만히 있으면 세 번 만에 끝난다`() {
        for (seed in 0 until 30) {
            val g = ChamGame(Random(seed))
            var n = 0
            while (g.round < 25 && n++ < 60_000) {
                if (g.shown < 0f && g.tell != 0f) { val to = if (g.tell > 0) 1 else -1; g.choose(if (g.turn == ChamGame.Turn.POINT) to else -to) }
                g.step(dt)
            }
            assertEquals("seed $seed", ChamGame.HEARTS, g.hearts)
        }
        val idle = ChamGame(Random(1)); var t = 0f
        while (!idle.over) { idle.step(dt); t += dt; assertTrue(t < 20f) }
        assertEquals(3, idle.round); assertEquals(0, idle.score)
    }

    @Test fun `참참참의 힌트는 사람이 보고 누를 만큼 길다`() {
        val g = ChamGame(Random(5))
        while (g.round < 40) {
            val round = g.round; var right = 0f
            while (g.round == round) {
                if (g.shown < 0f && g.tell == g.side.toFloat()) { right += dt; g.choose(if (g.turn == ChamGame.Turn.POINT) g.side else -g.side) }
                g.step(dt)
            }
            assertTrue("round $round $right", right >= 0.33f)
        }
    }

    @Test fun `방석은 언제나 뛰어서 한가운데에 내려앉을 수 있다`() {
        for (seed in 0 until 30) {
            val g = TowerGame(Random(seed)); var n = 0
            val air = flight()
            while (g.layers.size < 45 && n++ < 60_000) {
                val b = g.block
                if (b != null && b.rest <= 0f && (!b.sly || b.teased)) { if ((0.5f - b.x) * b.from <= air * b.speed) g.jump() }
                g.step(dt)
            }
            assertEquals("seed $seed", 45, g.layers.size)
            assertEquals("seed $seed", TowerGame.HEARTS, g.hearts)
            assertTrue("seed $seed ${g.combo}", g.combo >= 40)
        }
        val idle = TowerGame(Random(1)); var t = 0f
        while (!idle.over) { idle.step(dt); t += dt; assertTrue(t < 30f) }
        assertEquals(0, idle.score)
    }

    /** Seconds from the jump until the feet come down to the lid of the next cushion. */
    private fun flight(): Float { val v = TowerGame.JUMP; val a = TowerGame.GRAVITY; return (v + kotlin.math.sqrt(v * v - 2 * a * TowerGame.THICK)) / a }

    @Test fun `하고 싶은 놀이는 날마다 바뀌고 하루에 한 번만 선물을 준다`() {
        val first = com.kokomasoft.mongle.core.Day.of(7L * 3000)
        val week = (0 until Game.entries.size).map { PetEngine.wish(pet.copy(today = first.plusDays(it.toLong()).toString())) }
        assertEquals(Game.entries.toSet(), week.toSet())
        val w = PetEngine.wish(pet); val other = (Game.entries - w).first()
        val a = PetEngine.played(pet, w, 10)
        assertEquals(pet.coins + PetEngine.coinsFor(w, 10) + PetEngine.WISH_GIFT, a.coins)
        assertEquals(a.coins + PetEngine.coinsFor(w, 10), PetEngine.played(a, w, 10).coins)
        assertEquals(pet.coins + PetEngine.coinsFor(other, 10), PetEngine.played(pet, other, 10).coins)
        assertEquals(PetEngine.WISH_GIFT, PetEngine.wishGift(a.copy(today = "2027-01-08"), PetEngine.wish(a.copy(today = "2027-01-08"))))
        assertEquals(a, Json.decodeFromString<PetState>(Json.encodeToString(a)))
    }
}
