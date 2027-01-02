package com.kokomasoft.mongle.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** 화면과 무관한 게임 규칙. 모든 함수는 새 상태를 돌려주는 순수 함수다. */
object PetEngine {
    private const val STEP_MIN = 5
    private const val STEP_MS = STEP_MIN * 60_000L

    /** 아무리 오래 비워도 펫이 죽거나 떠나지 않는다. 바닥에서 기다릴 뿐이다. */
    private const val FLOOR = 6f
    private const val MAX_AWAY_MS = 3 * PetState.DAY

    fun hatch(name: String, species: Species, now: Long, today: String): PetState {
        val favorite = when (species) {
            Species.CAT -> Food.FISH
            Species.BUNNY -> Food.CARROT
            Species.BEAR -> Food.HONEY
            Species.DINO -> Food.STRAWBERRY
        }
        return PetState(
            name = name, species = species, bornAt = now, lastTick = now, today = today,
            favorite = favorite, events = listOf(tr("알에서 태어났다")),
        ).let { newDay(it, today) }
    }

    /** 지난번 이후 흐른 시간을 반영한다. 앱이 꺼져 있던 시간도 같은 규칙으로 흐른다. */
    fun tick(s: PetState, now: Long): PetState {
        // 기기 시계를 뒤로 돌린 경우 기준만 다시 맞춘다.
        if (now < s.lastTick) return s.copy(lastTick = now)
        var last = max(s.lastTick, now - MAX_AWAY_MS)
        // 여행 중에는 배고프거나 더러워지지 않는다.
        s.trip?.let { last = max(last, min(now, it.backAt)) }
        var p = s
        while (now - last >= STEP_MS) {
            p = step(p)
            last += STEP_MS
        }
        return if (p === s && last == s.lastTick) s else p.copy(lastTick = last)
    }

    private fun step(s: PetState): PetState {
        val h = STEP_MIN / 60f
        fun drop(v: Float, perHour: Float) = if (v <= FLOOR) v else max(FLOOR, v - perHour * h)
        if (s.sleeping) {
            val energy = min(100f, s.energy + 16f * h)
            return s.copy(
                energy = energy,
                fullness = drop(s.fullness, 3.5f),
                clean = drop(s.clean, 1f),
                sleeping = energy < 100f,
            )
        }
        val clock = s.poopClock + h
        val poop = clock >= 4f && s.poops < 3
        val energy = drop(s.energy, 6f)
        return s.copy(
            fullness = drop(s.fullness, 8f),
            joy = drop(s.joy, if (s.poops > 0) 8f else 5.5f),
            energy = energy,
            clean = drop(s.clean, 4f + s.poops * 3f),
            poops = if (poop) s.poops + 1 else s.poops,
            poopClock = if (poop) 0f else min(clock, 4f),
            // 지치면 스스로 잠든다.
            sleeping = energy <= FLOOR + 2f,
        )
    }

    enum class Refusal { FULL, ASLEEP, TIRED, POOR, CLEAN, RESTED, AWAY, YOUNG }

    sealed interface Result {
        data class Ok(val state: PetState, val favorite: Boolean = false) : Result
        data class No(val why: Refusal) : Result
    }

    fun feed(s: PetState, food: Food): Result {
        busy(s)?.let { return Result.No(it) }
        if (s.fullness >= 96f) return Result.No(Refusal.FULL)
        if (s.coins < food.price) return Result.No(Refusal.POOR)
        val fav = food == s.favorite
        val fed = s.copy(
            coins = s.coins - food.price,
            fullness = up(s.fullness, food.fill),
            joy = up(s.joy, food.joy * if (fav) 2f else 1f),
            favoriteFound = s.favoriteFound || fav,
        )
        return Result.Ok(earn(fed, 6, Trait.FOODIE).did(Quest.FEED).log(tr("{0} 먹었다", Korean.eul(food.label))), fav)
    }

    fun bathe(s: PetState): Result {
        busy(s)?.let { return Result.No(it) }
        if (s.clean >= 97f) return Result.No(Refusal.CLEAN)
        return Result.Ok(earn(s.copy(clean = 100f, joy = up(s.joy, 6f)), 8, null).did(Quest.BATH).log(tr("거품 목욕을 했다")))
    }

