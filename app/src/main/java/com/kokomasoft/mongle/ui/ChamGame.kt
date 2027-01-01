package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Rules of "cham cham cham". On the third beat one side points and the other looks away.
 * It is never a coin toss: the pet glances where it is about to turn, and raises the paw it is about to point with.
 */
class ChamGame(private val random: Random = Random.Default) {
    enum class Turn { /** The player points, and wins when the pet looks there. */ POINT, /** The pet points, and the player wins by looking the other way. */ DODGE }

    var turn = Turn.POINT; private set
    /** Where the pet will look or point: -1 left, 1 right, as seen on the screen. */
    var side = 1; private set
    /** The player's choice, or 0. The last one before the third beat counts. */
    var choice = 0; private set
    var round = 0; private set
    /** Seconds since this round began. */
    var age = 0f; private set
    /** Seconds since it was settled, or negative. */
    var shown = -1f; private set
    var won = false; private set
    var hearts = HEARTS; private set
    var score = 0; private set
    var combo = 0; private set
    private var fake = false
    val over get() = hearts <= 0 && shown > 1f
    val beat get() = max(0.36f, 0.62f - round * 0.016f)
    /** How many of the three words were said. */
    val said get() = (age / beat).toInt().coerceIn(0, 3)
    /** When the choice closes. */
    val close get() = beat * 3 + 0.12f
    private val hint get() = max(0.20f, 0.62f - round * 0.026f)

    /** What the pet gives away right now: -1..1. Later it first looks the wrong way on purpose. */
    val tell: Float get() {
        if (shown >= 0f) return 0f
        val to = close - age
        return when {
            to < hint + 0.16f -> side.toFloat()
            fake && to < hint + 0.16f + 0.34f -> -side * 0.8f
            else -> 0f
        }
    }

    init { next() }

    private fun next() {
        round++
        // The first two rounds teach pointing, the third teaches dodging. Then the turns alternate in pairs.
        turn = if (round % 4 == 3 || round % 4 == 0) Turn.DODGE else Turn.POINT
        side = if (random.nextBoolean()) 1 else -1
        fake = round >= 5 && random.nextFloat() < 0.45f
        choice = 0; age = 0f; shown = -1f
    }

    fun choose(s: Int): Sfx? {
        if (shown >= 0f || over) return null
        choice = s
        return Sfx.POP
    }

    fun step(dt: Float): Sfx? {
        if (over) return null
        if (shown >= 0f) {
            shown += dt
            if (shown > 1.15f && hearts > 0) next()
            return null
        }
        val before = said
        age += dt
        if (age < close) return if (said > before) Sfx.BUBBLE else null
        shown = 0f
        won = choice != 0 && (choice == side) == (turn == Turn.POINT)
        if (!won) { hearts--; combo = 0; return Sfx.BOING }
        combo++
        score += 2 + min(combo, 5)
        return Sfx.CATCH
    }

    companion object { const val HEARTS = 3 }
}

@Composable
fun ChamScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: ChamGame = remember { ChamGame() }, running: Boolean = true) = GameShell(
    m, pet, Game.CHAM, insets, running,
    how = tr("참, 참, 참! 셋째 박자에 고개를 돌려요.\n내 차례에는 펫이 볼 쪽을 가리키고\n펫 차례에는 펫이 가리킨 반대쪽을 골라요.\n돌리기 전에 눈이 먼저 움직여요."),
    score = { game.score }, over = { game.over },
    status = { if (game.turn == ChamGame.Turn.POINT) tr("내 차례: 펫이 볼 쪽을 눌러요") else tr("펫 차례: 반대쪽을 눌러요") },
    gauge = { game.hearts / ChamGame.HEARTS.toFloat() }, step = game::step, aim = null,
    content = { started, _ ->
        if (started && !game.over) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = insets.calculateBottomPadding() + 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            for ((s, label) in listOf(-1 to tr("왼쪽"), 1 to tr("오른쪽"))) JellyButton({ game.choose(s)?.let(m::gameSound) }, label, Modifier.weight(1f).height(92.dp), Tone.Pink, Tone.PinkDeep, 30.dp) {
                CuteText(if (s < 0) "◀  $label" else "$label  ▶", 22, maxLines = 1)
            }
        }
    },
) { time -> drawCham(pet, game, time) }

