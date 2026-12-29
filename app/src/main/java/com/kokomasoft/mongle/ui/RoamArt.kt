package com.kokomasoft.mongle.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawBlanket
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawGlyph
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.core.Doodle
import com.kokomasoft.mongle.core.DoodleReader
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Pt
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * 홈 화면에 나온 펫의 그림. 모두 dp 단위의 화면 좌표로 그린다.
 * 창마다 나눠 그리므로 부르는 쪽이 배율과 창의 위치를 먼저 맞춘다.
 */

private class Crayon(val main: Color, val dark: Color, val light: Color)

private val CRAYONS = listOf(
    Crayon(Color(0xFFFF7D93), Color(0xFFC94F68), Color(0xFFFFB4C0)),
    Crayon(Color(0xFF5FB4F0), Color(0xFF3480BE), Color(0xFFA9DAFB)),
    Crayon(Color(0xFFFFB23E), Color(0xFFC97A16), Color(0xFFFFDB94)),
    Crayon(Color(0xFF8E7BE0), Color(0xFF5F4DB3), Color(0xFFC6BBF5)),
)

private fun pen(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
private fun path(p: List<Pt>, close: Boolean = false) = Path().apply { moveTo(p[0].x, p[0].y); for (i in 1 until p.size) lineTo(p[i].x, p[i].y); if (close) close() }

/** 작은 펫. 장난감 상자 안에 있거나 크게 그리는 동안에는 부르지 않는다. */
fun DrawScope.drawRoamer(r: Roam) {
    if (r.shrink <= 0f) return
    rotate(r.angle, Offset(r.footX, r.footY)) { drawRoamer(r, r.pose(), r.footX, r.footY, r.scale * r.shrink) }
}

private fun DrawScope.drawRoamer(r: Roam, pose: PetPose, x: Float, y: Float, unit: Float) {
    val p = r.pet
    val still = pose.copy(lift = 0f)
    // 폴짝 뛰는 높이는 몸만 띄운다. 어떤 배경 위에서도 보이게 흰 테를 옅게 두른다.
    drawOval(Brush.radialGradient(listOf(Color(0x40402820), Color(0x00402820)), Offset(x, y - 1f), 46f * unit * 2f), Offset(x - 84f * unit, y - 12f * unit), Size(168f * unit, 22f * unit))
    drawPet(p.copy(worn = r.wearing), still, Offset(x, y - pose.lift * unit), unit, shadow = false)
    if (p.sleeping) { val s = petShape(p.stage); drawBlanket(Offset(x, y), unit, s.halfWidth, s.height, pose.squash * 20f) }
    r.anim.eating?.let { f ->
        val t = r.anim.eatT
        val mouth = petShape(p.stage).let { it.height * it.eyeY - 14f }
        if (t < 0.24f) drawFood(f, Offset(x, y - (mouth + 60f * (1f - t / 0.24f)) * unit), 56f * unit)
    }
    withTransform({ translate(x, y); scale(unit, unit, Offset.Zero) }) { for (s in r.anim.particles) drawSpark(s) }
}

/** 손으로 만질 수 있는 장난감. */
fun DrawScope.drawToy(r: Roam) {
    val t = r.toy ?: return
    val c = CRAYONS[t.color % CRAYONS.size]
    withTransform({ translate(t.x, t.y); scale(t.grow, t.grow, Offset.Zero) }) {
        when (t.kind) {
            Roam.ToyKind.BALL -> rotate(t.spin, Offset.Zero) {
                val ball = Path().apply { addOval(Rect(-t.r, -t.r, t.r, t.r)) }
                drawPath(ball, Color(0xFFFFFBF6))
                clipPath(ball) {
                    for (i in 0 until 3) rotate(i * 120f, Offset.Zero) {
                        drawPath(Path().apply { moveTo(0f, 0f); quadraticTo(t.r * 0.7f, -t.r * 0.35f, t.r * 1.1f, -t.r * 0.2f); lineTo(t.r * 0.9f, t.r); quadraticTo(t.r * 0.55f, t.r * 0.4f, 0f, 0f) }, if (i == 0) c.main else c.light)
                    }
                    drawCircle(Color.White.copy(alpha = 0.7f), t.r * 0.22f, Offset(-t.r * 0.4f, -t.r * 0.45f))
                }
                drawCircle(c.dark, t.r - 1.2f, Offset.Zero, style = pen(2.4f)); drawCircle(c.dark, t.r * 0.13f, Offset.Zero)
            }
            Roam.ToyKind.BALLOON -> rotate(r.angle * 0.6f, Offset.Zero) {
                drawHeart(Offset(0f, 0f), t.r, c.dark); drawHeart(Offset(0f, 0f), t.r - 2.6f, c.main)
                rotate(-35f, Offset(-t.r * 0.42f, -t.r * 0.35f)) { drawOval(Color.White.copy(alpha = 0.75f), Offset(-t.r * 0.62f, -t.r * 0.46f), Size(t.r * 0.42f, t.r * 0.22f)) }
            }
            Roam.ToyKind.BOX -> box(r, t)
            Roam.ToyKind.RICE, Roam.ToyKind.SNACK -> drawFood(t.food ?: Food.ONIGIRI, Offset.Zero, t.r * 2f)
            Roam.ToyKind.STAR -> rotate(t.spin * 0.2f, Offset.Zero) {
                val s = path(DoodleReader.outline(Doodle.STAR).map { Pt(it.x * t.r, it.y * t.r) }, true)
                drawCircle(Brush.radialGradient(listOf(Color(0x88FFE27A), Color(0x00FFE27A)), Offset.Zero, t.r * 1.5f), t.r * 1.5f, Offset.Zero)
                drawPath(s, Color(0xFFC98A2B), style = pen(8f)); drawPath(s, Color(0xFFFFD65C)); drawPath(s, Color(0xFFFFD65C), style = pen(3.4f))
            }
        }
    }
}

private fun DrawScope.box(r: Roam, t: Roam.Toy) {
    val w = t.r; val line = Color(0xFF8A5A34)
    val back = Path().apply { moveTo(-w * 0.86f, -w * 0.2f); lineTo(-w * 0.66f, -w * 0.5f); lineTo(w * 0.66f, -w * 0.5f); lineTo(w * 0.86f, -w * 0.2f); close() }
    drawPath(back, Color(0xFF9C6B41)); drawPath(back, line, style = pen(2.6f))
    if (r.mode == Roam.Mode.BOXED) {
        // 상자 밖을 빼꼼 내다본다.
        val up = (sin(t.age * 1.3f) * 1.6f).coerceIn(-1f, 1f)
        val look = r.anim.pose.copy(lift = 0f, squash = 0.04f, lookX = sin(t.age * 0.8f), mouth = Mouth.OMEGA, eyes = Eyes.OPEN)
        clipRect(-w * 2, -w * 3, w * 2, w * 0.2f) { drawPet(r.pet.copy(worn = r.wearing), look, Offset(0f, w * 0.62f - up * w * 0.14f), r.scale * 0.92f, shadow = false) }
    }
    val front = Path().apply { addRoundRect(RoundRect(Rect(-w * 0.88f, -w * 0.2f, w * 0.88f, w), CornerRadius(4f))) }
    drawPath(front, Brush.verticalGradient(listOf(Color(0xFFE9BC85), Color(0xFFD79F62)), -w * 0.2f, w)); drawPath(front, line, style = pen(2.6f))
    for (k in listOf(-1f, 1f)) {
        val flap = Path().apply { moveTo(k * w * 0.88f, -w * 0.2f); lineTo(k * w * 1.12f, w * 0.12f); lineTo(k * w * 1.0f, w * 0.2f); lineTo(k * w * 0.86f, w * 0.02f); close() }
        drawPath(flap, Color(0xFFF1CB98)); drawPath(flap, line, style = pen(2.4f))
    }
    drawRect(Color(0xFFF6DDB4), Offset(-w * 0.13f, -w * 0.18f), Size(w * 0.26f, w * 0.42f))
    drawHeart(Offset(0f, w * 0.56f), w * 0.17f, Color(0xFFFF8C9B))
}

/** 화면 전체를 덮는 창. 그림, 말풍선, 메뉴처럼 펫 바깥의 것을 모두 그린다. */
fun DrawScope.drawStageLayer(r: Roam, text: TextMeasurer, font: FontFamily) {
    val w = r.width; val h = r.height
    if (r.menu || r.drawing) drawRect(Tone.Ink.copy(alpha = if (r.drawing) 0.42f else 0.30f), Offset.Zero, Size(w, h))
    r.door?.let { door(it, r) }
    if (r.print > 0f) {
        val a = min(1f, r.print * 2.2f); val o = Offset(w / 2, h * 0.45f)
        rotate(-10f, o) { drawHeart(o, w * 0.15f, Color(0xFFFF6F8A).copy(alpha = 0.35f * a)); drawHeart(o, w * 0.10f, Color(0xFFFF6F8A).copy(alpha = 0.45f * a)) }
    }
    r.line?.let { crayon(it.points, CRAYONS[it.color % CRAYONS.size], it.alpha) }
    r.toy?.let { t -> if (t.kind == Roam.ToyKind.BALLOON && r.mode == Roam.Mode.FLOAT) {
        val knot = Offset(t.x + r.downX * t.r * 0.8f, t.y + r.downY * t.r * 0.8f)
        drawPath(Path().apply { moveTo(knot.x, knot.y); quadraticTo(knot.x + 8f * sin(t.age * 3f), (knot.y + r.y) / 2, r.x, r.y - r.downY * r.half * 0.5f) }, Color(0xFF8A5F52), style = pen(1.8f))
    } }
    for (g in r.glints) { val a = (1f - g.age / 1.1f).coerceIn(0f, 1f); rotate(g.age * 200f, Offset(g.x, g.y)) { drawStar(Offset(g.x, g.y), g.size + 2.4f, Color(0xFFC98A2B).copy(alpha = a)); drawStar(Offset(g.x, g.y), g.size, Color(0xFFFFE27A).copy(alpha = a)) } }

    if (r.drawing) paper(r, text, font)
    r.big?.let { b ->
        val s = b.spot
        val near = b.kiss && b.p > 0.9f
        val pose = if (near) r.anim.pose.copy(lift = 0f, eyes = Eyes.HAPPY, mouth = Mouth.SMALL_O, mouthOpen = 1f, blush = 1f, armL = 0.8f, armR = 0.8f)
        else r.anim.pose.copy(lift = 0f, eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f)
        rotate(b.tilt * (1f - b.p), Offset(s.x, s.y)) { drawRoamer(r, pose, s.x, s.y, s.unit) }
        if (near) glass(r, s)
    }
    if (r.menu) {
        for (i in Roam.Item.entries) {
            val o = r.menuSpot(i)
            drawCircle(Tone.Edge, 35f, Offset(o.x, o.y + 3f)); drawCircle(Tone.Paper, 34f, Offset(o.x, o.y))
            val icon = Offset(o.x, o.y - 7f)
            when (i) {
                Roam.Item.CRAYON -> crayonIcon(icon)
                Roam.Item.SNACK -> drawFood(Food.ONIGIRI, icon, 32f)
                Roam.Item.HIDE -> hideIcon(icon)
                Roam.Item.HOME -> homeIcon(icon)
            }
            word(text, font, i.label, 12f, Tone.Ink, Offset(o.x, o.y + 19f))
        }
    }
    r.bubble?.let { if (!r.menu && !r.drawing && r.big == null) bubble(r, it, text, font) }
}

/** 유리에 눌린 볼. 닿은 자리가 하얗게 납작해진다. */
private fun DrawScope.glass(r: Roam, s: Spot) {
    val shape = petShape(r.pet.stage)
    val y = s.y - shape.height * shape.eyeY * s.unit + 14f * s.unit
    for (k in listOf(-1f, 1f)) {
        val o = Offset(s.x + k * shape.eyeGap * 1.25f * s.unit, y)
        drawOval(Color.White.copy(alpha = 0.34f), Offset(o.x - 15f * s.unit, o.y - 9f * s.unit), Size(30f * s.unit, 18f * s.unit))
        drawOval(Color.White.copy(alpha = 0.5f), Offset(o.x - 15f * s.unit, o.y - 9f * s.unit), Size(30f * s.unit, 18f * s.unit), style = pen(1.2f * s.unit))
    }
}

/** 가장자리가 거친 왁스 자국. */
private fun DrawScope.crayon(p: List<Pt>, c: Crayon, alpha: Float) {
    if (p.size < 2) return
    val line = path(p)
    drawPath(line, Color.White.copy(alpha = 0.85f * alpha), style = pen(13f))
    drawPath(line, c.main.copy(alpha = alpha), style = pen(9f))
    val rough = Path(); val shine = Path()
    p.forEachIndexed { i, q ->
        val a = sin(i * 2.4f) * 2.6f; val b = sin(i * 1.7f + 1f) * 2.2f
        if (i % 7 == 0) { rough.moveTo(q.x + a, q.y + b); shine.moveTo(q.x - a, q.y - b - 1f) } else if (i % 7 < 5) { rough.lineTo(q.x + a, q.y + b); if (i % 7 < 3) shine.lineTo(q.x - a, q.y - b - 1f) }
    }
    drawPath(rough, c.dark.copy(alpha = 0.45f * alpha), style = pen(1.6f)); drawPath(shine, c.light.copy(alpha = 0.9f * alpha), style = pen(1.8f))
}

private fun DrawScope.paper(r: Roam, text: TextMeasurer, font: FontFamily) {
    val w = r.width
    val wide = min(w - 28f, 380f); val x0 = (w - wide) / 2; val y0 = 64f
    drawRoundRect(Tone.Edge, Offset(x0, y0 + 3f), Size(wide, 128f), CornerRadius(28f)); drawRoundRect(Tone.Paper, Offset(x0, y0), Size(wide, 126f), CornerRadius(28f))
    word(text, font, tr("화면에 한 번에 쓱 그려 보세요"), 17f, Tone.Ink, Offset(w / 2, y0 + 26f))
    val cell = wide / Doodle.entries.size
    Doodle.entries.forEachIndexed { i, d ->
        val o = Offset(x0 + cell * (i + 0.5f), y0 + 70f)
        val known = d in r.pet.doodles
        val s = 14f
        val p = path(DoodleReader.outline(d).map { Pt(o.x + it.x * s, o.y + it.y * s) }, d != Doodle.LINE)
        drawPath(p, if (known) CRAYONS[i % 4].main else Color(0xFFCDB3A6), style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        word(text, font, if (known) d.becomes else "?", 11f, if (known) Tone.Ink else Tone.Soft, Offset(o.x, y0 + 103f))
    }
    val c = r.closeSpot
    drawCircle(Tone.Edge, 29f, Offset(c.x, c.y + 3f)); drawCircle(Tone.Paper, 28f, Offset(c.x, c.y)); drawGlyph(Glyph.CLOSE, Offset(c.x, c.y), 26f, Tone.Soft)
    r.stroke?.let { crayon(it, CRAYONS[0], 1f) }
}

private fun DrawScope.crayonIcon(o: Offset) = rotate(38f, o) {
    val c = CRAYONS[0]
    val tip = Path().apply { moveTo(o.x - 5.5f, o.y - 8f); lineTo(o.x - 1.6f, o.y - 17f); lineTo(o.x + 1.6f, o.y - 17f); lineTo(o.x + 5.5f, o.y - 8f); close() }
    drawPath(tip, c.main); drawPath(tip, c.dark, style = pen(1.8f))
    drawRoundRect(c.main, Offset(o.x - 7f, o.y - 8f), Size(14f, 24f), CornerRadius(3f)); drawRect(Tone.Paper, Offset(o.x - 7f, o.y - 3f), Size(14f, 12f)); drawHeart(Offset(o.x, o.y + 3f), 3.6f, c.main)
    drawRoundRect(c.dark, Offset(o.x - 7f, o.y - 8f), Size(14f, 24f), CornerRadius(3f), style = pen(1.8f))
}

private fun DrawScope.hideIcon(o: Offset) {
    drawCircle(InkSoft, 12f, o); drawCircle(Color(0xFFFFE9D6), 10.4f, o)
    for (k in listOf(-1f, 1f)) { drawOval(InkSoft, Offset(o.x + k * 5f - 5.6f, o.y - 7f), Size(11.2f, 10f)); drawOval(Color(0xFFFFC9B8), Offset(o.x + k * 5f - 4.2f, o.y - 5.6f), Size(8.4f, 7.2f)) }
    drawArc(InkSoft, 20f, 140f, false, Offset(o.x - 3.4f, o.y + 1.4f), Size(6.8f, 5.4f), style = pen(1.7f))
}

private val InkSoft = Color(0xFF8A5F52)

private fun DrawScope.homeIcon(o: Offset) {
    val wall = Path().apply { addRoundRect(RoundRect(Rect(o.x - 10.5f, o.y - 3f, o.x + 10.5f, o.y + 13f), CornerRadius(3f))) }
    drawPath(wall, Color(0xFFFFF1DC)); drawPath(wall, InkSoft, style = pen(1.9f))
    val roof = Path().apply { moveTo(o.x - 15f, o.y - 1f); quadraticTo(o.x, o.y - 25f, o.x + 15f, o.y - 1f); close() }
    drawPath(roof, Color(0xFFFF9FAE)); drawPath(roof, InkSoft, style = pen(1.9f))
    drawPath(Path().apply { addRoundRect(RoundRect(Rect(o.x - 4f, o.y + 3f, o.x + 4f, o.y + 13f), CornerRadius(4f))) }, InkSoft)
}

private fun DrawScope.door(d: Pt, r: Roam) {
    val grow = min(1f, r.doorT / 0.35f).let { if (r.doorT > 200f) ((200.7f - r.doorT) / 0.5f).coerceIn(0f, 1f) else it }
    val open = when { r.doorT > 200f -> ((200.2f - r.doorT) / 0.2f).coerceIn(0f, 1f); else -> ((r.doorT - 0.3f) / 0.3f).coerceIn(0f, 1f) }
    val a = kotlin.math.atan2(-r.downX, r.downY) * 180f / PI.toFloat()
    rotate(a, Offset(d.x, d.y)) { drawHomeDoor(Offset(d.x, d.y), grow, open) }
}

/** 펫이 드나드는 작은 문. 바닥 가운데가 [foot]이고 높이는 약 88. [open]이 1이면 활짝 열린 문이다. */
fun DrawScope.drawHomeDoor(foot: Offset, unit: Float, open: Float) {
    withTransform({ translate(foot.x, foot.y); scale(unit, unit, Offset.Zero) }) {
        fun arch(w: Float, h: Float) = Path().apply { moveTo(-w, 0f); lineTo(-w, -h * 0.55f); cubicTo(-w, -h * 1.02f, w, -h * 1.02f, w, -h * 0.55f); lineTo(w, 0f); close() }
        drawPath(arch(46f, 108f), InkSoft); drawPath(arch(43f, 104f), Color(0xFFFFE2C4)); drawPath(arch(35f, 94f), Color(0xFF6B4338))
        drawPath(arch(35f, 94f), Brush.radialGradient(listOf(Color(0xFFFFD98C), Color(0x00FFD98C)), Offset(0f, -20f), 62f), alpha = open)
        clipPath(arch(35f, 94f)) {
            withTransform({ scale(1f - 0.86f * open, 1f, Offset(-35f, 0f)) }) {
                drawRect(Color(0xFFFF9FAE), Offset(-35f, -100f), Size(70f, 100f)); drawRect(Color(0xFFE77B8E), Offset(-35f, -100f), Size(70f, 100f), style = pen(5f))
                drawHeart(Offset(0f, -56f), 11f, Color.White); drawCircle(Color(0xFFFFE27A), 4f, Offset(24f, -34f))
            }
        }
    }
}

private fun DrawScope.word(text: TextMeasurer, font: FontFamily, s: String, size: Float, color: Color, center: Offset) {
    val m = text.measure(androidx.compose.ui.text.AnnotatedString(s), TextStyle(fontFamily = font, fontSize = size.sp, color = color))
    drawText(m, topLeft = Offset(center.x - m.size.width / 2f, center.y - m.size.height / 2f))
}

private fun DrawScope.bubble(r: Roam, s: String, text: TextMeasurer, font: FontFamily) {
    val m = text.measure(androidx.compose.ui.text.AnnotatedString(keepWords(s)), TextStyle(fontFamily = font, fontSize = 15.sp, lineHeight = 21.sp, color = Tone.Ink, textAlign = TextAlign.Center), constraints = Constraints(maxWidth = 212))
    val w = m.size.width + 30f; val h = m.size.height + 18f
    val half = r.half
    val cx = r.x.coerceIn(w / 2 + 8f, maxOf(w / 2 + 8f, r.width - w / 2 - 8f))
    // 머리 위에 띄우고, 자리가 없으면 발밑으로 옮긴다.
    val headroom = half + (if (r.downY > 0.5f) 30f else 12f)
    val above = r.mode != Roam.Mode.FLOAT && r.y - headroom - h - 10f > 28f
    val cy = if (above) r.y - headroom - 10f - h / 2 else r.y + headroom + 10f + h / 2
    val pop = min(1f, r.bubbleAge / 0.18f).let { it * (1.35f - 0.35f * it) }
    val tip = Offset(r.x.coerceIn(cx - w / 2 + 20f, cx + w / 2 - 20f), if (above) cy + h / 2 + 9f else cy - h / 2 - 9f)
    withTransform({ scale(pop, pop, tip) }) {
        val e = if (above) cy + h / 2 - 2f else cy - h / 2 + 2f
        val body = Path().apply { addRoundRect(RoundRect(Rect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), CornerRadius(min(18f, h / 2)))) }
        val tail = Path().apply { moveTo(tip.x - 8f, e); lineTo(tip.x, tip.y); lineTo(tip.x + 8f, e); close() }
        val p = Path.combine(PathOperation.Union, body, tail)
        drawPath(p, Tone.Paper); drawPath(p, Color(0xFFD9B5A5), style = pen(2f))
        drawText(m, topLeft = Offset(cx - m.size.width / 2f, cy - m.size.height / 2f))
    }
}
