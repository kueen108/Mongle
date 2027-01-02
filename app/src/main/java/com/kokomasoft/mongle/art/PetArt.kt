package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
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
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Form
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage

/** 종마다의 색. 검은 선 대신 몸 색을 짙게 한 선을 써서 부드럽게 보인다. */
class PetColors(
    val light: Color,
    val body: Color,
    val shade: Color,
    val line: Color,
    val accent: Color,
    val inner: Color,
)

fun petColors(s: Species): PetColors = when (s) {
    Species.CAT -> PetColors(Color(0xFFFFFDF8), Color(0xFFFFF3E2), Color(0xFFFFDDBE), Color(0xFFB67F63), Color(0xFFFFC48A), Color(0xFFFFB3AE))
    Species.BUNNY -> PetColors(Color(0xFFFFF5F6), Color(0xFFFFE0E6), Color(0xFFFFC0CD), Color(0xFFC57488), Color(0xFFFFFFFF), Color(0xFFFF9DB2))
    Species.BEAR -> PetColors(Color(0xFFFFDDAE), Color(0xFFF7C88F), Color(0xFFE8A866), Color(0xFF96603A), Color(0xFFFFF1DA), Color(0xFFFFE2B8))
    Species.DINO -> PetColors(Color(0xFFDDF7E5), Color(0xFFBDEBCD), Color(0xFF8FD5AE), Color(0xFF4A9273), Color(0xFFFFF5D0), Color(0xFFFFC56E))
}

val InkBrown = Color(0xFF45302E)
val BlushPink = Color(0xFFFF8C9B)

/** 성장 단계별 몸 비율. */
class PetShape(val halfWidth: Float, val height: Float, val eyeGap: Float, val eyeY: Float, val eyeScale: Float, val limbs: Boolean, val ear: Float)

fun petShape(stage: Stage): PetShape = when (stage) {
    Stage.EGG, Stage.BABY -> PetShape(62f, 92f, 27f, 0.40f, 0.98f, false, 0.62f)
    Stage.CHILD -> PetShape(75f, 112f, 32f, 0.44f, 1.08f, true, 0.86f)
    Stage.ADULT -> PetShape(84f, 128f, 35.5f, 0.46f, 1.16f, true, 1f)
}

/** 볼과 엉덩이가 아래로 처진 찹쌀떡 실루엣. 바닥 중앙이 (0, 0). */
fun mochiPath(w: Float, h: Float): Path = Path().apply {
    moveTo(0f, -h)
    cubicTo(w * 0.60f, -h, w * 0.90f, -h * 0.72f, w * 0.985f, -h * 0.36f)
    cubicTo(w * 1.06f, -h * 0.08f, w * 0.86f, 0f, w * 0.48f, 0f)
    lineTo(-w * 0.48f, 0f)
    cubicTo(-w * 0.86f, 0f, -w * 1.06f, -h * 0.08f, -w * 0.985f, -h * 0.36f)
    cubicTo(-w * 0.90f, -h * 0.72f, -w * 0.60f, -h, 0f, -h)
    close()
}

private fun Path.placed(x: Float, y: Float, deg: Float, sx: Float = 1f, sy: Float = 1f): Path {
    val m = Matrix()
    m.translate(x, y)
    m.rotateZ(deg)
    m.scale(sx, sy)
    transform(m)
    return this
}

private operator fun Path.plus(o: Path): Path = Path.combine(PathOperation.Union, this, o)

