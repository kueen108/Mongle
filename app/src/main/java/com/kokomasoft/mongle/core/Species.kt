package com.kokomasoft.mongle.core

enum class Species(private val ko: String, private val about: String) {
    CAT("모찌냥", "햇볕에 구운 찹쌀떡 같은 고양이"),
    BUNNY("솜토끼", "귀가 말랑하게 접히는 토끼"),
    BEAR("꿀곰", "늘 배가 고픈 꿀빛 아기곰"),
    DINO("민트룡", "씩씩한 척하는 겁쟁이 공룡"),
    ;

    val label get() = tr(ko)
    val blurb get() = tr(about)
}

enum class Stage(private val ko: String) {
    EGG("알"), BABY("아기"), CHILD("어린이"), ADULT("어른");

    val label get() = tr(ko)
}
