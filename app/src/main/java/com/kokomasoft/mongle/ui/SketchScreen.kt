package com.kokomasoft.mongle.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.BUDDY_LEG
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.CRAYON_BOX
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawInk
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Buddy
import com.kokomasoft.mongle.core.Ink
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Sketchbook
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** 태어나는 순간의 시간표(초). */
private const val T_FILL = 0.35f
private const val T_EYES = 0.95f
private const val T_LEGS = 2.3f
private const val T_JUMP = 2.95f
private const val T_LAND = 3.65f
private const val T_NAME = 4.3f

/** 마법 스케치북. 아무거나 그리고 숨을 불어넣으면 종이에서 일어나 걸어 나온다. */
@Composable
fun SketchScreen(m: GameModel, pet: PetState, insets: PaddingValues, ime: Dp, running: Boolean = true, startBreath: Float = 0f) {
    val ink = m.draft
    var line by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var color by remember { mutableIntStateOf(CRAYON_BOX[1]) }
    var wide by remember { mutableIntStateOf(34) }
    var breath by remember { mutableFloatStateOf(startBreath) }
    var blowing by remember { mutableStateOf(false) }
    var time by remember { mutableFloatStateOf(0f) }
    var born by remember { mutableFloatStateOf(-1f) }
    var body by remember { mutableStateOf<Body?>(null) }
    var picked by remember { mutableStateOf<Buddy?>(null) }

    fun wake() {
        if (body != null) return
        val tidy = Sketchbook.tidy(ink)
        ink.clear(); ink.addAll(tidy)
        body = Body.of(tidy)
        born = 0f
        blowing = false
        m.gameSound(Sfx.LIFE)
        m.christen(tidy, body!!.nature)
    }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            time += dt
            if (body == null) {
                breath = (breath + if (blowing) dt / 1.5f else -dt * 0.9f).coerceIn(0f, 1f)
                if (breath >= 1f) wake()
            } else {
                val before = born
                born += dt
                for ((at, s) in listOf(T_EYES to Sfx.POP, T_LEGS to Sfx.SQUISH, T_JUMP to Sfx.CHIRP, T_LAND to Sfx.POP)) if (before < at && born >= at) m.gameSound(s)
            }
        }
    }

    val spill = LocalSpill.current
    BoxWithConstraints(Modifier.fillMaxSize().drawBehind { val more = spill.toPx(); drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE9DC), Color(0xFFFFD3C4))), Offset(-more, 0f), Size(size.width + more * 2, size.height)) }) {
        val top = insets.calculateTopPadding() + 10.dp
        val side = min((maxWidth - 32.dp).value, (maxHeight - top - insets.calculateBottomPadding() - 330.dp).value / 1.08f).dp.coerceAtLeast(160.dp)
        val tall = side * 1.08f
        val paperTop = top + 66.dp
        val paperLeft = (maxWidth - side) / 2

        Canvas(Modifier.fillMaxSize()) {
            val r = Rect(Offset(paperLeft.toPx(), paperTop.toPx()), Size(side.toPx(), tall.toPx()))
            val k = r.width / 1000f
            book(r)
            val b = body
            if (b == null) {
                val shake = breath * breath * 7f
                translate(r.left + sin(time * 41f) * shake * k * 3, r.top + sin(time * 37f + 1f) * shake * k * 3) {
                    if (breath > 0f) glow(ink, k, breath)
                    drawInk(ink, k)
                    if (line.isNotEmpty()) drawInk(listOf(Ink(color, wide, line.flatMap { listOf(it.x.roundToInt(), it.y.roundToInt()) })), k)
                }
                if (breath > 0.02f) wind(r, breath, time)
            } else birth(b, r, k, born, time)
        }

        if (body == null) {
            // 종이
            val c by rememberUpdatedState(color); val w by rememberUpdatedState(wide)
            Box(Modifier.offset(paperLeft, paperTop).size(side, tall).semantics { contentDescription = tr("그림 그리는 종이") }.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun at(p: Offset) = Offset((p.x / size.width * 1000f).coerceIn(20f, 980f), (p.y / size.width * 1000f).coerceIn(20f, 1060f))
                    picked = null
                    line = listOf(at(down.position))
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        for (h in e.historical) line = line.joined(at(h.position))
                        line = line.joined(at(e.position))
                        e.consume()
                        if (!e.pressed) break
                    }
                    ink += Ink(c, w, line.flatMap { listOf(it.x.roundToInt(), it.y.roundToInt()) })
                    line = emptyList()
                }
            })
            if (ink.isEmpty() && line.isEmpty()) Box(Modifier.offset(paperLeft, paperTop).size(side, tall).padding(36.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CuteText(tr("아무거나 그려 보세요.\n숨을 불어넣으면 살아나요!"), 20, Color(0xFFA08375), align = TextAlign.Center)
                    if (m.showsDrawing) CuteText(tr("그림은 이름을 지을 때 연결한 AI에게도 보여 줘요."), 13, Color(0xFFA08375), Modifier.padding(top = 10.dp), align = TextAlign.Center)
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp + LocalAside.current, top = top), verticalAlignment = Alignment.CenterVertically) {
            CuteText(tr("마법 스케치북"), 23, modifier = Modifier.weight(1f), maxLines = 1)
            if (body == null) JellyButton({ m.closeSketch() }, tr("닫기"), Modifier.size(52.dp), radius = 26.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 24.dp, tint = Tone.Soft) }
        }

        if (body == null) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = insets.calculateBottomPadding() + 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (ink.isEmpty() && pet.buddies.isNotEmpty()) Shelf(m, pet, picked) { picked = it }
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((label, w) in listOf(tr("가는 크레용") to 20, tr("보통 크레용") to 34, tr("굵은 크레용") to 64)) JellyButton({ wide = w }, label, Modifier.size(50.dp).semantics { selected = wide == w }, if (wide == w) Color(0xFFFFE3E7) else Tone.Paper, if (wide == w) Tone.Pink else Tone.Edge, 25.dp, padding = PaddingValues(0.dp)) {
                    Canvas(Modifier.size(28.dp)) { drawCircle(Color(color), size.minDimension * (0.12f + w / 64f * 0.34f)) }
                }
                Spacer(Modifier.width(10.dp))
                JellyButton({ if (ink.isNotEmpty()) ink.removeAt(ink.lastIndex) }, tr("한 획 지우기"), enabled = ink.isNotEmpty(), padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) { CuteText(tr("한 획 지우기"), 15, maxLines = 1) }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CRAYON_BOX.forEachIndexed { i, c ->
                    val on = c == color
                    Canvas(Modifier.weight(1f).height(54.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { color = c; m.gameSound(Sfx.POP) }.semantics { contentDescription = tr("크레용 {0}번", i + 1); selected = on }) { crayon(Color(c), if (on) 0f else 9.dp.toPx()) }
                }
            }
            Spacer(Modifier.height(8.dp))
            val ready = Sketchbook.enough(ink)
            Breath(ready, breath, { blowing = it && ready }) { if (ready) wake() }
        }

        val hint = m.christening
        AnimatedVisibility(born >= T_NAME, Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it } + fadeIn()) {
            var name by remember { mutableStateOf("") }
            var typed by remember { mutableStateOf(false) }
            LaunchedEffect(hint) { if (!typed && hint != null) name = hint.name }
            val done = { if (name.isNotBlank()) m.adopt(name.trim(), ink.toList(), body!!.nature) }
            Column(Modifier.fillMaxWidth().background(Tone.Paper, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = maxOf(ime, insets.calculateBottomPadding()) + 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CuteText(tr("살아났어요!"), 24)
                CuteText(body?.nature?.label.orEmpty(), 16, Tone.Berry)
                CuteText(if (hint == null) tr("{0} 그림을 보며 이름을 생각하고 있어요…", com.kokomasoft.mongle.core.Korean.i(pet.name)) else hint.what?.let { tr("{0}의 생각: {1}!", pet.name, it) } ?: tr("이름을 지어 주세요"), 15, Tone.Soft, align = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Field(name, { typed = true; name = it.trimStart().take(if (Words.lang.wide) 8 else 12) }, tr("이름을 지어 주세요"), Modifier.fillMaxWidth(), align = TextAlign.Center, onDone = { done() })
                Spacer(Modifier.height(10.dp))
                JellyButton({ done() }, tr("집에 데려가기"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep, enabled = name.isNotBlank()) { CuteText(tr("집에 데려가기"), 19, maxLines = 1) }
            }
        }
    }
}

private fun List<Offset>.joined(p: Offset) = if (isEmpty() || hypot(last().x - p.x, last().y - p.y) > 5f) this + p else this

/** 꾹 누르는 동안 숨이 차오른다. 화면을 읽어 주는 도구로는 한 번 누르면 된다. */
@Composable
private fun Breath(ready: Boolean, amount: Float, blow: (Boolean) -> Unit, now: () -> Unit) {
    val hold by rememberUpdatedState(blow)
    val label = if (ready) tr("꾹 눌러 숨 불어넣기") else tr("조금만 더 크게 그려 줘!")
    Box(
        Modifier.fillMaxWidth().height(62.dp).semantics { contentDescription = label; role = Role.Button; onClick { now(); true } }.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                hold(true)
                while (true) { val e = awaitPointerEvent(); e.changes.forEach { it.consume() }; if (e.changes.none { it.pressed }) break }
                hold(false)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(if (ready) Tone.PinkDeep else Tone.Edge, size = size, cornerRadius = r)
            val inside = Size(size.width - 6.dp.toPx(), size.height - 9.dp.toPx())
            drawRoundRect(if (ready) Tone.Pink else Tone.Paper, Offset(3.dp.toPx(), 3.dp.toPx()), inside, r)
            if (amount > 0f) drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFFFF1A8), Color(0xFFFFFFFF))), Offset(3.dp.toPx(), 3.dp.toPx()), Size(maxOf(inside.height, inside.width * amount), inside.height), r)
        }
        CuteText(if (amount > 0f) tr("후우우…") else label, 19, if (ready) Tone.Ink else Tone.Soft, Modifier.padding(horizontal = 20.dp).padding(bottom = 3.dp), maxLines = 1)
    }
}

