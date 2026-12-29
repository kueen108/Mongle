package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.kokomasoft.mongle.core.Accessory

private fun pen(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.inked(p: Path, fill: Color, line: Color, width: Float = 3f) {
    drawPath(p, fill)
    drawPath(p, line, style = pen(width))
}

/** 머리 꼭대기 근처에 모자를 얹는다. 좌표계는 펫 좌표. */
fun DrawScope.drawHatAccessory(a: Accessory, w: Float, h: Float) {
    when (a) {
        Accessory.SPROUT -> translate(0f, -h + 2f) { sprout() }
        Accessory.RIBBON -> translate(-w * 0.42f, -h * 0.93f) { rotate(-20f, Offset.Zero) { ribbon(1f) } }
        Accessory.FLOWER -> translate(-w * 0.44f, -h * 0.90f) { daisy(1f) }
        Accessory.BERET -> translate(-w * 0.12f, -h + 5f) { rotate(-9f, Offset.Zero) { beret() } }
        Accessory.STRAWBERRY -> translate(0f, -h + 10f) { strawberryHat() }
        Accessory.CROWN -> translate(0f, -h + 5f) { crown() }
        Accessory.NIGHTCAP -> translate(-2f, -h + 13f) { nightcap() }
        Accessory.STRAW -> translate(0f, -h + 9f) { strawHat() }
        Accessory.PARTY -> translate(-w * 0.10f, -h + 5f) { rotate(-8f, Offset.Zero) { partyHat() } }
        Accessory.FROG -> translate(0f, -h + 12f) { frogHat() }
        Accessory.SANTA -> translate(-2f, -h + 12f) { santaHat() }
        Accessory.HEADPHONE -> headphone(w, h)
        else -> Unit
    }
}

fun DrawScope.drawNeckAccessory(a: Accessory, w: Float, h: Float) {
    val y = -h * 0.235f
    when (a) {
        Accessory.SCARF -> {
            val line = Color(0xFFB4504F)
            val red = Color(0xFFF58A86)
            val band = Path().apply {
                moveTo(-w * 0.99f, y - 8f)
                quadraticTo(0f, y + 16f, w * 0.99f, y - 8f)
                quadraticTo(w * 1.06f, y + 4f, w * 0.99f, y + 11f)
                quadraticTo(0f, y + 36f, -w * 0.99f, y + 11f)
                quadraticTo(-w * 1.06f, y + 4f, -w * 0.99f, y - 8f)
                close()
            }
            val tail = Path().apply {
                moveTo(w * 0.34f, y + 12f)
                lineTo(w * 0.62f, y + 9f)
                lineTo(w * 0.68f, y + 37f)
                quadraticTo(w * 0.54f, y + 43f, w * 0.38f, y + 40f)
                close()
            }
            inked(tail, red, line)
            inked(band, red, line)
            clipPath(band) {
                for (i in -3..3) {
                    val x = i * w * 0.31f
                    drawLine(Color(0xFFFFE3DC), Offset(x, y - 6f), Offset(x + 5f, y + 36f), 6f)
                }
            }
            drawPath(band, line, style = pen(3f))
        }
        Accessory.BELL -> {
            drawPath(Path().apply {
                moveTo(-w * 0.99f, y)
                quadraticTo(0f, y + 27f, w * 0.99f, y)
            }, Color(0xFFE0647A), style = pen(8f))
            val o = Offset(0f, y + 21f)
            drawCircle(Color(0xFFB57B22), 11.5f, o)
            drawCircle(Color(0xFFFFD35C), 9f, o)
            drawCircle(Color.White.copy(alpha = 0.8f), 2.4f, Offset(o.x - 3f, o.y - 3.6f))
            drawLine(Color(0xFFB57B22), Offset(o.x, o.y + 1f), Offset(o.x, o.y + 7f), 2.6f, StrokeCap.Round)
            drawCircle(Color(0xFFB57B22), 2.4f, Offset(o.x, o.y + 1f))
        }
        Accessory.BOWTIE -> translate(0f, y + 19f) { bowtie() }
        Accessory.PEARLS -> for (pass in 0..1) for (i in -5..5) {
            val t = i / 5f
            val o = Offset(t * w * 0.9f, y + 15f * (1 - t * t) + 1f)
            val r = 6.2f + 1.6f * (1 - t * t)
            if (pass == 0) drawCircle(Color(0xFFA792B8), r + 2.2f, o)
            else { drawCircle(Color(0xFFFFFBFF), r, o); drawCircle(Color(0xFFE9DDF4), r * 0.5f, Offset(o.x + r * 0.25f, o.y + r * 0.3f)); drawCircle(Color.White, r * 0.28f, Offset(o.x - r * 0.3f, o.y - r * 0.35f)) }
        }
        else -> Unit
    }
}

fun DrawScope.drawFaceAccessory(a: Accessory, gap: Float, eyeY: Float, dx: Float, dy: Float) {
    if (a == Accessory.SUNGLASSES || a == Accessory.HEARTS) return translate(dx, eyeY + dy) { shades(a == Accessory.HEARTS, gap) }
    if (a != Accessory.GLASSES) return
    translate(dx, eyeY + dy) {
        val c = Color(0xFF7B5A4A)
        for (s in listOf(-1f, 1f)) {
            drawCircle(Color.White.copy(alpha = 0.18f), 21f, Offset(s * gap, 0f))
            drawCircle(c, 21f, Offset(s * gap, 0f), style = Stroke(3.6f))
            drawLine(Color.White.copy(alpha = 0.8f), Offset(s * gap + 9f, -13f), Offset(s * gap + 14f, -7f), 3f, StrokeCap.Round)
        }
        drawPath(Path().apply {
            moveTo(-gap + 21f, -3f)
            quadraticTo(0f, -9f, gap - 21f, -3f)
        }, c, style = pen(3.6f))
    }
}

private fun DrawScope.sprout() {
    val line = Color(0xFF4E8F4A)
    drawPath(Path().apply { moveTo(0f, 0f); quadraticTo(-2f, -10f, 0f, -19f) }, line, style = pen(4.4f))
    for (s in listOf(-1f, 1f)) {
        val leaf = Path().apply {
            moveTo(0f, -18f)
            cubicTo(s * 5f, -34f, s * 22f, -37f, s * 29f, -30f)
            cubicTo(s * 27f, -17f, s * 12f, -11f, 0f, -18f)
            close()
        }
        inked(leaf, Color(0xFF9BDC83), line)
        drawLine(Color(0xFFD5F5C5), Offset(s * 8f, -22f), Offset(s * 18f, -27f), 2.4f, StrokeCap.Round)
    }
}

fun DrawScope.ribbon(k: Float) {
    val line = Color(0xFFB03E55)
    val red = Color(0xFFFF7C8E)
    for (s in listOf(-1f, 1f)) {
        inked(Path().apply {
            moveTo(0f, 0f)
            cubicTo(s * 10f * k, -17f * k, s * 25f * k, -20f * k, s * 28f * k, -13f * k)
            cubicTo(s * 31f * k, -4f * k, s * 31f * k, 6f * k, s * 27f * k, 13f * k)
            cubicTo(s * 22f * k, 18f * k, s * 9f * k, 12f * k, 0f, 0f)
            close()
        }, red, line)
        drawLine(line.copy(alpha = 0.6f), Offset(s * 9f * k, 0f), Offset(s * 17f * k, -3f * k), 2.4f * k, StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.6f), 2.4f * k, Offset(s * 21f * k, -10f * k))
    }
    drawRoundRect(line, Offset(-8.5f * k, -9f * k), Size(17f * k, 18f * k), CornerRadius(7f * k))
    drawRoundRect(Color(0xFFFF97A5), Offset(-6f * k, -6.5f * k), Size(12f * k, 13f * k), CornerRadius(5f * k))
}

