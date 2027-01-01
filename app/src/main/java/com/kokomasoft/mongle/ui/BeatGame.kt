package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Rules of drumming along. Times are in milliseconds of the song, and the pitch of a note picks one of three drums. */
class BeatGame(val show: Synth.Show) {
    class Note(val at: Int, val lane: Int) {
        /** 0 waiting, 1 good, 2 exact, -1 missed. */
        var mark = 0
        var age = 0f
    }

    val notes: List<Note> = ArrayList<Note>().apply {
        // Fast runs are thinned out so that a thumb can follow.
        for (s in show.sung) if (isEmpty() || s.at - last().at >= GAP) {
            val lane = (s.high * 3).toInt().coerceIn(0, 2)
            // A song that stays on one pitch would leave the other drums idle, so every third beat in a row steps aside.
            val stuck = size >= 2 && this[size - 1].lane == lane && this[size - 2].lane == lane
            add(Note(s.at, if (!stuck) lane else if (lane != 1) 1 else if (s.high >= 0.5f) 2 else 0))
        }
    }
    var now = 0f; private set
    var combo = 0; private set
    var best = 0; private set
    /** Seconds since each drum was hit. */
    val drum = FloatArray(3) { 9f }
    /** What the last hit was worth, and how long ago it was. */
    var mark = 0; private set
    var marked = 9f; private set
    private val end = minOf(show.long.toFloat(), (notes.lastOrNull()?.at ?: 0) + 1_900f)
    val over get() = now >= end
    val gone get() = (now / end).coerceIn(0f, 1f)
    /** Out of 100, whatever the length of the song. */
    val score get() = if (notes.isEmpty()) 0 else (notes.sumOf { it.mark.coerceAtLeast(0) } * 50f / notes.size).roundToInt()

    private var heard = -1

    /** [song] is where the music is. Players report it in coarse steps, and some never move it, so the clock runs by itself and only leans towards fresh reports. */
    fun step(dt: Float, song: Int) {
        if (over) return
        now += dt * 1000f
        if (song >= 0 && song != heard) { heard = song; val off = song - now; now += if (abs(off) > 180f) off else off * 0.08f }
        marked += dt
        for (i in drum.indices) drum[i] += dt
        for (n in notes) when {
            n.mark != 0 -> n.age += dt
            now - n.at > LATE -> { n.mark = -1; combo = 0 }
        }
    }

    /** Hits a drum. Hitting when nothing is due does no harm. */
    fun hit(lane: Int): Int {
        if (over) return 0
        drum[lane] = 0f
        val n = notes.filter { it.mark == 0 && it.lane == lane && abs(it.at - now) <= LATE }.minByOrNull { abs(it.at - now) } ?: return 0
        n.mark = if (abs(n.at - now) <= EXACT) 2 else 1
        combo++; best = maxOf(best, combo)
        mark = n.mark; marked = 0f
        return n.mark
    }

    companion object {
        const val GAP = 270
        const val EXACT = 85f
        const val LATE = 190f
        /** How long a note falls before it reaches the drum. */
        const val FALL = 1_700f
    }
}

@Composable
fun BeatScreen(m: GameModel, pet: PetState, insets: PaddingValues, given: BeatGame? = null, running: Boolean = true) {
    val show = m.tune
    val game = remember(show) { given ?: show?.let(::BeatGame) }
    val band = remember { pet.buddies.filter { it.out }.take(2).map { Body.of(it.ink) } }
    GameShell(
        m, pet, Game.BEAT, insets, running,
        how = if (pet.song != null) tr("가르쳐 준 노래에 맞춰 북을 쳐요.\n음표가 북에 닿을 때 눌러 주세요.\n놓쳐도 노래는 계속돼요.") else tr("몽글의 자장가에 맞춰 북을 쳐요.\n음표가 북에 닿을 때 눌러 주세요.\n노래를 가르치면 그 노래로 놀 수 있어요."),
        score = { game?.score ?: 0 }, over = { game?.over == true },
        status = { if (game == null) tr("노래를 준비하고 있어요") else if (game.combo >= 3) tr("{0}번 연속!", game.combo) else tr("노래에 맞춰 둥둥둥") },
        gauge = { game?.gone ?: 0f },
        step = { dt -> if (game != null && m.tuneReady) game.step(dt, m.tuneAt); null }, aim = null,
        tap = { x, _, _ -> if (game != null && m.tuneReady) game.hit((x * 3).toInt().coerceIn(0, 2)).let { if (it > 0) Sfx.TAP else null } else null },
        content = { started, _ -> LaunchedEffect(started, game != null) { if (started && game != null && running) m.playTune() } },
    ) { time -> drawBeat(pet, game, band, time) }
}

