package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.kokomasoft.mongle.core.Form
import kotlin.math.cos
import kotlin.math.sin

private fun c(v: Long) = Color(v)

/** 어른 모습마다의 색. 눈과 입이 잘 보이도록 몸은 모두 밝거나 중간 밝기로 둔다. */
fun formColors(f: Form): PetColors = when (f) {
    Form.CAT_CUDDLY -> PetColors(c(0xFFFFF4F4), c(0xFFFFDCE0), c(0xFFFFB9C3), c(0xFFC4657A), c(0xFFFF8FA0), c(0xFFFFFFFF))
    Form.CAT_PLAYFUL -> PetColors(c(0xFFFFEBC8), c(0xFFFFD08A), c(0xFFF5AC55), c(0xFF9A5A2B), c(0xFFFFF6E6), c(0xFFFFB9A0))
    Form.CAT_FOODIE -> PetColors(c(0xFFFFF6DC), c(0xFFFFE6B5), c(0xFFE9AE66), c(0xFF9C6234), c(0xFFDFA05C), c(0xFFFFCFA0))
    Form.CAT_CHATTY -> PetColors(c(0xFFD9D8F8), c(0xFFB4B4EA), c(0xFF8F8FD2), c(0xFF55549A), c(0xFF8482CB), c(0xFFFFD6E8))
    Form.BUNNY_CUDDLY -> PetColors(c(0xFFFFF8FA), c(0xFFFFE4EE), c(0xFFFFC2D8), c(0xFFC46B8F), c(0xFFFFFFFF), c(0xFFFF8FB6))
    Form.BUNNY_PLAYFUL -> PetColors(c(0xFFFFFBDC), c(0xFFFFEE9E), c(0xFFF8CF55), c(0xFFA97A20), c(0xFFFFFFFF), c(0xFFFFB45E))
    Form.BUNNY_FOODIE -> PetColors(c(0xFFFFE6CB), c(0xFFFFC48C), c(0xFFF79C55), c(0xFFAF5C26), c(0xFFFFF3E2), c(0xFFFF8F5A))
    Form.BUNNY_CHATTY -> PetColors(c(0xFFF7FCFF), c(0xFFD8EDFF), c(0xFFADD4F7), c(0xFF5C87B8), c(0xFFFFFFFF), c(0xFFFFC2D2))
    Form.BEAR_CUDDLY -> PetColors(c(0xFFFFEFE4), c(0xFFFFD0BA), c(0xFFFFAB93), c(0xFFB8604F), c(0xFFFFF7F0), c(0xFFFF9D94))
    Form.BEAR_PLAYFUL -> PetColors(c(0xFFFFF3B8), c(0xFFFFDE68), c(0xFFF3BB32), c(0xFF7B5420), c(0xFFFFF8E0), c(0xFFFFB66B))
    Form.BEAR_FOODIE -> PetColors(c(0xFFD9AC8C), c(0xFFC08A68), c(0xFF9C6547), c(0xFF603A28), c(0xFFF8E3CC), c(0xFFEDBE9C))
    Form.BEAR_CHATTY -> PetColors(c(0xFFF0F2FF), c(0xFFCDD4F1), c(0xFFA5B0DD), c(0xFF5D689F), c(0xFFFFFBEA), c(0xFFFFE9A6))
    Form.DINO_CUDDLY -> PetColors(c(0xFFFFEDF7), c(0xFFFFCDE6), c(0xFFF5A5D0), c(0xFFB15A8B), c(0xFFE8F6FF), c(0xFF9FD8F7))
    Form.DINO_PLAYFUL -> PetColors(c(0xFFFFE3CB), c(0xFFFFB792), c(0xFFF58A66), c(0xFFA84636), c(0xFFFFF0C2), c(0xFFFF6B4F))
    Form.DINO_FOODIE -> PetColors(c(0xFFDDF5C2), c(0xFFAEDF8E), c(0xFF7DC06B), c(0xFF3F7D45), c(0xFFFF9A9A), c(0xFFFF7B83))
    Form.DINO_CHATTY -> PetColors(c(0xFFE6F8FF), c(0xFFB3E3FA), c(0xFF84C6EE), c(0xFF3F7FA8), c(0xFFFFFFFF), c(0xFFFFFFFF))
}

