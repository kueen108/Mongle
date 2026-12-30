package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Ink
import com.kokomasoft.mongle.core.Nature
import com.kokomasoft.mongle.core.Pt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** 스케치북의 크레용. */
val CRAYON_BOX = listOf(0xFF5A4038, 0xFFFF7D93, 0xFFFF9A4D, 0xFFFFCB3D, 0xFF63C27C, 0xFF5FB4F0, 0xFF8E7BE0, 0xFFB67F63).map { it.toInt() }

/** 그림 친구 한 프레임의 자세. 그림 자체가 휘고 눌린다. */
data class BuddyPose(
    val squash: Float = 0f,
    /** 위쪽이 쏠리는 정도. 1이면 키만큼. */
    val lean: Float = 0f,
    val wave: Float = 0f,
    val time: Float = 0f,
    /** 바닥에서 떠오른 높이. */
    val lift: Float = 0f,
    /** 구르거나 공중에서 돈 각도. */
    val spin: Float = 0f,
    /** 걸음. 다리를 번갈아 든다. */
    val step: Float = 0f,
    val lookX: Float = 0f,
    val lookY: Float = 0f,
    val blink: Float = 0f,
    val eyes: Eyes = Eyes.OPEN,
    val mouthOpen: Float = 0f,
    val arms: Float = 0f,
    /** 태어나는 동안 차례로 0에서 1이 된다. */
    val fill: Float = 1f,
    val gaze: Float = 1f,
    val legs: Float = 1f,
)