    fun cleanPoop(s: PetState): PetState =
        if (s.poops == 0) s else earn(s.copy(poops = s.poops - 1, clean = up(s.clean, 5f), coins = s.coins + 2), 3, null)

    fun sleep(s: PetState): Result {
        if (s.trip != null) return Result.No(Refusal.AWAY)
        if (s.energy >= 92f) return Result.No(Refusal.RESTED)
        return Result.Ok(s.copy(sleeping = true).log(tr("포근하게 잠들었다")))
    }

    /** 덜 잤을 때 깨우면 살짝 삐진다. */
    fun wake(s: PetState): PetState =
        s.copy(sleeping = false, joy = if (s.energy < 60f) max(FLOOR, s.joy - 8f) else s.joy)

    /** 쓰다듬기. 문지르는 동안 계속 불려도 1초에 한 번만 센다. */
    fun stroke(s: PetState, now: Long): PetState {
        if (busy(s) != null || now - s.lastPetAt < 1_000L) return s
        val p = earn(s.copy(joy = up(s.joy, 1.6f), lastPetAt = now), 1, Trait.CUDDLY).did(Quest.STROKE)
        val line = tr("쓰다듬어 줘서 기분이 좋았다")
        return if (line in p.events) p else p.log(line)
    }

    fun canSing(s: PetState): Refusal? = busy(s)

    /** 노래를 새로 배웠다. 하루에 한 번은 더 친해진다. */
    fun learned(s: PetState, song: Song): PetState {
        val first = s.song?.day != song.day
        return earn(s.copy(joy = up(s.joy, 10f), song = song), if (first) 6 else 1, Trait.CUDDLY).log(tr("보호자가 흥얼거린 노래를 배워서 불렀다"))
    }

    /** 그림을 다 그려 벽에 걸었다. 하루에 한 번은 더 친해진다. */
    fun drew(s: PetState, d: Drawing): PetState {
        val first = s.drawings.none { it.day == d.day }
        return earn(s.copy(joy = up(s.joy, 10f), drawings = (s.drawings + d).takeLast(Painter.KEEP)), if (first) 6 else 1, Trait.CUDDLY).log(tr("보호자가 보여 준 사진을 크레용으로 그려서 벽에 걸었다"))
    }

    /** Held in the owner's hand. The first hug of the day brings them closer. */
    fun hugged(s: PetState, today: String): PetState {
        val first = s.hugDay != today
        val p = earn(s.copy(joy = up(s.joy, 8f), hugs = s.hugs + 1, hugDay = today), if (first) 6 else 1, Trait.CUDDLY)
        return if (first) p.log(tr("보호자가 꼭 안아 줬다")) else p
    }

    /** Fell asleep in the owner's hand. Unlike [sleep] it does not matter how tired the pet was. */
    fun dozed(s: PetState): PetState = if (busy(s) != null) s else s.copy(sleeping = true, energy = min(s.energy, 94f)).log(tr("보호자의 손안에서 잠들었다"))

    fun canPlay(s: PetState): Refusal? = when {
        busy(s) != null -> busy(s)
        s.energy < 14f -> Refusal.TIRED
        else -> null
    }

    /** 한 판의 코인 보상. 결과 화면과 실제 지급이 같은 값을 쓴다. */
    fun coinsFor(game: Game, score: Int): Int = when (game) {
        Game.SPARK -> min(60, 5 + score / 6)
        Game.MERGE -> min(60, 5 + score / 60)
        Game.SLED -> min(60, 5 + score / 8)
        Game.CATCH -> 5 + score / 2
        Game.JUMP -> min(60, 5 + score / 8)
        Game.MATCH -> min(60, 5 + score / 2)
        Game.SEEK -> min(60, 5 + score / 8)
        Game.BEAT -> 5 + score / 4
        Game.CHAM -> min(60, 5 + score / 2)
        Game.TOWER -> min(60, 5 + score / 2)
    }

    const val WISH_GIFT = 15

    /** The one game the pet longs for today. Every game comes around before any of them repeats. */
    fun wish(s: PetState): Game {
        val day = Day.parse(s.today)?.epoch ?: 0L
        val turn = day.floorDiv(Game.entries.size.toLong())
        return Game.entries.shuffled(Random(turn * 31 + s.bornAt))[day.mod(Game.entries.size)]
    }

