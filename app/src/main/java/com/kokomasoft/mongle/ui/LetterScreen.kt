package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.core.Day
import com.kokomasoft.mongle.core.Letter
import com.kokomasoft.mongle.core.Letters
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.Wait
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

private val LINE = Color(0xFFEAD3C2)
/** How long the pet takes to put a letter away, and to take one out. */
private const val SEAL_TIME = 5.2f
private const val OPEN_TIME = 3.0f

/** Writing to the future, handing it over, and reading it when the day has come. [at] fixes the time for a still preview. */
@Composable
fun LetterScreen(m: GameModel, pet: PetState, insets: PaddingValues, ime: Dp, running: Boolean = true, at: Float? = null) {
    var t by remember(m.desk) { mutableFloatStateOf(at ?: 0f) }
    LaunchedEffect(running, m.desk) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now -> if (last != 0L) t += ((now - last) / 1e9f).coerceAtMost(0.05f); last = now }
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF4B3A5E), Color(0xFF8A5F73), Color(0xFFE0A58C))))) {
        when (m.desk) {
            Desk.WRITE -> Writing(m, pet, insets, ime, t)
            Desk.SEAL -> m.letter?.let { Sealing(m, pet, it, insets, t) }
            Desk.OPEN -> m.letter?.let { Reading(m, pet, it, insets, t) }
            null -> Unit
        }
        JellyButton(m::closeDesk, tr("닫기"), Modifier.align(Alignment.TopEnd).padding(top = insets.calculateTopPadding() + 10.dp, end = 14.dp + LocalAside.current).size(48.dp), radius = 24.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 22.dp) }
    }
}

