package com.kokomasoft.mongle.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.Paper
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.cloud
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawEgg
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawPlace
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Films
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Reel
import com.kokomasoft.mongle.core.Shot
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Size of the picture on the wall, in units where the screen is 400 wide. */
private const val WIDE = 360f
private const val HIGH = 270f

/** Everything that has to be prepared once for the film. */
private class Props(pet: PetState, shots: List<Shot>) {
    val bodies = shots.flatMap { it.buddies }.associate { it.bornAt to Body.of(it.ink) }
    val seated = pet.buddies.filter { it.out }.take(2).map { Body.of(it.ink) }
    val drawing: ImageBitmap? = shots.firstNotNullOfOrNull { it.drawing }?.let { Paper(it, 560).finish() }
}

/** The pet shows the film of the two of us on the wall of the dark room. [at] fixes the time for a still preview. */
@Composable
fun FilmScreen(m: GameModel, pet: PetState, shots: List<Shot>, insets: PaddingValues, running: Boolean = true, at: Float? = null) {
    val spill = LocalSpill.current
    val props = remember(shots) { Props(pet, shots) }
    val long = Films.long(shots)
    // Seconds of film shown so far. Negative while the pet winds the projector.
    var t by remember { mutableFloatStateOf(at ?: -1f) }
    var time by remember { mutableFloatStateOf(at ?: 0f) }
    var over by remember { mutableStateOf(at != null && at >= long) }
    LaunchedEffect(running, m.rolling) {
        if (!running) return@LaunchedEffect
        var last = 0L
        if (!m.rolling) { t = -1f; over = false }
        while (true) withFrameNanos { now ->
            val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now; time += dt
            if (!m.rolling) return@withFrameNanos
            t = if (t < 0f) 0f else t + dt
            // The music leads; the picture drifts after it instead of jumping.
            val heard = m.filmAt
            if (heard >= 0 && !over) { val s = heard / 1000f; t = if (abs(s - t) > 0.4f) s else t + (s - t) * 0.06f }
            if (t >= long && !over) { over = true; m.filmOver() }
        }
    }
    val shot by remember(shots) { derivedStateOf { shots.lastOrNull { t >= it.from } } }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF1B1420))) {
        val u = maxWidth / 400f
        val tall = maxHeight / u
        val top = screenTop(tall, insets.calculateTopPadding() / u)
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 400f
            scale(k, k, Offset.Zero) { hall(pet, props, shots, shot, t, time, tall, top, spill.toPx() / k, m.score) }
        }

        // Words inside the picture.
        Box(Modifier.offset(u * 20f, u * top).size(u * WIDE, u * HIGH)) {
            val s = shot
            if (s != null && t >= 0f) {
                val own = t - s.from
                val a = (own / 0.7f).coerceIn(0f, 1f) * ((s.until - t) / 0.6f).coerceIn(0f, 1f)
                when (s.reel) {
                    Reel.TITLE -> Column(Modifier.fillMaxSize().alpha(a), Arrangement.Center, Alignment.CenterHorizontally) {
                        CuteText(s.words[0], 30, Color(0xFF6A4638), align = TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        CuteText(s.words[1], 17, Color(0xFF9A7462), align = TextAlign.Center)
                    }
                    Reel.HELLO -> Box(Modifier.align(Alignment.TopCenter).padding(top = u * 26f).widthIn(max = u * 300f).graphicsLayer { val p = ((own - 0.9f) / 0.35f).coerceIn(0f, 1f); scaleX = 0.7f + 0.3f * p; scaleY = scaleX; alpha = min(a, p) }.background(Color(0xFFFFF9F0), RoundedCornerShape(22.dp)).padding(horizontal = 20.dp, vertical = 12.dp)) {
                        val said = s.words[0]
                        // Typed letter by letter, the way it arrived that day.
                        CuteText(said.take(((own - 1.2f) * 11f).toInt().coerceIn(0, said.length)).ifEmpty { " " }, if (said.length > 34) 16 else 20, align = TextAlign.Center)
                    }
                    Reel.MEMORY -> for ((i, w) in s.words.withIndex()) {
                        val p = ((own - 1.0f - i * 0.9f) / 0.9f).coerceIn(0f, 1f)
                        val o = STARS[i]
                        Box(Modifier.offset(u * (o.x - 90f), u * (o.y + 10f)).widthIn(max = u * 180f).align(Alignment.TopStart).alpha(min(a, p))) { CuteText(w, 13, Color(0xFFFFF3C8), Modifier.widthIn(min = u * 180f), TextAlign.Center) }
                    }
                    Reel.TODAY -> {
                        val p = ((own - 11.2f) / 0.9f).coerceIn(0f, 1f)
                        val who = if (s.words.size > 1) tr("{0} 그리고 {1}", s.words[0], s.words[1]) else tr("{0} 그리고 너", s.words[0])
                        if (p > 0f) Column(Modifier.fillMaxSize().alpha(p), Arrangement.Center, Alignment.CenterHorizontally) {
                            CuteText(tr("나온 이들"), 14, Color(0xFF9A7462))
                            CuteText(who, 25, Color(0xFF6A4638), align = TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            CuteText(tr("다음 이야기에 계속"), 15, Color(0xFFB8405C))
                        }
                    }
                    else -> Unit
                }
            }
        }

        // What the pet says over the picture.
        Box(Modifier.offset(y = u * (top + HIGH + 16f)).fillMaxWidth().padding(horizontal = 26.dp), contentAlignment = Alignment.TopCenter) {
            if (t < 0f) CuteText(tr("잠깐만, 필름 좀 감고…"), 17, Color(0xFFE9D3C4), align = TextAlign.Center)
            else shot?.takeIf { it.lines.isNotEmpty() }?.let { s ->
                val lines = s.lines
                // The closing lines leave room for the credits.
                val span = (if (s.reel == Reel.TODAY) 11.4f else s.reel.seconds) / lines.size
                val own = t - s.from; val i = (own / span).toInt()
                val a = ((own - i * span) / 0.5f).coerceIn(0f, 1f) * (((i + 1) * span - own) / 0.4f).coerceIn(0f, 1f)
                if (i < lines.size) CuteText(lines[i], 19, Color(0xFFFFF1E2), Modifier.alpha(a), TextAlign.Center)
            }
        }

        JellyButton(m::closeFilm, tr("닫기"), Modifier.align(Alignment.TopEnd).padding(top = insets.calculateTopPadding() + 10.dp, end = 14.dp + LocalAside.current).size(48.dp), Color(0xFF3A2C3C), Color(0xFF2A1F2E), radius = 24.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 22.dp, tint = Color(0xFFBFA9B4)) }

        AnimatedVisibility(over, Modifier.align(Alignment.BottomCenter).padding(horizontal = 22.dp).padding(bottom = insets.calculateBottomPadding() + 18.dp), enter = fadeIn(tween(900)), exit = fadeOut()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                JellyButton(m::roll, tr("다시 보기"), Modifier.weight(1f)) { CuteText(tr("다시 보기"), 17, maxLines = 1) }
                JellyButton(m::closeFilm, tr("불 켜기"), Modifier.weight(1f), Tone.Pink, Tone.PinkDeep) { CuteText(tr("불 켜기"), 17, maxLines = 1) }
            }
        }
    }
}

