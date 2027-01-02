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
import com.kokomasoft.mongle.core.Korean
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
    // 손가락은 펫을 누르는 것이므로 큰 창이 아니라 펫의 창에 그려야 몸 위에 놓인다.
    if (r.guide) { val t = r.guideAge % Roam.GUIDE_BEAT; val up = 1f - smooth(t, 0.15f, 0.45f) + smooth(t, 2.0f, 2.3f); finger(Offset(r.x + 5f, r.y + 7f + 7f * up), 0.86f + 0.07f * up, r.guideShade) }
}

internal fun DrawScope.drawRoamer(r: Roam, pose: PetPose, x: Float, y: Float, unit: Float) {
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
    r.show?.let { show ->
        drawShow(r, show)
        if (!show.touched) showHint(show, w, text, font)
        val c = r.closeSpot
        if (show.shade > 0.4f) { drawCircle(Tone.Edge, 25f, Offset(c.x, c.y + 3f)); drawCircle(Tone.Paper, 24f, Offset(c.x, c.y)); drawGlyph(Glyph.CLOSE, Offset(c.x, c.y), 22f, Tone.Soft) }
    }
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
            menuIcon(i, Offset(o.x, o.y - 7f))
            word(text, font, i.label, 12f, Tone.Ink, Offset(o.x, o.y + 19f))
        }
    }
    if (r.guide) guide(r, text, font)
    r.bubble?.let { if (!r.menu && !r.drawing && r.big == null && (r.show?.unit ?: 0f) < r.scale * 1.2f) bubble(r, it, text, font) }
}

private fun DrawScope.menuIcon(i: Roam.Item, o: Offset) = when (i) {
    Roam.Item.SEA -> seaIcon(o)
    Roam.Item.PUFF -> puffIcon(o)
    Roam.Item.NIGHT -> nightIcon(o)
    Roam.Item.CRAYON -> crayonIcon(o)
    Roam.Item.SNACK -> drawFood(Food.ONIGIRI, o, 32f)
    Roam.Item.HIDE -> hideIcon(o)
    Roam.Item.HOME -> homeIcon(o)
}

