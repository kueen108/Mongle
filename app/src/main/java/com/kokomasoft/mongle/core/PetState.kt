package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable

/** 돌보는 방식에 따라 자라나는 성격. */
enum class Trait(private val ko: String, val tone: String) {
    CUDDLY("응석쟁이", "애교가 많고 자꾸 붙어 있고 싶어 한다"),
    PLAYFUL("장난꾸러기", "에너지가 넘치고 모든 걸 놀이로 바꾼다"),
    FOODIE("먹보", "이야기가 자꾸 먹을 것으로 흘러간다"),
    CHATTY("수다쟁이", "궁금한 게 많고 질문을 자주 한다"),
    ;

    val label get() = tr(ko)
}

enum class Mood { CALM, HAPPY, EXCITED, SHY, CURIOUS, SLEEPY, SAD, SULKY }

enum class Act { NONE, HOP, WIGGLE, WAVE, NOD }

@Serializable
data class ChatLine(
    val fromPet: Boolean,
    val text: String,
    val at: Long,
    /** 연결한 AI가 한 말이면 true, 정해진 말이면 false. 예전 버전에서 남긴 말은 알 수 없어 null. */
    val ai: Boolean? = null,
)

@Serializable
data class DiaryPage(val day: String, val text: String, val mood: Mood)

/** 대화를 맡길 AI. */
enum class Mind { CLAUDE, CHATGPT }

@Serializable
data class Settings(
    val sound: Boolean = true,
    val haptic: Boolean = true,
    val music: Boolean = true,
    val notify: Boolean = false,
    val model: String = "claude-opus-5-6",
    /** 둘 다 연결했을 때 고른 쪽. */
    val mind: Mind? = null,
    /** null이면 계정에서 쓸 수 있는 첫 모델. */
    val gptModel: String? = null,
    /** 홈 화면에 나가 있을 때 폰을 기울인 쪽으로 떨어진다. */
    val tilt: Boolean = true,
    /** 보호자가 말을 걸지 않아도 펫이 먼저 할 말을 AI로 떠올려도 되는지. 연결할 때 직접 고르게 한다. */
    val auto: Boolean = false,
    /** ChatGPT 플랜을 쓴다는 안내를 보았는지. */
    val gptSeen: Boolean = false,
    /** 홈 화면에서 펫을 꾹 누르면 메뉴가 열린다는 안내를 보인 횟수. 한 번이라도 메뉴를 열면 [KNOWN]이 되어 다시 보이지 않는다. */
    val menuTaught: Int = 0,
) {
    companion object { const val KNOWN = 9 }
}