fun DrawScope.daisy(k: Float) {
    val line = Color(0xFFD9A7A0)
    for (pass in 0..1) for (i in 0 until 6) rotate(i * 60f, Offset.Zero) {
        if (pass == 0) drawOval(line, Offset(-8.6f * k, -23.6f * k), Size(17.2f * k, 21f * k))
        else drawOval(Color.White, Offset(-6.4f * k, -21.4f * k), Size(12.8f * k, 18f * k))
    }
    drawCircle(Color(0xFFE09A3A), 8.4f * k, Offset.Zero)
    drawCircle(Color(0xFFFFCE58), 6.4f * k, Offset.Zero)
}

private fun DrawScope.beret() {
    val line = Color(0xFF8C3F4C)
    drawLine(line, Offset(2f, -27f), Offset(5f, -36f), 6f, StrokeCap.Round)
    inked(Path().apply {
        moveTo(-40f, 2f)
        cubicTo(-58f, -8f, -44f, -29f, 0f, -29f)
        cubicTo(42f, -29f, 58f, -10f, 42f, 2f)
        quadraticTo(0f, 11f, -40f, 2f)
        close()
    }, Color(0xFFD9707F), line, 3.4f)
    drawPath(Path().apply { moveTo(-30f, -14f); quadraticTo(-19f, -22f, -7f, -22f) }, Color.White.copy(alpha = 0.55f), style = pen(4f))
}

