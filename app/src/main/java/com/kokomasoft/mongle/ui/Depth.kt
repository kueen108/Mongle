package com.kokomasoft.mongle.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.exp

/**
 * 폰의 자세가 방에 미치는 일. 기울이면 창밖과 벽과 가구가 서로 다르게 밀려 깊이가 생기고,
 * 접으면 양옆 가구가 다가와 펫이 그 사이에 끼인다.
 */
class Depth {
    /** -1..1. 방을 왼쪽(-)이나 오른쪽(+)에서 들여다보는 정도. */
    var x by mutableFloatStateOf(0f); private set
    var y by mutableFloatStateOf(0f); private set
    /** 0 = 펼침, 1 = 꽉 끼임. 용수철이라 살짝 넘칠 수 있다. */
    var pinch by mutableFloatStateOf(0f); private set
    private var pinchV = 0f

    private var aimX = 0f; private var aimY = 0f
    private var restX = 0f; private var restY = 0f
    private var fresh = true
    private var hinge = 0f
    private var fingers = 0f

    /** 중력의 방향(m/s²). 들고 있는 자세를 천천히 가운데로 삼아 어떤 자세에서도 움직임만 보인다. */
    fun gravity(gx: Float, gy: Float) {
        if (fresh) { restX = gx; restY = gy; fresh = false }
        restX += (gx - restX) * 0.012f; restY += (gy - restY) * 0.012f
        aimX = ((gx - restX) / 3.2f).coerceIn(-1f, 1f)
        aimY = -((gy - restY) / 3.2f).coerceIn(-1f, 1f)
    }

    /**
     * 접힌 각도. 180이 활짝 펼친 것. 앱에 0, 90, 180만 알려 주는 폰이 많아서 값은 목표로만 쓰고 움직임은 용수철에 맡긴다.
     * 0은 완전히 닫혀 바깥 화면으로 넘어간 뒤이므로 끼이지 않는다.
     */
    fun fold(degrees: Float) { hinge = if (degrees < 30f) 0f else ((178f - degrees) / 88f).coerceIn(0f, 1f) }

    /** 두 손가락으로 방을 오므린 정도. */
    fun squeeze(amount: Float) { fingers = amount.coerceIn(0f, 1f) }

    fun rest() { aimX = 0f; aimY = 0f; fresh = true; fingers = 0f; hinge = 0f }

    val wanted get() = maxOf(hinge, fingers)

    fun step(dt: Float) {
        val e = 1f - exp(-7f * dt)
        val nx = x + (aimX - x) * e; val ny = y + (aimY - y) * e
        // 눈에 띄지 않는 떨림으로는 다시 그리지 않는다.
        if (abs(nx - x) > 0.0008f) x = nx
        if (abs(ny - y) > 0.0008f) y = ny
        pinchV += (130f * (wanted - pinch) - 13f * pinchV) * dt
        val n = pinch + pinchV * dt
        if (abs(n - pinch) > 0.0004f) pinch = n
    }
}