private fun pen(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** 다리 길이. 몸은 이만큼 떠 있다. */
const val BUDDY_LEG = 11f

fun DrawScope.drawInk(ink: List<Ink>, unit: Float, alpha: Float = 1f) {
    for (i in ink) {
        val p = i.points
        val c = Color(i.color)
        if (p.size == 1) drawCircle(c.copy(alpha = alpha), i.width * unit / 2, Offset(p[0].x * unit, p[0].y * unit))
        else crayonLine(Path().apply { moveTo(p[0].x * unit, p[0].y * unit); through(p.map { Offset(it.x * unit, it.y * unit) }) }, c, i.width * unit, alpha)
    }
}

private fun Path.through(p: List<Offset>) {
    for (k in 1 until p.size) { val a = p[k - 1]; val b = p[k]; quadraticTo(a.x, a.y, (a.x + b.x) / 2, (a.y + b.y) / 2) }
    lineTo(p.last().x, p.last().y)
}

/** 왁스가 뭉친 심과 옅은 가장자리. */
private fun DrawScope.crayonLine(path: Path, c: Color, w: Float, alpha: Float = 1f) {
    drawPath(path, c.copy(alpha = alpha * 0.55f), style = pen(w))
    drawPath(path, c.copy(alpha = alpha), style = pen(w * 0.78f))
    drawPath(path, Color.White.copy(alpha = alpha * 0.20f), style = pen(w * 0.22f))
}

/** 그림 친구. [center]는 발이 닿는 바닥, [unit]은 몸 좌표 1의 길이. */
fun DrawScope.drawBuddy(b: Body, pose: BuddyPose, center: Offset, unit: Float, shadow: Boolean = true) {
    val h = b.height
    val leg = BUDDY_LEG * pose.legs
    fun bend(x: Float, y: Float): Offset {
        val t = (-y / h).coerceIn(0f, 1.2f)
        val sway = pose.lean * h * t.pow(1.5f) + pose.wave * h * 0.07f * sin(pose.time * 5f + t * 4.2f) * t
        val hump = if (b.nature == Nature.WIGGLY) abs(pose.wave) * h * 0.22f * sin(pose.time * 7f + x / b.halfWidth * 2.6f) * t else 0f
        return Offset(x * (1f + pose.squash * 0.6f) + sway, y * (1f - pose.squash) - hump)
    }
    fun bend(p: Pt) = bend(p.x, p.y)
    val main = Color(b.color)
    val limb = lerp(main, InkBrown, 0.45f)

    withTransform({ translate(center.x, center.y); scale(unit, unit, Offset.Zero) }) {
        if (shadow) withTransform({ scale(1f, 0.17f, Offset.Zero) }) {
            val r = b.halfWidth * 1.15f * (1f - pose.lift / 220f).coerceIn(0.4f, 1f)
            drawCircle(Brush.radialGradient(0f to Color(0x55805048), 0.65f to Color(0x33805048), 1f to Color(0x00805048), center = Offset.Zero, radius = r), r, Offset.Zero)
        }
        withTransform({ translate(0f, -pose.lift - leg); rotate(pose.spin, Offset(0f, -h / 2)) }) {
            if (pose.legs > 0.02f) for (k in 0..1) {
                val hip = bend(if (k == 0) b.hips.first else b.hips.second)
                val swing = sin(pose.step + k * PI.toFloat())
                val foot = Offset(hip.x * 0.92f + swing * 5f, leg - maxOf(0f, swing) * 5f * pose.legs)
                val knee = Offset((hip.x + foot.x) / 2 + (if (k == 0) -2.5f else 2.5f), (hip.y + foot.y) / 2)
                val p = Path().apply { moveTo(hip.x, hip.y - 3f); quadraticTo(knee.x, knee.y, foot.x, foot.y - 2f) }
                drawPath(p, limb, style = pen(4.6f))
                drawOval(limb, Offset(foot.x - 5.4f + (if (k == 0) -1f else 1f), foot.y - 5.4f), Size(10.8f, 6.4f))
                val hand = bend(if (k == 0) b.hands.first else b.hands.second)
                val s = if (k == 0) -1f else 1f
                val up = pose.arms * (0.8f + 0.2f * sin(pose.time * 13f + k * 2f))
                val tip = Offset(hand.x + s * 10f * pose.legs, hand.y + (7f - 19f * up) * pose.legs - swing * 2f)
                drawPath(Path().apply { moveTo(hand.x - s * 3f, hand.y); quadraticTo(hand.x + s * 7f, hand.y + 3f - up * 4f, tip.x, tip.y) }, limb, style = pen(4.2f))
                drawCircle(limb, 3.1f, tip)
            }
            val skin = Path().apply {
                val o = b.outline.map(::bend)
                moveTo((o.last().x + o[0].x) / 2, (o.last().y + o[0].y) / 2)
                for (i in o.indices) { val z = o[(i + 1) % o.size]; quadraticTo(o[i].x, o[i].y, (o[i].x + z.x) / 2, (o[i].y + z.y) / 2) }
                close()
            }
            if (pose.fill > 0f) {
                drawPath(skin, Color(0x2E805048), style = pen(7.6f * pose.fill))
                drawPath(skin, Color.White, style = pen(5f * pose.fill))
                val light = lerp(main, Color.White, 0.80f)
                drawPath(skin, Brush.verticalGradient(listOf(lerp(light, Color.White, 0.5f), light), -h, 0f), alpha = pose.fill)
            }
            for (l in b.lines) {
                val p = l.points.map(::bend)
                val c = Color(l.color)
                if (p.size == 1) drawCircle(c, l.width / 2, p[0]) else crayonLine(Path().apply { moveTo(p[0].x, p[0].y); through(p) }, c, l.width.coerceAtLeast(2.2f))
            }
            if (pose.gaze > 0f) face(b, pose, bend(b.eyes.first), bend(b.eyes.second), b.mouth?.let(::bend))
        }
    }
}

private fun DrawScope.face(b: Body, pose: BuddyPose, l: Offset, r: Offset, mouth: Offset?) {
    val s = b.eyeSize * pose.gaze
    val line = pen(maxOf(1.6f, s * 0.36f))
    for ((k, o) in listOf(-1f to l, 1f to r)) {
        // 어떤 색 위에서도 눈이 보이도록 흰자부터 깐다.
        when {
            pose.eyes == Eyes.HAPPY || pose.eyes == Eyes.CLOSED || pose.blink > 0.8f -> {
                drawCircle(Color.White.copy(alpha = 0.75f), s * 1.12f, o)
                val up = if (pose.eyes == Eyes.HAPPY) -1f else 0.7f
                drawPath(Path().apply { moveTo(o.x - s * 0.8f, o.y - up * s * 0.25f); quadraticTo(o.x, o.y + up * s * 1.05f, o.x + s * 0.8f, o.y - up * s * 0.25f) }, InkBrown, style = line)
            }
            pose.eyes == Eyes.SQUEEZE -> drawPath(Path().apply { moveTo(o.x + k * s * 0.8f, o.y - s * 0.7f); lineTo(o.x - k * s * 0.6f, o.y); lineTo(o.x + k * s * 0.8f, o.y + s * 0.7f) }, InkBrown, style = line)
            pose.eyes == Eyes.DIZZY -> drawPath(Path().apply { moveTo(o.x, o.y); for (i in 1..20) { val a = i * 0.6f + pose.time * 7f; lineTo(o.x + kotlin.math.cos(a) * i * s * 0.05f, o.y + sin(a) * i * s * 0.05f) } }, InkBrown, style = pen(s * 0.2f + 0.6f))
            else -> {
                val open = (1f - pose.blink).coerceAtLeast(0.12f)
                drawOval(InkBrown, Offset(o.x - s * 1.18f, o.y - s * 1.18f * open), Size(s * 2.36f, s * 2.36f * open))
                drawOval(Color.White, Offset(o.x - s, o.y - s * open), Size(s * 2f, s * 2f * open))
                val p = Offset(o.x + pose.lookX * s * 0.36f, o.y + pose.lookY * s * 0.32f * open)
                drawOval(InkBrown, Offset(p.x - s * 0.62f, p.y - s * 0.66f * open), Size(s * 1.24f, s * 1.32f * open))
                drawCircle(Color.White, s * 0.24f * open, Offset(p.x - s * 0.2f, p.y - s * 0.24f * open))
            }
        }
        val c = Offset(o.x + k * s * 1.2f, o.y + s * 1.35f)
        drawOval(BlushPink.copy(alpha = 0.55f), Offset(c.x - s * 0.62f, c.y - s * 0.36f), Size(s * 1.24f, s * 0.72f))
    }
    mouth ?: return
    val m = s * 0.62f
    if (pose.mouthOpen > 0.08f) drawOval(Color(0xFFB8484F), Offset(mouth.x - m * 0.8f, mouth.y - m * 0.2f), Size(m * 1.6f, m * (0.5f + 1.5f * pose.mouthOpen)))
    else drawPath(Path().apply { moveTo(mouth.x - m, mouth.y); quadraticTo(mouth.x, mouth.y + m * 1.3f, mouth.x + m, mouth.y) }, InkBrown, style = line)
}
