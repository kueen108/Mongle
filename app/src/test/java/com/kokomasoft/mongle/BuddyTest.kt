package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Buddy
import com.kokomasoft.mongle.core.Doodle
import com.kokomasoft.mongle.core.DoodleReader
import com.kokomasoft.mongle.core.Dreams
import com.kokomasoft.mongle.core.Ink
import com.kokomasoft.mongle.core.Nature
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Place
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Sketchbook
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.Tint
import com.kokomasoft.mongle.core.Vision
import com.kokomasoft.mongle.ui.Depth
import com.kokomasoft.mongle.ui.DreamFlight
import com.kokomasoft.mongle.ui.PetAnimator
import com.kokomasoft.mongle.ui.Playroom
import com.kokomasoft.mongle.ui.Roam
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Sprite
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** 그림에서 살아난 친구, 꿈, 접히고 기울어지는 방. */
class BuddyTest {
    private val pet = PetState("몽이", Species.CAT, Stage.CHILD, 0, 10_000_000L, bond = 200, fullness = 50f, coins = 100, today = "2026-12-31")
    private fun drawn(d: Doodle, x: Int = 500, y: Int = 500, size: Int = 300, width: Int = 34) =
        Ink(0xFF45302E.toInt(), width, DoodleReader.outline(d).let { if (d == Doodle.LINE) it else it + it.first() }.flatMap { listOf((x + it.x * size).toInt(), (y + it.y * size).toInt()) })
    private fun buddy(n: Int, out: Boolean = true, d: Doodle = Doodle.CIRCLE) = listOf(drawn(d)).let { Buddy("친구$n", it, Body.of(it).nature, n.toLong(), out) }

    @Test fun `무엇을 그려도 얼굴이 몸 안에 있다`() {
        val r = Random(3)
        val all = Doodle.entries.map { listOf(drawn(it)) } + List(40) {
            // 아무렇게나 그은 낙서
            List(1 + r.nextInt(6)) { Ink(0xFF45302E.toInt(), listOf(20, 34, 64)[r.nextInt(3)], List(2 * (2 + r.nextInt(12))) { 20 + r.nextInt(960) }) }
        } + listOf(listOf(Ink(0, 20, listOf(100, 500, 900, 500))), listOf(Ink(0, 20, listOf(500, 100, 500, 900))))
        for (ink in all) {
            val b = Body.of(Sketchbook.tidy(ink))
            assertTrue("${b.height} ${b.halfWidth}", b.height in 2f..125f && b.halfWidth in 1f..70f)
            for (e in listOf(b.eyes.first, b.eyes.second)) assertTrue("$e", abs(e.x) <= b.halfWidth + 6f && -e.y in -6f..b.height + 6f)
            assertTrue(b.eyeSize > 0f && b.outline.all { it.x.isFinite() && it.y.isFinite() })
        }
    }

    @Test fun `너무 작은 그림은 살아나지 않고 긴 낙서는 가벼워진다`() {
        assertFalse(Sketchbook.enough(listOf(Ink(0, 34, listOf(500, 500)))))
        assertFalse(Sketchbook.enough(listOf(drawn(Doodle.CIRCLE, size = 30))))
        assertTrue(Sketchbook.enough(listOf(drawn(Doodle.CIRCLE))))
        val r = Random(1)
        val mess = List(200) { Ink(0, 34, List(600) { 20 + r.nextInt(960) }) }
        val tidy = Sketchbook.tidy(mess)
        assertTrue("${tidy.sumOf { it.at.size }}", tidy.sumOf { it.at.size } < 2400)
    }

    @Test fun `방에는 셋까지 나오고 나머지는 스케치북에서 쉰다`() {
        var s = pet
        for (i in 1..5) s = Sketchbook.add(s, buddy(i))
        assertEquals(listOf(3L, 4L, 5L), s.buddies.filter { it.out }.map { it.bornAt })
        s = Sketchbook.call(s, s.buddies.first { it.bornAt == 1L }, true)
        assertEquals(setOf(4L, 5L, 1L), s.buddies.filter { it.out }.map { it.bornAt }.toSet())
        s = Sketchbook.call(s, s.buddies.first { it.bornAt == 4L }, false)
        assertEquals(2, s.buddies.count { it.out })
        assertEquals(5, s.buddies.size)
        // 저장했다가 읽어도 그대로고, 예전 저장본에는 없어도 된다.
        assertEquals(s, Json.decodeFromString<PetState>(Json.encodeToString(s)))
    }

