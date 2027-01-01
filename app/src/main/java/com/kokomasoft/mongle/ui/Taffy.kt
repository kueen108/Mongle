package com.kokomasoft.mongle.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.port.drawMesh
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.tanh

/**
 * 찹쌀떡처럼 늘어나는 몸. 볼이나 귀를 잡은 자리마다 용수철이 하나씩 있어서, 놓으면 지나쳤다가 출렁이며 돌아온다.
 * 길이는 펫 좌표이고 원점은 발밑 가운데다.
 */
class Taffy {
    /** 잡은 자리 하나. ([ax], [ay])를 잡아 ([dx], [dy])만큼 끌어냈다. */
    class Grip(val ax: Float, val ay: Float) {
        var dx = 0f; var dy = 0f
        var vx = 0f; var vy = 0f
        var toX = 0f; var toY = 0f
        var held = true
        val length get() = hypot(dx, dy)
    }

    val grips = ArrayList<Grip>()
    val active get() = grips.isNotEmpty()
    val held get() = grips.any { it.held }
    /** 지금 가장 많이 늘어난 정도. 1이면 끝까지. */
    val reach get() = (grips.filter { it.held }.maxOfOrNull { it.length } ?: 0f) / MOST

    fun grab(x: Float, y: Float): Grip {
        // 출렁이던 자리를 다시 잡으면 그 자리는 새 손가락이 이어받는다.
        grips.removeAll { !it.held && hypot(it.ax - x, it.ay - y) < 40f }
        return Grip(x, y).also { grips += it }
    }

    /** 잡은 자리에서 ([x], [y])만큼 끌었다. 멀리 끌수록 뻑뻑해진다. 손에서 빠져나갈 만큼 당겼으면 true. */
    fun pull(g: Grip, x: Float, y: Float): Boolean {
        val far = hypot(x, y)
        if (far < 0.01f) { g.toX = 0f; g.toY = 0f; return false }
        val k = MOST * tanh(far / MOST * 0.92f) / far
        g.toX = x * k; g.toY = y * k
        return far > SLIP
    }

    fun letGo(g: Grip) { g.held = false }
    fun letGo() = grips.forEach { it.held = false }

    fun step(dt: Float) {
        // 용수철이 세서 잘게 나눠 셈한다.
        val n = ceil(dt / 0.006f).toInt().coerceAtLeast(1); val h = dt / n
        for (g in grips) repeat(n) {
            val stiff = if (g.held) 900f else 330f; val drag = if (g.held) 42f else 6.2f
            val x = if (g.held) g.toX else 0f; val y = if (g.held) g.toY else 0f
            g.vx += ((x - g.dx) * stiff - g.vx * drag) * h; g.vy += ((y - g.dy) * stiff - g.vy * drag) * h
            g.dx += g.vx * h; g.dy += g.vy * h
        }
        grips.removeAll { !it.held && it.length < 0.6f && hypot(it.vx, it.vy) < 12f }
    }

    /**
     * 점 하나가 옮겨 갈 자리. 끄는 방향 앞쪽은 통째로 따라가고 뒤쪽으로 갈수록 덜 따라가서 그 사이가 늘어난다.
     * 늘어난 목은 가늘어진다.
     */
    fun warp(x: Float, y: Float): Offset {
        var nx = x; var ny = y
        for (g in grips) {
            val l = g.length
            if (l < 0.05f) continue
            val ux = g.dx / l; val uy = g.dy / l
            val rx = x - g.ax; val ry = y - g.ay
            val along = rx * ux + ry * uy
            val across = -rx * uy + ry * ux
            // 많이 늘어날수록 더 안쪽 살까지 끌려 나온다.
            val deep = 30f + l * 0.26f
            val back = if (along < 0f) along / deep else along / 150f
            val w = exp(-back * back - (across / WIDE) * (across / WIDE))
            nx += g.dx * w; ny += g.dy * w
            val thin = across * (1f - exp(-l / 120f)) * 0.42f * w * (1f - w * 0.35f)
            nx += uy * thin; ny -= ux * thin
        }
        // 바닥 아래로는 내려가지 않는다.
        return Offset(nx, if (y <= 0f) min(ny, 3f) else ny)
    }

    private var sheet: ImageBitmap? = null
    private val brush = CanvasDrawScope()
    private val verts = FloatArray((COLS + 1) * (ROWS + 1) * 2)

    /** 펫을 한 장에 그린 다음 고무판처럼 늘인다. [draw]에는 그 장에서 펫이 설 자리와 배율을 준다. */
    fun DrawScope.stretched(center: Offset, unit: Float, draw: DrawScope.(Offset, Float) -> Unit) {
        // 늘어나며 조금 흐려지는 것은 티가 나지 않으므로 큰 화면에서도 적당한 크기로 그린다.
        val k = min(unit, 2.6f)
        val w = ceil(LEFT * 2 * k).toInt(); val h = ceil((UP + DOWN) * k).toInt()
        val image = sheet?.takeIf { it.width == w && it.height == h } ?: ImageBitmap(w, h).also { sheet = it }
        brush.draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
            drawRect(Color.Transparent, blendMode = BlendMode.Clear)
            draw(Offset(LEFT * k, UP * k), k)
        }
        for (j in 0..ROWS) for (i in 0..COLS) {
            val p = warp(-LEFT + LEFT * 2 * i / COLS, -UP + (UP + DOWN) * j / ROWS)
            val n = (j * (COLS + 1) + i) * 2
            verts[n] = center.x + p.x * unit; verts[n + 1] = center.y + p.y * unit
        }
        drawMesh(image, COLS, ROWS, verts)
    }

    companion object {
        /** 끝까지 늘인 길이와, 손에서 빠져나가는 거리. */
        const val MOST = 105f
        const val SLIP = 215f
        private const val WIDE = 40f
        /** 펫이 그려지는 장의 크기. 토끼 귀와 모자, 뛰어오른 높이까지 들어간다. */
        private const val LEFT = 150f
        private const val UP = 290f
        private const val DOWN = 26f
        private const val COLS = 40
        private const val ROWS = 42

        /**
         * 몸 가장자리를 바깥쪽으로 끌기 시작했는지. 같은 자리라도 안쪽으로 쓸면 쓰다듬는 것이다.
         * ([x], [y])는 손가락을 댄 자리, ([mx], [my])는 처음 움직인 방향.
         */
        fun pulls(species: Species, stage: Stage, x: Float, y: Float, mx: Float, my: Float): Boolean {
            val s = petShape(stage)
            val ear = (if (species == Species.BUNNY) 84f else 40f) * s.ear
            val px = x / s.halfWidth; val up = -y / s.height
            if (abs(px) > 1.35f || up < -0.1f || -y > s.height + ear) return false
            val l = hypot(mx, my); if (l < 0.01f) return false
            // 머리 위쪽은 위로, 볼은 옆으로 끌어야 늘어난다.
            return when {
                up > 0.86f -> -my / l > 0.5f || px * mx / l > 0.45f
                abs(px) > 0.5f -> mx * (if (px > 0) 1 else -1) / l > 0.6f
                else -> false
            }
        }
    }
}