private fun pen(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
private fun DrawScope.inked(p: Path, fill: Color, line: Color, w: Float = 3f) { drawPath(p, fill); drawPath(p, line, style = pen(w)) }

/** 몸 위의 무늬. 몸 실루엣 안에서만 그려진다. */
internal fun DrawScope.drawFormMarks(f: Form, col: PetColors, w: Float, h: Float) {
    fun stripe(x: Float, y: Float, len: Float, deg: Float, color: Color, width: Float = 7f) = rotate(deg, Offset(x, y)) {
        drawLine(color, Offset(x, y - len / 2), Offset(x, y + len / 2), width, StrokeCap.Round)
    }
    when (f) {
        Form.CAT_CUDDLY -> Unit
        Form.CAT_PLAYFUL -> {
            val s = c(0xFFB06A33)
            stripe(0f, -h * 0.94f, 24f, 0f, s); stripe(-w * 0.20f, -h * 0.93f, 17f, -12f, s); stripe(w * 0.20f, -h * 0.93f, 17f, 12f, s)
            for (k in listOf(-1f, 1f)) { stripe(k * w * 0.93f, -h * 0.32f, 24f, 82f * k, s); stripe(k * w * 0.95f, -h * 0.20f, 20f, 86f * k, s) }
        }
        Form.CAT_FOODIE -> {
            drawRect(Brush.verticalGradient(listOf(c(0x00B9702F), c(0x99B9702F)), -h * 0.24f, 0f), Offset(-w * 1.2f, -h * 0.24f), Size(w * 2.4f, h * 0.26f))
            for (x in listOf(-0.34f, 0f, 0.34f)) stripe(x * w, -h * 0.14f, 16f, 24f, c(0x88A05A26), 5f)
        }
        Form.CAT_CHATTY, Form.BEAR_CHATTY -> for ((x, y, r) in listOf(Triple(-0.62f, -0.70f, 6f), Triple(0.70f, -0.62f, 5f), Triple(-0.78f, -0.26f, 5f), Triple(0.66f, -0.20f, 6.5f), Triple(-0.10f, -0.13f, 5f))) {
            drawStar(Offset(x * w, y * h), r, c(0xFFFFF3B4))
        }
        Form.BUNNY_CUDDLY, Form.DINO_CUDDLY -> for ((x, y, d) in listOf(Triple(-0.70f, -0.24f, 30f), Triple(0.72f, -0.30f, -25f), Triple(0.52f, -0.13f, 50f), Triple(-0.46f, -0.12f, -40f))) {
            if (f == Form.DINO_CUDDLY) drawCircle(c(0x99FFFFFF), 7f, Offset(x * w, y * h))
            else rotate(d, Offset(x * w, y * h)) { drawOval(c(0xFFFF9FC2), Offset(x * w - 4f, y * h - 7f), Size(8f, 14f)) }
        }
        Form.BUNNY_PLAYFUL -> for (k in listOf(-1f, 1f)) translate(k * w * 0.80f, -h * 0.26f) { drawPath(bolt(0.55f), c(0xFFFFA63D)) }
        Form.BUNNY_FOODIE -> for ((x, y) in listOf(-0.82f to -0.34f, 0.82f to -0.38f, -0.78f to -0.18f, 0.80f to -0.20f)) {
            drawLine(c(0xFFD9732F), Offset(x * w - 6f, y * h), Offset(x * w + 6f, y * h), 4f, StrokeCap.Round)
        }
        Form.BUNNY_CHATTY, Form.DINO_CHATTY -> for ((x, y, r) in listOf(Triple(-0.72f, -0.20f, 11f), Triple(0.74f, -0.26f, 10f))) {
            for ((dx, dy, k) in listOf(Triple(-9f, 2f, 0.7f), Triple(0f, -3f, 1f), Triple(10f, 2f, 0.75f))) drawCircle(Color.White, r * k, Offset(x * w + dx, y * h + dy))
        }
        Form.BEAR_CUDDLY -> drawHeart(Offset(0f, -h * 0.13f), 11f, c(0xFFFF9D94))
        Form.BEAR_PLAYFUL -> for (y in listOf(-0.115f, 0.0f)) {
            drawPath(Path().apply { moveTo(-w * 1.1f, h * y - 7f); quadraticTo(0f, h * y + 7f, w * 1.1f, h * y - 7f) }, c(0xFF7B5420), style = Stroke(8f))
        }
        Form.BEAR_FOODIE -> {
            // 머리 위로 흘러내린 초콜릿
            drawPath(Path().apply {
                moveTo(-w, -h * 1.1f); lineTo(w, -h * 1.1f); lineTo(w * 0.86f, -h * 0.72f)
                cubicTo(w * 0.74f, -h * 0.60f, w * 0.66f, -h * 0.84f, w * 0.48f, -h * 0.82f)
                cubicTo(w * 0.34f, -h * 0.80f, w * 0.32f, -h * 0.66f, w * 0.20f, -h * 0.70f)
                cubicTo(w * 0.08f, -h * 0.74f, w * 0.06f, -h * 0.86f, -w * 0.10f, -h * 0.84f)
                cubicTo(-w * 0.28f, -h * 0.82f, -w * 0.30f, -h * 0.70f, -w * 0.44f, -h * 0.72f)
                cubicTo(-w * 0.60f, -h * 0.74f, -w * 0.62f, -h * 0.62f, -w * 0.86f, -h * 0.70f)
                close()
            }, c(0xFF73452F))
            rotate(-32f, Offset(-w * 0.44f, -h * 0.86f)) { drawOval(Color.White.copy(alpha = 0.55f), Offset(-w * 0.44f - 12f, -h * 0.86f - 4f), Size(24f, 8f)) }
        }
        Form.DINO_PLAYFUL -> for (k in listOf(-1f, 1f)) for ((i, y) in listOf(0.18f, 0.32f).withIndex()) {
            stripe(k * w * 0.92f, -h * y, 18f - i * 4f, 74f * k, col.inner, 6f)
        }
        Form.DINO_FOODIE -> for (k in listOf(-0.84f, -0.60f, 0.60f, 0.84f)) {
            drawPath(Path().apply {
                moveTo(k * w * 0.62f, -h)
                cubicTo(k * w * 1.05f, -h * 0.84f, k * w * 0.92f, -h * 0.66f, k * w * 1.14f, -h * 0.52f)
            }, c(0xFF4F9A55), style = pen(6f))
            if (kotlin.math.abs(k) < 0.7f) drawOval(c(0xFF57302E), Offset(k * w * 0.42f - 2f, -h * 0.12f - 3f), Size(4f, 6f))
        }
    }
}

private fun bolt(k: Float) = Path().apply {
    moveTo(5f * k, -22f * k); lineTo(-12f * k, 3f * k); lineTo(-1f * k, 3f * k); lineTo(-6f * k, 22f * k); lineTo(12f * k, -5f * k); lineTo(1f * k, -5f * k); close()
}

private fun leaf(len: Float, wide: Float) = Path().apply { moveTo(0f, 0f); cubicTo(-wide, -len * 0.4f, -wide * 0.7f, -len * 0.9f, 0f, -len); cubicTo(wide * 0.7f, -len * 0.9f, wide, -len * 0.4f, 0f, 0f); close() }

/** 정수리의 작은 장식. 모자를 쓰면 가려진다. */
internal fun DrawScope.drawFormTopper(f: Form, h: Float) = translate(0f, -h) {
    val green = c(0xFF93D183); val greenLine = c(0xFF4E8F4A)
    when (f) {
        Form.CAT_CUDDLY -> { for (a in listOf(-74f, -37f, 37f, 74f, 0f)) rotate(a, Offset(0f, -1f)) { inked(leaf(21f, 7f), green, greenLine, 2.6f) }; drawCircle(green, 5f, Offset(0f, -1f)) }
        Form.CAT_PLAYFUL -> Unit
        Form.CAT_FOODIE -> rotate(-9f, Offset.Zero) {
            drawRoundRect(c(0xFFC79A2E), Offset(-17f, -13f), Size(34f, 19f), CornerRadius(6f))
            drawRoundRect(c(0xFFFFE788), Offset(-14.4f, -10.4f), Size(28.8f, 13.8f), CornerRadius(4f))
            drawLine(Color.White, Offset(-9f, -6f), Offset(-1f, -6f), 3f, StrokeCap.Round)
        }
        Form.CAT_CHATTY -> translate(0f, -13f) { drawStar(Offset.Zero, 18f, c(0xFF8A6B1E)); drawStar(Offset.Zero, 13.5f, c(0xFFFFE27A)) }
        Form.BUNNY_CUDDLY -> translate(0f, -3f) { blossom(11f) }
        Form.BUNNY_PLAYFUL -> translate(0f, -17f) { rotate(8f, Offset.Zero) { inked(bolt(1f), c(0xFFFFC23D), c(0xFFA06A12)) } }
        Form.BUNNY_FOODIE -> for (a in listOf(-34f, 34f, 0f)) rotate(a, Offset(0f, 4f)) { translate(0f, 4f) { inked(leaf(30f, 8f), green, greenLine, 2.8f) } }
        Form.BUNNY_CHATTY, Form.DINO_CHATTY -> translate(0f, if (f == Form.DINO_CHATTY) -13f else -9f) {
            val p = listOf(Triple(-13f, 3f, 8f), Triple(0f, -3f, 11f), Triple(13f, 3f, 8f))
            for ((x, y, r) in p) drawCircle(c(0xFF6B94BF), r + 2.6f, Offset(x, y)); for ((x, y, r) in p) drawCircle(Color.White, r, Offset(x, y))
        }
        Form.BEAR_CUDDLY -> { drawLine(c(0xFF8B5A3C), Offset(0f, 3f), Offset(1f, -12f), 5f, StrokeCap.Round); translate(1f, -9f) { rotate(58f, Offset.Zero) { inked(leaf(27f, 9f), green, greenLine, 2.8f) } } }
        Form.BEAR_PLAYFUL -> for (k in listOf(-1f, 1f)) {
            drawPath(Path().apply { moveTo(k * 9f, 4f); quadraticTo(k * 11f, -18f, k * 23f, -24f) }, c(0xFF7B5420), style = pen(3.6f)); drawCircle(c(0xFF7B5420), 6f, Offset(k * 24f, -25f)); drawCircle(c(0xFFFFB66B), 3f, Offset(k * 24f, -25f))
        }
        Form.BEAR_FOODIE -> { drawCircle(c(0xFFB23347), 9f, Offset(0f, -7f)); drawCircle(c(0xFFFF7081), 6.4f, Offset(0f, -7f)); drawCircle(Color.White, 1.8f, Offset(-2.4f, -9.6f)); drawPath(Path().apply { moveTo(0f, -14f); quadraticTo(2f, -23f, 9f, -25f) }, greenLine, style = pen(3f)) }
        Form.BEAR_CHATTY -> translate(0f, -14f) {
            fun o(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(Offset(x, y), r)) }
            rotate(-24f, Offset.Zero) { inked(Path.combine(PathOperation.Difference, o(0f, 0f, 14f), o(7f, -4f, 11.5f)), c(0xFFFFE27A), c(0xFF9A7A2A)) }
        }
        Form.DINO_CUDDLY -> translate(0f, -20f) { drawHeart(Offset.Zero, 14.5f, c(0xFFB15A8B)); drawHeart(Offset.Zero, 11f, c(0xFFFF8DB9)) }
        Form.DINO_PLAYFUL -> translate(0f, -10f) {
            fun flame(k: Float) = Path().apply { moveTo(0f, 8f * k); cubicTo(-17f * k, 6f * k, -14f * k, -10f * k, -5f * k, -15f * k); cubicTo(-5f * k, -20f * k, 0f, -26f * k, 3f * k, -30f * k); cubicTo(4f * k, -20f * k, 17f * k, -12f * k, 14f * k, -1f * k); cubicTo(12f * k, 6f * k, 6f * k, 8f * k, 0f, 8f * k); close() }
            inked(flame(1f), c(0xFFFF7A4F), c(0xFFA83A2A)); drawPath(flame(0.52f), c(0xFFFFDF75))
        }
        Form.DINO_FOODIE -> translate(0f, -12f) { drawPath(Path().apply { moveTo(0f, 6f); cubicTo(-3f, -10f, 12f, -14f, 12f, -5f); cubicTo(11f, 1f, 4f, -1f, 7f, -7f) }, greenLine, style = pen(4f)) }
    }
}

/** 다섯 장 꽃잎. */
internal fun DrawScope.blossom(r: Float, petal: Color = c(0xFFFFB6D0), line: Color = c(0xFFC46B8F)) {
    for (pass in 0..1) for (i in 0..4) {
        val a = i * 1.2566f - 1.5708f
        drawCircle(if (pass == 0) line else petal, if (pass == 0) r * 0.62f + 2.2f else r * 0.62f, Offset(cos(a) * r * 0.72f, sin(a) * r * 0.72f))
    }
    drawCircle(c(0xFFFFE27A), r * 0.36f, Offset.Zero)
}

/** 아직 만나지 못한 모습의 그림자. */
fun DrawScope.drawFormShadow(f: Form, center: Offset, unit: Float) {
    val layer = androidx.compose.ui.graphics.Paint().apply { colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(c(0xFFD9C3B8), androidx.compose.ui.graphics.BlendMode.SrcIn) }
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size).inflate(size.maxDimension), layer)
    drawPet(f.species, com.kokomasoft.mongle.core.Stage.ADULT, PetPose(), center, unit, shadow = false, form = f)
    drawContext.canvas.restore()
}