@Composable
private fun Writing(m: GameModel, pet: PetState, insets: PaddingValues, ime: Dp, t: Float) {
    var wait by rememberSaveable { mutableStateOf(Wait.MONTH) }
    val focus = LocalFocusManager.current
    val typing = ime > 0.dp
    val day = Day.parse(pet.today)
    Column(Modifier.fillMaxSize().padding(top = insets.calculateTopPadding() + 12.dp, bottom = maxOf(ime, insets.calculateBottomPadding()) + 12.dp).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CuteText(tr("미래의 나에게"), 24, Color(0xFFFFF1E2), Modifier.padding(horizontal = 56.dp, vertical = 8.dp), TextAlign.Center)
        if (!typing) {
            CuteText(tr("{0} 배 속에 넣어 뒀다가, 그날이 되면 꺼내 줄 거예요.", com.kokomasoft.mongle.core.Korean.i(pet.name)), 15, Color(0xFFF6DCCB), align = TextAlign.Center)
            // The pet leans over the top of the paper.
            Canvas(Modifier.fillMaxWidth().height(104.dp)) {
                val u = size.height / 118f
                drawPet(pet, PetPose(squash = 0.02f * sin(t * 2f), lookY = 0.9f, lookX = 0.3f * sin(t * 0.7f), blink = if (t % 3.9f > 3.75f) 1f else 0f, eyes = if (m.draftLetter.length > 20) Eyes.SPARKLE else Eyes.OPEN, mouth = Mouth.OMEGA, blush = 0.9f, tilt = 2f * sin(t)), Offset(center.x, size.height + 34f * u), u)
            }
        } else Spacer(Modifier.height(6.dp))
        Column(Modifier.weight(1f).widthIn(max = 520.dp).fillMaxWidth().background(Color(0xFFFFFBF2), RoundedCornerShape(20.dp)).border(2.dp, LINE, RoundedCornerShape(20.dp)).padding(18.dp)) {
            CuteText(day?.let { Words.monthDay(it) } ?: pet.today, 14, Tone.Berry)
            Spacer(Modifier.height(6.dp))
            val hint = tr("그때의 나는 잘 지내고 있을까? 지금 마음을 적어 보세요.")
            BasicTextField(
                m.draftLetter, { m.draftLetter = it.take(Letters.MOST) }, Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = tr("미래로 보내는 편지") },
                textStyle = TextStyle(fontFamily = LocalCuteFont.current, fontSize = 18.sp, lineHeight = 28.sp, color = Tone.Ink), cursorBrush = SolidColor(Tone.PinkDeep),
                decorationBox = { inner -> Box(Modifier.fillMaxSize()) { if (m.draftLetter.isEmpty()) CuteText(hint, 17, Tone.Soft.copy(alpha = 0.7f)); inner() } },
            )
            if (m.draftLetter.length > Letters.MOST - 200) CuteText("${m.draftLetter.length} / ${Letters.MOST}", 12, Tone.Soft, Modifier.align(Alignment.End))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.widthIn(max = 520.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (w in Wait.entries) JellyButton({ wait = w }, w.label, Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = w == wait }, if (w == wait) Color(0xFFDDF4E2) else Tone.Paper, if (w == wait) Color(0xFF8CCB9D) else Tone.Edge, 18.dp, padding = PaddingValues(4.dp)) { CuteText(w.label, 13, align = TextAlign.Center, maxLines = 2) }
        }
        Spacer(Modifier.height(8.dp))
        val due = day?.let { Letters.opens(it, wait) }
        val label = tr("{0}에게 맡기기", pet.name)
        JellyButton({ focus.clearFocus(); m.sealLetter(wait) }, label, Modifier.widthIn(max = 520.dp).fillMaxWidth(), Tone.Pink, Tone.PinkDeep, enabled = m.draftLetter.isNotBlank()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CuteText(label, 18, maxLines = 1)
                due?.let { CuteText(tr("{0}년 {1}에 열려요", it.year, Words.monthDay(it)), 12, Tone.Soft, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun Sealing(m: GameModel, pet: PetState, l: Letter, insets: PaddingValues, t: Float) {
    LaunchedEffect(t > 2.35f) { if (t in 2.35f..3.4f) m.gameSound(Sfx.SQUISH) }
    LaunchedEffect(t > 3.6f) { if (t in 3.6f..4.6f) m.gameSound(Sfx.HEART) }
    Canvas(Modifier.fillMaxSize()) {
        val u = size.width.coerceAtMost(size.height * 0.62f) / 400f
        val o = Offset(center.x, size.height * 0.66f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE3C0).copy(alpha = 0.5f), Color.Transparent), Offset(o.x, o.y - 80f * u), 260f * u), 260f * u, Offset(o.x, o.y - 80f * u))
        // Mouth and belly sit lower on a smaller body.
        val tall = petShape(pet.stage).height / petShape(Stage.ADULT).height
        val fly = ((t - 1.3f) / 1.0f).coerceIn(0f, 1f); val e = fly * fly * (3 - 2 * fly)
        val gulp = t - 2.3f
        val full = t > 2.3f
        val beat = if (t > 3.5f) { val b = (t - 3.5f) % 1f; exp(-7f * b) + if (b > 0.2f) 0.6f * exp(-7f * (b - 0.2f)) else 0f } else 0f
        val pose = when {
            !full -> PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, mouthOpen = ((t - 0.9f) / 0.5f).coerceIn(0.2f, 1f), lookY = -0.9f * (1f - e), armL = 0.9f, armR = 0.9f, blush = 0.9f)
            gulp < 1.1f -> PetPose(eyes = Eyes.CLOSED, mouth = Mouth.CHEW, squash = 0.16f * exp(-2.6f * gulp) * sin(gulp * 15f) + 0.04f, blush = 1f)
            else -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OMEGA, squash = 0.03f * beat + 0.02f * sin(t * 2f), armL = 0.15f, armR = 0.15f, blush = 1f, tilt = 2.5f * sin(t * 1.5f))
        }
        drawPet(pet, pose, o, u * 1.5f)
        // The letter keeps a small light inside the soft belly.
        if (gulp > 0.9f) {
            val a = ((gulp - 0.9f) / 0.6f).coerceIn(0f, 1f); val c = Offset(o.x, o.y - 27f * tall * u)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3B8).copy(alpha = (0.5f + 0.3f * beat) * a), Color.Transparent), c, (54f + 16f * beat) * u), (54f + 16f * beat) * u, c)
            drawEnvelope(c, 30f * u, a * 0.85f, 0f)
        }
        if (!full) {
            val pop = (t / 0.4f).coerceIn(0f, 1f)
            val y = o.y - 300f * u + (300f - 66f * tall) * u * e - 26f * u * sin(fly * PI.toFloat())
            rotate(-6f + 8f * sin(t * 2f) * (1f - e), Offset(o.x, y)) { drawEnvelope(Offset(o.x, y), 128f * u * (1f - 0.72f * e) * (0.7f + 0.3f * pop), pop, ((0.9f - t) / 0.5f).coerceIn(0f, 1f)) }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 30.dp).padding(bottom = insets.calculateBottomPadding() + 26.dp), Arrangement.Bottom, Alignment.CenterHorizontally) {
        val a = ((t - 3.4f) / 0.7f).coerceIn(0f, 1f)
        CuteText(tr("꿀꺽. 배 속에 꼭 넣어 뒀어."), 21, Color(0xFFFFF7EC), Modifier.alpha(a), TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Day.parse(l.opens)?.let { CuteText(tr("{0}년 {1}에 꺼내 줄게.", it.year, Words.monthDay(it)), 17, Color(0xFFFFF7EC), Modifier.alpha(a), TextAlign.Center) }
        Spacer(Modifier.height(18.dp))
        JellyButton(m::closeDesk, tr("잘 부탁해"), Modifier.alpha(((t - SEAL_TIME + 0.6f) / 0.5f).coerceIn(0f, 1f)).widthIn(min = 180.dp), Tone.Pink, Tone.PinkDeep, enabled = t > SEAL_TIME - 0.6f) { CuteText(tr("잘 부탁해"), 18) }
    }
}

