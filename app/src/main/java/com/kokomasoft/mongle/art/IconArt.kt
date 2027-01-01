package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kokomasoft.mongle.core.Food
import kotlin.math.cos
import kotlin.math.sin

enum class Glyph { FOOD, PLAY, BATH, SLEEP, SUN, CHAT, CLOSET, DIARY, GEAR, COIN, HEART, SMILE, DROP, BOLT, SEND, CLOSE, CHECK, BURR, ALBUM, QUEST, TRAVEL, FLAG, LOCK, SHARE, CRAYON, CAMERA, PICTURE, SONG, STOP, FILM, LETTER }

private fun pen(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
private fun DrawScope.ink(p: Path, fill: Color, line: Color, w: Float = 3.2f) { drawPath(p, fill); drawPath(p, line, style = pen(w)) }
private fun oval(x: Float, y: Float, rx: Float, ry: Float) = Path().apply { addOval(Rect(x - rx, y - ry, x + rx, y + ry)) }

/** 48 x 48 격자에 그린 아이콘을 [s] 픽셀 크기로 그린다. */
fun DrawScope.drawGlyph(g: Glyph, center: Offset, s: Float, tint: Color = InkBrown) {
    val k = s / 48f
    withTransform({ translate(center.x, center.y); scale(k, k, Offset.Zero) }) {
        when (g) {
            Glyph.FOOD -> translate(0f, 1f) { onigiri() }
            Glyph.PLAY -> {
                val b = oval(0f, 0f, 19f, 19f)
                drawPath(b, Color(0xFFFFFDF6))
                clipPath(b) {
                    drawOval(Color(0xFFFF97A0), Offset(-34f, -22f), Size(27f, 44f)); drawOval(Color(0xFF8FD0F0), Offset(7f, -22f), Size(27f, 44f))
                }
                drawPath(b, Color(0xFFA9675A), style = pen(3.2f)); drawCircle(Color.White, 3f, Offset(-8f, -10f))
            }
            Glyph.BATH -> {
                val l = Color(0xFF6D9CC6)
                for (pass in 0..1) for ((x, y, r) in listOf(Triple(-5f, 5f, 14f), Triple(12f, -7f, 9.5f), Triple(-11f, -14f, 6.5f), Triple(13f, 12f, 5f))) {
                    if (pass == 0) drawCircle(l, r + 1.6f, Offset(x, y))
                    else { drawCircle(Color(0xFFCDEBFF), r - 1.4f, Offset(x, y)); drawCircle(Color.White, r * 0.28f, Offset(x - r * 0.35f, y - r * 0.35f)) }
                }
            }
            Glyph.SLEEP -> {
                val m = Path.combine(PathOperation.Difference, oval(-2f, 0f, 18f, 18f), oval(8f, -6f, 15f, 15f))
                ink(m, Color(0xFFFFDD7D), Color(0xFFBE8B35))
                drawStar(Offset(12f, -8f), 7f, Color(0xFFFFC94F)); drawStar(Offset(16f, 8f), 4.5f, Color(0xFFFFC94F))
            }
            Glyph.SUN -> {
                for (i in 0 until 8) { val a = i * 0.785398f; drawLine(Color(0xFFE09A3A), Offset(cos(a) * 16f, sin(a) * 16f), Offset(cos(a) * 20.5f, sin(a) * 20.5f), 4f, StrokeCap.Round) }
                ink(oval(0f, 0f, 11.5f, 11.5f), Color(0xFFFFDD7D), Color(0xFFE09A3A))
            }
            Glyph.CHAT -> {
                val b = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(-19f, -16f, 19f, 11f, CornerRadius(12f))) }
                val t = Path().apply { moveTo(-10f, 7f); lineTo(-12f, 19f); lineTo(2f, 9f); close() }
                ink(Path.combine(PathOperation.Union, b, t), Color(0xFFFFFDF8), Color(0xFF7DB98A))
                drawHeart(Offset(0f, -2.5f), 7f, Color(0xFFFF8E9E))
            }
            Glyph.CRAYON -> {
                val l = Color(0xFFC75468)
                drawPath(Path().apply { moveTo(-18f, 13f); cubicTo(-10f, 5f, -8f, 21f, 0f, 14f); cubicTo(6f, 9f, 9f, 19f, 18f, 13f) }, Color(0xFF8FD0F0), style = pen(4.6f))
                rotate(38f, Offset.Zero) {
                    ink(Path().apply { moveTo(-6.5f, 5f); lineTo(-3f, 14f); quadraticTo(0f, 17f, 3f, 14f); lineTo(6.5f, 5f); close() }, Color(0xFFFF8E9E), l)
                    drawRoundRect(l, Offset(-8f, -21f), Size(16f, 28f), CornerRadius(4f)); drawRoundRect(Color(0xFFFF9FAE), Offset(-5f, -18f), Size(10f, 22f), CornerRadius(2f))
                    drawRect(Color.White.copy(alpha = 0.8f), Offset(-5f, -12f), Size(10f, 10f))
                }
            }
            Glyph.SONG -> {
                val l = Color(0xFF6E5DB8); val f = Color(0xFFB9A8F2)
                drawPath(Path().apply { moveTo(-8f, 12f); lineTo(-8f, -12f); lineTo(14f, -17f); lineTo(14f, 7f) }, l, style = pen(4.4f))
                drawLine(l, Offset(-8f, -5f), Offset(14f, -10f), 4.4f, StrokeCap.Round)
                for (o in listOf(Offset(-12.5f, 13f), Offset(9.5f, 8f))) rotate(-18f, o) { ink(oval(o.x, o.y, 6.6f, 5.2f), f, l) }
            }
            Glyph.STOP -> { drawRoundRect(Color(0xFFC75468), Offset(-13f, -13f), Size(26f, 26f), CornerRadius(7f)); drawRoundRect(Color(0xFFFF9FAE), Offset(-10f, -10f), Size(20f, 20f), CornerRadius(4.5f)) }
            Glyph.FILM -> {
                val l = Color(0xFF7A5A4C)
                drawRoundRect(l, Offset(-20f, -8f), Size(40f, 26f), CornerRadius(6f)); drawRoundRect(Color(0xFFFFE3B4), Offset(-17f, -5f), Size(34f, 20f), CornerRadius(3.5f))
                drawStar(Offset(0f, 5f), 7f, Color(0xFFFFB35C))
                rotate(-12f, Offset(-20f, -9f)) {
                    drawRoundRect(l, Offset(-20f, -18f), Size(40f, 10f), CornerRadius(3f))
                    for (i in 0..3) drawLine(Color(0xFFFFF3DE), Offset(-15f + i * 10f, -10.5f), Offset(-11f + i * 10f, -15.5f), 3.4f, StrokeCap.Round)
                }
            }
            Glyph.LETTER -> {
                val l = Color(0xFFC77A6A)
                drawRoundRect(l, Offset(-20f, -14f), Size(40f, 29f), CornerRadius(6f)); drawRoundRect(Color(0xFFFFEBDD), Offset(-17f, -11f), Size(34f, 23f), CornerRadius(3.5f))
                drawPath(Path().apply { moveTo(-16f, -10f); lineTo(0f, 3f); lineTo(16f, -10f) }, l, style = pen(3f))
                drawHeart(Offset(0f, 3f), 6f, Color(0xFFFF7F93))
            }
            Glyph.CAMERA -> {
                val l = Color(0xFF7A6BB8)
                drawRoundRect(l, Offset(-9f, -18f), Size(18f, 12f), CornerRadius(5f))
                drawRoundRect(l, Offset(-20f, -12f), Size(40f, 29f), CornerRadius(9f)); drawRoundRect(Color(0xFFD9CEFA), Offset(-17f, -9f), Size(34f, 23f), CornerRadius(6.5f))
                drawCircle(l, 9.6f, Offset(0f, 2.5f)); drawCircle(Color(0xFFBFE6F9), 6.4f, Offset(0f, 2.5f)); drawCircle(Color.White, 2.2f, Offset(-2.4f, 0f)); drawCircle(Color(0xFFFF8E9E), 2.4f, Offset(12f, -4f))
            }
            Glyph.PICTURE -> {
                val l = Color(0xFF5F92B8)
                drawRoundRect(l, Offset(-19f, -16f), Size(38f, 32f), CornerRadius(7f)); drawRoundRect(Color(0xFFCDEBFF), Offset(-16f, -13f), Size(32f, 26f), CornerRadius(4.5f))
                drawCircle(Color(0xFFFFDD7D), 4.2f, Offset(8f, -5f))
                drawPath(Path().apply { moveTo(-15f, 12f); lineTo(-6f, -3f); lineTo(1f, 6f); lineTo(6f, 1f); lineTo(15f, 12f); close() }, Color(0xFF7DB98A))
            }
            Glyph.CLOSET -> withTransform({ scale(0.68f, 0.72f, Offset.Zero) }) { ribbon(1f) }
            Glyph.DIARY -> {
                drawRoundRect(Color(0xFF8268B8), Offset(-15f, -18f), Size(31f, 36f), CornerRadius(6f))
                drawRoundRect(Color(0xFFC9B4F4), Offset(-12f, -15f), Size(25f, 30f), CornerRadius(3.5f))
                drawRect(Color(0xFF8268B8), Offset(-7f, -16f), Size(2.6f, 32f)); drawStar(Offset(4f, -1f), 7.5f, Color(0xFFFFF3B8))
            }
            Glyph.GEAR -> {
                val l = Color(0xFF8D7468)
                for (i in 0 until 8) rotate(i * 45f, Offset.Zero) { drawRoundRect(l, Offset(-4f, -19f), Size(8f, 10f), CornerRadius(3f)) }
                drawCircle(l, 14f, Offset.Zero); drawCircle(Color(0xFFEBD9CC), 10.8f, Offset.Zero); drawCircle(l, 5.2f, Offset.Zero); drawCircle(Color(0xFFFFFBF5), 2.6f, Offset.Zero)
            }
            Glyph.COIN -> {
                drawCircle(Color(0xFFC98A2B), 20f, Offset.Zero); drawCircle(Color(0xFFFFD35C), 16.6f, Offset.Zero)
                drawCircle(Color(0xFFF2B33D), 12.5f, Offset.Zero, style = Stroke(2f)); drawHeart(Offset(0f, 0.5f), 7f, Color(0xFFE09A3A))
                drawArc(Color.White.copy(alpha = 0.8f), 190f, 60f, false, Offset(-14f, -14f), Size(28f, 28f), style = pen(3f))
            }
            Glyph.HEART -> { ink(heartPath(Offset(0f, 1f), 17f), Color(0xFFFF8E9E), Color(0xFFC75468)); drawCircle(Color.White.copy(alpha = 0.85f), 3f, Offset(-8f, -7f)) }
            Glyph.SMILE -> {
                ink(oval(0f, 0f, 18f, 18f), Color(0xFFFFDD7D), Color(0xFFD59A3A))
                drawCircle(InkBrown, 2.8f, Offset(-7f, -3f)); drawCircle(InkBrown, 2.8f, Offset(7f, -3f))
                drawArc(InkBrown, 20f, 140f, false, Offset(-5f, -3f), Size(10f, 10f), style = pen(2.6f))
                drawOval(BlushPink.copy(alpha = 0.6f), Offset(-14.5f, 1f), Size(6f, 4f)); drawOval(BlushPink.copy(alpha = 0.6f), Offset(8.5f, 1f), Size(6f, 4f))
            }
            Glyph.DROP -> {
                ink(Path().apply { moveTo(0f, -19f); cubicTo(6f, -9f, 14f, -2f, 14f, 6f); cubicTo(14f, 14f, 8f, 19f, 0f, 19f); cubicTo(-8f, 19f, -14f, 14f, -14f, 6f); cubicTo(-14f, -2f, -6f, -9f, 0f, -19f); close() }, Color(0xFF9EDBFA), Color(0xFF5792BC))
                drawArc(Color.White, 110f, 60f, false, Offset(-8f, -3f), Size(16f, 16f), style = pen(3f))
            }
            Glyph.BOLT -> ink(Path().apply { moveTo(4f, -19f); lineTo(-12f, 3f); lineTo(-2f, 3f); lineTo(-5f, 19f); lineTo(12f, -5f); lineTo(1.5f, -5f); close() }, Color(0xFFFFDD7D), Color(0xFFD59A3A))
            Glyph.SEND -> { ink(Path().apply { moveTo(-13f, -14f); lineTo(17f, 0f); lineTo(-13f, 14f); lineTo(-8f, 0f); close() }, tint, tint, 4f); drawLine(Color.White.copy(alpha = 0.55f), Offset(-7f, 0f), Offset(5f, 0f), 2.6f, StrokeCap.Round) }
            Glyph.CLOSE -> { drawLine(tint, Offset(-9f, -9f), Offset(9f, 9f), 6f, StrokeCap.Round); drawLine(tint, Offset(9f, -9f), Offset(-9f, 9f), 6f, StrokeCap.Round) }
            Glyph.CHECK -> drawPath(Path().apply { moveTo(-11f, 1f); lineTo(-3f, 9f); lineTo(12f, -8f) }, tint, style = pen(6f))
            Glyph.BURR -> burr()
            Glyph.ALBUM -> {
                val l = Color(0xFF5F92B8)
                rotate(-9f, Offset.Zero) { drawRoundRect(l, Offset(-19f, -15f), Size(30f, 32f), CornerRadius(5f)); drawRoundRect(Color(0xFFFFFDF8), Offset(-16f, -12f), Size(24f, 26f), CornerRadius(3f)) }
                rotate(7f, Offset.Zero) {
                    drawRoundRect(l, Offset(-10f, -17f), Size(30f, 33f), CornerRadius(5f)); drawRoundRect(Color(0xFFFFFDF8), Offset(-7f, -14f), Size(24f, 27f), CornerRadius(3f))
                    drawRoundRect(Color(0xFFBFE6F9), Offset(-5f, -12f), Size(20f, 17f), CornerRadius(2f)); drawHeart(Offset(5f, -3.5f), 6f, Color(0xFFFF8E9E))
                }
            }
            Glyph.QUEST -> {
                val l = Color(0xFFB98145)
                drawRoundRect(l, Offset(-16f, -17f), Size(32f, 36f), CornerRadius(7f)); drawRoundRect(Color(0xFFFFF6DF), Offset(-13f, -14f), Size(26f, 30f), CornerRadius(4.5f))
                drawRoundRect(l, Offset(-8f, -21f), Size(16f, 9f), CornerRadius(4f))
                for ((i, y) in listOf(-5f, 3f, 11f).withIndex()) {
                    if (i < 2) drawPath(Path().apply { moveTo(-9f, y); lineTo(-6.5f, y + 2.6f); lineTo(-2.5f, y - 3f) }, Color(0xFF6DB980), style = pen(3f)) else drawCircle(Color(0xFFE4C79A), 2.6f, Offset(-6f, y))
                    drawLine(Color(0xFFE4C79A), Offset(2f, y), Offset(9f, y), 3f, StrokeCap.Round)
                }
            }
            Glyph.TRAVEL -> {
                val l = Color(0xFFA85B45)
                drawPath(Path().apply { moveTo(-7f, -9f); lineTo(-7f, -14f); quadraticTo(-7f, -18f, -3f, -18f); lineTo(3f, -18f); quadraticTo(7f, -18f, 7f, -14f); lineTo(7f, -9f) }, l, style = pen(3.4f))
                drawRoundRect(l, Offset(-20f, -10f), Size(40f, 28f), CornerRadius(8f)); drawRoundRect(Color(0xFFFFB18A), Offset(-17f, -7f), Size(34f, 22f), CornerRadius(5.5f))
                for (x in listOf(-11.5f, 8.5f)) drawRect(l.copy(alpha = 0.55f), Offset(x, -7f), Size(3f, 22f)); drawHeart(Offset(0f, 4f), 5.5f, Color.White)
            }
            Glyph.FLAG -> {
                drawLine(tint, Offset(-10f, -17f), Offset(-10f, 18f), 4f, StrokeCap.Round)
                drawPath(Path().apply { moveTo(-9f, -15f); quadraticTo(0f, -19f, 5f, -14f); quadraticTo(10f, -11f, 15f, -13f); lineTo(15f, 1f); quadraticTo(9f, 3f, 5f, 0f); quadraticTo(0f, -4f, -9f, 0f); close() }, tint)
            }
            Glyph.LOCK -> {
                val l = Color(0xFFA38A80)
                drawPath(Path().apply { moveTo(-8f, -2f); lineTo(-8f, -9f); cubicTo(-8f, -20f, 8f, -20f, 8f, -9f); lineTo(8f, -2f) }, l, style = pen(4.4f))
                drawRoundRect(l, Offset(-15f, -4f), Size(30f, 23f), CornerRadius(7f)); drawRoundRect(Color(0xFFF3E4D8), Offset(-12f, -1f), Size(24f, 17f), CornerRadius(4.5f)); drawCircle(l, 3.4f, Offset(0f, 7f))
            }
            Glyph.SHARE -> {
                drawPath(Path().apply { moveTo(-13f, 1f); lineTo(-13f, 16f); lineTo(13f, 16f); lineTo(13f, 1f) }, tint, style = pen(4f))
                drawLine(tint, Offset(0f, 7f), Offset(0f, -16f), 4f, StrokeCap.Round); drawPath(Path().apply { moveTo(-8f, -9f); lineTo(0f, -17f); lineTo(8f, -9f) }, tint, style = pen(4f))
            }
        }
    }
}

