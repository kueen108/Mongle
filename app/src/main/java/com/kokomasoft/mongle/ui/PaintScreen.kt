package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.FLOOR_AT
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.Paper
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.art.formColors
import com.kokomasoft.mongle.art.petColors
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.art.roomColors
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** 그림 한 장을 다 그리는 데 걸리는 시간(초). 화면을 누르고 있으면 빨라진다. */
private const val PAINTING = 26f

/** 펫의 화실. 보여 준 사진을 펫이 크레용으로 그리고, 벽에 건 그림을 크게 본다. */
@Composable
fun PaintScreen(m: GameModel, pet: PetState, insets: PaddingValues, running: Boolean = true) {
    val art = m.easel
    val fresh = m.painting
    key(art?.art) {
        val paper = remember { art?.let { Paper(it, 820) } }
        var part by remember { mutableFloatStateOf(if (fresh) 0f else 1f) }
        var time by remember { mutableFloatStateOf(0f) }
        var since by remember { mutableFloatStateOf(if (fresh) -1f else 9f) }
        val pressing = remember { MutableInteractionSource() }
        var hurry by remember { mutableStateOf(false) }
        val arm = remember { Arm() }
        val friends = remember(pet.buddies) { pet.buddies.filter { it.out }.take(2).map { Body.of(it.ink) } }
        LaunchedEffect(running, paper) {
            if (!running) return@LaunchedEffect
            var last = 0L; var scratch = 0f
            while (true) withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now; time += dt
                if (paper == null) return@withFrameNanos
                if (part < 1f) {
                    // 종이를 한번 바라보고 나서 그리기 시작한다.
                    if (time > 0.9f) part = (part + dt / PAINTING * if (hurry) 5f else 1f).coerceAtMost(1f)
                    scratch -= dt
                    if (scratch < 0f) { m.gameSound(Sfx.SCRATCH); scratch = 0.42f }
                    if (part >= 1f) { since = 0f; m.painted() }
                } else since += dt
                val tip = paper.advance(part)
                if (tip != null) arm.follow(tip, dt)
            }
        }

        val room = roomColors(pet.room)
        val spill = LocalSpill.current
        val top = insets.calculateTopPadding()
        val bottom = insets.calculateBottomPadding()
        Box(Modifier.fillMaxSize()) {
            val label = if (paper == null) tr("화실") else if (part < 1f) tr("{0} 그림을 그리는 중", Korean.i(pet.name)) else tr("{0}의 그림", pet.name)
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = label }.clickable(pressing, null) { if (part < 1f) hurry = !hurry }) {
                time
                val more = spill.toPx(); val w = size.width; val h = size.height; val floor = h * (FLOOR_AT + 0.10f)
                drawRect(Brush.verticalGradient(listOf(room.wallTop, room.wallBottom), 0f, floor), Offset(-more, 0f), Size(w + more * 2, floor))
                drawRect(Brush.verticalGradient(listOf(room.floorTop, room.floorBottom), floor, h), Offset(-more, floor), Size(w + more * 2, h - floor))
                drawRect(room.board, Offset(-more, floor - 11.dp.toPx()), Size(w + more * 2, 11.dp.toPx()))
                // 그림에 드는 빛.
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.75f), Color.Transparent), Offset(w / 2, h * 0.34f), w * 0.85f), w * 0.85f, Offset(w / 2, h * 0.34f))

                val u = min(w / 400f, h / 800f)
                val stand = Offset(w / 2f, h - bottom.toPx() - (if (part < 1f && paper != null) 74.dp else 148.dp).toPx())
                // 펫이 서는 자리 위로 남는 만큼 종이를 놓는다.
                val head = petShape(pet.stage).height * 0.92f * u
                val area = Rect(w * 0.07f, top.toPx() + 84.dp.toPx(), w * 0.93f, stand.y - head - 34f * u)
                val pw = art?.w ?: 800; val ph = art?.h ?: 1000
                val k = min(area.width / pw, area.height / ph)
                val pop = if (since in 0f..1.2f) 1f + 0.06f * exp(-4f * since) * sin(since * 16f) else 1f
                val sheet = Size(pw * k * pop, ph * k * pop)
                val at = Offset(w / 2f - sheet.width / 2f, area.top + (area.height - sheet.height) / 2f)
                easel(Rect(at, sheet), floor + 46f * u, u, room.wood, room.woodLine)
                drawRect(Color(0xFFFDF9F0), at, sheet)
                if (paper != null) drawImage(paper.image, dstOffset = IntOffset(at.x.toInt(), at.y.toInt()), dstSize = IntSize(sheet.width.toInt(), sheet.height.toInt()))
                drawRect(room.woodLine.copy(alpha = 0.35f), at, sheet, style = Stroke(1.5.dp.toPx()))

                for ((i, b) in friends.withIndex()) {
                    val side = if (i == 0) -1f else 1f
                    val hop = if (since in 0f..5f) abs(sin(since * 7f + i)) * 20f else 0f
                    drawBuddy(b, BuddyPose(lean = 0.05f * sin(time * 2f + i), wave = 0.5f, time = time, lift = hop, lookX = -side * 0.3f, lookY = -0.9f, eyes = if (hop > 0f) Eyes.HAPPY else Eyes.OPEN, arms = if (hop > 0f) 1f else 0.2f, mouthOpen = if (hop > 0f) 0.8f else 0.2f), Offset(stand.x + side * 142f * u, stand.y - 8f * u), 0.62f * u)
                }
                painter(pet, arm, paper != null && part < 1f, stand, u, Rect(at, sheet), time, since)
                if (since in 0f..2.4f) for (i in 0 until 16) {
                    val a = i * 2f * PI.toFloat() / 16f; val go = 1f - exp(-3f * since)
                    val o = Offset(w / 2f + kotlin.math.cos(a) * sheet.width * (0.45f + 0.30f * go), at.y + sheet.height / 2f + sin(a) * sheet.height * (0.45f + 0.25f * go))
                    val c = listOf(Color(0xFFFFD76A), Color(0xFFFF9FAE), Color(0xFF8FD8FF))[i % 3].copy(alpha = (1f - since / 2.4f).coerceIn(0f, 1f))
                    if (i % 2 == 0) drawStar(o, 11f * u, c) else drawHeart(o, 9f * u, c)
                }
            }

            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp + LocalAside.current, top = top + 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CuteText(label, 22, maxLines = 1)
                    if (art != null && part >= 1f) CuteText(art.day.replace('-', '.'), 14, Tone.Soft, maxLines = 1)
                }
                JellyButton(m::closeEasel, tr("닫기"), Modifier.size(52.dp), radius = 26.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 24.dp, tint = Tone.Soft) }
            }

            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = bottom + 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    paper == null && m.sketchingPhoto -> CuteText(tr("사진을 찬찬히 보고 있어요…"), 17, align = TextAlign.Center)
                    paper != null && part < 1f -> CuteText(if (hurry) tr("슥슥 빨리 그리는 중!") else tr("화면을 톡 누르면 더 빨리 그려요."), 15, Tone.Soft, align = TextAlign.Center)
                    else -> {
                        if (paper == null) {
                            CuteText(tr("사진을 보여 주면 {0} 그림으로 그려요.", Korean.i(pet.name)), 17, align = TextAlign.Center)
                            CuteText(tr("사진은 이 폰 안에서만 보고 남기지 않아요. 펫의 그림만 남아요."), 12, Tone.Soft, Modifier.padding(top = 2.dp), align = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                        } else Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val more = pet.drawings.size > 1
                            if (more) JellyButton(m::nextDrawing, tr("다른 그림 보기"), Modifier.weight(1f), padding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) { CuteText(tr("다른 그림"), 15, maxLines = 1) }
                            JellyButton(m::takeDown, tr("그림 떼기"), Modifier.weight(1f), padding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) { CuteText(tr("그림 떼기"), 15, maxLines = 1) }
                            JellyButton({ m.shareDrawing(paper.image) }, tr("자랑하기"), Modifier.weight(1f), padding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) { CuteText(tr("자랑하기"), 15, maxLines = 1) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for ((camera, text) in listOf(true to tr("사진 찍기"), false to tr("사진 고르기"))) JellyButton({ m.paint(camera) }, text, Modifier.weight(1f), Tone.Pink, Tone.PinkDeep, padding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { GlyphIcon(if (camera) Glyph.CAMERA else Glyph.PICTURE, 26.dp); Spacer(Modifier.width(6.dp)); CuteText(text, 16, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 크레용 끝을 따라가는 손. 획이 바뀌어도 순간 이동하지 않는다. */
private class Arm {
    var x = 0.5f; var y = 0.9f
    var color = Color(0xFFFF9FAE)
    var wide = 60f
    /** 팔이 나온 쪽. -1은 왼쪽, 1은 오른쪽. */
    var side = 1f
    var out = 0f
    fun follow(t: Paper.Tip, dt: Float) {
        val k = 1f - exp(-22f * dt)
        x += (t.x - x) * k; y += (t.y - y) * k
        color = lerp(color, t.color, 1f - exp(-9f * dt)); wide += (t.wide - wide) * k
        val to = if (x < 0.42f) -1f else if (x > 0.58f) 1f else if (side < 0f) -1f else 1f
        side += (to - side) * (1f - exp(-7f * dt))
        out = min(1f, out + dt * 2.5f)
    }
}

/** 이젤. 다리 셋과 그림을 받치는 턱. */
private fun DrawScope.easel(r: Rect, foot: Float, u: Float, wood: Color, line: Color) {
    val x = r.center.x
    fun leg(a: Offset, b: Offset) { drawLine(line, a, b, 15f * u, StrokeCap.Round); drawLine(wood, a, b, 10f * u, StrokeCap.Round) }
    leg(Offset(x, r.top - 14f * u), Offset(x, foot - 40f * u))
    leg(Offset(x - 26f * u, r.top - 10f * u), Offset(x - min(r.width * 0.44f, 150f * u), foot))
    leg(Offset(x + 26f * u, r.top - 10f * u), Offset(x + min(r.width * 0.44f, 150f * u), foot))
    drawRoundRect(Color(0x22604038), Offset(r.left + 3f * u, r.top + 7f * u), Size(r.width, r.height), CornerRadius(4f * u))
    val p = 9f * u
    drawRoundRect(line, Offset(r.left - p - 2f * u, r.top - p - 2f * u), Size(r.width + (p + 2f * u) * 2, r.height + (p + 2f * u) * 2), CornerRadius(9f * u))
    drawRoundRect(wood, Offset(r.left - p, r.top - p), Size(r.width + p * 2, r.height + p * 2), CornerRadius(7f * u))
}

/** 그리는 펫. 떡처럼 죽 늘어난 팔로 종이 어디든 닿는다. */
private fun DrawScope.painter(pet: PetState, arm: Arm, working: Boolean, stand: Offset, u: Float, sheet: Rect, time: Float, since: Float) {
    val k = 1.12f * u
    val shape = petShape(pet.stage)
    val happy = since in 0f..5f
    val hop = if (happy) abs(sin(since * 6.5f)) * 24f * exp(-since * 0.5f) else 0f
    val tip = Offset(sheet.left + sheet.width * arm.x, sheet.top + sheet.height * arm.y)
    val look = Offset((tip.x - stand.x) / (sheet.width / 2), -0.9f)
    val blink = if (time % 3.4f > 3.24f) 1f else 0f
    val pose = when {
        working -> PetPose(squash = 0.02f * sin(time * 5f), tilt = look.x * 5f + 1.2f * sin(time * 7f), lookX = look.x, lookY = look.y, blink = blink, mouth = if (sin(time * 0.9f) > 0.2f) Mouth.OMEGA else Mouth.SMALL_O, mouthOpen = 0.35f, earSwing = 0.3f * sin(time * 6f), tailSwing = sin(time * 4f), blush = 0.8f)
        happy -> PetPose(squash = if (hop < 4f) 0.08f else -0.04f, lift = hop, eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, tailSwing = sin(time * 9f), blush = 1f)
        else -> PetPose(squash = 0.02f * sin(time * 2f), tilt = 2f * sin(time * 1.1f), eyes = Eyes.SPARKLE, lookY = -0.6f, blink = blink, tailSwing = sin(time * 2.4f), blush = 0.8f)
    }
    // 팔은 몸 뒤에서 옆으로 돋아 나와 얼굴을 가리지 않는다.
    if (working) reaching(pet, arm, stand, u, k, tip)
    drawPet(pet, pose, stand, k)
}

private fun DrawScope.reaching(pet: PetState, arm: Arm, stand: Offset, u: Float, k: Float, tip: Offset) {
    val shape = petShape(pet.stage)
    val c = pet.form?.takeIf { pet.stage == Stage.ADULT }?.let(::formColors) ?: petColors(pet.species)
    val from = Offset(stand.x + arm.side * shape.halfWidth * 0.72f * k, stand.y - shape.height * 0.34f * k)
    // 크레용은 손 위로 비스듬히 나와 있다.
    val fist = tip + Offset(arm.side * 13f * u, 30f * u)
    val reach = lerpOffset(from, fist, arm.out)
    val bow = Offset(stand.x + arm.side * (shape.halfWidth * k + 74f * u), from.y * 0.62f + reach.y * 0.38f)
    val path = Path().apply { moveTo(from.x - arm.side * 10f * u, from.y + 4f * u); quadraticTo(bow.x, bow.y, reach.x, reach.y) }
    // 멀리 뻗을수록 가늘어진다.
    val thick = (25f - (reach - from).getDistance() / (38f * u)).coerceIn(14f, 24f) * u
    drawPath(path, c.line, style = Stroke(thick + 6f * u, cap = StrokeCap.Round))
    drawPath(path, c.body, style = Stroke(thick, cap = StrokeCap.Round))
    translate(reach.x, reach.y) {
        rotate(-arm.side * 24f, Offset.Zero) { stick(arm.color, u) }
        drawCircle(c.line, 15.5f * u, Offset.Zero); drawCircle(c.body, 12.5f * u, Offset.Zero)
        drawCircle(c.light.copy(alpha = 0.8f), 5f * u, Offset(-3.5f * u, -4.5f * u))
    }
}

private fun lerpOffset(a: Offset, b: Offset, t: Float) = a + (b - a) * (1f - (1f - t) * (1f - t))

/** 손에 쥔 크레용. 끝이 위로 간다. */
private fun DrawScope.stick(c: Color, u: Float) = withTransform({ scale(u, u, Offset.Zero) }) {
    val dark = lerp(c, Color(0xFF45302E), 0.45f)
    val body = Path().apply { moveTo(-7f, 22f); lineTo(-7f, -20f); lineTo(-2.4f, -31f); quadraticTo(0f, -34f, 2.4f, -31f); lineTo(7f, -20f); lineTo(7f, 22f); close() }
    drawPath(body, c); drawRect(Color.White.copy(alpha = 0.45f), Offset(-7f, -13f), Size(14f, 30f)); drawPath(body, dark, style = Stroke(2.4f))
}