private fun screenTop(tall: Float, inset: Float) = maxOf(inset + 66f, (tall - 790f) * 0.5f + 84f).coerceAtMost(tall * 0.24f).coerceAtLeast(inset + 14f)

private val STARS = listOf(Offset(104f, 58f), Offset(252f, 92f), Offset(112f, 140f), Offset(250f, 182f))

/** The dark room: picture, beam, projector, and the small audience. */
private fun DrawScope.hall(pet: PetState, props: Props, shots: List<Shot>, shot: Shot?, t: Float, time: Float, tall: Float, top: Float, spill: Float, score: Synth.Show?) {
    val lit = if (t < 0f) 0f else (t / 1.2f).coerceIn(0f, 1f)
    val flick = lit * (0.94f + 0.04f * sin(time * 31f) * sin(time * 7.3f) + 0.02f * sin(time * 57f))
    val floor = tall - 134f
    val last = shot?.reel == Reel.TODAY
    val own = if (shot == null) 0f else t - shot.from
    val mood = lerp(Color(0xFFFFE2BC), shot?.let { glow(it.reel) } ?: Color(0xFFFFE2BC), 0.6f)

    // Wall and floor take a little of the light from the picture.
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2A1F2E), Color(0xFF1E1622)), 0f, floor), Offset(-spill, 0f), Size(400f + spill * 2, floor))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2E2029), Color(0xFF140E18)), floor, tall), Offset(-spill, floor), Size(400f + spill * 2, tall - floor))
    val mid = Offset(200f, top + HIGH / 2)
    drawCircle(Brush.radialGradient(listOf(mood.copy(alpha = 0.34f * flick), Color.Transparent), mid, 380f), 380f, mid)
    scale(1f, 0.24f, Offset(200f, floor + 20f)) { drawCircle(Brush.radialGradient(listOf(mood.copy(alpha = 0.28f * flick), Color.Transparent), Offset(200f, floor + 20f), 230f), 230f, Offset(200f, floor + 20f)) }

    // The picture.
    val frame = RoundRect(Rect(20f, top, 20f + WIDE, top + HIGH), CornerRadius(10f))
    val hole = Path().apply { addRoundRect(frame) }
    drawPath(hole, Color(0xFF3A2D38))
    if (lit > 0f) clipPath(hole) {
        translate(20f, top) {
            if (shot != null) {
                // A slow push in, like a hand-held camera holding its breath.
                val zoom = 1f + 0.05f * (own / shot.reel.seconds).coerceIn(0f, 1f)
                translate(0.5f * sin(time * 9f), 0.4f * sin(time * 11f)) { scale(zoom, zoom, Offset(WIDE / 2, HIGH * 0.55f)) { scene(pet, props, shot, own, time) } }
                // Each scene opens and closes like an eye.
                val open = min((own / 0.55f).coerceIn(0f, 1f), if (last) 1f else ((shot.until - t) / 0.45f).coerceIn(0f, 1f))
                if (open < 1f) drawRect(Color(0xFF241A26).copy(alpha = 1f - open * open * (3 - 2 * open)), Offset.Zero, Size(WIDE, HIGH))
            }
            film(time)
        }
        drawRect(Color(0xFF241A26).copy(alpha = (1f - flick).coerceIn(0f, 1f)), Offset(20f, top), Size(WIDE, HIGH))
    }
    drawPath(hole, mood.copy(alpha = 0.5f * lit), style = Stroke(2f))

    // The projector sits on a stool and throws its light up.
    val lens = Offset(92f, floor - 66f)
    if (lit > 0f) {
        val beam = Path().apply { moveTo(lens.x, lens.y - 5f); lineTo(frame.left, frame.bottom); lineTo(frame.right, frame.bottom); lineTo(lens.x, lens.y + 5f); close() }
        drawPath(beam, Brush.verticalGradient(listOf(mood.copy(alpha = 0.05f * flick), mood.copy(alpha = 0.24f * flick)), frame.bottom, lens.y))
        clipPath(beam) {
            for (i in 0 until 26) {
                val q = (i * 0.618f + time * (0.012f + 0.006f * (i % 4))) % 1f
                val y = frame.bottom + (lens.y - frame.bottom) * ((i * 0.377f + sin(time * 0.3f + i) * 0.03f) % 1f).coerceIn(0f, 1f)
                drawCircle(Color(0xFFFFF0D8).copy(alpha = 0.10f + 0.25f * abs(sin(time * 0.9f + i * 2f)) * lit), 1f + i % 3 * 0.6f, Offset(40f + q * 320f, y))
            }
        }
    }
    projector(Offset(66f, floor - 6f), time, if (t < 0f) 2.2f else if (last && own > 14f) 0.3f else 1f, lit)

    // The audience. Friends watch the picture; the pet turns to the owner in the last scene.
    for ((i, b) in props.seated.withIndex()) {
        val x = if (i == 0) 330f else 372f
        val hop = if (last && own > 11f) abs(sin(time * 6f + i)) * 9f else 0f
        drawBuddy(b, BuddyPose(lean = 0.04f * sin(time * 1.4f + i), wave = 0.3f, time = time, lift = hop, lookX = -0.5f, lookY = if (last && own > 10f) 0f else -0.9f, eyes = if (hop > 0f) Eyes.HAPPY else Eyes.OPEN, arms = if (hop > 0f) 1f else 0.1f, mouthOpen = 0.2f), Offset(x, floor + 20f + i * 8f), 0.56f)
    }
    val turn = if (last) ((own - 1.0f) / 0.9f).coerceIn(0f, 1f) else 0f
    val joy = shot != null && shot.reel in listOf(Reel.FOOD, Reel.BUDDY, Reel.DRAWING) && own > 1f
    val ms = (t * 1000f).toInt()
    val note = score?.sung?.lastOrNull { it.at <= ms && ms < it.at + it.long }
    val blink = if (time % 3.7f > 3.55f) 1f else 0f
    val done = last && own > 11f
    val pose = when {
        t < 0f -> PetPose(squash = 0.03f * sin(time * 9f), tilt = -7f, lookX = -0.9f, lookY = 0.2f, armL = 0.5f + 0.35f * sin(time * 12f), mouth = Mouth.OMEGA, blink = blink, blush = 0.7f)
        note != null && turn > 0.3f -> PetPose(squash = -0.05f * note.high, tilt = 3.5f * sin(time * 2.1f), eyes = Eyes.HAPPY, mouth = Mouth.OPEN, mouthOpen = 0.3f + 0.4f * note.high, blush = 1f, tailSwing = sin(time * 2f))
        done -> PetPose(squash = 0.02f * sin(time * 2f), tilt = 2f * sin(time * 1.4f), eyes = Eyes.HAPPY, mouth = Mouth.OMEGA, armL = 0.7f, armR = 0.7f, blush = 1f, tailSwing = sin(time * 5f))
        else -> PetPose(
            squash = 0.018f * sin(time * 1.9f), tilt = 2f * sin(time * 0.8f) + (1f - turn) * 3f, lookX = 0.15f * (1f - turn) + 0.1f * sin(time * 0.5f), lookY = -1f * (1f - turn), blink = blink,
            eyes = if (turn > 0.5f) Eyes.SPARKLE else if (joy) Eyes.HAPPY else Eyes.SPARKLE, mouth = if (note != null) Mouth.SMALL_O else Mouth.OMEGA, mouthOpen = 0.3f, blush = 0.85f, tailSwing = sin(time * 1.7f), earSwing = 0.2f * sin(time * 1.3f),
        )
    }
    val seat = Offset(194f, floor + 34f)
    drawPet(pet, pose, seat, if (pet.stage == Stage.ADULT) 0.92f else 1.06f)
    // Light of the picture on the dark little body.
    if (turn < 1f || !done) scale(1f, 1.1f, Offset(seat.x, seat.y - 60f)) { drawCircle(Brush.radialGradient(listOf(Color(0xFF1B1420).copy(alpha = 0.30f * (1f - 0.6f * turn)), Color.Transparent), Offset(seat.x, seat.y - 20f), 100f), 100f, Offset(seat.x, seat.y - 20f)) }
    if (done) for (i in 0 until 7) { val q = (time * 0.22f + i * 0.143f) % 1f; drawHeart(Offset(seat.x - 84f + i * 28f + sin(q * 8f + i) * 9f, seat.y - 96f - q * 150f), 6f + i % 3 * 2f, Color(0xFFFF8FA3).copy(alpha = sin(q * PI.toFloat()) * 0.9f)) }
}

