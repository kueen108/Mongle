package com.kokomasoft.mongle.core

/** 받침에 따라 조사를 고른다. */
object Korean {
    fun hasBatchim(word: String): Boolean {
        val c = word.lastOrNull() ?: return false
        return c in '가'..'힣' && (c - '가') % 28 != 0
    }

    private fun hasRieul(word: String): Boolean {
        val c = word.lastOrNull() ?: return false
        return c in '가'..'힣' && (c - '가') % 28 == 8
    }

    fun eul(w: String) = w + if (hasBatchim(w)) "을" else "를"
    fun i(w: String) = w + if (hasBatchim(w)) "이" else "가"
    fun eun(w: String) = w + if (hasBatchim(w)) "은" else "는"
    fun ro(w: String) = w + if (hasBatchim(w) && !hasRieul(w)) "으로" else "로"

    /** 부르는 말. 몽글 -> 몽글아, 모찌 -> 모찌야 */
    fun call(w: String) = w + if (hasBatchim(w)) "아" else "야"
}