@Serializable
data class PetState(
    val name: String,
    val species: Species,
    val stage: Stage = Stage.BABY,
    val bornAt: Long,
    val lastTick: Long,
    val fullness: Float = 60f,
    val joy: Float = 70f,
    val energy: Float = 85f,
    val clean: Float = 90f,
    val bond: Int = 0,
    val coins: Int = 40,
    val sleeping: Boolean = false,
    val poops: Int = 0,
    val poopClock: Float = 0f,
    val favorite: Food = Food.STRAWBERRY,
    val favoriteFound: Boolean = false,
    val traits: Map<Trait, Int> = emptyMap(),
    val owned: Set<Accessory> = emptySet(),
    val worn: Map<Slot, Accessory> = emptyMap(),
    val rooms: Set<RoomTheme> = setOf(RoomTheme.PEACH),
    val room: RoomTheme = RoomTheme.PEACH,
    val ownerName: String? = null,
    val memories: List<String> = emptyList(),
    val chat: List<ChatLine> = emptyList(),
    val diary: List<DiaryPage> = emptyList(),
    val today: String = "",
    val events: List<String> = emptyList(),
    val lastPetAt: Long = 0,
    val bestScore: Int = 0,
    val settings: Settings = Settings(),
    val form: Form? = null,
    val album: Set<Form> = emptySet(),
    val friends: List<Friend> = emptyList(),
    val visitDay: String = "",
    val trip: Trip? = null,
    val postcards: List<Postcard> = emptyList(),
    val souvenirs: Set<Souvenir> = emptySet(),
    val bests: Map<Game, Int> = emptyMap(),
    val quests: List<Quest> = emptyList(),
    val questCount: Map<Quest, Int> = emptyMap(),
    val questClaimed: Set<Quest> = emptySet(),
    val stamps: Int = 0,
    val stampDay: String = "",
    val askedDay: String = "",
    /** 물어봤지만 아직 답을 못 들은 질문. */
    val question: String? = null,
    /** 크레용으로 그려서 진짜가 된 적 있는 그림. */
    val doodles: Set<Doodle> = emptySet(),
    /** 오래된 대화를 접어 둔 "우리 이야기". [storyAt]까지의 대화가 들어 있다. */
    val story: String = "",
    val storyAt: Long = 0,
    /** 말로 하지 않은 마음. 다음 대화까지 이어진다. */
    val thought: String = "",
    val plans: List<Plan> = emptyList(),
    val lines: Lines = Lines(),
    /** 대화창 밖에서 마지막으로 한 혼잣말. 보호자가 거기에 대꾸할 수 있다. */
    val aside: String = "",
    /** 스케치북에 그려서 살아난 친구들. */
    val buddies: List<Buddy> = emptyList(),
    val dreams: List<Dream> = emptyList(),
    /** 보호자에게 마지막으로 배운 노래. */
    val song: Song? = null,
    /** 펫이 보호자의 사진을 보고 그린 그림. 마지막 것이 방에 걸려 있다. */
    val drawings: List<Drawing> = emptyList(),
    /** The owner's very first words. Kept apart so that they outlive the trimmed talk. */
    val hello: ChatLine? = null,
    /** How many times the pet was held, and the last day it was. */
    val hugs: Int = 0,
    val hugDay: String = "",
    /** Letters the owner wrote to their future self. */
    val letters: List<Letter> = emptyList(),
    /** How old the pet was, in days, when the film was last watched. */
    val filmDay: Int = 0,
    /** The last day the owner played the game the pet was longing for. */
    val wishDay: String = "",
    /** 마지막으로 말한 언어. 바뀌면 예전 언어로 떠올려 둔 말을 버린다. */
    val tongue: String = "ko",
) {
    val trait: Trait? get() = traits.maxByOrNull { it.value }?.takeIf { it.value >= 3 }?.key

    /** 이대로 자라면 될 어른 모습. */
    val nextForm: Form get() = form ?: Form.of(species, trait ?: traits.maxByOrNull { it.value }?.key ?: Trait.CUDDLY)

    /** 오늘 놀러 온 마을 친구. 날마다 바뀐다. */
    val visitor: Friend? get() = if (friends.isEmpty() || trip != null) null else friends[today.hashCode().mod(friends.size)]

    /** 돌봄이 가장 급한 순서로 본 지금 기분. */
    val mood: Mood
        get() = when {
            sleeping || energy < 18f -> Mood.SLEEPY
            fullness < 20f || clean < 18f -> Mood.SAD
            joy < 25f -> Mood.SULKY
            joy > 80f && fullness > 45f -> Mood.HAPPY
            else -> Mood.CALM
        }

    /** 다음 단계까지의 진행도 0..1. 어른이면 1. */
    val growth: Float
        get() = when (stage) {
            Stage.EGG -> 0f
            Stage.BABY -> bond / CHILD_BOND.toFloat()
            Stage.CHILD -> (bond - CHILD_BOND) / (ADULT_BOND - CHILD_BOND).toFloat()
            Stage.ADULT -> 1f
        }.coerceIn(0f, 1f)

    fun ageDays(now: Long): Int = ((now - bornAt) / DAY).toInt() + 1

    companion object {
        const val DAY = 86_400_000L
        const val CHILD_BOND = 120
        const val ADULT_BOND = 480
    }
}