@Composable
private fun Reading(m: GameModel, pet: PetState, l: Letter, insets: PaddingValues, t: Float) {
    LaunchedEffect(t > 1.7f) { if (t in 1.7f..2.6f) m.gameSound(Sfx.CHIRP) }
    val show = ((t - OPEN_TIME + 0.5f) / 0.7f).coerceIn(0f, 1f)
    if (show < 1f) Canvas(Modifier.fillMaxSize().alpha(1f - show)) {
        val u = size.width.coerceAtMost(size.height * 0.62f) / 400f
        val o = Offset(center.x, size.height * 0.68f)
        val out = ((t - 0.9f) / 0.9f).coerceIn(0f, 1f); val e = 1f - (1f - out) * (1f - out)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE3C0).copy(alpha = 0.5f), Color.Transparent), Offset(o.x, o.y - 80f * u), 260f * u), 260f * u, Offset(o.x, o.y - 80f * u))
        val pose = if (t < 0.9f) PetPose(eyes = Eyes.CLOSED, mouth = Mouth.OMEGA, squash = 0.07f * sin(t * 20f), blush = 1f) else PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, mouthOpen = 0.9f - 0.4f * e, lookY = -0.9f * e, armL = e, armR = e, squash = -0.06f * sin(e * PI.toFloat()), blush = 1f)
        drawPet(pet, pose, o, u * 1.5f)
        if (out > 0f) { val c = Offset(o.x, o.y - (80f + 210f * e) * u); rotate(10f * sin(t * 5f) * (1f - e), c) { drawEnvelope(c, (30f + 120f * e) * u, 1f, ((t - 1.9f) / 0.5f).coerceIn(0f, 1f)) } }
    }
    if (show > 0f) Column(Modifier.fillMaxSize().alpha(show).padding(top = insets.calculateTopPadding() + 12.dp, bottom = insets.calculateBottomPadding() + 14.dp).padding(horizontal = 18.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        CuteText(tr("예전의 내가 보낸 편지"), 22, Color(0xFFFFF1E2), Modifier.padding(horizontal = 56.dp, vertical = 8.dp), TextAlign.Center)
        Column(Modifier.weight(1f, fill = false).widthIn(max = 520.dp).fillMaxWidth().graphicsLayer { translationY = (1f - show) * 60f }.background(Color(0xFFFFFBF2), RoundedCornerShape(20.dp)).border(2.dp, LINE, RoundedCornerShape(20.dp)).verticalScroll(rememberScrollState()).padding(20.dp)) {
            val day = Day.parse(l.day)
            CuteText(if (day != null) tr("{0}년 {1}", day.year, Words.monthDay(day)) else l.day, 14, Tone.Berry)
            Spacer(Modifier.height(8.dp))
            CuteText(l.text, 18)
            Spacer(Modifier.height(18.dp))
            // What the pet remembers of that day.
            Column(Modifier.fillMaxWidth().background(Color(0xFFFFEFE0), RoundedCornerShape(18.dp)).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(96.dp).graphicsLayer { rotationZ = -4f }) {
                        drawRoundRect(Color.White, cornerRadius = CornerRadius(10f)); val q = size.width * 0.07f
                        drawRect(Color(0xFFCDEBFF), Offset(q, q), Size(size.width - q * 2, size.height - q * 3.2f)); drawRect(Color(0xFFBFE6B9), Offset(q, size.height * 0.62f), Size(size.width - q * 2, size.height * 0.38f - q * 2.2f))
                        drawPet(l.species, l.stage, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OMEGA, armR = 0.7f + 0.25f * sin(t * 6f), blush = 0.9f), Offset(center.x, size.height * 0.80f), size.width / 235f, l.worn[Slot.HAT], l.worn[Slot.NECK], l.worn[Slot.FACE], form = l.form)
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        CuteText(if (l.name == pet.name) tr("그날의 나, {0}", l.name) else tr("그날 편지를 맡은 {0}", l.name), 15)
                        CuteText(tr("우리가 만난 지 {0}일째였어.", l.age), 14, Tone.Soft)
                    }
                }
                if (l.events.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    CuteText(tr("그날 있었던 일"), 13, Tone.Berry)
                    for (e in l.events) CuteText("· $e", 14, Tone.Soft)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.widthIn(max = 520.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val again = tr("답장 쓰기"); val done = tr("고마워")
            JellyButton(m::writeLetter, again, Modifier.weight(1f)) { CuteText(again, 17, maxLines = 1) }
            JellyButton(m::closeDesk, done, Modifier.weight(1f), Tone.Pink, Tone.PinkDeep) { CuteText(done, 17, maxLines = 1) }
        }
    }
}