/** 귀 하나. 밑동 중앙이 원점, 위로 자란다. */
private fun earPath(s: Species): Path = Path().apply {
    when (s) {
        Species.CAT -> {
            moveTo(-23f, 12f)
            cubicTo(-22f, -10f, -14f, -30f, -5f, -37f)
            cubicTo(-1f, -40f, 4f, -39f, 7f, -35f)
            cubicTo(16f, -24f, 24f, -8f, 25f, 12f)
            close()
        }
        Species.BUNNY -> {
            moveTo(-13f, 12f)
            cubicTo(-22f, -22f, -21f, -74f, 0f, -76f)
            cubicTo(21f, -74f, 22f, -22f, 13f, 12f)
            close()
        }
        Species.BEAR -> addOval(Rect(-21f, -25f, 21f, 17f))
        Species.DINO -> {
            moveTo(-10f, 10f)
            cubicTo(-10f, -8f, -8f, -22f, 0f, -24f)
            cubicTo(8f, -22f, 10f, -8f, 10f, 10f)
            close()
        }
    }
}

private class EarSpot(val x: Float, val y: Float, val deg: Float)

private fun earSpot(s: Species, w: Float, h: Float, right: Boolean, swing: Float): EarSpot {
    val k = if (right) 1f else -1f
    return when (s) {
        Species.CAT -> EarSpot(k * w * 0.56f, -h * 0.87f, k * 22f + swing * 5f * k)
        Species.BUNNY -> EarSpot(k * w * 0.34f, -h * 0.95f, k * 13f + swing * 9f * k)
        Species.BEAR -> EarSpot(k * w * 0.62f, -h * 0.87f, k * 30f + swing * 5f * k)
        Species.DINO -> EarSpot(k * w * 0.42f, -h * 0.95f, k * 20f + swing * 3f * k)
    }
}

/**
 * 펫을 그린다. [center]는 발이 닿는 바닥 지점, [unit]은 펫 좌표 1이 몇 픽셀인지.
 */
fun DrawScope.drawPet(
    species: Species,
    stage: Stage,
    pose: PetPose,
    center: Offset,
    unit: Float,
    hat: Accessory? = null,
    neck: Accessory? = null,
    face: Accessory? = null,
    shadow: Boolean = true,
    form: Form? = null,
) {
    val grown = form?.takeIf { stage == Stage.ADULT }
    val c = grown?.let(::formColors) ?: petColors(species)
    val shape = petShape(stage)
    val w = shape.halfWidth * (1f + pose.squash * 0.55f)
    val h = shape.height * (1f - pose.squash)

    withTransform({
        translate(center.x, center.y)
        scale(unit, unit, Offset.Zero)
    }) {
        if (shadow) {
            val k = (1f - pose.lift / 160f).coerceIn(0.45f, 1f)
            val r = w * 1.02f * k
            withTransform({ scale(1f, 0.17f, Offset.Zero) }) {
                drawCircle(
                    Brush.radialGradient(
                        0f to Color(0x55805048), 0.65f to Color(0x33805048), 1f to Color(0x00805048),
                        center = Offset.Zero, radius = r,
                    ),
                    r, Offset.Zero,
                )
            }
        }
        withTransform({
            translate(0f, -pose.lift)
            rotate(pose.tilt, Offset.Zero)
        }) {
            if (!pose.turned) drawTail(species, c, w, h, pose, shape)
            drawBodyShape(species, stage, c, shape, w, h, pose, grown)
            if (!pose.turned) drawFace(species, c, shape, w, h, pose)
            neck?.let { clipPath(neckClip(w, h)) { drawNeckAccessory(it, w, h) } }
            if (shape.limbs && !pose.turned) {
                drawArm(c, w, h, -1f, pose.armL)
                drawArm(c, w, h, 1f, pose.armR)
            }
            if (pose.turned) translate(-w * (if (species == Species.CAT) 0.66f else if (species == Species.DINO) 0.62f else 0.92f), -h * 0.10f) { drawTail(species, c, w, h, pose, shape) }
            else face?.let { drawFaceAccessory(it, shape.eyeGap, -h * shape.eyeY, pose.lookX * 3f, pose.lookY * 2f) }
            if (hat != null) drawHatAccessory(hat, w, h) else grown?.let { drawFormTopper(it, h) }
        }
    }
}

