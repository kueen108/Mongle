package com.kokomasoft.mongle.art

/** 눈 모양. */
enum class Eyes { OPEN, HAPPY, CLOSED, SPARKLE, SAD, SQUEEZE, SULK, DIZZY }

/** 입 모양. */
enum class Mouth { OMEGA, SMILE, OPEN, SMALL_O, FROWN, CHEW, PUFF }

/**
 * 한 프레임의 자세. 애니메이션은 이 값들만 바꾸고, 그림은 [drawPet]이 전부 다시 그린다.
 * 단위는 몸 너비가 약 160인 펫 좌표계.
 */
data class PetPose(
    /** 양수면 납작하게 눌리고, 음수면 길쭉하게 늘어난다. */
    val squash: Float = 0f,
    /** 바닥에서 떠오른 높이. */
    val lift: Float = 0f,
    /** 몸 기울기(도). */
    val tilt: Float = 0f,
    /** 시선. -1..1 */
    val lookX: Float = 0f,
    val lookY: Float = 0f,
    /** 0 = 뜬 눈, 1 = 감은 눈. 어지러운 눈에서는 소용돌이가 돈 정도. */
    val blink: Float = 0f,
    val eyes: Eyes = Eyes.OPEN,
    val mouth: Mouth = Mouth.OMEGA,
    /** 입 벌림, 씹기 등에 쓰는 0..1 값. */
    val mouthOpen: Float = 1f,
    /** 팔 올림. 0 = 늘어뜨림, 1 = 만세. */
    val armL: Float = 0f,
    val armR: Float = 0f,
    /** 귀와 꼬리의 흔들림. -1..1 */
    val earSwing: Float = 0f,
    val tailSwing: Float = 0f,
    val blush: Float = 0.6f,
    /** 0 = 깨끗함, 1 = 꼬질꼬질. */
    val dirt: Float = 0f,
    /** Seen from behind: no face, and the tail in front. */
    val turned: Boolean = false,
)
