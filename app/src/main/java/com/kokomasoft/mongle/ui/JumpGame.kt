package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** 구름 타기의 규칙. 길이 단위는 화면 너비, y는 위로 갈수록 크다. 끝이 없고 높이 갈수록 어려워진다. */
class JumpGame(private val random: Random = Random.Default) {
    enum class Kind { SOFT, MOVING, RAIN, BOUNCY }
    class Cloud(val kind: Kind, val home: Float, val y: Float, val width: Float, val phase: Float) {
        var x = home
        /** 비구름은 한 번 밟으면 사라진다. */
        var gone = 0f
        var squash = 0f
    }
    class Star(val x: Float, val y: Float) { var age = -1f }

    val clouds = ArrayList<Cloud>()
    val stars = ArrayList<Star>()
    var x = 0.5f; private set
    var y = 0.2f; private set
    var speed = JUMP; private set
    var drift = 0f; private set
    var target = 0.5f
    /** 화면 아래쪽 끝의 높이. */
    var camera = 0f; private set
    var caught = 0; private set
    var over = false; private set
    val height get() = max(0f, camera)
    val score get() = (height * 10).toInt() + caught * 5
    private var time = 0f
    private var top = 0.1f

    init { clouds += Cloud(Kind.SOFT, 0.5f, 0.1f, 0.6f, 0f); grow() }

    private fun grow() {
        while (top < camera + 3.2f) {
            val hard = (top / 40f).coerceIn(0f, 1f)
            top += 0.20f + 0.14f * hard + random.nextFloat() * 0.06f
            val roll = random.nextFloat()
            val kind = when {
                top < 2f -> Kind.SOFT
                roll < 0.06f -> Kind.BOUNCY
                roll < 0.12f + 0.40f * hard -> Kind.MOVING
                roll < 0.18f + 0.62f * hard && clouds.last().kind != Kind.RAIN -> Kind.RAIN
                else -> Kind.SOFT
            }
            clouds += Cloud(kind, 0.14f + random.nextFloat() * 0.72f, top, 0.26f - 0.08f * hard, random.nextFloat() * 6f)
            if (random.nextFloat() < 0.22f) stars += Star(0.12f + random.nextFloat() * 0.76f, top + 0.16f)
        }
    }

    fun step(dt: Float): Sfx? {
        if (over) return null
        time += dt
        val before = x
        x += (target.coerceIn(0.08f, 0.92f) - x) * (1f - exp(-9f * dt))
        if (dt > 0f) drift = (x - before) / dt
        val from = y
        speed -= GRAVITY * dt
        y += speed * dt
        var sound: Sfx? = null
        for (c in clouds) {
            if (c.kind == Kind.MOVING) c.x = (c.home + 0.16f * sin(time * 1.5f + c.phase)).coerceIn(c.width / 2, 1f - c.width / 2)
            c.squash = max(0f, c.squash - dt * 4f)
            if (c.gone > 0f) c.gone += dt
            if (c.gone == 0f && speed < 0f && from >= c.y && y <= c.y && abs(c.x - x) < c.width / 2 + 0.05f) {
                y = c.y
                speed = if (c.kind == Kind.BOUNCY) JUMP * 1.55f else JUMP
                c.squash = 1f
                if (c.kind == Kind.RAIN) c.gone = 0.001f
                sound = if (c.kind == Kind.BOUNCY) Sfx.CATCH else Sfx.POP
                break
            }
        }
        for (s in stars) when {
            s.age >= 0f -> s.age += dt
            abs(s.x - x) < 0.12f && abs(s.y - y - 0.1f) < 0.14f -> { s.age = 0f; caught++; sound = Sfx.CATCH }
        }
        camera = max(camera, y - 0.95f)
        clouds.removeAll { it.y < camera - 0.3f || it.gone > 0.5f }
        stars.removeAll { it.y < camera - 0.3f || it.age > 0.5f }
        grow()
        if (y < camera - 0.25f) { over = true; sound = Sfx.NOPE }
        return sound
    }

    companion object {
        const val GRAVITY = 2.6f
        const val JUMP = 1.58f
        /** 한 번에 오를 수 있는 높이. 구름 사이는 언제나 이보다 가깝다. */
        const val REACH = JUMP * JUMP / (2 * GRAVITY)
    }
}

@Composable
fun JumpScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: JumpGame = remember { JumpGame() }, running: Boolean = true) = GameShell(
    m, pet, Game.JUMP, insets, running,
    how = tr("손가락을 좌우로 움직여 구름을 밟아요.\n비구름은 한 번 밟으면 사라지고\n분홍 구름은 높이 튕겨 줘요."),
    score = { game.score }, over = { game.over },
    status = { tr("높이 {0} · 별 {1}개", (game.height * 10).toInt(), game.caught) }, gauge = { (game.height / 40f).coerceIn(0f, 1f) },
    step = game::step, aim = { game.target = it },
) { time -> drawJump(pet, game, time) }