private fun glow(r: Reel) = when (r) {
    Reel.EGG -> Color(0xFFFFC9A0); Reel.HELLO -> Color(0xFFFFC4CE); Reel.FOOD -> Color(0xFFFFD08A); Reel.BUDDY -> Color(0xFFBFE8C4); Reel.TRIP -> Color(0xFFA8DCF0)
    Reel.DRAWING -> Color(0xFFFFE9B8); Reel.GROW -> Color(0xFFC8E0FF); Reel.HUG -> Color(0xFFFF9F98); Reel.SONG -> Color(0xFFD4BFFF); Reel.MEMORY -> Color(0xFF8C92E0); else -> Color(0xFFFFE9C8)
}

/** Old film: soft corners, dust and a hair now and then. */
private fun DrawScope.film(time: Float) {
    val c = Offset(WIDE / 2, HIGH / 2)
    drawRect(Color(0xFFFFB870).copy(alpha = 0.07f), Offset.Zero, Size(WIDE, HIGH))
    drawRect(Brush.radialGradient(0.55f to Color.Transparent, 1f to Color(0xFF3A2018).copy(alpha = 0.46f), center = c, radius = WIDE * 0.62f), Offset.Zero, Size(WIDE, HIGH))
    val step = (time * 12f).toInt()
    for (i in 0 until 5) {
        val h = (step * 7919 + i * 104_729) and 0xFFFF
        if (h % 3 == 0) drawCircle(Color(0xFF4A3028).copy(alpha = 0.35f), 0.8f + h % 5 * 0.3f, Offset(h % 360f, (h / 7) % 270f))
    }
    if ((step / 9) % 4 == 0) { val x = (step / 9 * 97) % 360f; drawLine(Color.White.copy(alpha = 0.16f), Offset(x, 0f), Offset(x + 1f, HIGH), 0.8f) }
}