    /** Extra coins for playing [game] now. Skipping the wish costs nothing. */
    fun wishGift(s: PetState, game: Game): Int = if (game == wish(s) && s.wishDay != s.today) WISH_GIFT else 0

    fun best(s: PetState, game: Game): Int = max(s.bests[game] ?: 0, if (game == Game.CATCH) s.bestScore else 0)

    fun played(s: PetState, game: Game, score: Int): PetState = earn(
        s.copy(
            coins = s.coins + coinsFor(game, score) + wishGift(s, game),
            wishDay = if (game == wish(s)) s.today else s.wishDay,
            joy = up(s.joy, 14f + min(score, 30) * 0.4f),
            energy = max(FLOOR, s.energy - 9f),
            fullness = max(FLOOR, s.fullness - 4f),
            bests = s.bests + (game to max(best(s, game), score)),
        ),
        10, Trait.PLAYFUL, 4,
    ).did(Quest.PLAY).log(tr("{0} 놀이에서 {1}점을 냈다", game.label, score))

    /** 홈 화면으로 나갈 수 있는지. */
    fun canRoam(s: PetState): Refusal? = busy(s)

    const val DOODLE_GIFT = 10

    /** 크레용 그림으로 놀았다. 처음 알아낸 그림이면 코인을 준다. */
    fun doodled(s: PetState, d: Doodle): PetState {
        val new = d !in s.doodles
        val p = earn(s.copy(doodles = s.doodles + d, coins = s.coins + if (new) DOODLE_GIFT else 0, joy = up(s.joy, 4f)), 2, Trait.PLAYFUL)
        val line = tr("크레용으로 그린 {0} 놀았다", Korean.ro(d.becomes))
        return if (line in p.events) p else p.log(line)
    }

    fun chatted(s: PetState): PetState = earn(s.copy(joy = up(s.joy, 3f)), 3, Trait.CHATTY).did(Quest.CHAT)

    fun buy(s: PetState, a: Accessory): PetState? =
        if (a in s.owned || s.coins < a.price) null
        else s.copy(coins = s.coins - a.price, owned = s.owned + a, worn = s.worn + (a.slot to a)).log(tr("{0} 선물받았다", Korean.eul(a.label)))

    fun toggle(s: PetState, a: Accessory): PetState = when {
        a !in s.owned -> s
        s.worn[a.slot] == a -> s.copy(worn = s.worn - a.slot)
        else -> s.copy(worn = s.worn + (a.slot to a))
    }

    fun pickRoom(s: PetState, r: RoomTheme): PetState? = when {
        r in s.rooms -> s.copy(room = r)
        s.coins < r.price -> null
        else -> s.copy(coins = s.coins - r.price, rooms = s.rooms + r, room = r).log(tr("방을 {0} 꾸몄다", Korean.ro(r.label)))
    }

    /** 기억은 같은 내용을 두 번 넣지 않고 최근 120개만 남긴다. */
    fun remember(s: PetState, fact: String): PetState {
        val f = fact.trim().take(80)
        if (f.isEmpty() || f in s.memories) return s
        return s.copy(memories = (s.memories + f).takeLast(120))
    }

    /** 사실이 달라졌을 때 옛 기억을 지운다. */
    fun forget(s: PetState, fact: String): PetState = s.copy(memories = s.memories - fact.trim())

    fun PetState.say(fromPet: Boolean, text: String, now: Long, ai: Boolean = false): PetState =
        (chat + ChatLine(fromPet, text, now, ai)).let { copy(chat = it.takeLast(Bond.KEEP), hello = hello ?: Films.firstWords(it)) }

    fun PetState.log(event: String): PetState = copy(events = (events + event).takeLast(24))

    /** 어른이 되는 순간 모습이 정해지고 그 뒤로는 바뀌지 않는다. 예전 버전에서 이미 어른이던 펫도 여기서 정해진다. */
    fun settleForm(s: PetState): PetState {
        if (s.stage != Stage.ADULT || s.form != null) return s
        val f = s.nextForm
        return s.copy(form = f, album = s.album + f)
    }