/** 가시 돋은 밤송이. 벌어진 틈으로 밤이 보인다. */
private fun DrawScope.burr() {
    val l = Color(0xFF80613A)
    val spikes = Path().apply {
        val n = 18
        for (i in 0 until n * 2) {
            val a = i * kotlin.math.PI.toFloat() / n
            val r = if (i % 2 == 0) 21.5f else 14f
            if (i == 0) moveTo(cos(a) * r, sin(a) * r) else lineTo(cos(a) * r, sin(a) * r)
        }
        close()
    }
    ink(spikes, Color(0xFFC9B26A), l, 2.4f)
    val nut = Path().apply { moveTo(0f, -10f); cubicTo(9f, -6f, 12f, 2f, 10f, 7f); quadraticTo(0f, 12f, -10f, 7f); cubicTo(-12f, 2f, -9f, -6f, 0f, -10f); close() }
    drawPath(nut, Color(0xFFA9623C))
    clipPath(nut) { drawOval(Color(0xFFE9C08F), Offset(-11f, 5f), Size(22f, 9f)) }
    drawPath(nut, l, style = pen(2.2f))
    drawLine(InkBrown, Offset(-6.5f, -3.4f), Offset(-3f, -2f), 1.9f, StrokeCap.Round); drawLine(InkBrown, Offset(6.5f, -3.4f), Offset(3f, -2f), 1.9f, StrokeCap.Round)
    drawCircle(InkBrown, 1.5f, Offset(-4f, 0.6f)); drawCircle(InkBrown, 1.5f, Offset(4f, 0.6f))
}