private fun DrawScope.projector(o: Offset, time: Float, speed: Float, lit: Float) {
    val dark = Color(0xFF5A4450); val body = Color(0xFF8A6A76); val light = Color(0xFFB391A0)
    fun Path.round(l: Float, t: Float, r: Float, b: Float, c: Float) = addRoundRect(RoundRect(l, t, r, b, CornerRadius(c)))
    // Stool
    for (x in listOf(-20f, 20f)) drawLine(Color(0xFF4A3530), Offset(o.x + x * 0.8f, o.y - 22f), Offset(o.x + x, o.y + 20f), 6f, StrokeCap.Round)
    drawPath(Path().apply { round(o.x - 32f, o.y - 32f, o.x + 32f, o.y - 20f, 6f) }, Color(0xFF6B4C42))
    rotate(-14f, Offset(o.x, o.y - 46f)) {
        drawPath(Path().apply { round(o.x + 18f, o.y - 64f, o.x + 34f, o.y - 46f, 4f) }, dark)
        drawCircle(lerp(Color(0xFF3A2C38), Color(0xFFFFF3D8), lit), 7f, Offset(o.x + 34f, o.y - 55f))
        drawPath(Path().apply { round(o.x - 26f, o.y - 74f, o.x + 22f, o.y - 34f, 10f) }, body)
        drawPath(Path().apply { round(o.x - 20f, o.y - 69f, o.x + 16f, o.y - 62f, 4f) }, light.copy(alpha = 0.6f))
        // A heart-shaped vent lets out a little light.
        drawHeart(Offset(o.x - 2f, o.y - 48f), 7f, lerp(dark, Color(0xFFFFC07A), lit))
        for ((i, c) in listOf(Offset(o.x - 20f, o.y - 90f), Offset(o.x + 16f, o.y - 92f)).withIndex()) {
            drawCircle(dark, 18f, c); drawCircle(light, 15f, c)
            rotate(time * 140f * speed + i * 30f, c) { for (j in 0 until 4) { val a = j * PI.toFloat() / 2; drawCircle(dark, 4f, Offset(c.x + cos(a) * 8.5f, c.y + sin(a) * 8.5f)) } }
            drawCircle(dark, 2.6f, c)
        }
    }
}

