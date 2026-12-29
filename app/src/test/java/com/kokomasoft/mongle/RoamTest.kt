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

    /** 한 번 던져서 끝날 때까지 지켜본다: 벌어진 일, 튕긴 횟수, 벽에 붙은 횟수, 구른 시간. */
    private class Show(val fling: Roam.Fling, val caroms: Int, val sticks: Int, val rolled: Boolean, val perched: Boolean)

    private fun Roam.watch(dx: Float, dy: Float, w: Float = 400f, h: Float = 860f): Show {
        throwTo(dx, dy)
        val f = fling!!
        var caroms = 0; var sticks = 0; var rolled = false; var perched = false
        var left = bounces; var before = mode
        run(9f) {
            assertTrue("$f ${it.x},${it.y}", it.x in 0f..w && it.y in 0f..h)
            if (f == Roam.Fling.BILLIARD || f == Roam.Fling.BANK) { if (it.bounces < left) caroms++ ; left = it.bounces }
            if (it.mode == Roam.Mode.STUCK && before != Roam.Mode.STUCK) sticks++
            if (it.mode == Roam.Mode.ROLL) rolled = true
            if (it.mode == Roam.Mode.PERCH) perched = true
            assertTrue("$f: 한 번 던져 두 번 붙음", sticks <= 1)
            before = it.mode
        }
        assertNull("$f", fling)
        assertTrue("$f $mode", mode == Roam.Mode.STAND || mode == Roam.Mode.FREE)
        return Show(f, caroms, sticks, rolled, perched)
    }

    @Test fun `던질 때마다 다른 일이 벌어지고 늘 화면 안에서 끝난다`() {
        val shows = (1..12).flatMap { seed ->
            val r = out(seed = seed)
            listOf(28f to -26f, -30f to -10f, 6f to -34f, -26f to -20f, 30f to 4f).map { (dx, dy) -> r.watch(dx, dy) }.also { all ->
                all.zipWithNext { a, b -> assertTrue(a.fling != b.fling) }
            }
        }.groupBy { it.fling }
        assertEquals(Roam.Fling.entries.toSet(), shows.keys)
        shows.getValue(Roam.Fling.STICK).let { all -> assertTrue(all.all { it.sticks <= 1 } && all.count { it.sticks == 1 } > all.size / 2) }
        shows.getValue(Roam.Fling.BILLIARD).forEach { assertTrue("${it.caroms}", it.caroms >= 5 && it.sticks == 0) }
        shows.getValue(Roam.Fling.BANK).forEach { assertTrue("${it.caroms}", it.caroms >= 2 && it.sticks == 1) }
        shows.getValue(Roam.Fling.KICK).forEach { assertTrue("벽에 붙지 않고 딛고 뛴다", it.perched && it.sticks == 0) }
        shows.getValue(Roam.Fling.ROLL).forEach { assertTrue(it.rolled && it.sticks == 0) }
    }

    @Test fun `기울인 채 던지거나 던진 사이에 접어도 화면 안에 남는다`() {
        for (seed in 1..10) for (way in listOf(1f to 0f, 0f to -1f, -1f to 0f)) {
            val r = out(seed = seed)
            r.gravity(way.first, way.second); r.run(2f)
            r.watch(-way.first * 30f + way.second * 12f, -way.second * 30f + way.first * 12f)
            r.gravity(0f, 1f); r.unfold(true); r.run(2f)
            r.throwTo(28f, -20f); r.run(0.1f * seed)
            r.unfold(false)
            r.run(9f) { assertTrue(it.x in 0f..400f && it.y in 0f..860f) }
            assertNull(r.fling)
        }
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

    /** 오른쪽 벽 앞에 데려다 놓는다. */
    private fun Roam.walkRight() { grab(x, y); drag(680f, 700f); run(1f); release(); run(1f); assertTrue("$x", x > 600f) }

    /** 접은 화면(400x860)과 펼친 화면(740x830)을 오간다. */
    private fun Roam.unfold(open: Boolean) = if (open) world(740f, 830f, 0f, 0f, 740f, 810f) else world(400f, 860f, 0f, 0f, 400f, 840f)

    @Test fun `접고 펼쳐도 화면 안에 남는다`() {
        val r = out()
        repeat(4) { i ->
            val wide = i % 2 == 0
            r.unfold(wide); r.run(2f)
            val w = if (wide) 740f else 400f
            assertTrue("${r.x}", r.x in 20f..w - 20f)
            assertEquals(if (wide) 810f else 840f, r.footY, 4f)
            if (wide) { r.throwTo(30f, -6f); r.run(9f); r.walkRight(); assertTrue(r.x > 400f) }
        }
    }

    @Test fun `가장자리에 숨은 채 접으면 새 가장자리로 옮겨 숨는다`() {
        val r = out()
        r.unfold(true); r.run(1f)
        r.throwTo(30f, -6f); r.run(9f); r.walkRight()
        r.press(); r.menuSpot(Roam.Item.HIDE).let { r.stageDown(it.x, it.y) }; r.run(2f)
        assertEquals(Roam.Mode.PEEK, r.mode)
        assertTrue(r.x > 740f)
        r.unfold(false); r.run(1f)
        assertTrue("${r.x}", r.x in 400f..400f + r.half)
        r.tap(); r.run(2f)
        assertTrue("${r.x}", r.x in 20f..380f)
    }

    @Test fun `집으로 가는 길에 접어도 집에 도착한다`() {
        for (after in listOf(0.3f, 0.9f, 1.4f)) {
            val r = out()
            r.unfold(true); r.throwTo(30f, -6f); r.run(9f); r.walkRight()
            r.leave(); r.run(after)
            r.unfold(false)
            // 이미 들어간 뒤라면 문은 옛 자리에서 곧 닫힌다.
            if (r.shrink > 0f) assertTrue("$after ${r.door!!.x}", r.door!!.x in 0f..400f)
            r.run(5f)
            assertTrue(host.gone); host.gone = false
        }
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