    private fun busy(s: PetState): Refusal? = when {
        s.trip != null -> Refusal.AWAY
        s.sleeping -> Refusal.ASLEEP
        else -> null
    }

    // --- 오늘의 할 일

    /** 날이 바뀌면 할 일 셋을 새로 고른다. 첫날은 기본 돌봄을 익히는 일로 정해져 있다. */
    fun newDay(s: PetState, today: String): PetState {
        val random = Random(today.hashCode() * 31L + s.bornAt)
        val pick = if (s.stamps == 0 && s.quests.isEmpty()) listOf(Quest.FEED, Quest.STROKE, Quest.PLAY)
        else Quest.entries.filter { it != Quest.TRAVEL || s.stage != Stage.BABY }.shuffled(random).take(3).sorted()
        return s.copy(today = today, quests = pick, questCount = emptyMap(), questClaimed = emptySet())
    }

    private fun PetState.did(q: Quest): PetState =
        if (q !in quests) this else copy(questCount = questCount + (q to min(q.goal, (questCount[q] ?: 0) + 1)))

    fun ready(s: PetState, q: Quest) = q in s.quests && q !in s.questClaimed && (s.questCount[q] ?: 0) >= q.goal

    class Claim(val state: PetState, val stamped: Boolean, val gift: Accessory? = null, val bonus: Int = 0)

    /** 할 일 보상을 받는다. 셋을 다 받으면 도장 하나, 도장 일곱 개마다 선물. 하루 쉬어도 도장은 그대로다. */
    fun claim(s: PetState, q: Quest): Claim? {
        if (!ready(s, q)) return null
        var p = s.copy(coins = s.coins + QUEST_COINS, questClaimed = s.questClaimed + q)
        if (!p.questClaimed.containsAll(p.quests) || p.stampDay == p.today) return Claim(p, false)
        p = p.copy(stamps = p.stamps + 1, stampDay = p.today)
        if (p.stamps % STAMPS_PER_GIFT != 0) return Claim(p, true)
        val gift = Accessory.entries.filter { it.price > 0 && it !in p.owned }.minByOrNull { it.price }
            ?: return Claim(p.copy(coins = p.coins + 150), true, bonus = 150)
        return Claim(p.copy(owned = p.owned + gift).log(tr("도장을 모아 {0} 받았다", Korean.eul(gift.label))), true, gift)
    }

    // --- 오늘의 질문

    /** 하루에 한 번, 펫이 물어볼 질문을 정한다. 이미 물어봤으면 null. */
    fun ask(s: PetState, now: Long): PetState? {
        if (s.askedDay == s.today) return null
        val q = DAILY_QUESTIONS[(s.today.hashCode() + s.bornAt.toInt()).mod(DAILY_QUESTIONS.size)]
        return s.copy(askedDay = s.today, question = tr(q)).say(true, tr(q), now)
    }

    fun answered(s: PetState): PetState = if (s.question == null) s else s.copy(question = null, coins = s.coins + 5).did(Quest.ANSWER)

    // --- 여행

    fun unlocked(s: PetState, place: Place) = s.postcards.size >= place.need

    fun depart(s: PetState, place: Place, lunch: Food, now: Long): Result {
        busy(s)?.let { return Result.No(it) }
        if (s.stage == Stage.BABY || !unlocked(s, place)) return Result.No(Refusal.YOUNG)
        if (s.energy < 25f) return Result.No(Refusal.TIRED)
        if (s.coins < lunch.price) return Result.No(Refusal.POOR)
        return Result.Ok(
            s.copy(coins = s.coins - lunch.price, trip = Trip(place, now, now + place.minutes * 60_000L, lunch))
                .did(Quest.TRAVEL).log(tr("{0} 여행을 떠났다", Korean.ro(place.label))),
        )
    }