private fun DrawScope.drawCham(pet: PetState, g: ChamGame, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    val mine = g.turn == ChamGame.Turn.POINT
    drawRect(Brush.verticalGradient(if (mine) listOf(Color(0xFFFFE3E8), Color(0xFFFFF4E4)) else listOf(Color(0xFFDDEBFF), Color(0xFFF1F6FF))))
    val mid = Offset(w / 2, h * 0.42f)
    rotate(time * 5f, mid) {
        for (i in 0 until 10) rotate(i * 36f, mid) { drawPath(Path().apply { moveTo(mid.x, mid.y); lineTo(mid.x - w * 0.16f, mid.y - h); lineTo(mid.x + w * 0.16f, mid.y - h); close() }, Color.White.copy(alpha = 0.38f)) }
    }
    for (i in 0 until ChamGame.HEARTS) { val on = i < g.hearts; drawHeart(Offset(w / 2 + (i - 1) * 40f * u, h * 0.185f), (if (on) 14f + sin(time * 4f + i) else 12f) * u, if (on) Color(0xFFFF7F95) else Color(0x33A06A6A)) }
    // The three words appear as three bouncing stars.
    for (i in 0..2) {
        val on = g.said > i || g.shown >= 0f
        val pop = if (on && g.shown < 0f) (1f - ((g.age - (i + 1) * g.beat) / 0.2f).coerceIn(0f, 1f)) else 0f
        drawStar(Offset(w / 2 + (i - 1) * 66f * u, h * 0.255f), (if (on) 21f + 14f * pop else 11f) * u, if (on) Color(0xFFFFC94F) else Color(0x40B98A4A))
    }
    val foot = Offset(w / 2, h * 0.665f)
    drawOval(Color(0x22805048), Offset(foot.x - 120f * u, foot.y - 14f * u), Size(240f * u, 34f * u))
    val t = g.shown; val s = g.side.toFloat()
    val turned = if (t >= 0f) min(1f, t / 0.09f) * s else 0f
    val bounce = abs(sin(g.age / g.beat * 3.1416f)) * 9f
    val pose = when {
        t < 0f && mine -> PetPose(eyes = Eyes.OPEN, mouth = Mouth.OMEGA, lookX = g.tell * 1.3f, lift = bounce, earSwing = g.tell, blush = 0.8f)
        t < 0f -> PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.SMILE, lift = bounce, armL = if (g.tell < 0f) 0.55f * -g.tell else 0f, armR = if (g.tell > 0f) 0.55f * g.tell else 0f, blush = 0.8f)
        mine && g.won -> PetPose(eyes = if (t > 0.4f) Eyes.SQUEEZE else Eyes.OPEN, mouth = Mouth.SMALL_O, lookX = turned * 2.6f, tilt = turned * 13f, earSwing = turned, blush = 1f)
        mine -> PetPose(eyes = if (t > 0.4f) Eyes.HAPPY else Eyes.OPEN, mouth = Mouth.OPEN, lookX = turned * 2.6f, tilt = turned * 13f, earSwing = turned, lift = if (t > 0.4f) abs(sin(t * 11f)) * 16f else 0f, blush = 1f)
        g.won -> PetPose(eyes = Eyes.DIZZY, blink = t * 0.4f, mouth = Mouth.FROWN, armL = if (s < 0) 1f else 0f, armR = if (s > 0) 1f else 0f, tilt = turned * 6f)
        else -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = if (s < 0) 1f else 0f, armR = if (s > 0) 1f else 0f, tilt = turned * 6f, lift = abs(sin(t * 11f)) * 16f, blush = 1f)
    }
    drawPet(pet, pose, foot, 1.5f * u)
    // Whoever points has a big glove.
    if (mine) { if (g.choice != 0 || t >= 0f) glove(Offset(w / 2 + g.choice * (40f + if (t >= 0f) 46f * min(1f, t / 0.09f) else 0f) * u, h * 0.735f), 0.95f * u, if (g.choice == 0) 0f else g.choice * 90f) else glove(Offset(w / 2, h * 0.735f + bounce * u), 0.95f * u, sin(time * 9f) * 10f) }
    else if (t >= 0f) glove(Offset(w / 2 + s * (128f + 22f * min(1f, t / 0.09f)) * u, h * 0.53f), 0.95f * u, s * 90f)
    if (t >= 0f && g.won) for (i in 0 until 10) { val a = i * 0.6283f; val r = (90f + t * 110f) * u; drawStar(Offset(w / 2 + kotlin.math.cos(a) * r, h * 0.50f + sin(a) * r), 13f * u * (1f - t / 1.1f).coerceAtLeast(0f), if (i % 2 == 0) Color(0xFFFFCB52) else Color(0xFFFF9FB4)) }
}

/** A puffy glove with one finger out, pointing up before it is turned by [deg]. */
internal fun DrawScope.glove(o: Offset, k: Float, deg: Float) = withTransform({ translate(o.x, o.y); rotate(deg, Offset.Zero); scale(k, k, Offset.Zero) }) {
    val edge = Color(0xFF8A5A50)
    for (pass in 0..1) {
        val c = if (pass == 0) edge else Color.White; val e = if (pass == 0) 3.4f else 0f
        drawRoundRect(c, Offset(-10f - e, -58f - e), Size(20f + e * 2, 50f + e * 2), CornerRadius(10f + e))
        drawRoundRect(c, Offset(-25f - e, -22f - e), Size(50f + e * 2, 42f + e * 2), CornerRadius(19f + e))
        drawRoundRect(c, Offset(-34f - e, -14f - e), Size(20f + e * 2, 26f + e * 2), CornerRadius(10f + e))
    }
    for (x in listOf(2f, 13f)) drawLine(edge.copy(alpha = 0.6f), Offset(x, -12f), Offset(x, 2f), 2.6f, StrokeCap.Round)
    drawRoundRect(edge, Offset(-22f, 15f), Size(44f, 17f), CornerRadius(8f)); drawRoundRect(Color(0xFFFF9FAE), Offset(-18.8f, 18.2f), Size(37.6f, 10.6f), CornerRadius(5f))
}