private fun smooth(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
private val Roam.guideShade get() = min(1f, guideAge / 0.3f) * ((Roam.GUIDE - guideAge) / 0.5f).coerceIn(0f, 1f)

/** 처음 나온 날의 안내. 손가락이 펫을 꾹 누르면 테두리가 차오르고, 다 차면 카드에 메뉴가 뿅 나타난다. */
private fun DrawScope.guide(r: Roam, text: TextMeasurer, font: FontFamily) {
    val a = r.guideShade
    val t = r.guideAge % Roam.GUIDE_BEAT
    val full = if (t < 2.0f) ((t - 0.45f) / 0.75f).coerceIn(0f, 1f) else 1f - smooth(t, 2.0f, 2.3f)
    // 한 번 다 누른 뒤로는 메뉴가 계속 보인다.
    val shown = if (r.guideAge > Roam.GUIDE_BEAT) 1f else ((t - 1.2f) / 0.6f).coerceIn(0f, 1f)

    val o = Offset(r.x, r.y); val ring = r.half + 13f
    drawCircle(Color.White.copy(alpha = 0.55f * a), ring, o, style = pen(9f)); drawCircle(Color(0xFFFFC3CC).copy(alpha = a), ring, o, style = pen(5f))
    if (full > 0f) drawArc(Color(0xFFFF6F8A).copy(alpha = a), -90f, 360f * full, false, Offset(o.x - ring, o.y - ring), Size(ring * 2, ring * 2), style = pen(5.6f))
    if (full >= 1f) { val g = ((t - 1.2f) / 0.5f).coerceIn(0f, 1f); drawCircle(Color(0xFFFF6F8A).copy(alpha = 0.5f * (1f - g) * a), ring + 22f * g, o, style = pen(4f)) }

    // 카드
    val title = text.measure(androidx.compose.ui.text.AnnotatedString(keepWords(tr("{0} 꾹 눌러 보세요", Korean.eul(r.pet.name)))), TextStyle(fontFamily = font, fontSize = 18.sp, lineHeight = 23.sp, color = Tone.Ink, textAlign = TextAlign.Center), constraints = Constraints(maxWidth = 250))
    val sub = text.measure(androidx.compose.ui.text.AnnotatedString(keepWords(tr("누르고 있으면 메뉴가 열려요"))), TextStyle(fontFamily = font, fontSize = 14.sp, lineHeight = 19.sp, color = Tone.Soft, textAlign = TextAlign.Center), constraints = Constraints(maxWidth = 250))
    val rows = (Roam.Item.entries.size + Roam.MENU_WIDE - 1) / Roam.MENU_WIDE
    val w = min(r.width - 24f, 286f); val h = 16f + title.size.height + 3f + sub.size.height + 10f + 64f * rows + 6f
    val x0 = (r.x - w / 2).coerceIn(12f, maxOf(12f, r.width - w - 12f))
    val above = r.y - ring - 22f - h > 34f
    val y0 = if (above) r.y - ring - 22f - h else r.y + ring + 64f
    val c = CornerRadius(26f)
    drawRoundRect(Tone.Edge.copy(alpha = a), Offset(x0, y0 + 3f), Size(w, h), c); drawRoundRect(Tone.Paper.copy(alpha = a), Offset(x0, y0), Size(w, h), c)
    drawText(title, topLeft = Offset(x0 + (w - title.size.width) / 2, y0 + 16f), alpha = a)
    drawText(sub, topLeft = Offset(x0 + (w - sub.size.width) / 2, y0 + 19f + title.size.height), alpha = a)
    val first = y0 + h - 6f - 64f * rows
    for (i in Roam.Item.entries) {
        val k = (shown * 1.6f - i.ordinal * 0.1f).coerceIn(0f, 1f).let { it * (1.45f - 0.45f * it) }
        val row = first + 64f * (i.ordinal / Roam.MENU_WIDE)
        val inRow = min(Roam.MENU_WIDE, Roam.Item.entries.size - i.ordinal / Roam.MENU_WIDE * Roam.MENU_WIDE)
        val at = Offset(x0 + w / 2 + w / Roam.MENU_WIDE * (i.ordinal % Roam.MENU_WIDE - (inRow - 1) / 2f), row + 20f)
        drawCircle(Color(0xFFFBEBDD).copy(alpha = a), 21f, at)
        if (k * a > 0.05f) { scale(k * a, k * a, at) { menuIcon(i, at) }; if (k > 0.6f) word(text, font, i.label, 12f, Tone.Ink.copy(alpha = a), Offset(at.x, row + 51f)) }
    }
}

/** 화면을 누르는 손가락. [tip]이 닿는 자리다. */
private fun DrawScope.finger(tip: Offset, k: Float, a: Float) = rotate(-22f, tip) {
    withTransform({ translate(tip.x, tip.y); scale(k, k, Offset.Zero) }) {
        val hand = Path().apply {
            // 검지, 접은 손가락 셋, 손목, 엄지
            moveTo(-7.5f, 2f); cubicTo(-7.5f, -8f, 7.5f, -8f, 7.5f, 2f); lineTo(7.5f, 24f)
            cubicTo(9f, 19f, 18f, 20f, 18f, 27f); cubicTo(20f, 23f, 28f, 25f, 27f, 32f); cubicTo(30f, 29f, 36f, 32f, 35f, 38f)
            lineTo(34f, 54f); cubicTo(33f, 66f, 26f, 72f, 14f, 72f); cubicTo(2f, 72f, -4f, 66f, -9f, 58f)
            lineTo(-20f, 42f); cubicTo(-24f, 34f, -15f, 29f, -10f, 35f); lineTo(-7.5f, 38f); close()
        }
        drawPath(hand, Color.White.copy(alpha = a), style = pen(7f)); drawPath(hand, Color(0xFFFFF3E8).copy(alpha = a)); drawPath(hand, InkSoft.copy(alpha = a), style = pen(2.4f))
        for (x in listOf(18f, 27f)) drawLine(InkSoft.copy(alpha = 0.7f * a), Offset(x, 30f), Offset(x - 0.6f, 38f), 2f, StrokeCap.Round)
        drawOval(Color(0xFFFFC3B8).copy(alpha = a), Offset(-4.2f, -3.6f), Size(8.4f, 8f))
    }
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

/** Says what the fingers can do, until they do it. */
private fun DrawScope.showHint(s: Show, w: Float, text: TextMeasurer, font: FontFamily) {
    val m = text.measure(androidx.compose.ui.text.AnnotatedString(keepWords(s.hint)), TextStyle(fontFamily = font, fontSize = 16.sp, lineHeight = 21.sp, color = Tone.Ink, textAlign = TextAlign.Center), constraints = Constraints(maxWidth = (w - 76f).toInt().coerceAtLeast(120)))
    val a = ((s.age - 0.6f) / 0.4f).coerceIn(0f, 1f) * s.shade
    val bw = m.size.width + 40f; val bh = m.size.height + 22f; val x0 = (w - bw) / 2; val y0 = 58f
    drawRoundRect(Tone.Edge.copy(alpha = a), Offset(x0, y0 + 3f), Size(bw, bh), CornerRadius(22f)); drawRoundRect(Tone.Paper.copy(alpha = a), Offset(x0, y0), Size(bw, bh), CornerRadius(22f))
    drawText(m, topLeft = Offset(x0 + 20f, y0 + 11f), alpha = a)
}

private fun DrawScope.seaIcon(o: Offset) {
    drawCircle(Color(0xFFE3F6FF), 15f, o)
    clipPath(Path().apply { addOval(Rect(o.x - 15f, o.y - 15f, o.x + 15f, o.y + 15f)) }) {
        for ((dy, c) in listOf(-3f to Color(0xFF9ADCF8), 3f to Color(0xFF4FAEE8))) drawPath(Path().apply {
            moveTo(o.x - 17f, o.y + dy); cubicTo(o.x - 8f, o.y + dy - 9f, o.x - 3f, o.y + dy + 7f, o.x + 4f, o.y + dy); cubicTo(o.x + 9f, o.y + dy - 5f, o.x + 13f, o.y + dy - 2f, o.x + 17f, o.y + dy + 2f)
            lineTo(o.x + 17f, o.y + 17f); lineTo(o.x - 17f, o.y + 17f); close()
        }, c)
    }
    drawCircle(Color(0xFF3480BE), 15f, o, style = pen(1.9f))
}

private fun DrawScope.puffIcon(o: Offset) {
    drawCircle(Color(0xFFFFB4C0), 14.5f, o); drawCircle(InkSoft, 14.5f, o, style = pen(1.9f))
    for (k in listOf(-1f, 1f)) { drawCircle(InkSoft, 1.9f, Offset(o.x + k * 5f, o.y - 1.5f)); drawCircle(Color(0xFFFF7D93), 2.6f, Offset(o.x + k * 9.2f, o.y + 3.4f)) }
    drawCircle(InkSoft, 2f, Offset(o.x, o.y + 4.4f), style = pen(1.6f))
    rotate(-35f, Offset(o.x - 6f, o.y - 8f)) { drawOval(Color.White.copy(alpha = 0.85f), Offset(o.x - 9.5f, o.y - 10f), Size(7f, 3.8f)) }
}

private fun DrawScope.nightIcon(o: Offset) {
    drawCircle(Color(0xFF3D3F7E), 15f, o)
    val moon = Path.combine(PathOperation.Difference, Path().apply { addOval(Rect(o.x - 10f, o.y - 8f, o.x + 8f, o.y + 10f)) }, Path().apply { addOval(Rect(o.x - 4f, o.y - 11f, o.x + 12f, o.y + 5f)) })
    drawPath(moon, Color(0xFFFFE08A))
    drawStar(Offset(o.x + 5.5f, o.y - 4.5f), 5.4f, Color.White); drawStar(Offset(o.x + 8.5f, o.y + 5f), 3f, Color(0xFFFFE08A))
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