/** 지금 모습 그대로. 옷까지 입혀서 그린다. */
fun DrawScope.drawPet(pet: PetState, pose: PetPose, center: Offset, unit: Float, shadow: Boolean = true) =
    drawPet(pet.species, pet.stage, pose, center, unit, pet.worn[Slot.HAT], pet.worn[Slot.NECK], pet.worn[Slot.FACE], shadow, pet.form)

/** 목걸이 끝이 몸 바깥으로 삐져나오지 않게 한다. */
private fun neckClip(w: Float, h: Float): Path = mochiPath(w + 1.7f, h + 1.7f) + Path().apply { addRect(Rect(-w * 0.9f, -h * 0.3f, w * 0.9f, 40f)) }

private const val LINE = 3.4f

private fun lineStroke(width: Float = LINE) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawTail(s: Species, c: PetColors, w: Float, h: Float, pose: PetPose, shape: PetShape) {
    val k = shape.ear
    when (s) {
        Species.CAT -> {
            val sway = pose.tailSwing * 9f
            val p = Path().apply {
                moveTo(w * 0.70f, -13f)
                cubicTo(w * 1.25f, -6f, w * 1.38f + sway, -h * 0.30f, w * 1.20f + sway, -h * 0.30f - 26f * k)
            }
            drawPath(p, c.line, style = lineStroke(19f * k + LINE * 2))
            drawPath(p, c.body, style = lineStroke(19f * k))
            val tip = Path().apply {
                moveTo(w * 1.245f + sway, -h * 0.30f - 14f * k)
                lineTo(w * 1.20f + sway, -h * 0.30f - 26f * k)
            }
            drawPath(tip, c.accent, style = lineStroke(19f * k))
        }
        Species.BUNNY, Species.BEAR -> {
            val r = (if (s == Species.BUNNY) 17f else 12f) * k
            val o = Offset(w * 0.99f + pose.tailSwing * 3f, -h * 0.17f)
            drawCircle(c.line, r + LINE / 2, o)
            drawCircle(if (s == Species.BUNNY) c.accent else c.body, r - LINE / 2, o)
        }
        Species.DINO -> {
            val sway = pose.tailSwing * 6f
            val p = Path().apply {
                moveTo(w * 0.60f, -h * 0.34f)
                cubicTo(w * 1.05f, -h * 0.30f, w * 1.30f, -h * 0.20f + sway, w * 1.50f, -h * 0.26f + sway)
                cubicTo(w * 1.56f, -h * 0.20f + sway, w * 1.30f, 0f, w * 0.60f, 0f)
                close()
            }
            drawPath(p, c.body)
            drawPath(p, c.line, style = lineStroke())
        }
    }
}

