package com.kokomasoft.mongle.core

enum class Slot { HAT, NECK, FACE }

enum class Accessory(val slot: Slot, private val ko: String, val price: Int) {
    SPROUT(Slot.HAT, "새싹", 30),
    RIBBON(Slot.HAT, "빨간 리본", 50),
    FLOWER(Slot.HAT, "데이지", 60),
    BERET(Slot.HAT, "화가 베레모", 90),
    STRAWBERRY(Slot.HAT, "딸기 모자", 140),
    CROWN(Slot.HAT, "꼬마 왕관", 220),
    SCARF(Slot.NECK, "폭신 목도리", 80),
    BELL(Slot.NECK, "방울 목걸이", 70),
    GLASSES(Slot.FACE, "동글 안경", 100),
    STRAW(Slot.HAT, "밀짚모자", 75),
    PARTY(Slot.HAT, "생일 고깔", 65),
    FROG(Slot.HAT, "개구리 모자", 160),
    SANTA(Slot.HAT, "산타 모자", 180),
    HEADPHONE(Slot.HAT, "헤드폰", 200),
    BOWTIE(Slot.NECK, "나비넥타이", 90),
    PEARLS(Slot.NECK, "진주 목걸이", 170),
    SUNGLASSES(Slot.FACE, "멋쟁이 선글라스", 130),
    HEARTS(Slot.FACE, "하트 안경", 150),
    NIGHTCAP(Slot.HAT, "잠자리 모자", 0),
    ;

    val label get() = tr(ko)
}

enum class Food(private val ko: String, val price: Int, val fill: Float, val joy: Float) {
    ONIGIRI("주먹밥", 0, 22f, 2f),
    MILK("우유", 4, 14f, 5f),
    CARROT("당근", 5, 18f, 4f),
    FISH("생선구이", 8, 28f, 6f),
    STRAWBERRY("딸기", 8, 12f, 10f),
    COOKIE("쿠키", 10, 12f, 13f),
    HONEY("꿀단지", 12, 20f, 14f),
    CAKE("조각 케이크", 18, 26f, 20f),
    ;

    val label get() = tr(ko)
}

enum class RoomTheme(private val ko: String, val price: Int) {
    PEACH("복숭아 방", 0),
    MINT("민트 숲 방", 150),
    LAVENDER("라벤더 별 방", 250),
    OCEAN("파도 소리 방", 320),
    COCOA("코코아 방", 400),
    ;

    val label get() = tr(ko)
}
