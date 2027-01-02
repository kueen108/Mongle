package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.ui.Night
import com.kokomasoft.mongle.ui.Puff
import com.kokomasoft.mongle.ui.Roam
import com.kokomasoft.mongle.ui.Sea
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Synth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** The sea, the balloon and the starry night of the walk menu. */
class ShowTest {
    private val day = PetState.DAY
    private val host = object : Roam.Host {
        override fun save(p: PetState) = Unit
        override fun sound(s: Sfx, p: PetState) = Unit
        override fun now() = day * 11 + 5
        override fun gone() = Unit
    }
    private val pet = PetState("몽이", Species.CAT, Stage.CHILD, 0, day * 11, bond = 200, fullness = 50f, today = "d")

    private fun Roam.run(seconds: Float, each: (Roam) -> Unit = {}) = repeat((seconds * 60).toInt()) { step(1 / 60f); each(this) }
    private fun out(seed: Int = 1, p: PetState = pet, w: Float = 400f, h: Float = 860f) = Roam(p, host, Random(seed)).apply { world(w, h, 0f, 0f, w, h - 20f); enter(null); run(2f) }
    private fun Roam.pick(i: Roam.Item) { press(); menuSpot(i).let { stageDown(it.x, it.y) }; stageUp() }
    private fun Roam.close() { stageDown(closeSpot.x, closeSpot.y); stageUp() }
    private fun Roam.backToNormal() { assertNull(show); assertFalse(stageTouch); assertFalse(bodyHidden); assertTrue("$mode", mode == Roam.Mode.STAND || mode == Roam.Mode.FREE); assertTrue("$x $y", x in 0f..width && y in 0f..height) }

    /** Share of the screen under the level surface, counted point by point. */
    private fun share(r: Roam, s: Sea): Float { var n = 0; for (i in 0 until 80) for (j in 0 until 160) if (((i + 0.5f) / 80 - 0.5f) * r.width * s.gx + ((j + 0.5f) / 160 - 0.5f) * r.height * s.gy > s.level) n++; return n / 12800f }

    @Test fun `menu buttons stay on the screen and do not overlap`() {
        for ((w, h) in listOf(320f to 560f, 400f to 860f, 740f to 830f)) for (to in listOf(0f to 1f, 1f to 0f, -1f to 0f, 0f to -1f)) {
            val r = out(w = w, h = h); r.gravity(to.first, to.second); r.run(3f); r.press()
            val at = Roam.Item.entries.map(r::menuSpot)
            at.forEach { assertTrue("$w $h $to ${it.x} ${it.y}", it.x in 34f..w - 34f && it.y in 34f..h - 34f) }
            for (a in at.indices) for (b in 0 until a) assertTrue(hypot(at[a].x - at[b].x, at[a].y - at[b].y) > 66f)
        }
    }

    @Test fun `water keeps its amount and lies level whichever way the phone turns`() {
        val r = out(); r.pick(Roam.Item.SEA); r.run(4f)
        val s = r.show as Sea
        for ((ax, ay) in listOf(0f to 9.8f, 6f to 7f, 9.8f to 0f, 0f to -9.8f, -7f to 6f)) {
            r.lean(ax, ay); r.run(6f) { assertEquals(0.46f, share(r, s), 0.02f); assertTrue(s.wave.all { it.isFinite() && abs(it) <= 90f }) }
            val g = hypot(ax, ay)
            assertEquals(ax / g, s.gx, 0.06f); assertEquals(ay / g, s.gy, 0.06f)
            assertTrue("floats at $ax $ay: ${s.under(r.x, r.y)}", abs(s.under(r.x, r.y)) < r.half)
            assertTrue(r.x in 0f..400f && r.y in 0f..860f)
        }
    }

    @Test fun `a pet dropped into the sea goes under and comes back up`() {
        val r = out(); r.pick(Roam.Item.SEA); r.run(5f)
        val s = r.show as Sea
        r.stageDown(r.x, r.y); for (i in 1..30) { r.stageMove(200f, 420f - i * 12f); r.step(1 / 60f) }; r.run(0.5f); r.stageUp()
        assertTrue(s.under(r.x, r.y) < -r.half)
        var deepest = -999f; var drops = 0
        r.run(5f) { deepest = maxOf(deepest, s.under(it.x, it.y)); drops = maxOf(drops, s.drops.size) }
        assertTrue("$deepest", deepest > r.half * 0.7f); assertTrue(drops > 5)
        assertTrue(abs(s.under(r.x, r.y)) < r.half)
        r.close(); r.run(4f); r.backToNormal()
    }