private val SKY = listOf(
    Color(0xFFB4E3FF) to Color(0xFFFFF3E0), Color(0xFF9CC9FF) to Color(0xFFFFDDEB),
    Color(0xFF8E9BE8) to Color(0xFFFFC2C9), Color(0xFF3C4488) to Color(0xFF8E86CF), Color(0xFF20264F) to Color(0xFF5560A8),
)

/** 낮에서 노을을 지나 별밤까지 올라가는 하늘. */
internal fun DrawScope.drawHeights(camera: Float, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    val t = (max(0f, camera) / 9f).coerceIn(0f, SKY.size - 1.001f)
    val (a, b) = SKY[t.toInt()] to SKY[t.toInt() + 1]
    drawRect(Brush.verticalGradient(listOf(lerp(a.first, b.first, t % 1f), lerp(a.second, b.second, t % 1f))))
    val night = ((t - 2f) / 1.2f).coerceIn(0f, 1f)
    if (night > 0f) for (i in 0 until 36) {
        val y = ((i * 0.137f + camera * 0.06f) % 1f) * h
        drawCircle(Color.White.copy(alpha = night * (0.5f + 0.4f * sin(time * 2f + i))), (1.2f + i % 3) * u, Offset((i * 0.271f % 1f) * w, y))
    }
}

private fun DrawScope.drawJump(pet: PetState, g: JumpGame, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    fun at(x: Float, y: Float) = Offset(x * w, h - (y - g.camera) * w)
    drawHeights(g.camera, time)
    val ground = at(0f, 0f).y
    if (ground < h + w * 0.2f) { drawOval(Color(0xFFBDE8B4), Offset(-w * 0.3f, ground - w * 0.10f), Size(w * 1.6f, w)); val low = ground + w * 0.06f; if (low < h) drawRect(Color(0xFFAADFA4), Offset(0f, low), Size(w, h - low)) }

    for (c in g.clouds) {
        val o = at(c.x, c.y); val r = c.width * w / 2
        val fade = 1f - (c.gone / 0.45f).coerceIn(0f, 1f)
        val (top, low) = when (c.kind) {
            JumpGame.Kind.RAIN -> Color(0xFFC9D3E6) to Color(0xFFA5B2CF)
            JumpGame.Kind.BOUNCY -> Color(0xFFFFC9D6) to Color(0xFFF79DB4)
            JumpGame.Kind.MOVING -> Color(0xFFE2F2FF) to Color(0xFFA9D2F2)
            JumpGame.Kind.SOFT -> Color(0xFFFFFFFF) to Color(0xFFD5E3F1)
        }
        val dy = 6f * u * c.squash + (1f - fade) * 30f * u
        for (pass in 0..1) {
            val col = (if (pass == 0) low else top).copy(alpha = fade); val sink = if (pass == 0) 4.5f * u else 0f
            drawRoundRect(col, Offset(o.x - r, o.y + dy + sink - 1f * u), Size(r * 2, 19f * u), CornerRadius(10f * u))
            drawCircle(col, r * 0.40f, Offset(o.x - r * 0.38f, o.y + dy + sink + 5f * u)); drawCircle(col, r * 0.48f, Offset(o.x + r * 0.22f, o.y + dy + sink + 5f * u))
        }
        if (c.kind == JumpGame.Kind.RAIN) for (i in -1..1) drawLine(Color(0xFF7FA8D8).copy(alpha = fade), Offset(o.x + i * r * 0.5f, o.y + dy + 30f * u), Offset(o.x + i * r * 0.5f - 3f * u, o.y + dy + 38f * u), 3f * u, androidx.compose.ui.graphics.StrokeCap.Round)
    }
    for (s in g.stars) {
        val fade = if (s.age < 0f) 1f else 1f - s.age / 0.5f
        val o = at(s.x, s.y + maxOf(0f, s.age) * 0.3f); val r = (17f + 2f * sin(time * 5f + s.x * 9f)) * u * (2f - fade)
        drawStar(o, r + 3.5f * u, Color(0xFFC98A2B).copy(alpha = fade)); drawStar(o, r, Color(0xFFFFE27A).copy(alpha = fade))
    }
    val up = g.speed > 0f
    drawPet(
        pet,
        if (g.over) PetPose(eyes = Eyes.SQUEEZE, mouth = Mouth.SMALL_O) else PetPose(
            eyes = if (up) Eyes.HAPPY else Eyes.OPEN, mouth = Mouth.OPEN, armL = if (up) 1f else 0.6f, armR = if (up) 1f else 0.6f,
            squash = (-0.10f * abs(g.speed) / JumpGame.JUMP + 0.05f), tilt = (g.drift * 10f).coerceIn(-14f, 14f), blush = 0.9f, tailSwing = sin(time * 9f), lookY = if (up) -0.6f else 0.6f,
        ),
        at(g.x, g.y), 0.58f * u, shadow = false,
    )
}