private fun DrawScope.strawberryHat() {
    val line = Color(0xFFB2384B)
    val p = Path().apply {
        moveTo(-50f, 7f)
        cubicTo(-52f, -20f, -26f, -46f, 0f, -47f)
        cubicTo(26f, -46f, 52f, -20f, 50f, 7f)
        quadraticTo(0f, -8f, -50f, 7f)
        close()
    }
    inked(p, Color(0xFFFF6F7F), line, 3.4f)
    for ((x, y) in listOf(-28f to -10f, -9f to -19f, 12f to -14f, 31f to -9f, -18f to -28f, 20f to -29f)) {
        drawOval(Color(0xFFFFE08A), Offset(x - 2f, y - 3f), Size(4f, 6f))
    }
    for (i in -2..2) {
        inked(Path().apply {
            moveTo(-7f, -45f)
            quadraticTo(i * 9f - 4f, -38f, i * 12f, -31f + kotlin.math.abs(i) * -4f)
            quadraticTo(i * 9f + 5f, -41f, 7f, -45f)
            close()
        }, Color(0xFF8FD27A), Color(0xFF4E8F4A), 2.4f)
    }
    drawLine(Color(0xFF4E8F4A), Offset(0f, -46f), Offset(3f, -56f), 5f, StrokeCap.Round)
}

private fun DrawScope.crown() {
    val line = Color(0xFFB57B22)
    inked(Path().apply {
        moveTo(-25f, 2f)
        lineTo(-29f, -24f); lineTo(-14f, -13f); lineTo(0f, -32f); lineTo(14f, -13f); lineTo(29f, -24f); lineTo(25f, 2f)
        quadraticTo(0f, 9f, -25f, 2f)
        close()
    }, Color(0xFFFFD766), line, 3.2f)
    for ((x, y) in listOf(-29f to -25f, 0f to -33f, 29f to -25f)) {
        drawCircle(line, 5.6f, Offset(x, y)); drawCircle(Color(0xFFFF93A2), 3.6f, Offset(x, y))
    }
    drawCircle(Color(0xFFFF7C8E), 4.6f, Offset(0f, -5f))
    drawCircle(Color(0xFF8AD4F5), 3.4f, Offset(-13f, -5f)); drawCircle(Color(0xFF8AD4F5), 3.4f, Offset(13f, -5f))
}

private fun DrawScope.nightcap() {
    val line = Color(0xFF6A78B8)
    val p = Path().apply {
        moveTo(-44f, 0f)
        cubicTo(-38f, -36f, -8f, -56f, 20f, -48f)
        cubicTo(46f, -42f, 62f, -22f, 66f, -4f)
        cubicTo(56f, -16f, 46f, -20f, 38f, -18f)
        cubicTo(42f, -10f, 44f, -4f, 44f, 0f)
        quadraticTo(0f, -12f, -44f, 0f)
        close()
    }
    drawPath(p, Color(0xFFA9B8F0))
    clipPath(p) {
        for ((x, y) in listOf(-20f to -20f, 4f to -34f, 14f to -14f, 38f to -30f)) drawStar(Offset(x, y), 7f, Color(0xFFFFF0B0))
    }
    drawPath(p, line, style = pen(3.4f))
    drawPath(Path().apply { moveTo(-44f, 1f); quadraticTo(0f, -11f, 44f, 1f) }, line, style = pen(17f))
    drawPath(Path().apply { moveTo(-44f, 1f); quadraticTo(0f, -11f, 44f, 1f) }, Color(0xFFF7F8FF), style = pen(11f))
    drawCircle(line, 11.5f, Offset(67f, 1f)); drawCircle(Color(0xFFF7F8FF), 8.6f, Offset(67f, 1f))
}