private val DRUM = listOf(Color(0xFF8FD0F0), Color(0xFFFFCF70), Color(0xFFFF9FB4))
private fun laneX(i: Int) = 0.19f + 0.31f * i
private const val DRUM_AT = 0.66f

private fun DrawScope.drawBeat(pet: PetState, g: BeatGame?, band: List<Body>, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF3B3F7E), Color(0xFF7C6BB5), Color(0xFFF0A9B8)), 0f, h * 0.86f))
    for (i in 0 until 30) drawCircle(Color.White.copy(alpha = 0.45f + 0.35f * sin(time * 2f + i)), (1.2f + i % 3 * 0.8f) * u, Offset((i * 0.271f % 1f) * w, (i * 0.137f % 1f) * h * 0.6f))
    val now = g?.now ?: 0f; val beat = g?.show?.beat ?: 700
    // Lights sweep with the song.
    for (s in listOf(-1f, 1f)) { val x = w / 2 + s * w * 0.44f; val to = w / 2 - s * w * 0.1f + sin(now / beat * PI.toFloat() / 2 + s) * w * 0.28f; drawPath(Path().apply { moveTo(x - 8f * u, 0f); lineTo(x + 8f * u, 0f); lineTo(to + 90f * u, h * 0.9f); lineTo(to - 90f * u, h * 0.9f); close() }, Brush.verticalGradient(listOf(Color(0x66FFF2B8), Color(0x00FFF2B8)), 0f, h * 0.9f)) }
    drawOval(Color(0xFF9A5F6E), Offset(-w * 0.2f, h * 0.845f), Size(w * 1.4f, h * 0.3f)); drawOval(Color(0xFFD88D93), Offset(-w * 0.2f, h * 0.835f), Size(w * 1.4f, h * 0.3f))
    val line = h * DRUM_AT
    for (i in 0..2) drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.20f)), h * 0.16f, line), Offset(w * laneX(i) - 36f * u, h * 0.14f), Size(72f * u, line - h * 0.14f), CornerRadius(30f * u))

    for (i in 0..2) {
        val hit = g?.drum?.get(i) ?: 9f
        val press = (1f - hit / 0.16f).coerceIn(0f, 1f); val c = Offset(w * laneX(i), line); val c2 = DRUM[i]; val edge = lerp(c2, Color(0xFF4B3038), 0.5f)
        if (hit < 0.35f) drawCircle(c2.copy(alpha = 0.5f * (1f - hit / 0.35f)), (52f + hit * 120f) * u, c)
        val rx = 50f * u * (1f + 0.05f * press); val dy = 7f * u * press
        drawRoundRect(edge, Offset(c.x - rx, c.y + dy), Size(rx * 2, 42f * u - dy), CornerRadius(22f * u)); drawRoundRect(c2, Offset(c.x - rx + 3f * u, c.y + dy), Size(rx * 2 - 6f * u, 39f * u - dy), CornerRadius(20f * u))
        for (k in -2..2) drawLine(Color.White.copy(alpha = 0.7f), Offset(c.x + k * 18f * u - 6f * u, c.y + 20f * u + dy * 0.6f), Offset(c.x + k * 18f * u + 6f * u, c.y + 34f * u), 2.6f * u, StrokeCap.Round)
        drawOval(edge, Offset(c.x - rx, c.y - 19f * u + dy), Size(rx * 2, 38f * u)); drawOval(Color(0xFFFFFAF0), Offset(c.x - rx + 4f * u, c.y - 15.5f * u + dy), Size(rx * 2 - 8f * u, 30f * u))
    }
    if (g != null) for (n in g.notes) {
        val to = (n.at - g.now) / BeatGame.FALL
        if (to > 1f || n.age > 0.45f || to < -0.25f) continue
        val x = w * laneX(n.lane); val y = line - to * (line - h * 0.15f)
        if (n.mark > 0) { for (k in 0 until 7) { val a = k * 0.8976f; val r = (18f + n.age * 150f) * u; drawStar(Offset(x + kotlin.math.cos(a) * r, line + sin(a) * r * 0.7f), (if (n.mark == 2) 12f else 7f) * u * (1f - n.age / 0.45f), if (n.mark == 2) Color(0xFFFFE27A) else Color.White) }; continue }
        note(Offset(x, y), u * (if (n.mark < 0) 0.8f else 1f), DRUM[n.lane], if (n.mark < 0) 0.35f else ((1f - to) * 5f).coerceIn(0f, 1f), sin(time * 5f + n.at) * 7f)
    }
    val hop = abs(sin(now / beat * PI.toFloat())); val playing = now > 1f && g?.over != true
    for ((i, b) in band.withIndex()) { val s = if (i == 0) -1f else 1f; drawBuddy(b, BuddyPose(time = time, arms = 1f, lift = if (playing) hop * 14f else 0f, lean = sin(now / beat * PI.toFloat() / 2) * 0.14f, mouthOpen = if (now > (g?.show?.chorus ?: 0)) hop else 0f), Offset(w / 2 + s * 138f * u, h * 0.945f), 70f * u / b.height) }
    // The pet sings each note, so the mouth shows the rhythm too.
    val sung = g?.show?.sung?.lastOrNull { it.at <= now }?.takeIf { now < it.at + it.long * 0.85f }
    val happy = (g?.combo ?: 0) >= 3
    val side = sin(now / beat * PI.toFloat() / 2)
    drawPet(pet, PetPose(
        eyes = if (happy) Eyes.HAPPY else Eyes.SPARKLE, mouth = if (sung != null) Mouth.OPEN else Mouth.SMILE, mouthOpen = if (sung != null) 0.55f + 0.45f * sung.high else 0f,
        lift = if (playing) hop * (if (happy) 20f else 10f) else 0f, squash = if (playing) 0.07f * (1f - hop) else 0.02f * sin(time * 3f), tilt = if (playing) side * (if (happy) 12f else 6f) else 0f,
        armL = if (happy && side < 0f) 1f else 0.5f, armR = if (happy && side > 0f) 1f else 0.5f, tailSwing = side, earSwing = side, blush = 0.9f,
    ), Offset(w / 2, h * 0.965f), 0.92f * u)
}

private fun DrawScope.note(o: Offset, k: Float, c: Color, alpha: Float, sway: Float) {
    val edge = lerp(c, Color(0xFF4B3038), 0.55f).copy(alpha = alpha); val x = o.x + sway * k * 0.3f
    drawLine(edge, Offset(x + 15f * k, o.y), Offset(x + 15f * k, o.y - 46f * k), 7f * k, StrokeCap.Round)
    drawPath(Path().apply { moveTo(x + 13f * k, o.y - 48f * k); quadraticTo(x + 36f * k, o.y - 42f * k, x + 30f * k, o.y - 20f * k); quadraticTo(x + 27f * k, o.y - 32f * k, x + 13f * k, o.y - 32f * k); close() }, edge)
    drawCircle(edge, 23f * k, Offset(x, o.y)); drawCircle(c.copy(alpha = alpha), 19f * k, Offset(x, o.y)); drawCircle(Color.White.copy(alpha = 0.75f * alpha), 5f * k, Offset(x - 7f * k, o.y - 7f * k))
}