    @Test fun `친구들은 던져도 방 안에 남고 자면 함께 잔다`() {
        val room = Playroom(Random(2)); val anim = PetAnimator(Random(2))
        room.settle(listOf(buddy(1), buddy(2, d = Doodle.STAR), buddy(3, d = Doodle.LINE)))
        fun run(seconds: Float, asleep: Boolean = false) = repeat((seconds * 60).toInt()) {
            anim.step(1 / 60f); room.step(1 / 60f, anim, 130f, asleep, false)
            for (s in room.sprites) assertTrue("${s.x} ${s.up}", s.x.isFinite() && s.up.isFinite() && (s.mode == Sprite.Mode.HELD || abs(s.x) <= Sprite.EDGE + 1f && s.up in -1f..1500f))
        }
        run(40f)
        for (s in room.sprites) {
            s.grab(s.x, s.z - 60f)
            for (i in 1..10) { s.drag(s.x + 40f, s.z - 60f - i * 30f); run(1 / 60f) }
            s.release(); run(6f); s.poke(); run(4f)
        }
        run(8f, asleep = true)
        assertTrue(room.sprites.all { it.mode == Sprite.Mode.NAP })
        run(1f)
        assertTrue(room.sprites.none { it.mode == Sprite.Mode.NAP })
        // 스케치북으로 돌아간 친구는 방에서 사라진다.
        room.settle(listOf(buddy(1)))
        assertEquals(1, room.sprites.size)
    }

    @Test fun `접으면 끼이고 펴면 풀린다`() {
        val d = Depth()
        fun run(seconds: Float) = repeat((seconds * 60).toInt()) { d.step(1 / 60f) }
        run(1f); assertEquals(0f, d.pinch, 0.01f)
        d.fold(90f); run(1.5f); assertEquals(1f, d.pinch, 0.05f)
        d.fold(180f); run(1.5f); assertEquals(0f, d.pinch, 0.05f)
        // 완전히 닫힌 바깥 화면에서는 끼이지 않는다.
        d.fold(0f); run(1f); assertEquals(0f, d.pinch, 0.05f)
        d.squeeze(1f); run(1.5f); assertEquals(1f, d.pinch, 0.05f); d.squeeze(0f)
        // 어떤 자세로 들든 처음에는 가운데고, 기울이면 밀렸다가 천천히 돌아온다.
        d.gravity(3f, 8f); run(0.5f); assertEquals(0f, d.x, 0.01f)
        d.gravity(6f, 8f); run(0.5f); assertTrue("${d.x}", d.x > 0.6f)
        repeat(600) { d.gravity(6f, 8f); d.step(1 / 60f) }; assertEquals(0f, d.x, 0.05f)
    }

    @Test fun `꿈은 늘 다섯 조각이고 보호자를 만나며 끝난다`() {
        val busy = pet.copy(ownerName = "하루", buddies = listOf(buddy(1)), postcards = listOf(Postcard(Place.entries[0], 0, "안녕", "몽이", Species.CAT, Stage.CHILD, null)))
        for (s in listOf(pet, busy)) for (day in 1..20) {
            val d = Dreams.of(s, "2026-12-$day")
            assertEquals(Dreams.BITS, d.bits.size)
            assertEquals(Vision.OWNER, d.bits.last().vision)
            assertEquals(d, Dreams.of(s, "2026-12-$day"))
        }
        assertTrue(Dreams.of(busy).bits.map { it.vision }.containsAll(listOf(Vision.BUDDY, Vision.TRIP)))
        val d = Dreams.of(pet)
        val once = Dreams.finish(pet, d)
        assertEquals(pet.coins + Dreams.GIFT, once.coins)
        assertEquals(once, Dreams.finish(once, d))
        // 줄 수가 다른 답은 버린다.
        assertEquals(d, Dreams.retold(d, "제목", listOf("하나")))
        assertEquals("다", Dreams.retold(d, "제목", listOf("가", "나", "라", "마", "다")).bits.last().line)
    }

    @Test fun `꿈은 가만히 둬도 끝난다`() {
        val f = DreamFlight(Dreams.of(pet), 860f)
        var t = 0f
        while (!f.done && t < 90f) { f.step(1 / 60f); t += 1 / 60f }
        assertTrue("$t", f.done)
        assertTrue("$t", t < 75f)
    }