/** 예전에 살아난 친구들. */
@Composable
private fun Shelf(m: GameModel, pet: PetState, picked: Buddy?, pick: (Buddy?) -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    val now = pet.buddies.firstOrNull { it.bornAt == picked?.bornAt }
    if (now == null) CuteText(tr("스케치북 친구들"), 15, Tone.Soft)
    else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CuteText(now.name, 16, maxLines = 1)
        val tight = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        val move = if (now.out) tr("쉬게 하기") else tr("방으로 부르기")
        JellyButton({ m.call(now, !now.out) }, move, color = Tone.Pink, edge = Tone.PinkDeep, padding = tight) { CuteText(move, 14, maxLines = 1) }
        JellyButton({ m.erase(now); pick(null) }, tr("지우기"), padding = tight) { CuteText(tr("지우기"), 14, Tone.Soft, maxLines = 1) }
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pet.buddies.forEach { b ->
            val on = b.bornAt == now?.bornAt
            val body = remember(b.bornAt) { Body.of(b.ink) }
            JellyButton({ pick(if (on) null else b) }, b.name, Modifier.size(72.dp).semantics { selected = on }, if (on) Color(0xFFFFE3E7) else if (b.out) Tone.Paper else Color(0xFFF6E7DC), if (on) Tone.Pink else Tone.Edge, 20.dp, padding = PaddingValues(4.dp)) {
                Canvas(Modifier.size(60.dp)) { drawBuddy(body, BuddyPose(eyes = if (b.out) Eyes.OPEN else Eyes.CLOSED), Offset(size.width / 2, size.height * 0.96f), size.height / 128f) }
            }
        }
    }
}

