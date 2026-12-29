package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable

/** 여행지. 엽서를 [need]장 모으면 열린다. 가까운 곳은 금방, 먼 곳은 자는 동안 다녀온다. */
enum class Place(private val ko: String, val minutes: Int, val need: Int, val coins: Int, private val about: String) {
    BERRY("딸기밭", 20, 0, 8, "달콤한 냄새를 따라 산책"),
    BLOSSOM("벚꽃 숲", 60, 1, 14, "꽃비가 내리는 오솔길"),
    BEACH("조개 바다", 120, 3, 22, "발바닥이 간질간질한 모래"),
    SNOW("눈사람 마을", 240, 5, 34, "하얀 숨이 나오는 곳"),
    SPRING("구름 온천", 360, 8, 44, "김이 모락모락, 잠이 솔솔"),
    STARS("별똥별 언덕", 480, 12, 56, "소원을 세 번 빌 수 있는 밤"),
    ;

    val label get() = tr(ko)
    val blurb get() = tr(about)
}

/** 기념품. 처음 가면 첫 번째를, 좋아하는 도시락을 싸 주거나 세 번째 가면 두 번째를 가져온다. */
enum class Souvenir(val place: Place, private val ko: String, private val memo: String) {
    JAM(Place.BERRY, "딸기잼", "뚜껑이 잘 안 열린다"),
    LADYBUG(Place.BERRY, "무당벌레 브로치", "진짜인 줄 알고 인사했다"),
    PETAL(Place.BLOSSOM, "꽃잎 유리병", "흔들면 봄 냄새가 난다"),
    DANGO(Place.BLOSSOM, "꽃 경단", "하나는 오는 길에 먹었다"),
    SHELL(Place.BEACH, "조개껍데기", "귀에 대면 파도가 산다"),
    BOTTLE(Place.BEACH, "편지 든 유리병", "답장을 쓰는 중이다"),
    SNOWGLOBE(Place.SNOW, "스노볼", "안에 눈사람이 산다"),
    MITTEN(Place.SNOW, "벙어리장갑 한 짝", "나머지 한 짝은 눈사람에게"),
    DUCK(Place.SPRING, "오리 인형", "물에 뜨는 재주가 있다"),
    EGG(Place.SPRING, "온천 달걀", "아까워서 못 먹겠다"),
    STARJAR(Place.STARS, "별사탕 병", "밤에 살짝 빛난다"),
    COMET(Place.STARS, "별똥별 조각", "소원을 하나 남겨 뒀다"),
    ;

    val label get() = tr(ko)
    val note get() = tr(memo)
}

@Serializable
data class Trip(val place: Place, val leftAt: Long, val backAt: Long, val lunch: Food)

/** 여행에서 보내온 엽서. 그때의 모습을 함께 남긴다. */
@Serializable
data class Postcard(
    val place: Place,
    val at: Long,
    val text: String,
    val name: String,
    val species: Species,
    val stage: Stage,
    val form: Form? = null,
    val worn: Map<Slot, Accessory> = emptyMap(),
    val souvenir: Souvenir? = null,
)

internal val PLACE_STORIES: Map<Place, List<String>> = mapOf(
    Place.BERRY to listOf(
        "딸기 하나에 씨가 몇 개인지 세다가 열까지 세고 다 먹어 버렸어.",
        "허수아비가 손을 흔들어 줬어. 바람이었을지도 몰라.",
        "제일 빨간 딸기는 네 거야. 근데 오는 길에… 미안.",
        "볼에 딸기물이 들었어. 원래 이런 색인 척할 거야.",
    ),
    Place.BLOSSOM to listOf(
        "꽃잎이 코에 앉았는데 재채기할까 봐 숨을 참았어.",
        "나무 밑에서 낮잠을 잤더니 꽃 이불이 생겼어.",
        "꽃잎을 백 장 잡으면 소원이 이뤄진대. 세 장 잡았어.",
        "다람쥐랑 도시락을 바꿔 먹었어. 도토리는 딱딱해.",
    ),
    Place.BEACH to listOf(
        "파도랑 술래잡기했어. 발이 젖었으니까 내가 진 거야.",
        "모래로 너를 만들었는데 조금 납작해. 그래도 닮았어.",
        "게가 옆으로 걸어서 나도 옆으로 걸어 봤어. 어렵더라.",
        "바다 끝에 뭐가 있는지 물어봤는데 갈매기가 모른대.",
    ),
    Place.SNOW to listOf(
        "눈사람한테 목도리를 빌려줬더니 안 녹겠다고 약속했어.",
        "눈밭에 굴렀더니 내가 제일 큰 눈덩이가 됐어.",
        "혀를 내밀고 눈송이를 먹었어. 아무 맛도 안 나는데 맛있어.",
        "발자국이 나만 따라와서 조금 무서웠어. 내 거였어.",
    ),
    Place.SPRING to listOf(
        "온천에 들어갔더니 몸이 더 말랑해졌어. 만져 볼래?",
        "수건을 머리에 얹는 게 규칙이래. 나 세 장 얹었어.",
        "원숭이 아저씨가 귤을 줬어. 물에 띄워 놓고 먹는 거래.",
        "김 때문에 앞이 안 보여서 바위한테 인사했어.",
    ),
    Place.STARS to listOf(
        "별똥별이 떨어질 때 네 이름을 세 번 말했어. 빨랐지?",
        "별이 너무 많아서 하나쯤 가져와도 모를 것 같았어.",
        "언덕에 누우면 하늘로 떨어질 것 같아서 풀을 꼭 잡았어.",
        "제일 밝은 별한테 우리 집 위치를 알려 줬어.",
    ),
)