private fun DrawScope.drawBodyShape(s: Species, stage: Stage, c: PetColors, shape: PetShape, w: Float, h: Float, pose: PetPose, form: Form?) {
    // 공룡 등의 볏은 몸 뒤에 놓는다.
    if (s == Species.DINO) {
        for (i in -1..1) {
            val r = (if (i == 0) 15f else 11f) * shape.ear
            val o = Offset(i * w * 0.27f, -h * (if (i == 0) 1.02f else 0.985f))
            drawCircle(c.line, r + LINE / 2, o)
            drawCircle(c.inner, r - LINE / 2, o)
        }
    }

    val left = earSpot(s, w, h, false, pose.earSwing)
    val right = earSpot(s, w, h, true, pose.earSwing)
    var sil = mochiPath(w, h)
    val hasEars = s != Species.DINO
    if (hasEars) {
        sil += earPath(s).placed(left.x, left.y, left.deg, shape.ear, shape.ear)
        sil += earPath(s).placed(right.x, right.y, right.deg, shape.ear, shape.ear)
    }
    if (shape.limbs) {
        for (k in listOf(-1f, 1f)) {
            sil += Path().apply { addOval(Rect(Offset(k * w * 0.46f - 20f, -15f), Size(40f, 21f))) }
            val raise = if (k < 0) pose.armL else pose.armR
            if (raise > ARM_OUT) sil += raisedArm(w, h, k, raise)
        }
    }

    drawPath(
        sil,
        Brush.radialGradient(
            0f to c.light, 0.55f to c.body, 1f to c.shade,
            center = Offset(-w * 0.28f, -h * 0.72f), radius = h * 1.12f,
        ),
    )

    clipPath(sil) {
        when (s) {
            Species.CAT -> if (form != Form.CAT_PLAYFUL) {
                // 이마의 살구색 무늬와 귀 끝
                drawPath(earPath(s).placed(right.x, right.y, right.deg, shape.ear, shape.ear), c.accent)
                drawOval(c.accent, Offset(w * 0.20f, -h * 1.12f), Size(w * 0.86f, h * 0.40f))
                if (stage == Stage.ADULT) {
                    drawOval(c.accent, Offset(-w * 1.22f, -h * 0.30f), Size(w * 0.55f, h * 0.26f))
                }
            }
            Species.BUNNY -> if (!pose.turned) drawOval(c.accent.copy(alpha = 0.85f), Offset(-w * 0.50f, -h * 0.27f), Size(w, h * 0.42f))
            Species.BEAR -> if (!pose.turned) drawOval(c.accent.copy(alpha = 0.80f), Offset(-w * 0.52f, -h * 0.25f), Size(w * 1.04f, h * 0.42f))
            Species.DINO -> {
                if (!pose.turned) drawOval(c.accent, Offset(-w * 0.52f, -h * 0.28f), Size(w * 1.04f, h * 0.46f))
                val dot = if (form == null) Color(0x5566BF93) else c.shade.copy(alpha = 0.7f)
                drawCircle(dot, 7f, Offset(-w * 0.56f, -h * 0.80f))
                drawCircle(dot, 4.5f, Offset(-w * 0.38f, -h * 0.88f))
                drawCircle(dot, 5.5f, Offset(w * 0.62f, -h * 0.76f))
            }
        }
        // 바닥 쪽 은은한 그늘과 왼쪽 위 반사광이 말랑한 부피감을 만든다.
        drawRect(
            Brush.verticalGradient(0f to c.shade.copy(alpha = 0f), 1f to c.shade.copy(alpha = 0.75f), startY = -h * 0.26f, endY = 4f),
            Offset(-w * 1.4f, -h * 0.26f), Size(w * 2.8f, h * 0.26f + 8f),
        )
        rotate(-32f, Offset(-w * 0.52f, -h * 0.80f)) {
            drawOval(Color.White.copy(alpha = 0.75f), Offset(-w * 0.52f - 13f, -h * 0.80f - 5f), Size(26f, 10f))
        }
        if (pose.dirt > 0.05f) {
            val d = Color(0xFF9C7B62).copy(alpha = 0.42f * pose.dirt)
            drawOval(d, Offset(-w * 0.86f, -h * 0.70f), Size(24f, 15f))
            drawOval(d, Offset(w * 0.42f, -h * 0.20f), Size(30f, 15f))
            drawOval(d, Offset(w * 0.60f, -h * 0.72f), Size(16f, 12f))
            drawOval(d, Offset(-w * 0.62f, -h * 0.16f), Size(20f, 11f))
        }
    }

    // 귀 안쪽
    if (!pose.turned) when (s) {
        Species.CAT -> for (e in listOf(left, right)) {
            drawPath(earPath(s).placed(e.x, e.y - 1f, e.deg, shape.ear * 0.52f, shape.ear * 0.58f), c.inner)
        }
        Species.BUNNY -> for (e in listOf(left, right)) {
            drawPath(earPath(s).placed(e.x, e.y - 6f * shape.ear, e.deg, shape.ear * 0.48f, shape.ear * 0.76f), c.inner.copy(alpha = 0.75f))
        }
        Species.BEAR -> for (e in listOf(left, right)) {
            drawPath(earPath(s).placed(e.x, e.y - 3f, e.deg, shape.ear * 0.52f, shape.ear * 0.52f), c.inner)
        }
        Species.DINO -> Unit
    }
    // 귀 안쪽 색이 이마까지 내려오지 않도록 몸통 윗부분을 덮는다.
    if (hasEars) {
        clipPath(mochiPath(w - 1f, h - 1f)) {
            drawRect(
                Brush.radialGradient(
                    0f to c.light, 0.55f to c.body, 1f to c.shade,
                    center = Offset(-w * 0.28f, -h * 0.72f), radius = h * 1.12f,
                ),
                Offset(-w, -h), Size(w * 2, h * 0.30f),
            )
            if (s == Species.CAT) drawOval(c.accent, Offset(w * 0.20f, -h * 1.12f), Size(w * 0.86f, h * 0.40f))
            rotate(-32f, Offset(-w * 0.52f, -h * 0.80f)) {
                drawOval(Color.White.copy(alpha = 0.75f), Offset(-w * 0.52f - 13f, -h * 0.80f - 5f), Size(26f, 10f))
            }
        }
    }
    if (form != null) clipPath(mochiPath(w - 1f, h - 1f)) { drawFormMarks(form, c, w, h) }
    drawPath(sil, c.line, style = lineStroke())
}