private fun DrawScope.crayon(c: Color, down: Float) = translate(0f, down) {
    val w = min(size.width * 0.62f, 30.dp.toPx()); val x = (size.width - w) / 2
    val dark = androidx.compose.ui.graphics.lerp(c, Color(0xFF45302E), 0.35f)
    val tip = Path().apply { moveTo(x + w * 0.10f, w * 0.75f); lineTo(x + w * 0.36f, w * 0.12f); quadraticTo(x + w * 0.5f, 0f, x + w * 0.64f, w * 0.12f); lineTo(x + w * 0.90f, w * 0.75f); close() }
    drawPath(tip, c); drawPath(tip, dark, style = Stroke(1.6.dp.toPx()))
    drawRoundRect(c, Offset(x, w * 0.72f), Size(w, size.height), CornerRadius(w * 0.16f))
    drawRect(Color.White.copy(alpha = 0.45f), Offset(x, w * 1.05f), Size(w, w * 0.62f))
    drawRoundRect(dark, Offset(x, w * 0.72f), Size(w, size.height), CornerRadius(w * 0.16f), style = Stroke(1.6.dp.toPx()))
}

/** 스프링이 달린 도화지. */
private fun DrawScope.book(r: Rect) {
    val p = 6.dp.toPx()
    drawRoundRect(Color(0xFFD9998A), Offset(r.left - p, r.top - p * 1.5f), Size(r.width + p * 2, r.height + p * 3f), CornerRadius(p * 3))
    drawRoundRect(Color(0xFFEBD9CB), Offset(r.left, r.top + p * 0.8f), r.size, CornerRadius(p * 1.6f))
    drawRoundRect(Color(0xFFFFFDF8), r.topLeft, r.size, CornerRadius(p * 1.6f))
    val gap = r.width / 14f
    for (i in 1..13) for (j in 1..15) drawCircle(Color(0xFFF1E3D8), 1.4.dp.toPx(), Offset(r.left + i * gap, r.top + j * gap).takeIf { it.y < r.bottom - 6 } ?: continue)
    for (i in 0..9) {
        val x = r.left + r.width * (0.06f + i * 0.0978f)
        drawCircle(Color(0xFFCBB3A6), p * 0.62f, Offset(x, r.top + p * 1.3f))
        drawLine(Color(0xFF9C8379), Offset(x, r.top + p * 1.3f), Offset(x, r.top - p * 1.9f), p * 0.55f, StrokeCap.Round)
        drawLine(Color(0xFFE9DDD6), Offset(x - p * 0.08f, r.top + p * 0.9f), Offset(x - p * 0.08f, r.top - p * 1.6f), p * 0.18f, StrokeCap.Round)
    }
}

