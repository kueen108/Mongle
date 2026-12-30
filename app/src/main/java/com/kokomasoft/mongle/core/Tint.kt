package com.kokomasoft.mongle.core

/** 사진에 가장 많은 빛깔. */
enum class Tint {
    DARK, PALE, RED, YELLOW, GREEN, BLUE;

    companion object {
        /** 0..1로 적은 빨강, 초록, 파랑의 평균에서 고른다. */
        fun of(r: Float, g: Float, b: Float): Tint {
            val most = maxOf(r, g, b); val least = minOf(r, g, b)
            if (most < 0.27f) return DARK
            if (most - least < 0.07f) return if (most > 0.5f) PALE else DARK
            val span = most - least
            val hue = when (most) { r -> ((g - b) / span).mod(6f); g -> (b - r) / span + 2f; else -> (r - g) / span + 4f } * 60f
            return when { hue < 32f || hue >= 290f -> RED; hue < 68f -> YELLOW; hue < 165f -> GREEN; else -> BLUE }
        }
    }
}
