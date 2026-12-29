package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Doodle
import com.kokomasoft.mongle.core.DoodleReader
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Pt
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.ui.Roam
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Spot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class RoamTest {
    private class Host : Roam.Host {
        var saved: PetState? = null
        var gone = false
        override fun save(p: PetState) { saved = p }
        override fun sound(s: Sfx, p: PetState) = Unit
        override fun now() = 10_000_000L
        override fun gone() { gone = true }
    }

    private val host = Host()
    private val pet = PetState("몽이", Species.CAT, Stage.CHILD, 0, 10_000_000L, bond = 200, fullness = 50f, coins = 100, today = "d", doodles = setOf(Doodle.LINE))

    private fun out(p: PetState = pet, seed: Int = 1) = Roam(p, host, Random(seed)).apply { world(400f, 860f, 0f, 0f, 400f, 840f); enter(null); run(2f) }
    private fun Roam.run(seconds: Float, each: (Roam) -> Unit = {}) { repeat((seconds * 60).toInt()) { step(1 / 60f); each(this) } }
    private fun Roam.throwTo(dx: Float, dy: Float) { grab(x, y); val x0 = x; val y0 = y; for (i in 1..12) { drag(x0 + dx * i, y0 + dy * i); step(1 / 60f) }; release() }
    private fun Roam.paint(p: List<Pt>) {
        press(); menuSpot(Roam.Item.CRAYON).let { stageDown(it.x, it.y) }
        assertTrue(drawing)
        stageDown(p[0].x, p[0].y); p.forEach { stageMove(it.x, it.y) }; stageUp()
    }
    private fun shape(d: Doodle, cx: Float, cy: Float, size: Float) = DoodleReader.outline(d).let { p -> (if (d == Doodle.LINE) p else p + p.first()).zipWithNext().flatMap { (a, b) -> List(8) { Pt(cx + size * (a.x + (b.x - a.x) * it / 8), cy + size * (a.y + (b.y - a.y) * it / 8)) } } }

    @Test fun `손으로 삐뚤빼뚤 그려도 알아본다`() {
        val r = Random(7)
        for (d in Doodle.entries) {
            var right = 0
            repeat(60) {
                val wide = 0.75f + r.nextFloat() * 0.5f; val lean = (r.nextFloat() - 0.5f) * 0.35f
                val phase = r.nextFloat() * 6f; val shaky = 0.06f
                var p = shape(d, 0f, 0f, 1f)
                if (d != Doodle.LINE) { val s = r.nextInt(p.size); p = p.drop(s) + p.take(s); p = p.dropLast(r.nextInt(p.size / 12 + 1)) }
                if (r.nextBoolean()) p = p.reversed()
                val drawn = p.mapIndexed { i, q ->
                    val x = q.x * wide + shaky * sin(i * 0.21f + phase); val y = q.y + shaky * cos(i * 0.17f + phase)
                    Pt(200 + 60 * (x * cos(lean) - y * sin(lean)), 400 + 60 * (x * sin(lean) + y * cos(lean)))
                }
                if (DoodleReader.read(drawn, 44f) == d) right++
            }
            assertTrue("$d $right/60", right >= 54)
        }
        assertNull(DoodleReader.read(shape(Doodle.CIRCLE, 0f, 0f, 10f), 44f))
        // 한 획으로 그린 오각별
        val star = List(6) { val a = -PI / 2 + 4 * PI * it / 5; Pt((cos(a) * 60).toFloat(), (sin(a) * 60).toFloat()) }.zipWithNext().flatMap { (a, b) -> List(10) { Pt(a.x + (b.x - a.x) * it / 10, a.y + (b.y - a.y) * it / 10) } }
        assertEquals(Doodle.STAR, DoodleReader.read(star, 44f))
    }

    @Test fun `떨어지면 바닥에 서고 화면 밖으로 나가지 않는다`() {
        for (seed in 1..6) {
            val r = out(seed = seed)
            assertEquals(840f, r.footY, 6f)
            r.run(60f) { assertTrue("${it.x} ${it.y}", it.x in 0f..400f && it.y in 0f..842f) }
        }
    }

    @Test fun `세게 던지면 벽에 붙었다가 미끄러져 내려온다`() {
        val r = out()
        r.throwTo(28f, -26f)
        var stuck = false
        r.run(1f) { if (it.mode == Roam.Mode.STUCK) stuck = true }
        assertTrue(stuck)
        r.run(6f)
        assertEquals(840f, r.footY, 60f)
        assertTrue(r.mode == Roam.Mode.STAND || r.mode == Roam.Mode.FREE)
    }

    @Test fun `기울인 쪽이 바닥이 된다`() {
        val r = out()
        r.gravity(1f, 0f); r.run(3f)
        assertTrue(r.footX > 360f)
        r.gravity(0f, -1f); r.run(3f)
        assertTrue(r.footY < 60f)
        r.gravity(0f, 1f); r.run(3f)
        assertTrue(r.footY > 780f)
    }

    @Test fun `키보드가 올라오면 그 위로 올라선다`() {
        val r = out()
        r.world(400f, 860f, 0f, 0f, 400f, 560f)
        r.run(3f)
        assertTrue(r.footY <= 562f)
    }

    @Test fun `그린 선을 끝까지 타고 내려온다`() {
        val r = out()
        r.paint(List(60) { Pt(40f + it * 5f, 200f + it * 4f) })
        assertNotNull(r.line)
        var rode = 0
        r.run(5f) { if (it.mode == Roam.Mode.RIDE) rode++ }
        assertTrue("$rode", rode > 15)
        assertNull(r.line)
        assertEquals(100, r.pet.coins)
    }

    @Test fun `그림마다 제 할 일을 하고 끝나면 손이 빈다`() {
        for (d in Doodle.entries.filter { it != Doodle.LINE }) for (way in listOf(0f to 1f, 1f to 0f, 0f to -1f)) {
            val r = out(seed = 3)
            r.gravity(way.first, way.second); r.run(2f)
            r.paint(shape(d, 200f, 380f, 40f))
            assertEquals(110, r.pet.coins)
            assertTrue(d in r.pet.doodles)
            val modes = HashSet<Roam.Mode>()
            r.run(60f) { modes += it.mode }
            if (d == Doodle.HEART) assertTrue("$way", Roam.Mode.FLOAT in modes)
            if (d == Doodle.SQUARE) assertTrue("$way", Roam.Mode.BOXED in modes)
            assertNull("$d $way", r.toy)
            assertFalse(r.stageTouch)
        }
    }

    @Test fun `그림 속 주먹밥은 배가 부르지 않고 진짜 간식은 부르다`() {
        val r = out(pet.copy(doodles = Doodle.entries.toSet()))
        r.paint(shape(Doodle.TRIANGLE, 200f, 500f, 40f)); r.run(12f)
        assertEquals(50f, r.pet.fullness, 0.01f)
        r.press(); r.menuSpot(Roam.Item.SNACK).let { r.stageDown(it.x, it.y) }; r.run(12f)
        assertTrue(r.pet.fullness > 55f)
        assertEquals(r.pet, host.saved)
    }

    @Test fun `세 번 톡톡 치면 유리창에 뽀뽀하고 돌아온다`() {
        val r = out()
        repeat(3) { r.tap(); r.run(0.15f) }
        assertTrue(r.big?.kiss == true && r.bodyHidden)
        r.run(3f)
        assertNull(r.big)
        assertFalse(r.bodyHidden)
    }

    @Test fun `숨었다가 톡 치면 나오고 문으로 집에 간다`() {
        val r = out()
        r.press(); r.menuSpot(Roam.Item.HIDE).let { r.stageDown(it.x, it.y) }; r.run(2f)
        assertEquals(Roam.Mode.PEEK, r.mode)
        r.tap(); r.run(3f)
        assertTrue(r.x in 20f..380f)
        r.leave(); r.run(4f)
        assertTrue(host.gone)
    }

    @Test fun `앱으로 돌아갈 때는 방 안의 자리로 날아간다`() {
        val r = out()
        var home = false
        r.goInside(Spot(200f, 560f, 1.3f)) { home = true }
        r.run(1f)
        assertTrue(home)
    }

    @Test fun `자는 펫은 돌아다니지 않는다`() {
        val r = out(pet.copy(sleeping = true))
        val at = r.x
        r.run(30f)
        assertEquals(at, r.x, 1f)
        assertTrue(r.pet.sleeping)
    }

    @Test fun `여행 중이거나 잘 때는 나갈 수 없다`() {
        assertEquals(PetEngine.Refusal.ASLEEP, PetEngine.canRoam(pet.copy(sleeping = true)))
        assertNull(PetEngine.canRoam(pet))
        assertTrue(Food.ONIGIRI.price == 0)
    }
}
