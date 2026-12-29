package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Form
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PLACE_STORIES
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Place
import com.kokomasoft.mongle.core.Quest
import com.kokomasoft.mongle.core.Souvenir
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.Trait
import com.kokomasoft.mongle.ui.JumpGame
import com.kokomasoft.mongle.ui.MatchGame
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 자라기, 여행, 할 일, 마을, 새 놀이. */
class LifeTest {
    private val min = 60_000L
    private val child = PetEngine.hatch("몽이", Species.CAT, 0, "2026-12-28").copy(stage = Stage.CHILD, bond = 200, coins = 500)
    private fun ok(r: PetEngine.Result) = (r as PetEngine.Result.Ok).state
    private fun why(r: PetEngine.Result) = (r as PetEngine.Result.No).why

    @Test fun `종과 성격마다 어른 모습이 하나씩 있다`() {
        assertEquals(16, Form.entries.size)
        for (s in Species.entries) for (t in Trait.entries) assertNotNull(Form.of(s, t))
    }

    @Test fun `돌본 방식대로 어른이 되고 그 뒤로는 바뀌지 않는다`() {
        val near = child.copy(bond = PetState.ADULT_BOND - 1, traits = mapOf(Trait.FOODIE to 9, Trait.PLAYFUL to 4))
        assertEquals(Form.CAT_FOODIE, near.nextForm)
        val grown = ok(PetEngine.feed(near, Food.ONIGIRI))
        assertEquals(Form.CAT_FOODIE, grown.form)
        assertTrue(Form.CAT_FOODIE in grown.album)
        assertEquals(Form.CAT_FOODIE, PetEngine.settleForm(grown.copy(traits = mapOf(Trait.CHATTY to 99))).form)
    }

    @Test fun `예전 버전에서 저장한 어른도 모습을 얻는다`() {
        val old = """{"name":"모찌","species":"DINO","stage":"ADULT","bornAt":1,"lastTick":2,"bond":600,"coins":77,"traits":{"PLAYFUL":12},"bestScore":21,"owned":["RIBBON"],"settings":{"sound":false}}"""
        val p = PetEngine.settleForm(Json.decodeFromString<PetState>(old))
        assertEquals(Form.DINO_PLAYFUL, p.form)
        assertEquals(21, PetEngine.best(p, Game.CATCH))
        assertEquals(77, p.coins)
        assertFalse(p.settings.sound)
        assertEquals(3, PetEngine.newDay(p, "2026-12-28").quests.size)
    }

    @Test fun `여행을 다녀오면 엽서와 기념품이 생기고 그동안 몸 상태는 그대로다`() {
        val away = ok(PetEngine.depart(child, Place.BERRY, Food.ONIGIRI, 0))
        assertNull(PetEngine.arrive(away, 19 * min))
        val later = PetEngine.tick(away, 20 * min)
        assertEquals(child.fullness, later.fullness)
        val home = PetEngine.arrive(later, 20 * min)!!
        assertNull(home.trip)
        assertEquals(Souvenir.JAM, home.postcards.single().souvenir)
        assertEquals(child.coins + Place.BERRY.coins, home.coins)
        assertTrue(PetEngine.unlocked(home, Place.BLOSSOM) && !PetEngine.unlocked(home, Place.BEACH))
        // 늦게 열어도 돌아온 뒤의 시간만 흐른다.
        val late = PetEngine.tick(away, 20 * min + 60 * min)
        assertEquals(PetEngine.tick(child.copy(lastTick = 20 * min), 80 * min).fullness, late.fullness)
    }

    @Test fun `좋아하는 도시락이나 세 번째 방문이면 귀한 기념품을 찾는다`() {
        fun go(p: PetState, lunch: Food): PetState {
            val t = p.lastTick
            return PetEngine.arrive(PetEngine.tick(ok(PetEngine.depart(p.copy(energy = 90f), Place.BERRY, lunch, t)), t + 20 * min), t + 20 * min)!!
        }
        val one = go(child, Food.FISH)
        assertEquals(setOf(Souvenir.JAM), one.souvenirs)
        assertEquals(setOf(Souvenir.JAM, Souvenir.LADYBUG), go(one, Food.FISH).souvenirs)
        val plain = go(one, Food.ONIGIRI)
        assertNull(plain.postcards.last().souvenir)
        assertEquals(Souvenir.LADYBUG, go(plain, Food.ONIGIRI).postcards.last().souvenir)
        assertTrue(Place.entries.all { p -> Souvenir.entries.count { it.place == p } == 2 && PLACE_STORIES.getValue(p).isNotEmpty() })
    }

    @Test fun `여행 중에는 돌볼 수 없고 부르면 바로 온다`() {
        val away = ok(PetEngine.depart(child, Place.BERRY, Food.ONIGIRI, 0))
        assertEquals(PetEngine.Refusal.AWAY, why(PetEngine.feed(away, Food.ONIGIRI)))
        assertEquals(PetEngine.Refusal.AWAY, why(PetEngine.sleep(away.copy(energy = 10f))))
        assertEquals(PetEngine.Refusal.AWAY, PetEngine.canPlay(away))
        assertEquals(away, PetEngine.stroke(away, 9_000))
        val back = PetEngine.recall(away)
        assertNull(back.trip)
        assertTrue(back.postcards.isEmpty())
        assertEquals(PetEngine.Refusal.YOUNG, why(PetEngine.depart(child.copy(stage = Stage.BABY), Place.BERRY, Food.ONIGIRI, 0)))
        assertEquals(PetEngine.Refusal.YOUNG, why(PetEngine.depart(child, Place.STARS, Food.ONIGIRI, 0)))
    }