    /** 도착했으면 엽서와 기념품을 푼다. 아직이면 null. */
    fun arrive(s: PetState, now: Long): PetState? {
        val t = s.trip ?: return null
        if (now < t.backAt) return null
        val before = s.postcards.filter { it.place == t.place }
        val (common, rare) = Souvenir.entries.filter { it.place == t.place }
        val found = when {
            common !in s.souvenirs -> common
            rare !in s.souvenirs && (t.lunch == s.favorite || before.size >= 2) -> rare
            else -> null
        }
        val stories = PLACE_STORIES.getValue(t.place)
        val card = Postcard(t.place, t.backAt, tr(stories[before.size % stories.size]), s.name, s.species, s.stage, s.form, s.worn, found)
        val home = s.copy(
            trip = null, postcards = (s.postcards + card).takeLast(200), souvenirs = s.souvenirs + setOfNotNull(found),
            coins = s.coins + t.place.coins, joy = up(s.joy, 25f), energy = max(FLOOR, s.energy - 12f), fullness = max(FLOOR, s.fullness - 15f),
        )
        return earn(home, 14, null).log(tr("{0}에 다녀왔다", t.place.label))
    }

    /** 여행을 그만두고 바로 돌아온다. 엽서는 없다. */
    fun recall(s: PetState): PetState = s.copy(trip = null)

    // --- 마을 친구

    /** 놀러 온 친구에게 인사. 하루 한 번 작은 선물을 준다. */
    fun greetVisitor(s: PetState): PetState =
        if (s.visitor == null || s.visitDay == s.today) s
        else s.copy(visitDay = s.today, coins = s.coins + 6, joy = up(s.joy, 8f)).log(tr("{0} 놀러 왔다", Korean.i(s.visitor!!.name)))

    /** 어른이 된 펫은 마을로 보내고 새 알을 맞는다. 코인, 물건, 추억은 그대로 이어진다. */
    fun adopt(s: PetState, name: String, species: Species, now: Long): PetState? {
        if (s.stage != Stage.ADULT || s.trip != null) return null
        val egg = hatch(name, species, now, s.today)
        return s.settle(egg.toFriend(), egg, s.friends + s.toFriend(), now).copy(events = listOf(tr("알에서 태어났다")))
    }

    /** 마을 친구를 집으로 데려오고, 지금 펫은 마을로 간다. */
    fun swap(s: PetState, index: Int, now: Long): PetState? {
        val f = s.friends.getOrNull(index) ?: return null
        if (s.trip != null) return null
        return s.settle(f, PetState(f.name, f.species, bornAt = f.bornAt, lastTick = now), s.friends.toMutableList().also { it[index] = s.toFriend() }, now)
            .log(tr("{0} 집에 돌아왔다", Korean.i(f.name)))
    }

    private fun PetState.settle(f: Friend, fresh: PetState, friends: List<Friend>, now: Long) = copy(
        name = f.name, species = f.species, stage = f.stage, form = f.form, bornAt = f.bornAt, bond = f.bond, traits = f.traits,
        favorite = f.favorite, favoriteFound = f.favoriteFound, worn = f.worn, chat = f.chat, story = f.story, storyAt = f.storyAt, thought = f.thought, hello = f.hello, hugs = f.hugs, hugDay = "", filmDay = f.filmDay, lines = Lines(), aside = "",
        fullness = fresh.fullness, joy = fresh.joy, energy = fresh.energy, clean = fresh.clean,
        sleeping = false, poops = 0, poopClock = 0f, lastTick = now, friends = friends,
    )

    private fun PetState.toFriend() = Friend(name, species, stage, form, bornAt, bond, traits, favorite, favoriteFound, worn, chat, story, storyAt, thought, hello, hugs, filmDay)

    const val QUEST_COINS = 15
    const val STAMPS_PER_GIFT = 7

    private fun up(v: Float, by: Float) = min(100f, v + by)

    private fun earn(s: PetState, bond: Int, trait: Trait?, weight: Int = 1): PetState {
        val b = s.bond + bond
        val stage = when {
            b >= PetState.ADULT_BOND -> Stage.ADULT
            b >= PetState.CHILD_BOND -> Stage.CHILD
            else -> Stage.BABY
        }
        val grown = maxOf(stage, s.stage)
        val traits = if (trait == null) s.traits else s.traits + (trait to (s.traits[trait] ?: 0) + weight)
        val next = settleForm(s.copy(bond = b, stage = grown, traits = traits))
        return if (grown != s.stage) next.log(tr("{0} 자랐다", Korean.ro(next.form?.label ?: grown.label))) else next
    }
}
