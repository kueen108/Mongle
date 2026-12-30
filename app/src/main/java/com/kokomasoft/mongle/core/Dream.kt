package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable

/** 꿈 조각. 무엇이 꿈에 나왔는지에 따라 하늘이 달라진다. */
enum class Vision { FOOD, TRIP, BUDDY, OWNER, FRIEND, SKY }

@Serializable
data class DreamBit(val vision: Vision, val line: String, val food: Food? = null, val place: Place? = null, val buddy: String? = null)

@Serializable
data class Dream(val day: String, val title: String, val bits: List<DreamBit>, val ai: Boolean = false, /** 조각을 모두 모아 끝까지 꾸었다. */ val whole: Boolean = false)

/** 오늘 있었던 일로 꿈을 짓는다. 같은 날에는 같은 꿈을 꾼다. */
object Dreams {
    const val BITS = 5
    const val KEEP = 30
    const val GIFT = 12

    fun of(s: PetState, today: String = s.today): Dream {
        val r = kotlin.random.Random(today.hashCode() * 31L + s.bornAt)
        val out = ArrayList<DreamBit>()
        val food = Food.entries.firstOrNull { f -> s.events.any { f.label in it } } ?: s.favorite
        out += DreamBit(Vision.FOOD, listOf(tr("{0} 산처럼 커졌어. 꼭대기부터 냠.", Korean.i(food.label)), tr("하늘에서 {0} 비가 내려. 입만 벌리면 돼.", food.label))[r.nextInt(2)], food = food)
        s.buddies.lastOrNull { it.out }?.let { out += DreamBit(Vision.BUDDY, listOf(tr("{0} 집채만큼 커졌어. 머리 위에 태워 준대!", Korean.i(it.name)), tr("{0} 손을 잡고 구름을 건너는 중이야.", Korean.i(it.name)))[r.nextInt(2)], buddy = it.name) }
        s.postcards.lastOrNull()?.let { out += DreamBit(Vision.TRIP, tr("여기는 {0}… 그런데 바닥이 폭신폭신해.", it.place.label), place = it.place) }
        s.friends.lastOrNull()?.let { out += DreamBit(Vision.FRIEND, tr("{0} 저 멀리서 손을 흔들어.", Korean.i(it.name))) }
        out += DreamBit(Vision.OWNER, s.ownerName?.let { tr("별을 이으니까 {0} 이름이 떠올랐어.", it) } ?: tr("별을 이으니까 하트가 됐어. 네 거야."))
        val fill = listOf(tr("발밑이 없는데 하나도 안 무서워."), tr("달을 톡 치니까 종소리가 나."), tr("구름을 한 입 먹었어. 하늘 맛이야."), tr("내 꼬리가 혜성이 됐어!")).shuffled(r)
        var i = 0
        while (out.size < BITS) out.add(r.nextInt(out.size), DreamBit(Vision.SKY, fill[i++]))
        // 너를 만나는 장면은 늘 마지막에 온다.
        val owner = out.first { it.vision == Vision.OWNER }
        return Dream(today, tr("{0}의 꿈", s.name), (out - owner).take(BITS - 1) + owner)
    }

    /** AI가 다시 쓴 말을 끼운다. 하늘과 나오는 것은 그대로라 어떤 답이 와도 꿈은 이어진다. */
    fun retold(d: Dream, title: String?, lines: List<String>): Dream =
        if (lines.size != d.bits.size) d else d.copy(title = title ?: d.title, bits = d.bits.mapIndexed { i, b -> b.copy(line = lines[i]) }, ai = true)

    fun tonight(s: PetState) = s.dreams.lastOrNull { it.day == s.today }

    fun keep(s: PetState, d: Dream): PetState = s.copy(dreams = (s.dreams.filter { it.day != d.day } + d).takeLast(KEEP))

    /** 꿈을 끝까지 함께 꾸었다. 하루에 한 번만 코인을 준다. */
    fun finish(s: PetState, d: Dream): PetState {
        if (s.dreams.any { it.day == d.day && it.whole }) return s
        return PetEngine.run { keep(s, d.copy(whole = true)).copy(coins = s.coins + GIFT).log(tr("꿈속에서 너를 만났다")) }
    }
}
