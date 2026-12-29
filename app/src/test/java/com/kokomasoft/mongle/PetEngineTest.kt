package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PetEngineTest {
    private val hour = 3_600_000L
    private val new = PetEngine.hatch("몽이", Species.CAT, 0, "2026-12-28")
    private fun ok(r: PetEngine.Result) = (r as PetEngine.Result.Ok).state
    private fun why(r: PetEngine.Result) = (r as PetEngine.Result.No).why

    @Test fun `시간이 지나면 배고파지고 여러 번 나눠 불러도 결과가 같다`() {
        val once = PetEngine.tick(new, 5 * hour)
        var many = new
        for (t in 0..5 * hour step 60_000L) many = PetEngine.tick(many, t)
        assertTrue(once.fullness < new.fullness)
        assertEquals(once, many)
    }

    @Test fun `한 달을 비워도 살아서 기다린다`() {
        val p = PetEngine.tick(new, 30 * 24 * hour)
        listOf(p.fullness, p.joy, p.energy, p.clean).forEach { assertTrue("$it", it in 0.5f..100f) }
        assertTrue(p.poops <= 3)
        assertTrue(30 * 24 * hour - p.lastTick < 5 * 60_000L)
    }

    @Test fun `시계를 뒤로 돌려도 멈추지 않는다`() {
        val p = PetEngine.tick(new.copy(lastTick = 10 * hour), 2 * hour)
        assertEquals(2 * hour, p.lastTick)
        assertEquals(new.fullness, p.fullness)
    }

    @Test fun `자면 기운이 차고 스스로 깬다`() {
        val p = PetEngine.tick(ok(PetEngine.sleep(new.copy(energy = 20f))), 6 * hour)
        assertFalse(p.sleeping)
        assertTrue(p.energy > 85f)
    }

    @Test fun `밥은 코인을 쓰고 좋아하는 음식을 알아낸다`() {
        val r = PetEngine.feed(new, Food.FISH) as PetEngine.Result.Ok
        assertTrue(r.favorite && r.state.favoriteFound)
        assertEquals(new.coins - Food.FISH.price, r.state.coins)
        assertEquals(PetEngine.Refusal.FULL, why(PetEngine.feed(new.copy(fullness = 98f), Food.MILK)))
        assertEquals(PetEngine.Refusal.POOR, why(PetEngine.feed(new.copy(coins = 0), Food.CAKE)))
        ok(PetEngine.feed(new.copy(coins = 0), Food.ONIGIRI))
    }

    @Test fun `유대감이 쌓이면 자라고 다시 어려지지 않는다`() {
        val child = ok(PetEngine.feed(new.copy(bond = PetState.CHILD_BOND - 1), Food.ONIGIRI))
        assertEquals(Stage.CHILD, child.stage)
        assertEquals(Stage.ADULT, PetEngine.played(child.copy(bond = PetState.ADULT_BOND - 1), Game.CATCH, 3).stage)
        assertEquals(Stage.ADULT, PetEngine.played(child.copy(bond = 0, stage = Stage.ADULT), Game.CATCH, 3).stage)
    }

    @Test fun `쓰다듬기는 1초에 한 번만 센다`() {
        val a = PetEngine.stroke(new, 5_000)
        assertEquals(new.bond + 1, a.bond)
        assertEquals(a, PetEngine.stroke(a, 5_500))
    }

    @Test fun `같은 자리 꾸미기는 하나만 걸친다`() {
        val rich = new.copy(coins = 500)
        val p = PetEngine.buy(PetEngine.buy(rich, Accessory.RIBBON)!!, Accessory.CROWN)!!
        assertEquals(Accessory.CROWN, p.worn[Slot.HAT])
        assertEquals(500 - 50 - 220, p.coins)
        assertNull(PetEngine.buy(p, Accessory.CROWN))
        assertNull(PetEngine.toggle(p, Accessory.CROWN).worn[Slot.HAT])
    }

    @Test fun `저장했다 불러와도 그대로다`() {
        val p = PetEngine.remember(PetEngine.played(PetEngine.buy(new, Accessory.SPROUT)!!, Game.CATCH, 12), "보호자는 비를 좋아한다")
        assertEquals(p, Json.decodeFromString<PetState>(Json.encodeToString(p)))
    }

    @Test fun `조사`() {
        assertEquals("몽글아", Korean.call("몽글"))
        assertEquals("모찌야", Korean.call("모찌"))
        assertEquals("어른으로", Korean.ro("어른"))
        assertEquals("별로", Korean.ro("별"))
        assertEquals("딸기를", Korean.eul("딸기"))
    }
}