/** 상점과 옷장에서 쓰는 낱개 그림. */
fun DrawScope.drawAccessoryIcon(a: Accessory, center: Offset, unit: Float) {
    translate(center.x, center.y) {
        drawContext.transform.scale(unit, unit, Offset.Zero)
        when (a) {
            Accessory.SPROUT -> translate(0f, 18f) { sprout() }
            Accessory.RIBBON -> ribbon(1f)
            Accessory.FLOWER -> daisy(1.1f)
            Accessory.BERET -> translate(0f, 14f) { beret() }
            Accessory.STRAWBERRY -> translate(0f, 24f) { strawberryHat() }
            Accessory.CROWN -> translate(0f, 14f) { crown() }
            Accessory.NIGHTCAP -> translate(-8f, 24f) { nightcap() }
            Accessory.SCARF -> translate(0f, 5f) { drawNeckAccessory(a, 40f, 60f) }
            Accessory.BELL -> translate(0f, 2f) { drawNeckAccessory(a, 36f, 40f) }
            Accessory.GLASSES, Accessory.SUNGLASSES, Accessory.HEARTS -> drawFaceAccessory(a, 25f, 0f, 0f, 0f)
            Accessory.STRAW -> translate(0f, 12f) { strawHat() }
            Accessory.PARTY -> translate(0f, 24f) { partyHat() }
            Accessory.FROG -> translate(0f, 22f) { frogHat() }
            Accessory.SANTA -> translate(-8f, 22f) { santaHat() }
            Accessory.HEADPHONE -> translate(0f, 42f) { headphone(40f, 56f) }
            Accessory.BOWTIE -> bowtie()
            Accessory.PEARLS -> translate(0f, 2f) { drawNeckAccessory(a, 40f, 40f) }
        }
    }
}

private fun DrawScope.strawHat() {
    val line = Color(0xFFA9772E)
    val crown = Path().apply { moveTo(-32f, 0f); cubicTo(-34f, -30f, -18f, -39f, 0f, -39f); cubicTo(18f, -39f, 34f, -30f, 32f, 0f); close() }
    inked(crown, Color(0xFFFFE1A0), line, 3.2f)
    clipPath(crown) {
        for (y in listOf(-31f, -22f)) drawPath(Path().apply { moveTo(-34f, y + 4f); quadraticTo(0f, y - 4f, 34f, y + 4f) }, Color(0xFFE9BE6C), style = pen(2.4f))
        drawPath(Path().apply { moveTo(-36f, -5f); quadraticTo(0f, -13f, 36f, -5f) }, Color(0xFFF4808D), style = pen(11f))
    }
    val brim = Path().apply { moveTo(-58f, 3f); cubicTo(-46f, -10f, 46f, -10f, 58f, 3f); cubicTo(44f, 12f, -44f, 12f, -58f, 3f); close() }
    inked(brim, Color(0xFFFFE9B8), line, 3.2f)
}

private fun DrawScope.partyHat() {
    val p = Path().apply { moveTo(-26f, 2f); lineTo(-3f, -50f); quadraticTo(0f, -54f, 3f, -50f); lineTo(26f, 2f); quadraticTo(0f, 11f, -26f, 2f); close() }
    drawPath(p, Color(0xFFA6DDF5))
    clipPath(p) { for ((i, col) in listOf(Color(0xFFFFE17F), Color(0xFFFF9FB4), Color(0xFFFFE17F)).withIndex()) drawLine(col, Offset(-34f, -2f - i * 17f), Offset(34f, -16f - i * 17f), 7f) }
    drawPath(p, Color(0xFF4F89AB), style = pen(3.2f))
    for (pass in 0..1) for (i in 0..4) { val a = i * 1.2566f; drawCircle(if (pass == 0) Color(0xFFB5556B) else Color(0xFFFF9FB4), if (pass == 0) 7.4f else 5.2f, Offset(kotlin.math.cos(a) * 5f, -53f + kotlin.math.sin(a) * 5f)) }
}

private fun DrawScope.frogHat() {
    val line = Color(0xFF4A8A4C); val green = Color(0xFFA2DD8C)
    for (s in listOf(-1f, 1f)) { drawCircle(line, 15.5f, Offset(s * 24f, -38f)); drawCircle(green, 12.4f, Offset(s * 24f, -38f)) }
    inked(Path().apply { moveTo(-50f, 5f); cubicTo(-52f, -24f, -28f, -43f, 0f, -43f); cubicTo(28f, -43f, 52f, -24f, 50f, 5f); quadraticTo(0f, -10f, -50f, 5f); close() }, green, line, 3.4f)
    for (s in listOf(-1f, 1f)) { drawCircle(green, 11f, Offset(s * 24f, -36f)); drawCircle(Color.White, 8.4f, Offset(s * 24f, -39f)); drawCircle(InkBrown, 4.8f, Offset(s * 23f, -38.4f)); drawCircle(Color.White, 1.6f, Offset(s * 23f - 1.6f, -40.4f)) }
    drawPath(Path().apply { moveTo(-11f, -20f); quadraticTo(0f, -12f, 11f, -20f) }, line, style = pen(3f))
    for (s in listOf(-1f, 1f)) drawOval(BlushPink.copy(alpha = 0.6f), Offset(s * 24f - 6f, -21f), Size(12f, 7f))
}