    private fun finish(p: PetState): PetEngine.Claim {
        val all = p.copy(questCount = p.quests.associateWith { it.goal })
        var c = PetEngine.claim(all, all.quests[0])!!
        for (q in all.quests.drop(1)) c = PetEngine.claim(c.state, q)!!
        return c
    }

    @Test fun `할 일은 하고 나서 한 번만 받고 도장 일곱 개면 선물이 온다`() {
        assertEquals(listOf(Quest.FEED, Quest.STROKE, Quest.PLAY), child.quests)
        assertNull(PetEngine.claim(child, Quest.FEED))
        val fed = ok(PetEngine.feed(ok(PetEngine.feed(child, Food.ONIGIRI)).copy(fullness = 40f), Food.ONIGIRI))
        val paid = PetEngine.claim(fed, Quest.FEED)!!.state
        assertEquals(fed.coins + PetEngine.QUEST_COINS, paid.coins)
        assertNull(PetEngine.claim(paid, Quest.FEED))

        var p = child
        for (day in 1..7) {
            // 하루씩 건너뛰어도 도장은 남는다.
            p = PetEngine.newDay(p, "2027-01-${10 + day * 2}")
            assertEquals(3, p.quests.distinct().size)
            val c = finish(p)
            assertTrue(c.stamped)
            assertEquals(day == 7, c.gift != null)
            p = c.state
        }
        assertEquals(7, p.stamps)
        assertEquals(1, p.owned.size)
        val everything = PetEngine.newDay(p.copy(stamps = 13, owned = Accessory.entries.toSet()), "2027-02-01")
        assertEquals(150, finish(everything).bonus)
    }

    @Test fun `질문은 하루에 한 번이고 답하면 끝난다`() {
        val asked = PetEngine.ask(child, 5)!!
        assertEquals(asked.question, asked.chat.last().text)
        assertNull(PetEngine.ask(asked, 6))
        assertNull(PetEngine.answered(asked).question)
        assertNotNull(PetEngine.ask(PetEngine.newDay(asked, "2026-12-29"), 7))
    }

    @Test fun `마을에 다녀와도 저마다의 모습과 유대감이 남는다`() {
        assertNull(PetEngine.adopt(child, "콩이", Species.BEAR, 9))
        val adult = PetEngine.settleForm(child.copy(stage = Stage.ADULT, bond = 700, traits = mapOf(Trait.CHATTY to 9), owned = setOf(Accessory.RIBBON), memories = listOf("보호자는 비를 좋아한다")))
        val two = PetEngine.adopt(adult, "콩이", Species.BEAR, 9)!!
        assertEquals("콩이", two.name)
        assertEquals(Stage.BABY, two.stage)
        assertNull(two.form)
        assertEquals(adult.coins, two.coins)
        assertEquals(adult.owned, two.owned)
        assertEquals(adult.memories, two.memories)
        assertEquals("몽이", two.visitor!!.name)
        val gift = PetEngine.greetVisitor(two)
        assertEquals(two.coins + 6, gift.coins)
        assertEquals(gift, PetEngine.greetVisitor(gift))
        val back = PetEngine.swap(two, 0, 10)!!
        assertEquals("몽이", back.name)
        assertEquals(700, back.bond)
        assertEquals(Form.CAT_CHATTY, back.form)
        assertEquals("콩이", back.friends.single().name)
        assertEquals(back, Json.decodeFromString<PetState>(Json.encodeToString(back)))
    }

    @Test fun `구름은 언제나 뛰어서 닿는 높이에 있다`() {
        for (seed in 0 until 30) {
            val g = JumpGame(Random(seed))
            // 규칙대로 오르기만 하면 되는지 보려고 높은 곳까지 자동으로 뛴다.
            var steps = 0
            while (!g.over && steps++ < 12_000) {
                val near = g.clouds.filter { it.gone == 0f }.sortedBy { it.y }
                // 밟고 지나온 비구름은 사라지므로 아직 안 간 위쪽만 본다.
                g.clouds.filter { it.y > g.y + JumpGame.REACH }.sortedBy { it.y }.zipWithNext().forEach { (a, b) -> assertTrue("$seed ${b.y - a.y}", b.y - a.y < JumpGame.REACH) }
                val apex = g.y + if (g.speed > 0) g.speed * g.speed / (2 * JumpGame.GRAVITY) else 0f
                near.lastOrNull { it.y < apex - 0.02f }?.let { g.target = it.x }
                g.step(1 / 60f)
            }
            assertTrue("seed $seed: ${g.score}", g.score > 60)
        }
    }

    @Test fun `짝을 모두 맞추면 더 큰 판이 나오고 시간이 다 되면 끝난다`() {
        val g = MatchGame(Random(1))
        assertNull(g.tap(g.cards[0]))
        var sizes = listOf(g.cards.size)
        repeat(3) {
            while (g.peek > 0f) g.step(0.05f)
            for ((_, pair) in g.cards.groupBy { it.face }) { assertEquals(2, pair.size); pair.forEach { assertNotNull(g.tap(it)) } }
            val now = g.level
            repeat(40) { if (g.level == now) g.step(0.05f) }
            sizes = sizes + g.cards.size
        }
        assertEquals(listOf(8, 12, 16, 20), sizes)
        repeat(3000) { g.step(0.05f) }
        assertTrue(g.over && g.score > 0)
    }
}