/** An envelope of [w] with a heart seal. [open] lifts the flap and lets the paper out. */
fun DrawScope.drawEnvelope(c: Offset, w: Float, alpha: Float, open: Float) {
    if (alpha <= 0f) return
    val h = w * 0.66f; val l = c.x - w / 2; val t = c.y - h / 2
    val line = Color(0xFFD79A86).copy(alpha = alpha); val pen = Stroke(w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val flap = Path().apply { moveTo(l + w * 0.03f, t + h * 0.04f); lineTo(c.x, t + h * (0.58f - 1.12f * open)); lineTo(l + w * 0.97f, t + h * 0.04f) }
    if (open > 0.45f) { drawPath(flap, Color(0xFFFFE3D2).copy(alpha = alpha)); drawPath(flap, line, style = pen) }
    drawRoundRect(Color(0xFFFFE9DA).copy(alpha = alpha), Offset(l, t), Size(w, h), CornerRadius(w * 0.06f))
    if (open > 0f) {
        val up = h * 0.62f * open
        drawRoundRect(Color(0xFFFFFDF6).copy(alpha = alpha), Offset(l + w * 0.09f, t + h * 0.08f - up), Size(w * 0.82f, h * 0.8f), CornerRadius(w * 0.03f))
        for (i in 0..2) drawLine(Color(0xFFE5C9B8).copy(alpha = alpha), Offset(l + w * 0.19f, t + h * (0.24f + i * 0.14f) - up), Offset(l + w * (0.8f - i * 0.1f), t + h * (0.24f + i * 0.14f) - up), w * 0.018f, StrokeCap.Round)
    }
    val front = Path().apply { moveTo(l, t + h * 0.06f); lineTo(c.x, t + h * 0.62f); lineTo(l + w, t + h * 0.06f); lineTo(l + w, t + h * 0.94f); lineTo(l, t + h * 0.94f); close() }
    drawPath(front, Color(0xFFFFF3E8).copy(alpha = alpha))
    drawRoundRect(line, Offset(l, t), Size(w, h), CornerRadius(w * 0.06f), style = pen)
    drawLine(line, Offset(l + w * 0.03f, t + h * 0.95f), Offset(l + w * 0.38f, t + h * 0.5f), pen.width, StrokeCap.Round); drawLine(line, Offset(l + w * 0.97f, t + h * 0.95f), Offset(l + w * 0.62f, t + h * 0.5f), pen.width, StrokeCap.Round)
    if (open <= 0.45f) { drawPath(flap, Color(0xFFFFE3D2).copy(alpha = alpha)); drawPath(flap, line, style = pen); drawHeart(Offset(c.x, t + h * (0.5f - open * 0.6f)), w * 0.10f, Color(0xFFFF7F93).copy(alpha = alpha)) }
}

/** The pet holds out a letter whose day has come. */
@Composable
fun LetterTicket(m: GameModel, l: Letter, modifier: Modifier) = Box(modifier) {
    JellyButton({ m.openLetter(l) }, tr("예전의 내가 보낸 편지 열기"), Modifier.graphicsLayer { m.anim.frame; rotationZ = 2.5f * sin(m.anim.time * 2f); translationY = -abs(sin(m.anim.time * 2.4f)) * 5f }, Color(0xFFFFF6EC), Color(0xFFE9B7A4), 20.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.LETTER, 34.dp)
            Spacer(Modifier.size(8.dp))
            Column { CuteText(tr("드디어 오늘이야!"), 12, Tone.Soft, maxLines = 1); CuteText(tr("예전의 네가 보낸 편지"), 16, maxLines = 1) }
        }
    }
}