private fun DrawScope.onigiri() {
    val l = Color(0xFF9C7B6C)
    val rice = Path().apply {
        moveTo(0f, -19f)
        cubicTo(7f, -19f, 10f, -13f, 14f, -5f); cubicTo(18f, 3f, 21f, 8f, 19f, 13f); cubicTo(17f, 17f, 12f, 17f, 0f, 17f)
        cubicTo(-12f, 17f, -17f, 17f, -19f, 13f); cubicTo(-21f, 8f, -18f, 3f, -14f, -5f); cubicTo(-10f, -13f, -7f, -19f, 0f, -19f); close()
    }
    drawPath(rice, Color(0xFFFFFEFA))
    clipPath(rice) { drawRoundRect(Color(0xFF4C5B4E), Offset(-9f, 4f), Size(18f, 20f), CornerRadius(3f)) }
    drawPath(rice, l, style = pen(3.2f))
    drawCircle(InkBrown, 1.7f, Offset(-6f, -3f)); drawCircle(InkBrown, 1.7f, Offset(6f, -3f))
    drawOval(BlushPink.copy(alpha = 0.6f), Offset(-12.5f, -1f), Size(5f, 3.4f)); drawOval(BlushPink.copy(alpha = 0.6f), Offset(7.5f, -1f), Size(5f, 3.4f))
}

