package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Painter
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.Species
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class PainterTest {
    private fun rgb(r: Int, g: Int, b: Int) = (255 shl 24) or (r shl 16) or (g shl 8) or b
    /** 파란 하늘에 노란 해, 초록 땅. */
    private fun scene(w: Int, h: Int) = IntArray(w * h) {
        val x = it % w; val y = it / w; val d = (x - w / 2) * (x - w / 2) + (y - h / 3) * (y - h / 3)
        if (d < w * w / 30) rgb(250, 210, 40) else if (y > h * 2 / 3) rgb(60, 160, 70) else rgb(90, 160, 235)
    }

    @Test fun `그림에 사진의 색과 선이 담긴다`() {
        val d = Painter.paint(scene(400, 400), 400, 400, "2027-01-01")
        val dabs = d.dabs()
        assertTrue("${dabs.size}획", dabs.size in 100..2_400)
        assertTrue(dabs.all { s -> s.pts.all { it in -40f..1_040f } })
        assertTrue("굵은 것부터 가는 선까지", dabs.first().wide > 80f && dabs.last().wide < 12f)
        fun has(ok: (Int, Int, Int) -> Boolean) = dabs.any { ok(it.color shr 16 and 255, it.color shr 8 and 255, it.color and 255) }
        assertTrue("노란 해", has { r, g, b -> r > 200 && g > 160 && b < 110 })
        assertTrue("파란 하늘", has { r, g, b -> b > 180 && r < 130 })
        assertTrue("초록 땅", has { r, g, b -> g > r + 50 && g > b + 50 })
    }

    @Test fun `같은 사진이면 같은 그림이고 저장본은 작다`() {
        val a = Painter.paint(scene(600, 400), 600, 400, "d"); val b = Painter.paint(scene(600, 400), 600, 400, "d")
        assertEquals(a, b)
        assertTrue(a.art.length < 60_000)
    }

    @Test fun `길쭉하거나 아주 작거나 한 가지 색인 사진도 그린다`() {
        for ((w, h) in listOf(1 to 1, 2 to 900, 900 to 3, 40 to 30, 300 to 900)) {
            val d = Painter.paint(scene(w, h), w, h, "d"); d.dabs()
            assertTrue("$w x $h -> ${d.w} x ${d.h}", d.w in 1..1000 && d.h in 1..1000)
        }
        for (c in listOf(rgb(0, 0, 0), rgb(255, 255, 255), rgb(200, 30, 30))) Painter.paint(IntArray(90_000) { c }, 300, 300, "d").dabs()
    }

    @Test fun `상한 저장본은 읽을 수 있는 데까지만 읽는다`() {
        val d = Painter.paint(scene(200, 200), 200, 200, "d")
        assertTrue(d.copy(art = d.art.take(d.art.length / 2)).dabs().size in 1 until d.dabs().size)
        assertEquals(0, d.copy(art = "???").dabs().size)
    }

    @Test fun `그림은 다섯 장까지만 간직한다`() {
        var s = PetEngine.hatch("몽글", Species.CAT, 1000L, "2027-01-01")
        val d = Painter.paint(scene(60, 60), 60, 60, "d")
        repeat(8) { s = PetEngine.drew(s, d.copy(day = "day$it")) }
        assertEquals(listOf("day3", "day4", "day5", "day6", "day7"), s.drawings.map { it.day })
    }
}
