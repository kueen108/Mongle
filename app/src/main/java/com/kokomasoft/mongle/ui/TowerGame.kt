package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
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
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Rules of the hopping tower. Lengths are in screen widths and y grows upwards. Jelly cushions slide in and the pet hops onto them. */
class TowerGame(private val random: Random = Random.Default) {
    class Block(val from: Int, val speed: Float, val color: Int, /** Stops for a moment before it dashes in. */ val sly: Boolean) {
        var x = 0.5f - from * START_AWAY
        var rest = 0f
        var teased = false
    }
    /** A cushion in the tower. [off] is how far from the middle it stopped. */
    class Layer(val off: Float, val color: Int) { var squash = 1f }

    val layers = ArrayList<Layer>()
    var block: Block? = null; private set
    /** Height of the pet's feet. */
    var y = 0f; private set
    var speed = 0f; private set
    var hearts = HEARTS; private set
    var score = 0; private set
    var combo = 0; private set
    /** Seconds since the last cushion bumped into the pet, or since a perfect landing. Large when long ago. */
    var ouch = 9f; private set
    var bravo = 9f; private set
    /** How much the tower sways. Sloppy landings make it sway more. */
    var sway = 0f; private set
    var camera = 0f; private set
    val top get() = layers.size * THICK
    val over get() = hearts <= 0 && ouch > 0.9f
    private var wait = 0.7f
    private var grounded = true

    fun jump(): Sfx? {
        if (!grounded || hearts <= 0) return null
        grounded = false
        speed = JUMP
        return Sfx.POP
    }

    fun step(dt: Float): Sfx? {
        if (over) return null
        ouch += dt; bravo += dt
        sway *= exp(-0.5f * dt)
        for (l in layers) l.squash = max(0f, l.squash - dt * 3f)
        camera += (top - camera) * (1f - exp(-5f * dt))
        if (hearts <= 0) { fall(dt); return null }
        val b = block
        if (b == null) {
            wait -= dt
            if (wait <= 0f) {
                val n = layers.size
                block = Block(if (random.nextBoolean()) 1 else -1, min(0.95f, 0.60f + n * 0.011f) * (0.94f + random.nextFloat() * 0.12f), random.nextInt(COLORS), n >= 8 && random.nextFloat() < 0.28f)
            }
            fall(dt)
            return null
        }
        val gap = (0.5f - b.x) * b.from
        if (b.sly && !b.teased && gap < 0.42f) { b.teased = true; b.rest = 0.25f + random.nextFloat() * 0.35f }
        if (b.rest > 0f) b.rest -= dt else b.x += b.from * b.speed * dt
        val was = y
        fall(dt)
        val dx = b.x - 0.5f
        val lid = top + THICK
        if (!grounded && speed < 0f && was >= lid && y <= lid && abs(dx) < WIDE / 2) return land(b, dx)
        if (y < lid - 0.015f && abs(dx) < WIDE / 2 + 0.03f) {
            // It bursts like a bubble. The pet is only startled.
            hearts--; combo = 0; ouch = 0f; sway = min(1f, sway + 0.4f); block = null; wait = 0.8f
            return Sfx.OUCH
        }
        if (gap < -START_AWAY) { block = null; wait = 0.3f }
        return null
    }

    private fun fall(dt: Float) {
        if (grounded) { y = top; return }
        speed -= GRAVITY * dt
        y += speed * dt
        if (speed < 0f && y <= top) { y = top; speed = 0f; grounded = true }
    }

    private fun land(b: Block, dx: Float): Sfx {
        val exact = abs(dx) < EXACT
        layers += Layer(if (exact) 0f else dx, b.color)
        y = top; speed = 0f; grounded = true; block = null
        wait = max(0.12f, 0.45f - layers.size * 0.012f)
        if (!exact) { combo = 0; score += 1; sway = min(1f, sway + abs(dx) * 2.4f); return Sfx.SQUISH }
        combo++; bravo = 0f
        score += 2 + min(combo, 4)
        sway *= 0.5f
        return Sfx.CATCH
    }

    companion object {
        const val HEARTS = 3
        const val THICK = 0.10f
        const val WIDE = 0.32f
        const val EXACT = 0.035f
        const val JUMP = 1.9f
        const val GRAVITY = 8f
        const val START_AWAY = 0.72f
        const val COLORS = 5
    }
}

@Composable
fun TowerScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: TowerGame = remember { TowerGame() }, running: Boolean = true) = GameShell(
    m, pet, Game.TOWER, insets, running,
    how = tr("젤리 방석이 옆에서 밀려와요.\n화면을 눌러 폴짝 뛰어올라요.\n한가운데에 내려앉으면 점수가 커져요."),
    score = { game.score }, over = { game.over },
    status = { if (game.combo >= 2) tr("{0}번 연속 한가운데!", game.combo) else tr("{0}층까지 쌓았어요", game.layers.size) },
    gauge = { game.hearts / TowerGame.HEARTS.toFloat() }, step = game::step, aim = null, tap = { _, _, _ -> game.jump() },
) { time -> drawTower(pet, game, time) }

private val JELLY = listOf(Color(0xFFFF9FB4), Color(0xFFFFC978), Color(0xFF9BDDAE), Color(0xFF93CDF5), Color(0xFFC3AEF2))