private fun DrawScope.santaHat() {
    val line = Color(0xFFA6303F)
    inked(Path().apply {
        moveTo(-42f, 0f); cubicTo(-34f, -34f, -6f, -56f, 20f, -48f); cubicTo(46f, -42f, 62f, -22f, 64f, -4f)
        cubicTo(54f, -16f, 46f, -20f, 38f, -18f); cubicTo(42f, -10f, 44f, -4f, 44f, 0f); quadraticTo(0f, -12f, -42f, 0f); close()
    }, Color(0xFFFF6A73), line, 3.4f)
    val band = Path().apply { moveTo(-43f, 1f); quadraticTo(0f, -11f, 44f, 1f) }
    drawPath(band, Color(0xFFB9A7A2), style = pen(19f)); drawPath(band, Color(0xFFFFFDFB), style = pen(13f))
    drawCircle(Color(0xFFB9A7A2), 11.5f, Offset(65f, 1f)); drawCircle(Color(0xFFFFFDFB), 8.6f, Offset(65f, 1f))
}

/** 머리띠가 정수리를 지나고 귀마개가 몸 양옆에 붙는다. */
private fun DrawScope.headphone(w: Float, h: Float) {
    val line = Color(0xFF6A5AA6)
    val band = Path().apply { moveTo(-w * 0.93f, -h * 0.56f); cubicTo(-w * 0.98f, -h * 1.18f, w * 0.98f, -h * 1.18f, w * 0.93f, -h * 0.56f) }
    drawPath(band, line, style = pen(12f)); drawPath(band, Color(0xFFCFC2F7), style = pen(6.4f))
    for (s in listOf(-1f, 1f)) {
        val x = s * w * 0.95f
        drawRoundRect(line, Offset(x - 13f, -h * 0.60f - 20f), Size(26f, 40f), androidx.compose.ui.geometry.CornerRadius(13f))
        drawRoundRect(Color(0xFFFFB3C4), Offset(x - 9.8f, -h * 0.60f - 16.8f), Size(19.6f, 33.6f), androidx.compose.ui.geometry.CornerRadius(9.8f))
        drawHeart(Offset(x, -h * 0.60f), 5.5f, Color.White)
    }
}

private fun DrawScope.bowtie() {
    val line = Color(0xFF3E6A9E)
    for (s in listOf(-1f, 1f)) {
        val p = Path().apply { moveTo(0f, 0f); lineTo(s * 25f, -13f); quadraticTo(s * 31f, 0f, s * 25f, 13f); close() }
        drawPath(p, Color(0xFF8CC3F2))
        clipPath(p) { for ((x, y) in listOf(11f to -1f, 20f to -7f, 20f to 6f)) drawCircle(Color.White, 2.6f, Offset(s * x, y)) }
        drawPath(p, line, style = pen(3f))
    }
    drawCircle(line, 8f, Offset.Zero); drawCircle(Color(0xFFB5DAFA), 5.4f, Offset.Zero)
}

private fun DrawScope.shades(hearts: Boolean, gap: Float) {
    val line = if (hearts) Color(0xFFB03E5C) else Color(0xFF2F2A3D)
    // 눈이 비쳐 보여야 표정이 살아 있다.
    val glass = if (hearts) Color(0x66FF8FA8) else Color(0x99403A58)
    for (s in listOf(-1f, 1f)) {
        val p = if (hearts) heartPath(Offset(s * gap, 1f), 21f) else Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(s * gap - 22f, -15f, s * gap + 22f, 18f, androidx.compose.ui.geometry.CornerRadius(8f), androidx.compose.ui.geometry.CornerRadius(8f), androidx.compose.ui.geometry.CornerRadius(17f), androidx.compose.ui.geometry.CornerRadius(17f))) }
        drawPath(p, glass); drawPath(p, line, style = pen(4f))
        drawLine(Color.White.copy(alpha = 0.75f), Offset(s * gap - 10f, -7f), Offset(s * gap - 4f, -11f), 3f, StrokeCap.Round)
    }
    drawLine(line, Offset(-gap + 21f, -6f), Offset(gap - 21f, -6f), 4f, StrokeCap.Round)
}