/** 이보다 많이 들면 팔이 몸 바깥 실루엣으로 나간다. */
private const val ARM_OUT = 0.3f

private fun raisedArm(w: Float, h: Float, side: Float, raise: Float): Path {
    val t = ((raise - ARM_OUT) / (1f - ARM_OUT)).coerceIn(0f, 1.1f)
    return Path().apply { addRoundRect(RoundRect(-11f, -30f, 11f, 14f, CornerRadius(11f))) }
        .placed(side * (w * 0.84f + 6f * t), -h * 0.36f, side * (125f - 78f * t))
}

/** 내린 팔은 배 앞에 살포시 모은 작은 손. */
private fun DrawScope.drawArm(c: PetColors, w: Float, h: Float, side: Float, raise: Float) {
    if (raise > ARM_OUT) return
    val x = side * w * 0.60f
    val y = -h * 0.17f - raise * 12f
    rotate(side * 24f, Offset(x, y)) {
        val hand = Path().apply {
            moveTo(x - 9f, y - 9f)
            cubicTo(x - 11f, y + 12f, x + 11f, y + 12f, x + 9f, y - 9f)
        }
        drawPath(hand, Brush.verticalGradient(0f to c.body.copy(alpha = 0f), 0.45f to c.body, 1f to c.body, startY = y - 9f, endY = y + 7f))
        drawPath(hand, c.line, style = lineStroke(3f))
    }
}

private fun DrawScope.drawFace(s: Species, c: PetColors, shape: PetShape, w: Float, h: Float, pose: PetPose) {
    val dx = pose.lookX * 6f
    val dy = pose.lookY * 4f
    translate(dx, -h * shape.eyeY + dy) {
        val g = shape.eyeGap * (1f + pose.squash * 0.4f)
        val k = shape.eyeScale

        // 볼터치
        for (side in listOf(-1f, 1f)) {
            val o = Offset(side * (g + 17f * k), 15f * k)
            withTransform({ scale(1f, 0.62f, o) }) {
                drawCircle(
                    Brush.radialGradient(
                        0f to BlushPink.copy(alpha = pose.blush), 0.6f to BlushPink.copy(alpha = pose.blush * 0.75f), 1f to BlushPink.copy(alpha = 0f),
                        center = o, radius = 14.5f * k,
                    ),
                    14.5f * k, o,
                )
            }
        }
        if (s == Species.BEAR) {
            drawOval(c.accent, Offset(-19f * k, -1f * k), Size(38f * k, 27f * k))
        }
        drawEye(pose, Offset(-g, 0f), k, -1f)
        drawEye(pose, Offset(g, 0f), k, 1f)
        translate(0f, 9f * k) {
            scale(k, k, Offset.Zero) { drawMouth(s, c, pose) }
        }
    }
}

