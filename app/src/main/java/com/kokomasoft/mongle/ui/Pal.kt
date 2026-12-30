package com.kokomasoft.mongle.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.core.Buddy
import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

/**
 * 홈 화면까지 펫을 따라 나온 그림 친구. 방에서와 같은 [Sprite]가 [Roam]이 알려 주는 바닥 위에서 움직인다.
 * 바닥이 벽이나 천장으로 바뀌면 바닥을 따라 통째로 돌아간다.
 */
class Pal(buddy: Buddy, private val random: Random) {
    val sprite = Sprite(buddy, random)
    /** 바닥 한가운데의 화면 위치와, 바닥을 따라가는 방향, 바닥에서 멀어지는 방향. */
    private var baseX = 0f; private var baseY = 0f
    private var rightX = 1f; private var rightY = 0f
    private var upX = 0f; private var upY = -1f
    /** 앱에서 막 나왔을 때는 펫이 자리를 잡은 뒤에 뒤따라 떨어진다. */
    var out = false; private set
    var shrink = 1f

    private val middle get() = sprite.up + sprite.height / 2
    val x get() = baseX + (rightX * sprite.x + upX * middle) * SIZE
    val y get() = baseY + (rightY * sprite.x + upY * middle) * SIZE
    /** 가만히 서 있어서 천천히 그려도 된다. */
    val still get() = !out || (sprite.mode == Sprite.Mode.IDLE || sprite.mode == Sprite.Mode.NAP) && sprite.up < 0.5f && sprite.particles.isEmpty()

    fun floor(bx: Float, by: Float, rx: Float, ry: Float, ux: Float, uy: Float, length: Float) {
        if (rx != rightX || ry != rightY) sprite.fall(60f)
        baseX = bx; baseY = by; rightX = rx; rightY = ry; upX = ux; upY = uy
        sprite.edge = (length / 2 / SIZE - sprite.body.halfWidth * sprite.scale).coerceAtLeast(10f)
    }

    fun appear(along: Float) { out = true; sprite.x = along / SIZE; sprite.drop(420f) }

    /** [petX]는 바닥을 따라 잰 펫의 자리, [seat]은 펫 머리 꼭대기의 높이. 펫이 바닥에 서 있지 않으면 null. */
    fun step(dt: Float, petX: Float, petSide: Float, seat: Float?, asleep: Boolean, home: Float?) {
        if (!out) return
        val s = sprite
        s.nap(asleep && s.mode != Sprite.Mode.ON_HEAD)
        if (seat == null || asleep) s.getOff()
        val px = petX / SIZE
        s.move(dt, px, (seat ?: 0f) / SIZE)
        if (asleep) return
        // 펫의 한쪽 옆이 제자리. 벽에 막히면 반대쪽에 선다.
        val gap = petSide / SIZE + s.body.halfWidth * s.scale + 8f
        val way = (s.x - px).sign.let { if (it == 0f) 1f else it }
        val spot = home?.let { it / SIZE } ?: (px + way * gap).let { if (abs(it) > s.edge) px - way * gap else it }
        val far = abs(s.x - spot)
        s.hurry = if (far > 120f || home != null) 2.6f else 1f
        if (s.mode == Sprite.Mode.WALK) { s.go(spot); return }
        if (s.mode != Sprite.Mode.IDLE) return
        if (far > 46f || home != null) { s.go(spot); return }
        if (!s.idle) return
        when (random.nextInt(8)) {
            0 -> s.dance()
            1 -> if (seat != null) s.rideOn() else s.rest(2f)
            2 -> s.cheer()
            else -> { s.look(px, -60f); s.rest(2f + random.nextFloat() * 4f) }
        }
    }

    private fun along(px: Float, py: Float) = ((px - baseX) * rightX + (py - baseY) * rightY) / SIZE
    private fun high(px: Float, py: Float) = ((px - baseX) * upX + (py - baseY) * upY) / SIZE

    fun drag(px: Float, py: Float) { if (sprite.mode == Sprite.Mode.HELD) sprite.drag(along(px, py), sprite.z - high(px, py)) else sprite.grab(along(px, py), sprite.z - high(px, py)) }
    fun release() = sprite.release()
    fun tap() = sprite.poke()

    fun draw(d: DrawScope) = with(d) {
        val angle = Math.toDegrees(kotlin.math.atan2(rightY, rightX).toDouble()).toFloat()
        val o = Offset(baseX + rightX * sprite.x * SIZE, baseY + rightY * sprite.x * SIZE)
        rotate(angle, o) {
            drawBuddy(sprite.body, sprite.pose, o, sprite.scale * SIZE * shrink, shadow = sprite.mode != Sprite.Mode.ON_HEAD)
            withTransform({ translate(o.x, o.y - sprite.up * SIZE); scale(SIZE, SIZE, Offset.Zero) }) { for (p in sprite.particles) drawSpark(p) }
        }
    }

    companion object {
        /** 방에서의 길이 1이 홈 화면에서 몇 dp인지. */
        const val SIZE = 0.66f
        /** 창의 한 변(dp). */
        const val BOX = 92f
    }
}
