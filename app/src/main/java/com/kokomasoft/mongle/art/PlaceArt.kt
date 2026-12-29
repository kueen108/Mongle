package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Place
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Souvenir
import kotlin.math.cos
import kotlin.math.sin

private fun pen(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
private fun DrawScope.inked(p: Path, fill: Color, line: Color, w: Float = 3f) { drawPath(p, fill); drawPath(p, line, style = pen(w)) }
private fun oval(x: Float, y: Float, rx: Float, ry: Float) = Path().apply { addOval(Rect(x - rx, y - ry, x + rx, y + ry)) }

/** 엽서 그림의 좌표계. 이 비율 그대로 늘려 쓴다. */
const val CARD_W = 300f
const val CARD_H = 200f

/** 여행지 풍경. 화면에 맞춰 잘라 채운다. [front]는 펫 앞에 오는 것들만 그린다. */
fun DrawScope.drawPlace(place: Place, front: Boolean = false) {
    val k = maxOf(size.width / CARD_W, size.height / CARD_H)
    clipRect {
        withTransform({ translate((size.width - CARD_W * k) / 2, (size.height - CARD_H * k) / 2); scale(k, k, Offset.Zero) }) {
            if (front) front(place) else back(place)
        }
    }
}

private fun DrawScope.sky(a: Color, b: Color, c: Color = b) = drawRect(Brush.verticalGradient(listOf(a, b, c), 0f, CARD_H * 0.75f), Offset.Zero, Size(CARD_W, CARD_H))

private fun DrawScope.back(place: Place) = when (place) {
    Place.BERRY -> {
        sky(Color(0xFFBFE8FF), Color(0xFFFFF6DE))
        drawCircle(Color(0x66FFF3B8), 34f, Offset(246f, 40f)); drawCircle(Color(0xFFFFE48A), 20f, Offset(246f, 40f))
        cloud(Offset(70f, 42f), 1f, Color.White); cloud(Offset(168f, 30f), 0.7f, Color.White)
        drawOval(Color(0xFFBEE8AE), Offset(-60f, 92f), Size(230f, 120f)); drawOval(Color(0xFFAEE0A0), Offset(120f, 98f), Size(250f, 120f))
        drawRect(Color(0xFF9CD58E), Offset(0f, 136f), Size(CARD_W, 70f))
        // 허수아비
        translate(248f, 132f) {
            drawLine(Color(0xFFA0703F), Offset(0f, 8f), Offset(0f, -40f), 5f, StrokeCap.Round); drawLine(Color(0xFFA0703F), Offset(-20f, -26f), Offset(20f, -26f), 5f, StrokeCap.Round)
            inked(oval(0f, -46f, 11f, 11f), Color(0xFFFFEBC4), Color(0xFFA0703F), 2.4f); drawCircle(InkBrown, 1.5f, Offset(-4f, -46f)); drawCircle(InkBrown, 1.5f, Offset(4f, -46f))
            inked(Path().apply { moveTo(-17f, -52f); quadraticTo(0f, -58f, 17f, -52f); lineTo(5f, -68f); lineTo(-5f, -68f); close() }, Color(0xFFFFD583), Color(0xFFA0703F), 2.4f)
        }
        for (r in 0..1) for (i in 0..5) berryBush(Offset(16f + i * 54f + r * 26f, 146f + r * 15f), 0.62f + r * 0.1f)
    }
    Place.BLOSSOM -> {
        sky(Color(0xFFDDEEFF), Color(0xFFFFE9F1))
        drawOval(Color(0xFFFFD6E3), Offset(-50f, 84f), Size(220f, 120f)); drawOval(Color(0xFFFFC9DA), Offset(140f, 90f), Size(230f, 120f))
        drawRect(Color(0xFFCBE8B5), Offset(0f, 140f), Size(CARD_W, 60f))
        drawPath(Path().apply { moveTo(130f, 140f); lineTo(168f, 140f); cubicTo(176f, 160f, 220f, 176f, 236f, 200f); lineTo(70f, 200f); cubicTo(86f, 176f, 122f, 160f, 130f, 140f); close() }, Color(0xFFFFF1DF))
        for ((x, k) in listOf(40f to 1f, 262f to 1.1f, 104f to 0.55f, 200f to 0.58f)) translate(x, 146f) { scale(k, k, Offset.Zero) { cherryTree() } }
        for (i in 0 until 26) petal(Offset((i * 83 % 300).toFloat(), 14f + (i * 57 % 180)), i * 37f)
    }
    Place.BEACH -> {
        sky(Color(0xFF9EDCFF), Color(0xFFE8F8FF))
        cloud(Offset(60f, 40f), 1.1f, Color.White); cloud(Offset(214f, 56f), 0.8f, Color.White)
        drawRect(Brush.verticalGradient(listOf(Color(0xFF6FC5E8), Color(0xFFA5E3EE)), 92f, 140f), Offset(0f, 92f), Size(CARD_W, 60f))
        for ((x, y) in listOf(30f to 104f, 120f to 112f, 230f to 106f, 180f to 124f)) drawLine(Color.White.copy(alpha = 0.8f), Offset(x, y), Offset(x + 22f, y), 2.6f, StrokeCap.Round)
        translate(226f, 96f) { // 돛단배
            inked(Path().apply { moveTo(-2f, -5f); lineTo(-2f, -38f); lineTo(-22f, -8f); close() }, Color(0xFFFFFDF8), Color(0xFF7B93A6), 2.2f)
            inked(Path().apply { moveTo(2f, -5f); lineTo(2f, -32f); lineTo(17f, -8f); close() }, Color(0xFFFFB3B8), Color(0xFF7B93A6), 2.2f)
            inked(Path().apply { moveTo(-25f, -2f); lineTo(24f, -2f); quadraticTo(17f, 9f, 9f, 9f); lineTo(-13f, 9f); quadraticTo(-21f, 8f, -25f, -2f); close() }, Color(0xFFE6B27C), Color(0xFF8D6238), 2.4f)
        }
        val sand = Path().apply { moveTo(0f, 146f); cubicTo(70f, 132f, 120f, 156f, 190f, 144f); cubicTo(240f, 136f, 270f, 146f, 300f, 140f); lineTo(300f, 200f); lineTo(0f, 200f); close() }
        drawPath(sand, Color.White, style = pen(9f)); drawPath(sand, Color(0xFFFFE8BC))
        translate(48f, 150f) { // 파라솔
            drawLine(Color(0xFFA9824F), Offset(0f, 22f), Offset(-6f, -44f), 4.4f, StrokeCap.Round)
            rotate(-6f, Offset(0f, -40f)) {
                val top = Path().apply { moveTo(-42f, -34f); cubicTo(-36f, -72f, 30f, -72f, 36f, -34f); quadraticTo(26f, -42f, 17f, -34f); quadraticTo(6f, -42f, -3f, -34f); quadraticTo(-13f, -42f, -23f, -34f); quadraticTo(-32f, -42f, -42f, -34f); close() }
                drawPath(top, Color(0xFFFFFDF8)); clipPath(top) { drawOval(Color(0xFFFF9FAE), Offset(-23f, -72f), Size(20f, 54f)); drawOval(Color(0xFFFF9FAE), Offset(17f, -72f), Size(28f, 60f)) }; drawPath(top, Color(0xFFB5636F), style = pen(2.8f))
            }
        }
        translate(250f, 168f) { scale(0.6f, 0.6f, Offset.Zero) { shell() } }; translate(108f, 184f) { scale(0.4f, 0.4f, Offset.Zero) { shell() } }
    }
    Place.SNOW -> {
        sky(Color(0xFFB7CBF0), Color(0xFFEFF4FF))
        drawOval(Color(0xFFDDE8FA), Offset(-40f, 82f), Size(200f, 130f)); drawOval(Color(0xFFE8F0FC), Offset(130f, 90f), Size(240f, 130f))
        for ((x, k) in listOf(28f to 1f, 70f to 0.7f, 272f to 1.05f, 226f to 0.65f)) translate(x, 144f) { scale(k, k, Offset.Zero) { snowTree() } }
        translate(178f, 128f) { // 오두막
            inked(Path().apply { addRect(Rect(-21f, -24f, 21f, 8f)) }, Color(0xFFE2B083), Color(0xFF8A5C3A), 2.6f)
            drawRoundRect(Color(0xFFFFE68E), Offset(-13f, -16f), Size(11f, 11f), CornerRadius(2f)); drawRoundRect(Color(0xFF9A6540), Offset(3f, -14f), Size(12f, 22f), CornerRadius(4f))
            inked(Path().apply { moveTo(-29f, -22f); lineTo(0f, -48f); lineTo(29f, -22f); quadraticTo(0f, -30f, -29f, -22f); close() }, Color.White, Color(0xFF9DB0D4), 2.6f)
        }
        drawRect(Color(0xFFFAFCFF), Offset(0f, 142f), Size(CARD_W, 60f)); drawOval(Color(0xFFFAFCFF), Offset(-20f, 132f), Size(340f, 40f))
        translate(56f, 176f) { // 눈사람
            val l = Color(0xFF9DB0D4)
            inked(oval(0f, -16f, 22f, 19f), Color.White, l, 2.8f); inked(oval(0f, -44f, 16f, 15f), Color.White, l, 2.8f)
            drawCircle(InkBrown, 2f, Offset(-5f, -46f)); drawCircle(InkBrown, 2f, Offset(5f, -46f)); drawLine(Color(0xFFFF9B4B), Offset(0f, -42f), Offset(9f, -40f), 3.6f, StrokeCap.Round)
            drawPath(Path().apply { moveTo(-15f, -33f); quadraticTo(0f, -25f, 15f, -33f) }, Color(0xFFF2707F), style = pen(6.5f)); drawLine(Color(0xFFF2707F), Offset(9f, -30f), Offset(13f, -16f), 6.5f, StrokeCap.Round)
        }
        for (i in 0 until 34) drawCircle(Color.White, 1.6f + i % 3, Offset((i * 71 % 300).toFloat(), (i * 43 % 190).toFloat()))
    }
    Place.SPRING -> {
        sky(Color(0xFFFFC9A8), Color(0xFFFFE9D2))
        drawPath(Path().apply { moveTo(30f, 130f); lineTo(118f, 34f); quadraticTo(128f, 26f, 138f, 34f); lineTo(236f, 130f); close() }, Color(0xFFBFA6D8))
        drawPath(Path().apply { moveTo(96f, 58f); lineTo(118f, 34f); quadraticTo(128f, 26f, 138f, 34f); lineTo(162f, 58f); quadraticTo(150f, 66f, 141f, 57f); quadraticTo(128f, 68f, 117f, 57f); quadraticTo(107f, 67f, 96f, 58f); close() }, Color.White)
        drawOval(Color(0xFFA9CF9A), Offset(-50f, 98f), Size(190f, 90f)); drawOval(Color(0xFF9CC58F), Offset(170f, 100f), Size(190f, 90f))
        for (x in 6..300 step 20) { drawRoundRect(Color(0xFF9A744B), Offset(x - 7f, 100f), Size(14f, 46f), CornerRadius(5f)); drawRoundRect(Color(0xFFD7B07E), Offset(x - 5f, 102f), Size(10f, 44f), CornerRadius(4f)) }
        drawRect(Color(0xFF9A744B), Offset(0f, 116f), Size(CARD_W, 5f))
        drawOval(Color(0xFF8FA0AE), Offset(6f, 134f), Size(288f, 96f)); drawOval(Color(0xFF9FDDE6), Offset(20f, 142f), Size(260f, 84f))
        translate(258f, 128f) { drawRoundRect(Color(0xFF7D6A5B), Offset(-11f, -24f), Size(22f, 22f), CornerRadius(4f)); drawRoundRect(Color(0xFFFFE8A4), Offset(-7f, -20f), Size(14f, 14f), CornerRadius(3f)); inked(Path().apply { moveTo(-18f, -23f); lineTo(0f, -36f); lineTo(18f, -23f); close() }, Color(0xFF9B8877), Color(0xFF6A594C), 2.4f) }
    }
    Place.STARS -> {
        sky(Color(0xFF2F3672), Color(0xFF6E6BB5), Color(0xFFB79AD0))
        for (i in 0 until 40) { val p = Offset((i * 97 % 300).toFloat(), (i * 53 % 126).toFloat()); if (i % 4 == 0) drawStar(p, 5f + i % 3, Color(0xFFFFF4C4)) else drawCircle(Color.White.copy(alpha = 0.8f), 1.1f + i % 2 * 0.6f, p) }
        for ((x, y, l) in listOf(Triple(214f, 34f, 62f), Triple(92f, 24f, 44f), Triple(272f, 78f, 34f))) {
            drawLine(Brush.linearGradient(listOf(Color(0x00FFF4C4), Color(0xFFFFF4C4)), Offset(x - l, y - l * 0.55f), Offset(x, y)), Offset(x - l, y - l * 0.55f), Offset(x, y), 3.4f, StrokeCap.Round); drawStar(Offset(x, y), 9f, Color(0xFFFFE98A))
        }
        drawOval(Color(0xFF5E6AA8), Offset(-60f, 112f), Size(230f, 130f)); drawOval(Color(0xFF52609C), Offset(110f, 118f), Size(260f, 130f))
        drawOval(Color(0xFF7B93C4), Offset(-30f, 142f), Size(360f, 120f))
        for (i in 0 until 14) { val x = 10f + i * 22f; val y = 168f + (i * 7 % 4) * 6f; drawPath(Path().apply { moveTo(x - 4f, y - 7f); lineTo(x, y); lineTo(x + 4f, y - 8f) }, Color(0xFFA3B8DE), style = pen(2.2f)) }
    }
}

private fun DrawScope.front(place: Place) = when (place) {
    Place.BERRY -> for (i in 0..3) berryBush(Offset(20f + i * 88f, 204f), 1f)
    Place.BLOSSOM -> for (i in 0 until 9) petal(Offset((i * 113 % 300).toFloat(), 80f + (i * 67 % 116)), i * 61f, 1.5f)
    Place.BEACH, Place.STARS -> Unit
    Place.SNOW -> for (i in 0 until 12) drawCircle(Color.White, 3f + i % 3, Offset((i * 83 % 300).toFloat(), (i * 59 % 196).toFloat()))
    Place.SPRING -> {
        val water = Path().apply { moveTo(20f, 176f); quadraticTo(85f, 169f, 150f, 175f); quadraticTo(215f, 181f, 280f, 174f); lineTo(280f, 200f); lineTo(20f, 200f); close() }
        clipPath(oval(150f, 184f, 129f, 41f)) { drawPath(water, Color(0xDDB4E9EE)) }
        drawPath(Path().apply { moveTo(44f, 178f); quadraticTo(150f, 168f, 258f, 178f) }, Color.White.copy(alpha = 0.7f), style = pen(2.6f))
        translate(66f, 182f) { scale(0.5f, 0.5f, Offset.Zero) { duck() } }
        for ((x, r) in listOf(12f to 20f, 44f to 13f, 288f to 21f, 254f to 14f)) inked(oval(x, 200f, r, r * 0.75f), Color(0xFFB3C0CB), Color(0xFF7B8B99), 2.6f)
        for ((x, y) in listOf(66f to 128f, 226f to 118f, 100f to 96f)) drawPath(Path().apply { moveTo(x, y); cubicTo(x + 11f, y - 12f, x - 11f, y - 22f, x, y - 36f) }, Color.White.copy(alpha = 0.65f), style = pen(6f))
    }
}

private fun DrawScope.berryBush(o: Offset, k: Float) = translate(o.x, o.y) {
    scale(k, k, Offset.Zero) {
        for ((x, y, r) in listOf(Triple(-14f, -8f, 14f), Triple(14f, -8f, 14f), Triple(0f, -17f, 16f))) drawCircle(Color(0xFF5FA862), r + 2.2f, Offset(x, y))
        for ((x, y, r) in listOf(Triple(-14f, -8f, 14f), Triple(14f, -8f, 14f), Triple(0f, -17f, 16f))) drawCircle(Color(0xFF84C97C), r, Offset(x, y))
        for ((x, y) in listOf(-15f to -4f, 4f to -19f, 16f to -3f)) translate(x, y) { scale(0.36f, 0.36f, Offset.Zero) { drawFood(Food.STRAWBERRY, Offset.Zero, 48f) } }
    }
}

private fun DrawScope.cherryTree() {
    drawPath(Path().apply { moveTo(-6f, 4f); quadraticTo(-3f, -28f, -13f, -52f); lineTo(-3f, -46f); lineTo(3f, -60f); lineTo(7f, -44f); lineTo(17f, -52f); quadraticTo(5f, -26f, 9f, 4f); close() }, Color(0xFF9A6B5E))
    val puffs = listOf(Triple(-24f, -62f, 21f), Triple(24f, -62f, 22f), Triple(0f, -82f, 26f), Triple(0f, -58f, 18f), Triple(-38f, -46f, 13f), Triple(39f, -46f, 14f))
    for ((x, y, r) in puffs) drawCircle(Color(0xFFE88DAE), r + 2.4f, Offset(x, y))
    for ((x, y, r) in puffs) drawCircle(Color(0xFFFFC1D6), r, Offset(x, y))
    for ((x, y, r) in puffs) drawCircle(Color(0xFFFFDDE8), r * 0.45f, Offset(x - r * 0.3f, y - r * 0.35f))
}

private fun DrawScope.petal(o: Offset, deg: Float, k: Float = 1f) = rotate(deg, o) { drawOval(Color(0xFFFFA4C2), Offset(o.x - 2.4f * k, o.y - 4.4f * k), Size(4.8f * k, 8.8f * k)) }

private fun DrawScope.snowTree() {
    drawRect(Color(0xFF9A6B4E), Offset(-4f, -10f), Size(8f, 14f))
    for ((y, r) in listOf(-8f to 25f, -28f to 20f, -46f to 14f)) {
        inked(Path().apply { moveTo(-r, y); lineTo(0f, y - r * 1.25f); lineTo(r, y); quadraticTo(0f, y + 6f, -r, y); close() }, Color(0xFF7FB9A3), Color(0xFF4F8C78), 2.4f)
        drawPath(Path().apply { moveTo(-r * 0.52f, y - r * 0.6f); lineTo(0f, y - r * 1.25f); lineTo(r * 0.52f, y - r * 0.6f); quadraticTo(r * 0.2f, y - r * 0.35f, 0f, y - r * 0.6f); quadraticTo(-r * 0.2f, y - r * 0.35f, -r * 0.52f, y - r * 0.6f); close() }, Color.White)
    }
}

private fun DrawScope.shell() {
    val l = Color(0xFFB5714F)
    val p = Path().apply { moveTo(0f, 17f); cubicTo(-12f, 14f, -22f, 2f, -20f, -8f); cubicTo(-15f, -22f, 15f, -22f, 20f, -8f); cubicTo(22f, 2f, 12f, 14f, 0f, 17f); close() }
    drawPath(p, Color(0xFFFFCDB4)); for (x in listOf(-11f, 0f, 11f)) drawLine(Color(0xFFF09E7C), Offset(0f, 14f), Offset(x, -13f), 2.8f, StrokeCap.Round); drawPath(p, l, style = pen(3f))
}

private fun DrawScope.duck() {
    val l = Color(0xFFB98A1E)
    val body = Path.combine(androidx.compose.ui.graphics.PathOperation.Union, oval(-1f, 8f, 19f, 12f), oval(7f, -8f, 11f, 11f))
    inked(body, Color(0xFFFFE06B), l); inked(oval(20f, -6f, 6f, 3.6f), Color(0xFFFF9D4A), Color(0xFFB5601E), 2.2f)
    drawCircle(InkBrown, 2f, Offset(10f, -11f)); drawPath(Path().apply { moveTo(-11f, 5f); quadraticTo(-4f, 14f, 4f, 6f) }, l, style = pen(2.6f))
}

/** 기념품. 48 x 48 격자. */
fun DrawScope.drawSouvenir(s: Souvenir, center: Offset, px: Float) {
    val k = px / 48f
    withTransform({ translate(center.x, center.y); scale(k, k, Offset.Zero) }) {
        when (s) {
            Souvenir.JAM -> {
                val l = Color(0xFF9A4354)
                drawRoundRect(l, Offset(-16f, -10f), Size(32f, 30f), CornerRadius(8f)); drawRoundRect(Color(0xFFFF8292), Offset(-13f, -7f), Size(26f, 24f), CornerRadius(5.5f))
                drawRoundRect(Color(0xFFFFF8EC), Offset(-10f, -2f), Size(20f, 13f), CornerRadius(3f)); drawHeart(Offset(0f, 4.5f), 5f, Color(0xFFFF7081))
                inked(Path().apply { moveTo(-17f, -10f); lineTo(-13f, -20f); quadraticTo(0f, -24f, 13f, -20f); lineTo(17f, -10f); quadraticTo(0f, -5f, -17f, -10f); close() }, Color(0xFFFFFDF8), l, 2.8f)
                for (x in listOf(-7f, 0f, 7f)) drawLine(Color(0xFFFF9FAE), Offset(x * 0.8f, -19f), Offset(x * 1.4f, -11f), 2.4f)
            }
            Souvenir.LADYBUG -> {
                val b = oval(0f, 3f, 17f, 15f); inked(oval(0f, -11f, 9f, 7f), Color(0xFF57423F), Color(0xFF3B2B29))
                drawPath(b, Color(0xFFFF6A6A)); clipPath(b) { drawLine(Color(0xFF57302E), Offset(0f, -12f), Offset(0f, 18f), 3f); for ((x, y) in listOf(-8f to -2f, 8f to -2f, -9f to 9f, 9f to 9f)) drawCircle(Color(0xFF57302E), 3f, Offset(x, y)) }; drawPath(b, Color(0xFF8E2F33), style = pen(3f))
                drawCircle(Color.White, 1.8f, Offset(-3.4f, -12f)); drawCircle(Color.White, 1.8f, Offset(3.4f, -12f)); drawCircle(Color.White.copy(alpha = 0.6f), 2.6f, Offset(-9f, -6f))
            }
            Souvenir.PETAL, Souvenir.STARJAR -> {
                val star = s == Souvenir.STARJAR; val l = if (star) Color(0xFF6A78B8) else Color(0xFF7FA3B8)
                val jar = Path().apply { moveTo(-9f, -14f); lineTo(9f, -14f); cubicTo(10f, -8f, 17f, -8f, 17f, 2f); lineTo(17f, 12f); quadraticTo(17f, 20f, 9f, 20f); lineTo(-9f, 20f); quadraticTo(-17f, 20f, -17f, 12f); lineTo(-17f, 2f); cubicTo(-17f, -8f, -10f, -8f, -9f, -14f); close() }
                drawPath(jar, if (star) Color(0xFFD9DEFA) else Color(0xFFEAF7FC))
                clipPath(jar) {
                    if (star) for ((i, p) in listOf(-9f to 14f, 0f to 13f, 9f to 14f, -5f to 5f, 5f to 5f, 0f to -3f).withIndex()) { drawStar(Offset(p.first, p.second), 7.4f, listOf(Color(0xFFFFD75E), Color(0xFFFF9FB4), Color(0xFF9FDDB8))[i % 3]) }
                    else for ((i, p) in listOf(-10f to 14f, -2f to 15f, 7f to 13f, -6f to 6f, 4f to 5f, 11f to 6f, 0f to -3f).withIndex()) petal(Offset(p.first, p.second), i * 50f, 1.5f)
                }
                drawPath(jar, l, style = pen(3f)); drawRoundRect(Color(0xFF9A6B3E), Offset(-10f, -22f), Size(20f, 9f), CornerRadius(3f)); drawRoundRect(Color(0xFFE0B27C), Offset(-7.6f, -19.6f), Size(15.2f, 4.6f), CornerRadius(2f))
                drawLine(Color.White, Offset(-12f, 2f), Offset(-12f, 9f), 3f, StrokeCap.Round)
            }
            Souvenir.DANGO -> rotate(28f, Offset.Zero) {
                drawLine(Color(0xFFB98A55), Offset(0f, -20f), Offset(0f, 22f), 3.6f, StrokeCap.Round)
                for ((y, c) in listOf(9f to Color(0xFFB9DDA0), -3f to Color(0xFFFFFDF6), -15f to Color(0xFFFFB3C9))) inked(oval(0f, y, 9.4f, 7.8f), c, Color(0xFF9A7568), 2.6f)
            }
            Souvenir.SHELL -> shell()
            Souvenir.BOTTLE -> rotate(24f, Offset.Zero) {
                val l = Color(0xFF4F97A5)
                val b = Path().apply { moveTo(-4.5f, -15f); lineTo(4.5f, -15f); lineTo(4.5f, -7f); cubicTo(12f, -4f, 12f, 0f, 12f, 4f); lineTo(12f, 16f); quadraticTo(12f, 21f, 7f, 21f); lineTo(-7f, 21f); quadraticTo(-12f, 21f, -12f, 16f); lineTo(-12f, 4f); cubicTo(-12f, 0f, -12f, -4f, -4.5f, -7f); close() }
                drawPath(b, Color(0xFFCDF1F2)); drawRoundRect(Color(0xFFFFF7DE), Offset(-6.5f, 1f), Size(13f, 16f), CornerRadius(3f)); drawHeart(Offset(0f, 9f), 4f, Color(0xFFFF8E9E)); drawPath(b, l, style = pen(3f))
                drawRoundRect(Color(0xFFC98F58), Offset(-5f, -22f), Size(10f, 8f), CornerRadius(2.5f))
            }
            Souvenir.SNOWGLOBE -> {
                val g = oval(0f, -4f, 18f, 17f)
                drawPath(g, Color(0xFFCFE4FB)); clipPath(g) { drawOval(Color.White, Offset(-22f, 4f), Size(44f, 18f)); drawCircle(Color.White, 7f, Offset(0f, 3f)); drawCircle(Color.White, 5f, Offset(0f, -6f)); drawCircle(InkBrown, 1f, Offset(-1.8f, -6.6f)); drawCircle(InkBrown, 1f, Offset(1.8f, -6.6f)); drawLine(Color(0xFFF2707F), Offset(-4f, -1.6f), Offset(4f, -1.6f), 2.6f, StrokeCap.Round); for ((x, y) in listOf(-10f to -10f, 9f to -13f, 12f to -3f, -12f to 0f, -3f to -16f)) drawCircle(Color.White, 1.7f, Offset(x, y)) }
                drawPath(g, Color(0xFF6D8DB8), style = pen(3f)); inked(Path().apply { moveTo(-14f, 11f); lineTo(14f, 11f); lineTo(17f, 21f); lineTo(-17f, 21f); close() }, Color(0xFFE4959E), Color(0xFF9A4A58), 2.8f)
            }
            Souvenir.MITTEN -> rotate(-12f, Offset.Zero) {
                val l = Color(0xFFA6404F)
                inked(Path().apply { moveTo(-11f, 8f); lineTo(-13f, -8f); cubicTo(-13f, -24f, 9f, -24f, 9f, -8f); lineTo(9f, -4f); cubicTo(14f, -11f, 22f, -6f, 17f, 1f); quadraticTo(13f, 6f, 9f, 8f); close() }, Color(0xFFFF8590), l)
                drawRoundRect(l, Offset(-14f, 6f), Size(26f, 14f), CornerRadius(5f)); drawRoundRect(Color(0xFFFFFBF6), Offset(-11.2f, 8.8f), Size(20.4f, 8.4f), CornerRadius(3f)); drawStar(Offset(-2f, -8f), 7f, Color.White)
            }
            Souvenir.DUCK -> duck()
            Souvenir.EGG -> {
                val e = Path().apply { moveTo(0f, -21f); cubicTo(12f, -21f, 17f, -4f, 17f, 4f); cubicTo(17f, 14f, 9f, 20f, 0f, 20f); cubicTo(-9f, 20f, -17f, 14f, -17f, 4f); cubicTo(-17f, -4f, -12f, -21f, 0f, -21f); close() }
                inked(e, Color(0xFFFFF1DC), Color(0xFFAF835E)); for (x in listOf(-6f, 0f, 6f)) drawPath(Path().apply { moveTo(x, 3f); cubicTo(x + 3f, 0f, x - 3f, -4f, x, -8f) }, Color(0xFFE88A72), style = pen(2.4f)); drawArc(Color(0xFFE88A72), 0f, 180f, false, Offset(-10f, 0f), Size(20f, 11f), style = pen(2.6f))
            }
            Souvenir.COMET -> {
                for ((d, w) in listOf(-7f to 3f, 0f to 5f, 7f to 3f)) drawLine(Brush.linearGradient(listOf(Color(0x00B9A6F2), Color(0xFFB9A6F2)), Offset(-22f, -20f), Offset(4f, 6f)), Offset(-20f + d, -18f - d), Offset(4f + d, 6f - d), w, StrokeCap.Round)
                translate(6f, 7f) { val p = Path().apply { for (i in 0 until 10) { val a = i * 0.62832f - 1.5708f; val r = if (i % 2 == 0) 15f else 7.6f; if (i == 0) moveTo(cos(a) * r, sin(a) * r) else lineTo(cos(a) * r, sin(a) * r) }; close() }; inked(p, Color(0xFFFFE27A), Color(0xFF9A7A2A)); drawCircle(InkBrown, 1.4f, Offset(-3f, 0f)); drawCircle(InkBrown, 1.4f, Offset(3f, 0f)) }
            }
        }
    }
}

/** 엽서 속 풍경과 그때의 펫. 여행지마다 자세가 다르다. */
fun DrawScope.drawPostcard(p: Postcard) {
    drawPlace(p.place)
    val pose = when (p.place) {
        Place.BERRY -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.CHEW, armL = 0.2f, blush = 1f)
        Place.BLOSSOM -> PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.SMALL_O, lookY = -0.8f, tilt = 4f)
        Place.BEACH -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, lift = 12f)
        Place.SNOW -> PetPose(mouth = Mouth.OPEN, lookX = -0.8f, armL = 0.9f, blush = 1f)
        Place.SPRING -> PetPose(eyes = Eyes.CLOSED, mouth = Mouth.SMILE, blush = 1f, squash = 0.08f)
        Place.STARS -> PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OMEGA, lookY = -1f, lookX = 0.4f)
    }
    val k = maxOf(size.width / CARD_W, size.height / CARD_H)
    val foot = if (p.place == Place.SPRING) 0.99f else 0.93f
    drawPet(p.species, p.stage, pose, Offset(size.width * 0.5f, size.height / 2 + CARD_H * k * (foot - 0.5f)), k * 0.74f, p.worn[Slot.HAT], p.worn[Slot.NECK], p.worn[Slot.FACE], form = p.form)
    drawPlace(p.place, front = true)
}