private fun DrawScope.drawEye(pose: PetPose, o: Offset, k: Float, side: Float) {
    val pen = Stroke(3.8f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (pose.eyes) {
        Eyes.HAPPY -> drawPath(Path().apply {
            moveTo(o.x - 10f * k, o.y + 4f * k)
            quadraticTo(o.x, o.y - 13f * k, o.x + 10f * k, o.y + 4f * k)
        }, InkBrown, style = pen)

        Eyes.CLOSED -> drawPath(Path().apply {
            moveTo(o.x - 10f * k, o.y)
            quadraticTo(o.x, o.y + 11f * k, o.x + 10f * k, o.y)
        }, InkBrown, style = pen)

        Eyes.SQUEEZE -> drawPath(Path().apply {
            moveTo(o.x + side * 8f * k, o.y - 8f * k)
            lineTo(o.x - side * 7f * k, o.y)
            lineTo(o.x + side * 8f * k, o.y + 8f * k)
        }, InkBrown, style = pen)

        Eyes.DIZZY -> drawPath(Path().apply {
            moveTo(o.x, o.y)
            for (i in 1..26) {
                val a = i * 0.52f + pose.blink * 6f
                lineTo(o.x + side * kotlin.math.cos(a) * i * 0.46f * k, o.y + kotlin.math.sin(a) * i * 0.46f * k)
            }
        }, InkBrown, style = Stroke(3f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))

        else -> {
            val sparkle = pose.eyes == Eyes.SPARKLE
            val open = 1f - pose.blink
            if (open < 0.18f) {
                drawPath(Path().apply {
                    moveTo(o.x - 9f * k, o.y + 1f * k)
                    quadraticTo(o.x, o.y + 7f * k, o.x + 9f * k, o.y + 1f * k)
                }, InkBrown, style = pen)
                return
            }
            val rx = (if (sparkle) 11.6f else 10f) * k
            val ry = (if (sparkle) 14f else 12.6f) * k * open
            val e = Offset(o.x + pose.lookX * 1.5f, o.y)
            drawOval(
                Brush.verticalGradient(0f to Color(0xFF38211F), 0.55f to InkBrown, 1f to Color(0xFF8A5648), startY = e.y - ry, endY = e.y + ry),
                Offset(e.x - rx, e.y - ry), Size(rx * 2, ry * 2),
            )
            if (sparkle) {
                drawStar(Offset(e.x - 3.2f * k, e.y - 4.4f * k * open), 6.6f * k, Color.White)
                drawCircle(Color.White, 2.7f * k, Offset(e.x + 4.4f * k, e.y + 5.6f * k * open))
                drawCircle(Color.White.copy(alpha = 0.8f), 1.5f * k, Offset(e.x - 4f * k, e.y + 7.2f * k * open))
            } else {
                drawCircle(Color.White, 4.1f * k * open.coerceAtLeast(0.5f), Offset(e.x - 3f * k, e.y - 4.8f * k * open))
                drawCircle(Color.White.copy(alpha = 0.9f), 2f * k, Offset(e.x + 3.6f * k, e.y + 4.6f * k * open))
            }
            if (pose.eyes == Eyes.SAD) {
                // 팔자 눈썹과 눈물 방울
                drawLine(InkBrown, Offset(o.x - side * 7f * k, o.y - 23f * k), Offset(o.x + side * 6f * k, o.y - 18.5f * k), 3.2f * k, StrokeCap.Round)
                drawOval(Color(0xFFA9DEFF), Offset(e.x + side * 5f * k - 4f * k, e.y + 7f * k), Size(8f * k, 9.5f * k))
                drawCircle(Color.White, 1.6f * k, Offset(e.x + side * 5f * k - 1.2f * k, e.y + 10f * k))
            }
            if (pose.eyes == Eyes.SULK) {
                drawLine(InkBrown, Offset(o.x - side * 5f * k, o.y - 17.5f * k), Offset(o.x + side * 5f * k, o.y - 20f * k), 3.2f * k, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawMouth(s: Species, c: PetColors, pose: PetPose) {
    val pen = lineStroke(3f)
    val y = 0f
    if (s == Species.CAT || s == Species.BUNNY) {
        drawOval(Color(0xFFFF8E95), Offset(-3.6f, y - 4.4f), Size(7.2f, 5f))
    } else if (s == Species.BEAR) {
        drawOval(InkBrown, Offset(-5.4f, y - 6.4f), Size(10.8f, 7.6f))
        drawOval(Color.White.copy(alpha = 0.7f), Offset(-2.8f, y - 5.2f), Size(3.6f, 2f))
    } else {
        drawCircle(InkBrown.copy(alpha = 0.55f), 1.3f, Offset(-4f, y - 4f))
        drawCircle(InkBrown.copy(alpha = 0.55f), 1.3f, Offset(4f, y - 4f))
    }
    val top = y + 2.6f
    when (pose.mouth) {
        Mouth.OMEGA -> drawPath(Path().apply {
            moveTo(-9f, top)
            cubicTo(-8.5f, top + 6.5f, -1f, top + 6.5f, 0f, top + 0.6f)
            cubicTo(1f, top + 6.5f, 8.5f, top + 6.5f, 9f, top)
        }, InkBrown, style = pen)

        Mouth.SMILE -> drawPath(Path().apply {
            moveTo(-7.5f, top + 0.5f)
            quadraticTo(0f, top + 9f, 7.5f, top + 0.5f)
        }, InkBrown, style = pen)

        Mouth.OPEN -> {
            val d = 5f + 13f * pose.mouthOpen
            val p = Path().apply {
                moveTo(-9.5f, top)
                quadraticTo(0f, top + 3.4f, 9.5f, top)
                cubicTo(10f, top + d * 0.8f, 5f, top + d, 0f, top + d)
                cubicTo(-5f, top + d, -10f, top + d * 0.8f, -9.5f, top)
                close()
            }
            drawPath(p, Color(0xFF9E4149))
            clipPath(p) { drawOval(Color(0xFFFF97A0), Offset(-7f, top + d * 0.52f), Size(14f, 12f)) }
            drawPath(p, InkBrown, style = lineStroke(2.8f))
        }

        Mouth.SMALL_O -> {
            val r = 2.6f + 2.6f * pose.mouthOpen
            drawOval(Color(0xFF9E4149), Offset(-r, top + 0.6f), Size(r * 2, r * 2.3f))
            drawOval(InkBrown, Offset(-r, top + 0.6f), Size(r * 2, r * 2.3f), style = lineStroke(2.6f))
        }

        Mouth.FROWN -> drawPath(Path().apply {
            moveTo(-7f, top + 6f)
            cubicTo(-4f, top, 4f, top, 7f, top + 6f)
        }, InkBrown, style = pen)

        Mouth.CHEW -> {
            val q = pose.mouthOpen
            drawPath(Path().apply {
                moveTo(-7f, top + 3f + q)
                cubicTo(-3f, top + 1f - q * 2, -2f, top + 6f + q * 2, 0f, top + 3.5f)
                cubicTo(2f, top + 1f - q * 2, 3f, top + 6f + q * 2, 7f, top + 3f + q)
            }, InkBrown, style = pen)
            // 볼록해진 볼
            drawArc(c.line.copy(alpha = 0.55f), -70f, 140f, false, Offset(10f - q, top - 4f), Size(11f + q * 3, 14f), style = lineStroke(2.4f))
            drawArc(c.line.copy(alpha = 0.55f), 110f, 140f, false, Offset(-21f - q * 2, top - 4f), Size(11f + q * 3, 14f), style = lineStroke(2.4f))
        }

        Mouth.PUFF -> {
            drawPath(Path().apply {
                moveTo(-4f, top + 5f)
                quadraticTo(0f, top + 0.5f, 4f, top + 5f)
            }, InkBrown, style = pen)
        }
    }
}

/** 모서리가 둥근 네 갈래 반짝이. */
fun DrawScope.drawStar(o: Offset, r: Float, color: Color) {
    val q = r * 0.22f
    drawPath(Path().apply {
        moveTo(o.x, o.y - r)
        quadraticTo(o.x + q, o.y - q, o.x + r, o.y)
        quadraticTo(o.x + q, o.y + q, o.x, o.y + r)
        quadraticTo(o.x - q, o.y + q, o.x - r, o.y)
        quadraticTo(o.x - q, o.y - q, o.x, o.y - r)
        close()
    }, color)
}

/** 알. [crack]이 커질수록 금이 간다. */
fun DrawScope.drawEgg(species: Species, center: Offset, unit: Float, tilt: Float = 0f, squash: Float = 0f, crack: Int = 0) {
    val c = petColors(species)
    withTransform({
        translate(center.x, center.y)
        scale(unit, unit, Offset.Zero)
    }) {
        withTransform({ scale(1f, 0.18f, Offset.Zero) }) {
            drawCircle(Brush.radialGradient(0f to Color(0x55805048), 0.65f to Color(0x33805048), 1f to Color(0x00805048), center = Offset.Zero, radius = 52f), 52f, Offset.Zero)
        }
        rotate(tilt, Offset.Zero) {
            val w = 47f * (1 + squash * 0.5f)
            val h = 118f * (1 - squash)
            val p = Path().apply {
                moveTo(0f, -h)
                cubicTo(w * 0.72f, -h, w * 1.05f, -h * 0.60f, w * 1.05f, -h * 0.38f)
                cubicTo(w * 1.05f, -h * 0.12f, w * 0.62f, 0f, 0f, 0f)
                cubicTo(-w * 0.62f, 0f, -w * 1.05f, -h * 0.12f, -w * 1.05f, -h * 0.38f)
                cubicTo(-w * 1.05f, -h * 0.60f, -w * 0.72f, -h, 0f, -h)
                close()
            }
            drawPath(p, Brush.radialGradient(0f to Color.White, 0.5f to c.light, 1f to c.body, center = Offset(-w * 0.35f, -h * 0.7f), radius = h))
            clipPath(p) {
                val spot = if (species == Species.BUNNY || species == Species.BEAR) c.inner else c.accent
                val tone = if (species == Species.DINO) c.shade else spot
                drawCircle(tone.copy(alpha = 0.8f), 13f, Offset(w * 0.62f, -h * 0.66f))
                drawCircle(tone.copy(alpha = 0.8f), 9f, Offset(-w * 0.55f, -h * 0.42f))
                drawCircle(tone.copy(alpha = 0.8f), 7f, Offset(w * 0.08f, -h * 0.86f))
                drawCircle(tone.copy(alpha = 0.8f), 15f, Offset(w * 0.30f, -h * 0.14f))
                drawCircle(tone.copy(alpha = 0.8f), 6f, Offset(-w * 0.20f, -h * 0.20f))
                rotate(-28f, Offset(-w * 0.48f, -h * 0.72f)) {
                    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(-w * 0.48f - 5f, -h * 0.72f - 12f), Size(9f, 24f), CornerRadius(5f))
                }
            }
            drawPath(p, c.line, style = lineStroke())
            if (crack > 0) {
                val pts = listOf(-w * 0.95f to -h * 0.56f, -w * 0.55f to -h * 0.48f, -w * 0.30f to -h * 0.60f, 0f to -h * 0.49f, w * 0.28f to -h * 0.61f, w * 0.58f to -h * 0.50f, w * 0.98f to -h * 0.57f)
                val shown = pts.take((2 + crack * 2).coerceAtMost(pts.size))
                drawPath(Path().apply {
                    moveTo(shown[0].first, shown[0].second)
                    shown.drop(1).forEach { lineTo(it.first, it.second) }
                }, c.line, style = lineStroke(3f))
            }
        }
    }
}