    @Test fun `사진의 빛깔을 가린다`() {
        assertEquals(Tint.DARK, Tint.of(0.05f, 0.06f, 0.1f))
        assertEquals(Tint.PALE, Tint.of(0.9f, 0.9f, 0.92f))
        assertEquals(Tint.RED, Tint.of(0.8f, 0.3f, 0.3f))
        assertEquals(Tint.YELLOW, Tint.of(0.9f, 0.75f, 0.3f))
        assertEquals(Tint.GREEN, Tint.of(0.4f, 0.7f, 0.35f))
        assertEquals(Tint.BLUE, Tint.of(0.4f, 0.6f, 0.9f))
    }

    // ---- 홈 화면 ----

    private val host = object : Roam.Host {
        var gone = false
        override fun save(p: PetState) = Unit
        override fun sound(s: Sfx, p: PetState) = Unit
        override fun now() = 10_000_000L
        override fun gone() { gone = true }
    }

    private fun Roam.run(seconds: Float, each: () -> Unit = {}) = repeat((seconds * 60).toInt()) { step(1 / 60f); each() }

    @Test fun `부른 친구만 마실에 따라가고 펫 곁을 지킨다`() {
        assertNull(Roam(pet, host).pal)
        assertNull(Roam(pet.copy(buddies = listOf(buddy(1, out = false))), host).pal)
        for (seed in 1..5) {
            val r = Roam(pet.copy(buddies = listOf(buddy(1), buddy(2, d = Doodle.STAR))), host, Random(seed)).apply { world(400f, 860f, 0f, 0f, 400f, 840f); enter(null) }
            val p = r.pal!!
            assertEquals(2L, p.sprite.buddy.bornAt)
            r.run(6f); assertTrue(p.out)
            var near = 0; var all = 0
            r.run(60f) { all++; if (hypot(p.x - r.x, p.y - r.y) < 200f) near++; assertTrue("${p.x} ${p.y}", p.x in -5f..405f && p.y in -200f..845f) }
            assertTrue("$near/$all", near > all * 0.7)
            // 던지고, 기울이고, 접어도 화면 안에 남는다.
            r.palDrag(p.x, p.y); repeat(10) { r.palDrag(p.x + 30f, p.y - 30f); r.step(1 / 60f) }; r.palRelease()
            r.run(4f)
            r.gravity(1f, 0f); r.run(4f); assertTrue("${p.x}", p.x > 330f && p.y in 0f..840f)
            r.world(800f, 700f, 0f, 0f, 800f, 680f); r.gravity(0f, 1f); r.run(5f)
            assertTrue("${p.x} ${p.y}", p.x in 0f..800f && p.y in 500f..680f)
            r.leave(); r.run(12f); assertTrue(host.gone)
        }
    }

    @Test fun `처음 나오면 꾹 누르는 법을 알려 주고 메뉴를 열면 다시 보이지 않는다`() {
        fun out(p: PetState) = Roam(p, host, Random(1)).apply { world(400f, 860f, 0f, 0f, 400f, 840f); enter(com.kokomasoft.mongle.ui.Spot(200f, 600f, 1.3f)) }
        fun Roam.shows(seconds: Float): Boolean { var seen = false; run(seconds) { seen = seen || guide }; return seen }
        val first = out(pet)
        assertTrue(first.shows(8f)); assertTrue(first.guide)
        // 안내는 아래 앱의 터치를 막지 않고, 보여 주는 동안 펫은 제자리에 있다.
        assertFalse(first.stageTouch); assertTrue(first.stageShown)
        val at = first.x; first.run(3f); assertEquals(at, first.x, 1f)
        first.press(); assertTrue(first.menu); assertFalse(first.guide)
        first.tap(); assertFalse(first.shows(20f))
        assertFalse(out(first.pet).shows(12f))
        // 눌러 보지 않으면 시간이 지나 사라지고, 다음 마실에서 한 번만 더 알려 준다.
        val missed = out(pet); missed.run(25f); assertFalse(missed.guide)
        val again = out(missed.pet); assertTrue(again.shows(8f)); again.run(20f)
        assertFalse(out(again.pet).shows(12f))
        // 이미 크레용을 써 본 보호자에게는 보이지 않는다.
        assertFalse(out(pet.copy(doodles = setOf(Doodle.CIRCLE))).shows(12f))
    }

    @Test fun `모든 움직임이 나온다`() = assertEquals(Nature.entries.size, Nature.entries.map { it.label }.toSet().size)
}