/** A see-through cushion. [c] is the middle of its bottom. */
internal fun DrawScope.drawJelly(c: Offset, wide: Float, high: Float, color: Color, squash: Float = 0f, lean: Float = 0f) {
    val w = wide * (1f + squash * 0.14f) / 2; val h = high * (1f - squash * 0.22f); val edge = lerp(color, Color(0xFF6B4038), 0.42f)
    val p = Path().apply {
        moveTo(c.x - w * 0.9f, c.y); cubicTo(c.x - w * 1.08f, c.y - h * 0.1f, c.x - w * 1.04f + lean, c.y - h * 0.9f, c.x - w * 0.84f + lean, c.y - h * 0.97f)
        quadraticTo(c.x + lean, c.y - h * 1.08f, c.x + w * 0.84f + lean, c.y - h * 0.97f)
        cubicTo(c.x + w * 1.04f + lean, c.y - h * 0.9f, c.x + w * 1.08f, c.y - h * 0.1f, c.x + w * 0.9f, c.y); close()
    }
    drawPath(p, color); drawPath(p, edge, style = androidx.compose.ui.graphics.drawscope.Stroke(high * 0.075f))
    drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(c.x - w * 0.72f + lean, c.y - h * 0.80f), Size(w * 0.7f, h * 0.16f), CornerRadius(h * 0.08f)); drawCircle(Color.White.copy(alpha = 0.55f), h * 0.08f, Offset(c.x + w * 0.16f + lean, c.y - h * 0.72f))
    for (s in listOf(-1f, 1f)) drawCircle(edge, h * 0.065f, Offset(c.x + s * w * 0.2f + lean * 0.5f, c.y - h * 0.36f))
    drawArc(edge, 20f, 140f, false, Offset(c.x - w * 0.08f + lean * 0.5f, c.y - h * 0.38f), Size(w * 0.16f, h * 0.16f), style = androidx.compose.ui.graphics.drawscope.Stroke(h * 0.055f, cap = StrokeCap.Round))
}

private fun DrawScope.drawTower(pet: PetState, g: TowerGame, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    drawHeights(g.camera * 6f, time)
    val floor = h * 0.80f
    val base = floor + g.camera * w
    if (base < h * 1.2f) { drawOval(Color(0xFFBDE8B4), Offset(-w * 0.35f, base - w * 0.04f), Size(w * 1.7f, w)); drawRect(Color(0xFFBDE8B4), Offset(0f, base + w * 0.3f), Size(w, h)) }
    /** How far the tower leans at height [y]. Lower parts hardly move. */
    fun bend(y: Float): Float { val k = ((y - g.camera + 1f) / 1f).coerceIn(0f, 1.3f); return sin(time * 2.6f - k * 0.8f) * (0.008f + 0.045f * g.sway) * k * k * min(1f, g.layers.size / 4f) * w }
    val first = max(0, ((g.camera - h * 0.25f / w) / TowerGame.THICK).toInt() - 1)
    for (i in first until g.layers.size) {
        val l = g.layers[i]; val y = i * TowerGame.THICK
        drawJelly(Offset(w * (0.5f + l.off) + bend(y), floor - (y - g.camera) * w), TowerGame.WIDE * w, TowerGame.THICK * w * 0.98f, JELLY[l.color], if (i == g.layers.size - 1) l.squash else l.squash * 0.5f, bend(y + TowerGame.THICK) - bend(y))
    }
    val lean = bend(g.top)
    g.block?.let {
        val wob = if (it.rest > 0f) sin(time * 30f) * 2f * u else 0f
        drawJelly(Offset(it.x * w + lean + wob, floor - (g.top - g.camera) * w), TowerGame.WIDE * w, TowerGame.THICK * w * 0.98f, JELLY[it.color], lean = -it.from * 7f * u)
    }
    val foot = Offset(w / 2 + lean, floor - (g.y - g.camera) * w + 2f * u)
    val up = g.speed > 0f; val air = g.y > g.top + 0.004f
    val done = g.hearts <= 0
    val pose = when {
        g.ouch < 0.8f || done -> PetPose(eyes = if (done) Eyes.DIZZY else Eyes.SQUEEZE, blink = time * 0.3f % 1f, mouth = Mouth.SMALL_O, tilt = sin(time * 30f) * 8f * (1f - min(1f, g.ouch)), armL = 0.8f, armR = 0.8f)
        air -> PetPose(eyes = if (up) Eyes.HAPPY else Eyes.OPEN, mouth = Mouth.OPEN, armL = 1f, armR = 1f, squash = -0.10f, lookY = if (up) -0.5f else 0.8f, blush = 0.9f)
        g.bravo < 0.45f -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, squash = 0.16f * (1f - g.bravo / 0.45f), blush = 1f)
        else -> PetPose(eyes = Eyes.OPEN, mouth = Mouth.OMEGA, lookX = -(g.block?.from ?: 0).toFloat(), lookY = 0.4f, squash = 0.02f * sin(time * 6f), tilt = lean / w * 120f, blush = 0.8f)
    }
    drawPet(pet, pose, foot, 0.66f * u, shadow = false)
    if (g.bravo < 0.6f) for (i in 0 until 8) { val a = i * 0.7854f; val r = (40f + g.bravo * 130f) * u; drawStar(foot + Offset(kotlin.math.cos(a) * r, sin(a) * r * 0.6f), 10f * u * (1f - g.bravo / 0.6f), Color(0xFFFFE27A)) }
    if (g.ouch < 0.6f) for (i in 0 until 10) { val a = i * 0.628f; val r = (30f + g.ouch * 190f) * u; drawCircle(Color(0xFFFFB3C6).copy(alpha = 1f - g.ouch / 0.6f), 7f * u, foot + Offset(kotlin.math.cos(a) * r, -20f * u + sin(a) * r * 0.7f)) }
    for (i in 0 until TowerGame.HEARTS) drawHeart(Offset(w / 2 + (i - 1) * 36f * u, h * 0.175f), 12f * u, if (i < g.hearts) Color(0xFFFF7F95) else Color(0x40FFFFFF))
}
