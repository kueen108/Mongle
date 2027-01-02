package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable

/** 어른이 됐을 때의 모습. 종과, 가장 많이 자란 성격으로 정해진다. 운에 맡기지 않는다. */
enum class Form(val species: Species, val trait: Trait, private val ko: String, private val about: String) {
    CAT_CUDDLY(Species.CAT, Trait.CUDDLY, "딸기모찌냥", "품에 안기면 딸기 향이 난다"),
    CAT_PLAYFUL(Species.CAT, Trait.PLAYFUL, "호랑모찌냥", "자기가 진짜 호랑이인 줄 안다"),
    CAT_FOODIE(Species.CAT, Trait.FOODIE, "식빵냥", "노릇하게 구워진 자세가 특기"),
    CAT_CHATTY(Species.CAT, Trait.CHATTY, "별밤냥", "밤마다 별에게 말을 건다"),
    BUNNY_CUDDLY(Species.BUNNY, Trait.CUDDLY, "벚꽃토끼", "수줍으면 꽃잎이 떨어진다"),
    BUNNY_PLAYFUL(Species.BUNNY, Trait.PLAYFUL, "번개토끼", "눈 깜짝할 사이에 방을 돈다"),
    BUNNY_FOODIE(Species.BUNNY, Trait.FOODIE, "당근토끼", "당근을 너무 먹어 물들었다"),
    BUNNY_CHATTY(Species.BUNNY, Trait.CHATTY, "구름토끼", "하늘 소식을 제일 먼저 안다"),
    BEAR_CUDDLY(Species.BEAR, Trait.CUDDLY, "복숭아곰", "꼭 안으면 잠이 솔솔 온다"),
    BEAR_PLAYFUL(Species.BEAR, Trait.PLAYFUL, "꿀벌곰", "벌들과 친구가 되고 말았다"),
    BEAR_FOODIE(Species.BEAR, Trait.FOODIE, "초코곰", "주머니에 늘 초콜릿이 있다"),
    BEAR_CHATTY(Species.BEAR, Trait.CHATTY, "달빛곰", "잠들기 전 이야기꾼"),
    DINO_CUDDLY(Species.DINO, Trait.CUDDLY, "솜사탕룡", "무서운 척을 포기했다"),
    DINO_PLAYFUL(Species.DINO, Trait.PLAYFUL, "불꽃룡", "재채기하면 불똥이 톡 튄다"),
    DINO_FOODIE(Species.DINO, Trait.FOODIE, "수박룡", "여름이 가장 좋다"),
    DINO_CHATTY(Species.DINO, Trait.CHATTY, "하늘룡", "날지는 못해도 꿈은 크다"),
    ;

    val label get() = tr(ko)
    val blurb get() = tr(about)

    companion object {
        fun of(species: Species, trait: Trait) = entries.first { it.species == species && it.trait == trait }
    }
}

/** 다 자라 마을에서 지내는 친구. 언제든 다시 데려올 수 있다. */
@Serializable
data class Friend(
    val name: String,
    val species: Species,
    val stage: Stage,
    val form: Form?,
    val bornAt: Long,
    val bond: Int,
    val traits: Map<Trait, Int>,
    val favorite: Food,
    val favoriteFound: Boolean,
    val worn: Map<Slot, Accessory> = emptyMap(),
    val chat: List<ChatLine> = emptyList(),
    val story: String = "",
    val storyAt: Long = 0,
    val thought: String = "",
    val hello: ChatLine? = null,
    val hugs: Int = 0,
    val filmDay: Int = 0,
)

enum class Game(private val ko: String, private val about: String) {
    SPARK("불꽃 그리기", "같은 색 불씨를 이어 밤하늘을 수놓아요"),
    MERGE("말랑 합치기", "같은 말랑이를 붙여 크게 키워요"),
    SLED("무지개 썰매", "무지개 길을 타고 우주까지 달려요"),
    CATCH("간식 받기", "떨어지는 간식을 30초 동안 받아요"),
    JUMP("구름 타기", "구름을 밟고 끝없이 올라가요"),
    MATCH("짝 맞추기", "같은 그림 두 장을 찾아요"),
    SEEK("숨바꼭질", "삐죽 나온 귀를 보고 찾아요"),
    BEAT("박자 놀이", "노래에 맞춰 북을 두드려요"),
    CHAM("참참참", "어느 쪽을 볼지 눈치로 맞혀요"),
    TOWER("폴짝 탑", "젤리 방석을 밟고 높이 쌓아요"),
    ;

    val label get() = tr(ko)
    val blurb get() = tr(about)
}