/** One scene, drawn in a box of [WIDE] x [HIGH]. [s] is seconds since it began. */
private fun DrawScope.scene(pet: PetState, props: Props, shot: Shot, s: Float, time: Float) {
    fun back(vararg c: Long) = drawRect(Brush.verticalGradient(c.map { Color(it) }, 0f, HIGH), Offset(-20f, -20f), Size(WIDE + 40f, HIGH + 40f))
    fun ground(y: Float, c: Long) = drawRect(Color(c), Offset(-20f, y), Size(WIDE + 40f, HIGH - y + 40f))
    fun pop(from: Float, long: Float = 0.5f): Float { val q = ((s - from) / long).coerceIn(0f, 1f); return if (q <= 0f) 0f else 1f + exp(-5f * q) * sin(q * 11f) * 0.35f - (1f - q) * (1f - q) }
    val cx = WIDE / 2
    when (shot.reel) {
        Reel.TITLE -> {
            back(0xFFFFF3DE, 0xFFFFE3C4)
            // Countdown rings of an old leader.
            for (r in listOf(118f, 104f)) drawCircle(Color(0xFFD9B594).copy(alpha = 0.45f), r, Offset(cx, HIGH / 2), style = Stroke(1.6f))
            val a = s * 360f % 360f
            drawArc(Color(0xFFE8C6A4).copy(alpha = 0.30f), -90f, a, true, Offset(cx - 104f, HIGH / 2 - 104f), Size(208f, 208f))
            for (i in 0 until 6) drawHeart(Offset(30f + i * 60f, 24f + 6f * sin(time * 1.5f + i)), 5f, Color(0xFFFFA9B4).copy(alpha = 0.8f))
        }
        Reel.EGG -> {
            val born = 4.9f
            val morning = ((s - born) / 1.2f).coerceIn(0f, 1f)
            back(0xFF57405C, 0xFF9A6A68)
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE7BE), Color(0xFFFFC6B4)), 0f, HIGH), Offset(-20f, -20f), Size(WIDE + 40f, HIGH + 40f), alpha = morning)
            val o = Offset(cx, 226f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0C8).copy(alpha = 0.55f + 0.3f * morning), Color.Transparent), Offset(cx, 165f), 150f), 150f, Offset(cx, 165f))
            drawOval(Color(0xFFE79A9A), Offset(cx - 92f, 208f), Size(184f, 42f)); drawOval(Color(0xFFF8BDB8), Offset(cx - 84f, 207f), Size(168f, 32f))
            if (s < born) {
                val shake = if (s > 1.4f) sin(s * 22f) * 5f * ((sin(s * 2.6f) + 1f) / 2f) * ((s - 1f) / 3f).coerceIn(0f, 1f) else 0f
                drawEgg(pet.species, o, 1.05f, shake, 0f, if (s < 2.2f) 0 else if (s < 3.2f) 1 else if (s < 4.1f) 2 else 3)
            } else {
                val up = s - born; val h = 1f + exp(-4f * up) * sin(up * 15f) * 0.22f
                val look = up > 1.3f
                drawPet(pet.species, Stage.BABY, PetPose(squash = 0.16f * exp(-4f * up) * cos(up * 15f) + 0.015f * sin(time * 3f), eyes = if (look) Eyes.SPARKLE else Eyes.CLOSED, mouth = if (look) Mouth.SMALL_O else Mouth.SMILE, mouthOpen = 0.4f, blush = 0.9f, lookY = if (look) -0.1f else 0f, tilt = if (up > 2.4f) 5f * sin((up - 2.4f) * 2f) else 0f), o, 1.12f * h.coerceIn(0.8f, 1.2f))
                // Bits of shell fly off.
                for (i in 0 until 9) { val a = -PI.toFloat() * (0.1f + 0.1f * i); val d = 150f * (1f - exp(-3f * up)); val p = Offset(cx + cos(a) * d, 165f + sin(a) * d * 0.7f + 120f * up * up * 0.5f); rotate(up * 200f + i * 40f, p) { drawArc(Color(0xFFFFF6EA).copy(alpha = (1.6f - up).coerceIn(0f, 1f)), 20f, 200f, true, Offset(p.x - 8f, p.y - 8f), Size(16f, 16f)) } }
            }
        }
        Reel.HELLO -> {
            back(0xFFFFE3E0, 0xFFFFD0C4); ground(206f, 0xFFF2B8A8)
            drawCircle(Color(0xFFFFF0E4).copy(alpha = 0.8f), 120f, Offset(cx, 190f))
            val heard = s > 1.4f
            drawPet(pet.species, Stage.BABY, PetPose(squash = 0.015f * sin(time * 3f) - if (s in 1.4f..2f) 0.08f else 0f, lookY = -0.9f, eyes = if (s > 5f) Eyes.HAPPY else Eyes.SPARKLE, mouth = if (heard && s < 5f) Mouth.SMALL_O else Mouth.OMEGA, mouthOpen = 0.4f, blush = if (heard) 1f else 0.6f, tilt = if (s > 5f) 5f * sin(time * 3f) else 6f, earSwing = if (heard) 0.3f * sin(time * 4f) else 0f), Offset(cx, 240f), 1.06f)
            if (s > 4.5f) for (i in 0 until 4) { val q = ((s - 4.5f) * 0.5f + i * 0.25f) % 1f; drawHeart(Offset(cx - 66f + i * 44f, 160f - q * 70f), 7f, Color(0xFFFF7F93).copy(alpha = sin(q * PI.toFloat()))) }
        }
        Reel.FOOD -> {
            back(0xFFFFF0CC, 0xFFFFD9A0); ground(210f, 0xFFF0BE84)
            for (i in 0 until 9) { val x = (i * 47f + 14f - s * 9f).mod(WIDE + 60f) - 30f; val y = 26f + (i * 53f) % 110f; rotate(sin(time + i) * 14f, Offset(x, y)) { drawFood(pet.favorite, Offset(x, y), 30f) } }
            val bite = s > 2.3f
            drawPet(pet.species, if (pet.stage == Stage.EGG) Stage.BABY else Stage.BABY, PetPose(eyes = if (bite) Eyes.HAPPY else Eyes.SPARKLE, mouth = if (bite) Mouth.CHEW else Mouth.OPEN, mouthOpen = if (bite) abs(sin(s * 9f)) else 1f, squash = if (bite) 0.04f * abs(sin(s * 9f)) else 0f, lookY = if (bite) 0f else -0.8f, armL = if (bite) 0.3f else 0.8f, armR = if (bite) 0.3f else 0.8f, blush = 1f), Offset(cx, 246f), 1.25f)
            val fall = (s / 2.3f).coerceIn(0f, 1f); val gone = ((s - 2.1f) / 0.5f).coerceIn(0f, 1f)
            if (gone < 1f) drawFood(pet.favorite, Offset(cx, 30f + 150f * fall * fall), 62f * (1f - gone))
        }
        Reel.BUDDY -> {
            back(0xFFE8F6DC, 0xFFCDEBC8); ground(206f, 0xFFA6D8A0)
            // The sketchbook they came out of.
            rotate(-5f, Offset(cx, 205f)) { drawRoundRect(Color(0xFFD9B594), Offset(cx - 128f, 176f), Size(256f, 62f), CornerRadius(8f)); drawRoundRect(Color(0xFFFFFDF6), Offset(cx - 122f, 170f), Size(244f, 60f), CornerRadius(7f)) }
            val n = shot.buddies.size
            for ((i, b) in shot.buddies.withIndex()) {
                val body = props.bodies[b.bornAt] ?: continue
                val k = pop(0.6f + i * 0.9f); if (k <= 0f) continue
                val x = cx + (i - (n - 1) / 2f) * 104f
                val unit = min(1.35f, 96f / (body.halfWidth * 2)) * k
                drawBuddy(body, BuddyPose(lean = 0.06f * sin(time * 2f + i), wave = 0.6f, time = time, lift = abs(sin(time * 3.6f + i)) * 16f, eyes = Eyes.HAPPY, arms = 1f, mouthOpen = 0.7f, legs = 1f), Offset(x, 214f), unit)
            }
        }
        Reel.TRIP -> {
            val two = shot.cards.size > 1
            val turn = if (two) ((s - 3.6f) / 0.8f).coerceIn(0f, 1f) else 0f
            val e = turn * turn * (3 - 2 * turn)
            for ((i, card) in shot.cards.withIndex()) {
                val dx = (i - e) * (WIDE + 20f)
                if (abs(dx) > WIDE + 10f) continue
                translate(dx, 0f) {
                    // Places draw themselves to fit the canvas, so cut the canvas down to the picture first.
                    val rightOf = size.width - WIDE; val below = size.height - HIGH
                    inset(0f, 0f, rightOf, below) { drawPlace(card.place); }
                    drawPet(card.species, card.stage, PetPose(squash = 0.02f * sin(time * 2.4f), armR = 0.75f + 0.25f * sin(time * 9f), eyes = Eyes.HAPPY, mouth = Mouth.OPEN, mouthOpen = 0.6f, blush = 0.95f, tilt = 3f * sin(time * 1.6f)), Offset(cx, 246f), 1.0f, card.worn[Slot.HAT], card.worn[Slot.NECK], card.worn[Slot.FACE], form = card.form)
                    inset(0f, 0f, rightOf, below) { drawPlace(card.place, front = true) }
                }
            }
        }
        Reel.DRAWING -> {
            back(0xFFFFF4DC, 0xFFFFE4B8); ground(222f, 0xFFE8B98A)
            val art = props.drawing
            if (art != null) {
                val k = min(190f / art.width, 176f / art.height); val w = art.width * k; val h = art.height * k
                val x = 196f - w * 0.28f; val y = 18f + (176f - h) / 2
                rotate(2.5f * sin(time * 0.7f), Offset(x + w / 2, y)) {
                    drawRoundRect(Color(0xFFB98A62), Offset(x - 9f, y - 9f), Size(w + 18f, h + 18f), CornerRadius(6f))
                    drawImage(art, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(w.toInt(), h.toInt()))
                }
            }
            drawPet(pet.species, if (pet.stage > Stage.BABY) Stage.CHILD else Stage.BABY, PetPose(squash = 0.02f * sin(time * 2.6f), eyes = if (s > 4f) Eyes.HAPPY else Eyes.SPARKLE, mouth = Mouth.OMEGA, armR = 0.9f, lookX = 0.7f, lookY = -0.5f, tilt = 4f, blush = 1f), Offset(78f, 250f), 0.86f)
        }
        Reel.GROW -> {
            back(0xFFDDEBFF, 0xFFFFE4EC); ground(214f, 0xFFF0C4BC)
            val stages = Stage.entries.filter { it != Stage.EGG && it <= pet.stage }
            // Pencil marks on the door frame.
            drawRoundRect(Color(0xFFE2B48C), Offset(20f, -10f), Size(26f, 232f), CornerRadius(3f))
            for ((i, st) in stages.withIndex()) {
                val k = pop(0.5f + i * 1.5f); if (k <= 0f) continue
                val x = (if (stages.size == 3) listOf(92f, 168f, 276f) else listOf(120f, 246f))[i]; val unit = (if (stages.size == 3) listOf(0.52f, 0.62f, 0.72f) else listOf(0.66f, 0.84f))[i]
                val y = 214f - unit * com.kokomasoft.mongle.art.petShape(st).height
                drawLine(Color(0xFFB8405C).copy(alpha = k.coerceIn(0f, 1f)), Offset(24f, y), Offset(42f, y), 2.6f, StrokeCap.Round)
                val newest = i == stages.size - 1
                drawPet(pet.species, st, PetPose(squash = 0.02f * sin(time * 2.6f + i), eyes = if (newest && s > 4f) Eyes.HAPPY else Eyes.OPEN, mouth = Mouth.OMEGA, armL = if (newest && s > 3.6f) 0.9f else 0f, armR = if (newest && s > 3.6f) 0.9f else 0f, blush = 0.9f, lookX = if (newest) 0f else 0.7f), Offset(x, 232f), unit * k, form = pet.form)
            }
        }
        Reel.HUG -> {
            back(0xFF5A2C38, 0xFF8E4A4C)
            val beat = (time * 1.05f) % 1f; val b = exp(-7f * beat) + if (beat > 0.2f) 0.6f * exp(-7f * (beat - 0.2f)) else 0f
            val c = Offset(cx, 150f); val r = 190f + 26f * b
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD9B0), Color(0xFFFF9F8A).copy(alpha = 0.5f), Color.Transparent), c, r), r, c)
            drawPet(pet.species, pet.stage, PetPose(squash = 0.08f + 0.03f * b, eyes = Eyes.CLOSED, mouth = Mouth.SMILE, blush = 1f, tilt = 3f * sin(time * 1.1f)), Offset(cx, 244f), if (pet.stage == Stage.ADULT) 1.22f else 1.5f, form = pet.form)
            drawHeart(Offset(cx, 222f), 11f + 5f * b, Color(0xFFFF5F7C).copy(alpha = 0.45f + 0.4f * b))
        }
        Reel.SONG -> {
            back(0xFF6C5AA8, 0xFFC79AD0)
            for (i in 0 until 4) { val y = 46f + i * 16f; val p = Path().apply { moveTo(-10f, y); for (x in 0..12) lineTo(x * 32f, y + 9f * sin(x * 0.7f + time * 1.2f)) }; drawPath(p, Color.White.copy(alpha = 0.34f), style = Stroke(1.8f)) }
            for (i in 0 until 8) {
                val x = (i * 52f - time * 34f).mod(WIDE + 40f) - 20f; val y = 50f + (i * 29f) % 48f + 9f * sin(x / 32f * 0.7f + time * 1.2f)
                val c = Color(NOTE_COLORS[i % NOTE_COLORS.size]).let { lerp(it, Color.White, 0.45f) }
                drawOval(c, Offset(x - 8f, y - 6f), Size(15f, 11f)); drawLine(c, Offset(x + 6f, y), Offset(x + 6f, y - 26f), 3f, StrokeCap.Round)
            }
            drawPet(pet.species, pet.stage, PetPose(squash = -0.03f * sin(time * 4f), tilt = 6f * sin(time * 2.1f), eyes = Eyes.HAPPY, mouth = Mouth.OPEN, mouthOpen = 0.35f + 0.3f * sin(time * 4f), blush = 1f, armL = 0.4f, armR = 0.4f), Offset(cx, 250f), 1.1f, form = pet.form)
        }
        Reel.MEMORY -> {
            back(0xFF1E2458, 0xFF5A4C98)
            val all = min(90, 24 + pet.memories.size)
            for (i in 0 until all) { val x = (i * 0.618f % 1f) * WIDE; val y = (i * 0.377f % 1f) * 215f; drawCircle(Color.White.copy(alpha = (0.25f + 0.6f * abs(sin(time * (0.7f + i % 4 * 0.2f) + i))) * ((s - i * 0.03f) / 0.6f).coerceIn(0f, 1f)), 0.9f + i % 3 * 0.5f, Offset(x, y)) }
            val named = shot.words.size
            val lit = if (named == 0) 4 else named
            for (i in 0 until lit) {
                val k = pop(0.8f + i * 0.9f); if (k <= 0f) continue
                val o = STARS[i]
                if (i > 0) { val q = ((s - 0.8f - i * 0.9f) / 0.6f).coerceIn(0f, 1f); val z = STARS[i - 1]; drawLine(Color(0xFFFFF3C4).copy(alpha = 0.45f), z, Offset(z.x + (o.x - z.x) * q, z.y + (o.y - z.y) * q), 1.4f) }
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4).copy(alpha = 0.5f), Color.Transparent), o, 24f), 24f, o)
                drawStar(o, 9.5f * k * (1f + 0.15f * sin(time * 4f + i)), Color(0xFFFFF6D0))
            }
            drawCircle(Color(0xFF2E2C62), 210f, Offset(cx, 424f))
            drawPet(pet.species, pet.stage, PetPose(lookY = -1f, lookX = -0.3f, eyes = Eyes.SPARKLE, mouth = Mouth.OMEGA, tilt = -4f, blush = 0.8f), Offset(cx + 6f, 236f), 0.36f, form = pet.form)
        }
        Reel.TODAY -> {
            // The film runs out and only warm light is left, waiting for the next scene.
            back(0xFFFFF6E4, 0xFFFFE6C8)
            val end = ((s - 10.8f) / 0.8f).coerceIn(0f, 1f)
            if (end < 1f) {
                val open = ((s - 4f) / 0.8f).coerceIn(0f, 1f)
                // An empty frame, drawn in pencil, with two places in it.
                val a = open * (1f - end)
                val p = Stroke(2.6f, cap = StrokeCap.Round, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(9f, 8f), time * 6f))
                drawRoundRect(Color(0xFFC79A78).copy(alpha = a), Offset(66f, 46f), Size(WIDE - 132f, 178f), CornerRadius(18f), style = p)
                for (i in 0..1) drawHeart(Offset(cx - 34f + i * 68f, 135f + 4f * sin(time * 2f + i * 2f)), 21f, Color(0xFFFF9FAE).copy(alpha = a * (0.35f + 0.2f * sin(time * 2f + i))))
                if (open < 1f) { val now = 1f - open; drawPet(pet, PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OMEGA, armR = 0.8f + 0.2f * sin(time * 9f), blush = 1f), Offset(cx, 236f), 1.2f * (0.9f + 0.1f * now)); drawRect(Color(0xFFFFF0D8).copy(alpha = open), Offset(-20f, -20f), Size(WIDE + 40f, HIGH + 40f)) }
            }
        }
    }
}

/** The ticket the pet holds out on a day worth looking back on. */
@Composable
fun FilmTicket(m: GameModel, modifier: Modifier) = Box(modifier) {
    JellyButton(m::openFilm, tr("우리 둘의 영화 보기"), Modifier.graphicsLayer { m.anim.frame; rotationZ = 2f * sin(m.anim.time * 1.5f) }, Color(0xFFFFF0CF), Color(0xFFE5BE82), 20.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.FILM, 32.dp)
            Spacer(Modifier.size(8.dp))
            Column { CuteText(tr("보여 줄 게 있어"), 12, Tone.Soft, maxLines = 1); CuteText(tr("우리 둘의 영화"), 17, maxLines = 1) }
        }
    }
}