private fun DrawScope.glow(ink: List<Ink>, k: Float, a: Float) {
    for (i in ink) { val p = i.points; if (p.size > 1) drawPath(Path().apply { moveTo(p[0].x * k, p[0].y * k); p.drop(1).forEach { lineTo(it.x * k, it.y * k) } }, Color(0xFFFFE27A).copy(alpha = 0.55f * a), style = Stroke((i.width + 46f * a) * k, cap = StrokeCap.Round)) }
}

/** 아래에서 불어 올라가 종이 위를 맴도는 숨. */
private fun DrawScope.wind(r: Rect, a: Float, time: Float) {
    for (i in 0 until 6) {
        val t = (time * 0.9f + i / 6f) % 1f
        val x0 = r.center.x + (i - 2.5f) * r.width * 0.11f
        val p = Path()
        for (s in 0..14) {
            val q = (t + s * 0.016f).coerceAtMost(1.1f)
            val y = r.bottom + r.width * 0.42f - q * r.width * 1.15f
            val x = x0 + sin(q * 6f + i * 1.3f) * r.width * 0.07f
            if (s == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, Color.White.copy(alpha = 0.9f * a * sin(t * PI.toFloat())), style = Stroke(11.dp.toPx() * (0.6f + (i % 3) * 0.3f), cap = StrokeCap.Round))
        drawPath(p, Color(0xFFFFDD7D).copy(alpha = 0.7f * a * sin(t * PI.toFloat())), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun ease(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
/** 튀어나오며 살짝 넘쳤다가 돌아온다. */
private fun pop(t: Float) = if (t <= 0f) 0f else if (t >= 1f) 1f else 1f + 2.0f * (t - 1f).pow(3) + 1.0f * (t - 1f).pow(2)

private fun DrawScope.birth(b: Body, r: Rect, k: Float, t: Float, time: Float) {
    val foot = Offset(r.left + b.foot.x * k, r.top + b.foot.y * k)
    val unit = k / b.unit
    val c = Offset(foot.x, foot.y - b.height * unit / 2)
    // 종이에 남은 자리
    if (t > T_FILL) withTransform({ translate(foot.x, foot.y); scale(unit, unit, Offset.Zero) }) {
        val hole = Path().apply { b.outline.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
        drawPath(hole, Color(0xFFF3E4D8))
        drawPath(hole, Color(0xFFD9B9A8), style = Stroke(1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))))
    }
    // 빛이 터진다
    val flash = (t / 0.8f).coerceIn(0f, 1f)
    if (flash < 1f) {
        val wide = r.width * (0.2f + flash * 0.7f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF4C2).copy(alpha = 0.95f * (1 - flash)), Color(0x00FFF4C2)), c, wide), wide, c)
    }
    val jump = ease((t - T_JUMP) / (T_LAND - T_JUMP))
    // 펼친 폰처럼 납작한 화면에서도 이름 짓는 판에 발이 가리지 않는다.
    val ground = Offset(size.width / 2, min(r.bottom + (size.height - r.bottom) * 0.02f + 48.dp.toPx(), size.height - 286.dp.toPx()))
    val big = min(size.width * 0.0042f, unit)
    val u = unit + (big - unit) * jump
    val at = Offset(foot.x + (ground.x - foot.x) * jump, foot.y + (ground.y - foot.y) * jump - sin(jump * PI.toFloat()) * r.width * 0.42f)
    val after = t - T_LAND
    val bounce = if (after > 0f) 0.30f * sin(after * 16f) * kotlin.math.exp(-after * 4.5f) else 0f
    val ready = if (t in T_LEGS + 0.25f..T_JUMP) ease((t - T_LEGS - 0.25f) / 0.35f) * 0.18f else 0f
    val legs = pop((t - T_LEGS) / 0.45f)
    val look = when { t < T_EYES + 0.75f -> 0f; t < T_EYES + 1.05f -> -1f; t < T_EYES + 1.35f -> 1f; else -> 0f }
    drawBuddy(
        b,
        BuddyPose(
            squash = bounce + ready - 0.07f * (1f - ease((t - T_FILL) / 0.6f)) + 0.02f * sin(time * 3f),
            wave = if (t < T_EYES) 1f else if (after > 0f) 0.5f else 0.3f, time = time, fill = pop((t - T_FILL) / 0.4f).coerceAtLeast(0f).coerceAtMost(1f), gaze = pop((t - T_EYES) / 0.35f),
            legs = legs, lookX = look, blink = if (t in T_EYES + 0.45f..T_EYES + 0.6f) 1f else 0f,
            arms = if (t > T_JUMP) 1f else 0f, eyes = if (after > 0f && sin(after * 1.7f) > -0.3f) Eyes.HAPPY else Eyes.OPEN, mouthOpen = if (t > T_JUMP) 0.8f else 0f,
            spin = if (jump > 0f && jump < 1f) jump * 360f else 0f,
            // 다리가 돋기 전에는 그렸던 자리에 그대로 붙어 있다.
            lift = -BUDDY_LEG * legs * (1f - ease((t - T_LEGS) / 0.5f)),
        ),
        at, u, shadow = t > T_JUMP,
    )
    for (i in 0 until 18) {
        val s = (t - T_FILL) * 0.9f
        if (s !in 0f..1f) break
        val a = i * 2.4f
        val d = r.width * (0.12f + 0.42f * ease(s)) * (0.7f + (i % 4) * 0.13f)
        val o = Offset(c.x + cos(a) * d, c.y + sin(a) * d + s * s * r.width * 0.12f)
        rotate(s * 200f + i * 30f, o) { drawStar(o, (7f + i % 3 * 3f).dp.toPx() * (1 - s), Color(CRAYON_BOX[1 + i % 6])) }
    }
}