fun DrawScope.drawFood(f: Food, center: Offset, s: Float) {
    val k = s / 48f
    withTransform({ translate(center.x, center.y); scale(k, k, Offset.Zero) }) {
        when (f) {
            Food.ONIGIRI -> onigiri()
            Food.MILK -> {
                val l = Color(0xFF6A94B8)
                ink(Path().apply { moveTo(-11f, -9f); lineTo(-7f, -19f); lineTo(7f, -19f); lineTo(11f, -9f); close() }, Color(0xFFA9D8F5), l)
                drawRoundRect(l, Offset(-13f, -10f), Size(26f, 31f), CornerRadius(5f)); drawRoundRect(Color(0xFFFFFEFA), Offset(-10f, -7f), Size(20f, 25f), CornerRadius(2.6f))
                drawHeart(Offset(0f, 7f), 7f, Color(0xFFFFA0AC))
            }
            Food.CARROT -> rotate(28f, Offset.Zero) {
                for (a in listOf(-28f, 0f, 28f)) rotate(a, Offset(0f, -9f)) { drawLine(Color(0xFF4E8F4A), Offset(0f, -10f), Offset(0f, -21f), 8f, StrokeCap.Round); drawLine(Color(0xFF93D183), Offset(0f, -10f), Offset(0f, -21f), 3.6f, StrokeCap.Round) }
                ink(Path().apply { moveTo(-11f, -8f); quadraticTo(0f, -15f, 11f, -8f); cubicTo(12f, 4f, 5f, 21f, 0f, 21f); cubicTo(-5f, 21f, -12f, 4f, -11f, -8f); close() }, Color(0xFFFFAA62), Color(0xFFC46F2B))
                drawLine(Color(0xFFD98141), Offset(-7f, -1f), Offset(-1f, 0f), 2.6f, StrokeCap.Round); drawLine(Color(0xFFD98141), Offset(6f, 5f), Offset(1f, 6f), 2.6f, StrokeCap.Round)
            }
            Food.FISH -> {
                val l = Color(0xFF5C87A6)
                ink(Path().apply { moveTo(9f, 0f); lineTo(21f, -11f); quadraticTo(17f, 0f, 21f, 11f); close() }, Color(0xFF8CC3E3), l)
                ink(oval(-4f, 0f, 17f, 11.5f), Color(0xFFB4DDF2), l)
                drawArc(l, -60f, 120f, false, Offset(-14f, -7f), Size(9f, 14f), style = pen(2.4f)); drawCircle(InkBrown, 2.2f, Offset(-14.5f, -2.5f))
                for (x in listOf(-1f, 6f)) drawLine(l.copy(alpha = 0.6f), Offset(x, -5f), Offset(x - 2f, 4f), 2.4f, StrokeCap.Round)
            }
            Food.STRAWBERRY -> {
                ink(Path().apply { moveTo(0f, -11f); cubicTo(11f, -18f, 21f, -8f, 17f, 3f); cubicTo(13f, 13f, 5f, 20f, 0f, 20f); cubicTo(-5f, 20f, -13f, 13f, -17f, 3f); cubicTo(-21f, -8f, -11f, -18f, 0f, -11f); close() }, Color(0xFFFF7585), Color(0xFFB83F54))
                for ((x, y) in listOf(-8f to -2f, 0f to 3f, 8f to -2f, -4f to 11f, 5f to 11f)) drawOval(Color(0xFFFFE08A), Offset(x - 1.4f, y - 2.2f), Size(2.8f, 4.4f))
                for (a in listOf(-62f, -22f, 22f, 62f)) rotate(a, Offset(0f, -13f)) { ink(oval(0f, -17f, 3f, 6f), Color(0xFF93D183), Color(0xFF4E8F4A), 2.4f) }
                drawCircle(Color.White.copy(alpha = 0.7f), 2.4f, Offset(-11f, -7f))
            }
            Food.COOKIE -> {
                ink(oval(0f, 0f, 18.5f, 18f), Color(0xFFF1C182), Color(0xFFA66F3C))
                for ((x, y, r) in listOf(Triple(-8f, -7f, 3.6f), Triple(5f, -9f, 3f), Triple(9f, 3f, 3.6f), Triple(-3f, 4f, 3.4f), Triple(-10f, 7f, 2.6f), Triple(3f, 12f, 2.8f))) drawCircle(Color(0xFF7B4B3A), r, Offset(x, y))
            }
            Food.HONEY -> {
                val l = Color(0xFFAE6A28)
                ink(Path().apply { moveTo(-12f, -10f); cubicTo(-22f, -2f, -20f, 19f, -10f, 19f); lineTo(10f, 19f); cubicTo(20f, 19f, 22f, -2f, 12f, -10f); close() }, Color(0xFFF2A650), l)
                drawRoundRect(Color(0xFFFFF6E0), Offset(-10f, -1f), Size(20f, 13f), CornerRadius(5f)); drawHeart(Offset(0f, 6f), 4.6f, Color(0xFFF2A650))
                val drip = Path().apply { moveTo(-15f, -15f); lineTo(15f, -15f); cubicTo(17f, -9f, 13f, -8f, 12f, -9f); cubicTo(11f, -2f, 6f, -3f, 6f, -8f); cubicTo(0f, -9f, -4f, -8f, -8f, -8f); cubicTo(-9f, -4f, -13f, -5f, -13f, -9f); cubicTo(-16f, -9f, -17f, -12f, -15f, -15f); close() }
                ink(drip, Color(0xFFFFD35C), l, 2.8f); drawRoundRect(l, Offset(-14f, -20f), Size(28f, 7f), CornerRadius(3.5f))
            }
            Food.CAKE -> {
                val l = Color(0xFFB8705E)
                ink(Path().apply { moveTo(-19f, -3f); lineTo(19f, -3f); lineTo(19f, 17f); quadraticTo(0f, 20f, -19f, 17f); close() }, Color(0xFFFFE3AE), l)
                drawRect(Color(0xFFFF9FAE), Offset(-17.4f, 5f), Size(34.8f, 4.6f))
                ink(Path().apply { moveTo(-19f, -4f); cubicTo(-19f, -11f, 19f, -11f, 19f, -4f); cubicTo(19f, 3f, 13f, 3f, 12f, -1f); cubicTo(10f, 5f, 3f, 5f, 2f, -1f); cubicTo(0f, 4f, -7f, 4f, -8f, -1f); cubicTo(-10f, 4f, -19f, 3f, -19f, -4f); close() }, Color(0xFFFFFDF8), l, 2.8f)
                ink(oval(0f, -13f, 6.4f, 6.4f), Color(0xFFFF7585), Color(0xFFB83F54), 2.6f); drawCircle(Color.White, 1.6f, Offset(-2f, -15f))
            }
        }
    }
}
