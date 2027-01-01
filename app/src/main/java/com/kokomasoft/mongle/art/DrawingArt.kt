package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.kokomasoft.mongle.core.Dab
import com.kokomasoft.mongle.core.Drawing
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

private val PAPER = Color(0xFFFDF9F0)

/** 종이의 오톨도톨한 결. 크레용이 덜 묻은 자리가 점점이 비친다. */
private val grain: ImageBitmap by lazy {
    picture(160, 160) {
        val r = Random(7)
        repeat(3_400) { drawCircle(PAPER.copy(alpha = 0.10f + 0.36f * r.nextFloat() * r.nextFloat()), 0.5f + 0.7f * r.nextFloat(), Offset(r.nextFloat() * 160f, r.nextFloat() * 160f)) }
    }
}

/** 펫의 그림을 한 획씩 그려 나가는 종이. [px]는 긴 쪽의 픽셀 수. 한 번에 한 스레드에서만 쓴다. */
class Paper(d: Drawing, px: Int) {
    private val dabs = d.dabs()
    private val k = px / 1000f
    val image = ImageBitmap(max(1, (d.w * k).toInt()), max(1, (d.h * k).toInt()))
    private val size = Size(image.width.toFloat(), image.height.toFloat())
    private val canvas = Canvas(image)
    private val scope = CanvasDrawScope()
    private val tooth = ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated))
    private var done = 0

    /** 획마다 그리는 데 드는 시간. 굵은 바탕은 쓱쓱, 마지막 선은 또박또박. */
    private val ends = FloatArray(dabs.size).also { e ->
        var t = 0f
        val share = dabs.groupBy { it.wide }.mapValues { (_, g) -> g.sumOf { s -> cost(s).toDouble() }.toFloat() }
        // 굵기마다 비슷한 시간을 쓴다. 가는 덧칠이 수백 획이어도 지루하지 않다.
        for ((i, s) in dabs.withIndex()) { t += cost(s) / share.getValue(s.wide) * (if (s.wide < 12f) 1.5f else 1f); e[i] = t }
        for (i in e.indices) e[i] = e[i] / max(0.001f, t)
    }

    private fun cost(s: Dab): Float { var l = s.wide * 0.8f; for (i in 2 until s.pts.size step 2) l += hypot(s.pts[i] - s.pts[i - 2], s.pts[i + 1] - s.pts[i - 1]); return l }

    init { draw { drawRect(PAPER) } }

    private fun draw(f: DrawScope.() -> Unit) = scope.draw(Density(1f), LayoutDirection.Ltr, canvas, size, f)

    /** 크레용 끝이 지금 있는 자리(그림 크기에 견준 0..1)와 색. */
    class Tip(val x: Float, val y: Float, val color: Color, val wide: Float)

    /** 전체의 [part]만큼 그린 데까지 나아간다. 되돌아가지는 않는다. */
    fun advance(part: Float): Tip? {
        if (dabs.isEmpty()) return null
        draw {
            while (done < dabs.size) {
                if (part < 1f && ends[done] > part) break
                crayon(dabs[done], done)
                done++
            }
        }
        val i = done.coerceAtMost(dabs.size - 1); val s = dabs[i]
        val from = if (i == 0) 0f else ends[i - 1]
        val t = if (done >= dabs.size) 1f else ((part - from) / max(1e-6f, ends[i] - from)).coerceIn(0f, 1f)
        val n = s.pts.size / 2; val at = t * (n - 1); val a = at.toInt().coerceAtMost(max(0, n - 2)); val b = (a + 1).coerceAtMost(n - 1)
        val x = s.pts[a * 2] + (s.pts[b * 2] - s.pts[a * 2]) * (at - a); val y = s.pts[a * 2 + 1] + (s.pts[b * 2 + 1] - s.pts[a * 2 + 1]) * (at - a)
        return Tip(x * k / size.width, y * k / size.height, Color(s.color), s.wide)
    }

    fun finish(): ImageBitmap { advance(1f); return image }

    private fun DrawScope.crayon(s: Dab, seed: Int) {
        val r = Random(seed * 31 + 5)
        val c = Color(s.color); val w = s.wide * k
        fun path(shift: Float) = Path().apply {
            val p = s.pts
            fun x(i: Int) = p[i * 2] * k
            fun y(i: Int) = p[i * 2 + 1] * k
            val n = p.size / 2
            // 획에 직각으로 조금 비켜서 겹쳐 긋는다.
            val dx = x(n - 1) - x(0); val dy = y(n - 1) - y(0); val m = max(0.01f, hypot(dx, dy)); val ox = -dy / m * shift; val oy = dx / m * shift
            moveTo(x(0) + ox, y(0) + oy)
            if (n == 1) lineTo(x(0) + ox + 0.1f, y(0) + oy)
            else { for (i in 1 until n - 1) quadraticTo(x(i) + ox, y(i) + oy, (x(i) + x(i + 1)) / 2 + ox, (y(i) + y(i + 1)) / 2 + oy); lineTo(x(n - 1) + ox, y(n - 1) + oy) }
        }
        fun pen(wide: Float) = Stroke(wide, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val whole = path(0f)
        drawPath(whole, c.copy(alpha = if (s.wide < 12f) 0.86f else 0.93f), style = pen(w))
        if (s.wide >= 12f) {
            // 왁스가 뭉친 결.
            for (j in 0..2) drawPath(path((r.nextFloat() - 0.5f) * w * 0.8f), (if (j == 1) lerp(c, Color.Black, 0.16f) else lerp(c, Color.White, 0.26f)).copy(alpha = 0.34f), style = pen(w * (0.07f + 0.10f * r.nextFloat())))
        }
        drawPath(whole, tooth, style = pen(w))
    }
}

/** 공유할 카드의 네모난 자리(90..990)에 그림을 잘리지 않게 넣는다. 남는 곳은 종이색. */
fun DrawScope.drawFramed(art: ImageBitmap) {
    drawRect(PAPER)
    val k = 900f / max(art.width, art.height)
    val w = (art.width * k).toInt(); val h = (art.height * k).toInt()
    drawImage(art, dstOffset = IntOffset(90 + (900 - w) / 2, 90 + (900 - h) / 2), dstSize = IntSize(w, h))
}
