package com.kokomasoft.mongle

import com.kokomasoft.mongle.ai.LocalBrain
import com.kokomasoft.mongle.ai.PetReply
import com.kokomasoft.mongle.ai.Shape
import com.kokomasoft.mongle.ai.Thinker
import com.kokomasoft.mongle.ai.Turn
import com.kokomasoft.mongle.core.Bond
import com.kokomasoft.mongle.core.Deed
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetEngine.say
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Plan
import com.kokomasoft.mongle.core.Species
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 지난 대화를 잊지 않고 다음 대화로 잇는지 본다. */
class BondTest {
    private val now = LocalDateTime.of(2026, 12, 28, 21, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val hour = 3_600_000L
    private val pet = PetEngine.hatch("몽이", Species.CAT, now - 30 * PetState.DAY, "2026-12-28")

    /** 물어본 것을 적어 두고 정해 준 답을 돌려준다. */
    private class Pretend(var answer: String) : Thinker() {
        override val modelName = "pretend"
        val asked = mutableListOf<Pair<String, List<Turn>>>()
        override suspend fun ask(system: String, talk: List<Turn>, shape: Shape, partial: (String) -> Unit): JsonObject {
            asked += system to talk
            return Json.parseToJsonElement(answer).jsonObject
        }
        val last get() = asked.last().second
    }

    private fun chatty(n: Int, step: Long = 60_000): PetState {
        var p = pet
        repeat(n) { p = p.say(it % 2 == 1, if (it == 3) "할머니 댁 고구마는 꿀맛이겠다" else if (it == 2) "주말에 할머니 댁에서 고구마 캤어" else "말 $it", now - (n - it) * step) }
        return p
    }

    @Test fun `아직 접지 않은 대화는 하나도 빠뜨리지 않고 보낸다`() {
        val p = chatty(Bond.FOLD_AT - 1)
        assertTrue(Bond.toFold(p).isEmpty())
        assertEquals(p.chat, Bond.recent(p))
    }

    @Test fun `쌓이면 오래된 것부터 접고 접은 뒤에도 원문이 남는다`() {
        val p = chatty(Bond.FOLD_AT)
        val lines = Bond.toFold(p)
        assertEquals("말 0", lines.first().text)
        val q = Bond.folded(p, "고구마를 캔 이야기", lines)
        assertEquals(p.chat, q.chat)
        assertTrue(Bond.toFold(q).isEmpty())
        // 접은 대화와 그대로 보내는 대화 사이에 빈틈이 없다.
        assertEquals(p.chat, (lines + Bond.recent(q)).distinct())
    }

    @Test fun `접힌 대화도 비슷한 이야기가 나오면 떠올린다`() = runBlocking {
        val p = chatty(80).let { Bond.folded(it, "이야기", Bond.toFold(it)) }
        val found = Bond.remindedOf(p, "고구마 구워 먹을까?").map { it.text }.take(2)
        assertEquals(listOf("주말에 할머니 댁에서 고구마 캤어", "할머니 댁 고구마는 꿀맛이겠다"), found)
        assertTrue(Bond.remindedOf(p, "우주선 멋지다").isEmpty())

        val brain = Pretend("""{"mood":"HAPPY","act":"NOD","say":["그 고구마!"]}""")
        brain.reply(p, "고구마 구워 먹을까?", now)
        assertTrue("할머니 댁" in brain.last.last().text)
        assertTrue("우리 이야기: 이야기" in brain.last.last().text)
    }

    @Test fun `새 대화에 시간과 속마음과 지난 대화가 이어진다`() = runBlocking {
        val p = pet.say(false, "면접 준비 때문에 잠을 못 잤어", now - 26 * hour).say(true, "내가 옆에서 지킬게", now - 26 * hour, true)
            .say(true, "그리고 이불도", now - 26 * hour, true).copy(thought = "면접이 걱정된다", plans = listOf(Plan("면접", "2026-12-28")))
        val brain = Pretend("""{"mood":"CURIOUS","act":"NOD","say":["면접 어땠어?"]}""")
        brain.reply(p, "나 왔어", now)
        val talk = brain.last
        assertEquals(listOf(false, true, false), talk.map { it.fromPet })
        assertTrue(talk[0].text, "<when>어제 저녁</when>" in talk[0].text)
        assertEquals("내가 옆에서 지킬게\n그리고 이불도", talk[1].text)
        for (part in listOf("월요일 밤", "면접이 걱정된다", "면접 (바로 오늘)")) assertTrue(part, part in talk[2].text)
        assertTrue(talk[2].text.endsWith("나 왔어"))
    }

    @Test fun `지난 일은 며칠 안에 한 번만 먼저 묻는다`() {
        var p = Bond.promise(pet, Plan("치과", "2026-12-28"))
        assertNull(Bond.overdue(p, LocalDate.of(2026, 12, 28)))
        val due = Bond.overdue(p, LocalDate.of(2026, 12, 29))!!
        assertTrue("치과" in LocalBrain().greet(p.copy(fullness = 80f), 10f, now + 24 * hour).say)
        p = Bond.asked(p, due)
        assertNull(Bond.overdue(p, LocalDate.of(2026, 12, 29)))
        assertNull(Bond.overdue(Bond.promise(pet, Plan("치과", "2026-12-01")), LocalDate.of(2026, 12, 29)))
        assertTrue(Bond.promise(pet, Plan("언젠가", "나중에")).plans.isEmpty())
    }

    @Test fun `위급한 말에는 AI가 빠뜨려도 상담 전화가 나온다`() = runBlocking {
        val r = Pretend("""{"mood":"HAPPY","act":"HOP","say":["놀자!"],"deed":"PLAY"}""").reply(pet, "요즘 죽고 싶어", now)
        assertTrue(r.says.any { "109" in it })
        assertEquals(Deed.NONE, r.deed)
    }

    @Test fun `홈 화면에서 할 말을 따로 받는다`() = runBlocking {
        val w = Pretend("""{"mood":"HAPPY","act":"HOP","say":["왔다!"],"thought":"","inside":["하나","둘"],"outside":["아이콘이 많다"],"fed":["냠"],"played":["헥헥"]}""").wake(pet, 5f, now)
        assertEquals("왔다!", w.hello.say)
        assertEquals(listOf("아이콘이 많다"), w.lines.outside)
        assertEquals(now, w.lines.at)
    }

    @Test fun `AI 없이도 약속을 기억하고 행동한다`() {
        fun ask(s: String): PetReply = runBlocking { LocalBrain().reply(pet, s, now) }
        assertEquals(Plan("면접", "2026-12-29"), ask("내일 면접이 있어").plan)
        assertEquals(Plan("친구 만나기로", "2026-12-30").day, ask("모레 친구 생일 파티 있어!").plan?.day)
        assertNull(ask("내일 시간 있어").plan)
        assertEquals(Deed.GO_OUT, ask("나가 놀자").deed)
        assertEquals(Deed.NONE, ask("밖에 나갔다 왔어").deed)
        assertEquals(Deed.PLAY, ask("심심해 놀자").deed)
    }

    @Test fun `마을에 다녀와도 나눈 이야기가 남는다`() {
        val p = chatty(70).copy(stage = com.kokomasoft.mongle.core.Stage.ADULT, story = "우리 이야기", thought = "졸리다")
        val away = PetEngine.adopt(p, "둘째", Species.BEAR, now)!!
        assertEquals("", away.story)
        val home = PetEngine.swap(away, away.friends.indexOfFirst { it.name == "몽이" }, now)!!
        assertEquals(p.chat, home.chat)
        assertEquals("우리 이야기", home.story)
        assertFalse(home.friends.any { it.name == "몽이" })
    }
}