    @Test fun `a pet washed to the side drifts back to where a finger can reach it`() {
        val r = out(); r.pick(Roam.Item.SEA); r.run(5f)
        r.lean(0.6f, 0.8f); r.run(3f)
        r.lean(0f, 1f); r.run(5f)
        assertTrue("${r.x}", r.x in r.half + 24f..r.width - r.half - 24f)
    }

    @Test fun `held, the pet fills the screen, and let go it flies and lands`() {
        for (seed in 1..20) {
            val r = out(seed); r.pick(Roam.Item.PUFF); r.run(0.5f)
            val s = r.show as Puff
            r.stageDown(200f, 300f); r.run(3.4f)
            assertTrue("${s.air}", s.air > 0.85f)
            assertTrue(r.side * s.unit / r.scale * 2 > 400f * 0.6f)
            r.stageUp(); assertEquals(Puff.Act.FLY, s.act)
            var far = 0f
            r.run(6f) { far = maxOf(far, hypot(it.x - 200f, it.y - 430f)); assertTrue(it.x in 0f..400f && it.y in 0f..860f) }
            assertTrue("$far", far > 120f); assertEquals(Puff.Act.REST, s.act); assertEquals(r.scale, s.unit, 0.02f)
            r.run(10f); r.backToNormal()
        }
    }

    @Test fun `closing in mid flight still gives back a pet of its own size`() {
        val r = out(); r.pick(Roam.Item.PUFF); r.run(0.5f); r.stageDown(200f, 300f); r.run(4f); r.stageUp(); r.run(0.2f)
        val s = r.show as Puff
        r.close(); r.run(8f); r.backToNormal(); assertEquals(r.scale, s.unit, 0.05f)
    }

    @Test fun `there is one gold star for each day together`() {
        val r = out(); r.pick(Roam.Item.NIGHT)
        val s = r.show as Night
        assertEquals(12, s.ours.size); assertEquals(0f, s.lit, 0f)
        r.run(5f); assertEquals(12f, s.lit, 0f)
        repeat(3) { r.stageDown(60f, 120f); r.stageMove(160f, 160f); r.stageUp(); r.run(0.1f) }
        assertEquals(3, s.meteors.size); assertTrue(s.dust.isNotEmpty())
        r.run(6f); assertEquals(1f, s.joined, 0f)
        r.close(); r.run(2f); r.backToNormal()
        // The same pet sees the same sky again.
        r.run(2f); r.pick(Roam.Item.NIGHT); assertEquals(s.ours.map { it.x }, (r.show as Night).ours.map { it.x })
    }

    @Test fun `left alone, every show gives the screen back`() {
        for (i in listOf(Roam.Item.SEA, Roam.Item.PUFF, Roam.Item.NIGHT)) { val r = out(); r.pick(i); r.run(66f); r.backToNormal() }
    }

    @Test fun `going home, folding and shaking in the middle of a show are safe`() {
        for (i in listOf(Roam.Item.SEA, Roam.Item.PUFF, Roam.Item.NIGHT)) {
            val a = out(); a.pick(i); a.run(1f); a.shaken(); a.run(1f); a.world(740f, 830f, 0f, 0f, 740f, 810f); a.run(3f); a.backToNormal()
            val b = out(); b.pick(i); b.run(1f); b.leave(); b.run(1f); assertNull(b.show)
        }
    }

    @Test fun `a sleeping pet does not start a show`() {
        val r = out(p = pet.copy(sleeping = true)); r.pick(Roam.Item.SEA); assertNull(r.show)
    }

    @Test fun `new sounds are short and not silent`() {
        for (s in listOf(Sfx.SPLASH, Sfx.BLOW, Sfx.WHEEZE, Sfx.TWINKLE)) { val w = Synth.wav(s); assertTrue("$s", w.size in 2_000..130_000 && w.drop(44).any { abs(it.toInt()) > 20 }) }
    }
}
