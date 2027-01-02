package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Rules of merging mochis in a jar. Two of a kind that touch become one of the next kind, and the last kind is the pet itself.
 * Lengths are in screen widths. x runs from 0 to [WIDE] inside the jar, and y grows upwards from its floor.
 */
class MergeGame(private val random: Random = Random.Default) {
    class Mochi(val kind: Int, var x: Float, var y: Float) {
        var vx = 0f; var vy = 0f
        /** How far it has rolled, in radians. */
        var turn = 0f; internal var spin = 0f
        var age = 0f
        /** Seconds spent above the line. */
        var high = 0f
        /** It has touched something, so it is no longer falling in. */
        var landed = false
        /** How hard its neighbours press, 0..1, and where from. Only for the picture. */
        var press = 0f; var pressX = 0f; var pressY = 0f
        internal var px = x; internal var py = y; internal var pt = 0f; internal var came = 0f
        /** A new one swells up instead of appearing at full size, or it would fling its neighbours away. */
        val r: Float get() = SIZE[kind] * min(1f, 0.72f + age * 1.9f)
    }
    class Puff(val x: Float, val y: Float, val kind: Int) { var age = 0f }

    val all = ArrayList<Mochi>()
    val puffs = ArrayList<Puff>()
    /** Where the pet holds the next one. */
    var aim = WIDE / 2; private set
    var hold = 0; private set
    var next = 1; private set
    var score = 0; private set
    var best = 0; private set
    /** How many merges came in one breath, and how long ago the last one was. */
    var combo = 0; private set
    var merged = 9f; private set
    /** Seconds since a new record kind appeared, since the jar was shaken, and since the last drop. */
    var wow = 9f; private set
    var shaken = 9f; private set
    var dropped = 9f; private set
    /** Fills up with every merge. When it is full, touching the pet shakes the jar. */
    val charge get() = min(1f, saved / CHARGE.toFloat())
    private var saved = 0
    /** How close the pile is to ending the game, 0..1. */
    val danger get() = ((all.maxOfOrNull { it.high } ?: 0f) / PATIENCE).coerceIn(0f, 1f)
    private var ended = 0f
    val full get() = ended > 0f
    val over get() = ended > 1.6f
    val ready get() = dropped > REST && !full
    private val sounds = ArrayDeque<Sfx>()

    fun hand(h: Hand, x: Float, onPet: Boolean): Sfx? {
        if (full) return null
        if (h == Hand.DOWN && onPet && charge >= 1f) { shake(); skip = true; return Sfx.BOING }
        if (skip) { if (h == Hand.UP) skip = false; return null }
        val r = SIZE[hold]
        aim = x.coerceIn(r + 0.004f, WIDE - r - 0.004f)
        if (h == Hand.UP && ready) { drop(); return Sfx.POP }
        return null
    }
    /** This touch shook the jar, so lifting the finger drops nothing. */
    private var skip = false

    fun drop() {
        if (!ready) return
        all += Mochi(hold, aim, HIGH + 0.10f).apply { age = 0.2f; vy = -0.5f }
        hold = next; next = random.nextInt(FIRST); dropped = 0f
        aim = aim.coerceIn(SIZE[hold] + 0.004f, WIDE - SIZE[hold] - 0.004f)
    }

    private fun shake() {
        saved = 0; shaken = 0f
        // The smallest ones pop like bubbles and the rest are tossed about, which often brings pairs together.
        for (m in all.filter { it.kind <= 1 }) { all -= m; puffs += Puff(m.x, m.y, m.kind); score += 1 }
        for (m in all) { m.vy += 1.5f + random.nextFloat() * 0.6f; m.vx += (random.nextFloat() - 0.5f) * 2.4f; m.high = 0f }
    }

    fun step(dt: Float): Sfx? {
        if (over) return null
        merged += dt; wow += dt; shaken += dt; dropped += dt
        puffs.forEach { it.age += dt }; puffs.removeAll { it.age > 0.6f }
        if (full) { ended += dt; return null }
        val n = max(1, kotlin.math.ceil(dt / (1 / 120f)).toInt())
        repeat(n) { move(dt / n) }
        for (m in all) {
            m.age += dt
            m.high = if (m.landed && m.y + m.r > HIGH) m.high + dt else max(0f, m.high - dt * 2f)
        }
        if (all.any { it.high > PATIENCE }) { ended = 0.001f; return Sfx.SLEEP }
        return sounds.removeFirstOrNull().also { sounds.clear() }
    }

    private fun move(dt: Float) {
        for (m in all) {
            m.vy -= GRAVITY * dt
            m.came = hypot(m.vx, m.vy)
            m.px = m.x; m.py = m.y; m.pt = m.turn
            m.x += m.vx * dt; m.y += m.vy * dt; m.turn += m.spin * dt
            m.press *= exp(-9f * dt); m.pressX *= exp(-9f * dt); m.pressY *= exp(-9f * dt)
        }
        var joined: Pair<Mochi, Mochi>? = null
        repeat(6) { round ->
            for (i in all.indices) {
                val a = all[i]
                for (j in i + 1 until all.size) {
                    val b = all[j]
                    val dx = b.x - a.x; val dy = b.y - a.y; val reach = a.r + b.r
                    if (abs(dx) >= reach || abs(dy) >= reach) continue
                    val d = hypot(dx, dy)
                    if (d >= reach) continue
                    a.landed = true; b.landed = true
                    if (joined == null && a.kind == b.kind && a.age > 0.12f && b.age > 0.12f) joined = a to b
                    val nx = if (d > 1e-5f) dx / d else 0f; val ny = if (d > 1e-5f) dy / d else 1f
                    val ma = a.r * a.r; val mb = b.r * b.r; val wa = mb / (ma + mb); val wb = 1f - wa
                    val push = min((reach - d) * 0.8f, 0.007f)
                    a.x -= nx * push * wa; a.y -= ny * push * wa; b.x += nx * push * wb; b.y += ny * push * wb
                    rub(a, b, nx, ny, wa, wb)
                    if (round == 0) { feel(a, nx, ny, push / a.r); feel(b, -nx, -ny, push / b.r) }
                }
                wall(a, round)
            }
        }
        joined?.let { (a, b) -> join(a, b) }
        for (m in all) {
            m.vx = (m.x - m.px) / dt * 0.999f; m.vy = (m.y - m.py) / dt * 0.999f; m.spin = ((m.turn - m.pt) / dt * 0.995f).coerceIn(-ROLL, ROLL)
            // Being squeezed out of a tight spot must not fling anyone: nobody leaves faster than they came, or than a gentle nudge.
            val v = hypot(m.vx, m.vy); val cap = min(FAST, max(m.came, NUDGE))
            if (v > cap) { m.vx *= cap / v; m.vy *= cap / v }
        }
    }

    /** Skins that slide along each other drag and roll each other a little. */
    private fun rub(a: Mochi, b: Mochi, nx: Float, ny: Float, wa: Float, wb: Float) {
        val tx = -ny; val ty = nx
        val slip = ((b.x - b.px) - (a.x - a.px)) * tx + ((b.y - b.py) - (a.y - a.py)) * ty - (b.turn - b.pt) * b.r - (a.turn - a.pt) * a.r
        val fix = (slip * 0.12f).coerceIn(-0.0015f, 0.0015f)
        a.x += tx * fix * wa; a.y += ty * fix * wa; b.x -= tx * fix * wb; b.y -= ty * fix * wb
        a.turn += fix * wa / a.r; b.turn += fix * wb / b.r
    }

    private fun wall(m: Mochi, round: Int) {
        val r = m.r
        if (m.y < r) {
            if (round == 0) feel(m, 0f, -1f, (r - m.y) / r)
            m.y = r; m.landed = true
            val slip = (m.x - m.px) + (m.turn - m.pt) * r
            m.x -= slip * 0.15f; m.turn -= slip * 0.15f / r
        }
        if (m.x < r) { m.x = r; if (round == 0) feel(m, -1f, 0f, 0.02f) }
        if (m.x > WIDE - r) { m.x = WIDE - r; if (round == 0) feel(m, 1f, 0f, 0.02f) }
    }

    private fun feel(m: Mochi, nx: Float, ny: Float, k: Float) { m.press = min(1f, m.press + k * 1.4f); m.pressX += nx * k; m.pressY += ny * k }

    private fun join(a: Mochi, b: Mochi) {
        all -= a; all -= b
        val x = (a.x + b.x) / 2; val y = (a.y + b.y) / 2
        puffs += Puff(x, y, a.kind)
        combo = if (merged < 1.1f) combo + 1 else 1
        merged = 0f
        saved++
        val k = a.kind + 1
        score += k * (k + 1) / 2 + (combo - 1) * 2
        if (k > LAST) { score += 100; wow = 0f; sounds += Sfx.LIFE; return }
        all += Mochi(k, x.coerceIn(SIZE[k], WIDE - SIZE[k]), y).apply { turn = (a.turn + b.turn) / 2; vx = (a.vx + b.vx) / 2; vy = max(0.35f, (a.vy + b.vy) / 2); landed = true }
        if (k > best) { best = k; if (k >= 5) { wow = 0f; sounds += Sfx.GROW; return } }
        sounds += if (k >= 6) Sfx.BOING else if (combo >= 2) Sfx.CATCH else Sfx.SQUISH
    }

    companion object {
        val SIZE = floatArrayOf(0.030f, 0.040f, 0.052f, 0.065f, 0.080f, 0.096f, 0.114f, 0.133f, 0.154f, 0.177f, 0.205f)
        val LAST = SIZE.size - 1
        const val WIDE = 0.84f
        /** The line. A pile that stays above it ends the game. */
        const val HIGH = 0.92f
        const val FIRST = 5
        const val GRAVITY = 3.4f
        const val FAST = 3f
        const val ROLL = 14f
        const val NUDGE = 0.35f
        const val REST = 0.42f
        const val PATIENCE = 2.2f
        const val CHARGE = 28
    }
}

/** Where the jar stands, in screen widths. On a screen that is nearly square the whole scene shrinks by [fit] to stay in view. */
private class Jar(high: Float) {
    val fit = min(1f, high / 1.62f)
    private val tall = high / fit
    val floor = min(tall * 0.925f, tall - 0.09f)
    val left = (1f - MergeGame.WIDE) / 2
    val top = floor - MergeGame.HIGH
    /** The pet's feet. */
    val perch = top - 0.11f
}

@Composable
fun MergeScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: MergeGame = remember { MergeGame() }, running: Boolean = true) = GameShell(
    m, pet, Game.MERGE, insets, running,
    how = tr("손가락으로 자리를 고르고, 떼면 톡 떨어져요.\n같은 말랑이 둘이 닿으면 더 큰 아이가 돼요.\n계속 키우면 마지막에 누가 나올까요?"),
    score = { game.score }, over = { game.over },
    status = {
        when {
            game.danger > 0.25f -> tr("병이 넘치려고 해요!")
            game.charge >= 1f -> tr("{0} 누르면 병을 흔들어요!", com.kokomasoft.mongle.core.Korean.eul(pet.name))
            game.combo >= 3 && game.merged < 1.4f -> tr("{0}번 연속 합체!", game.combo)
            game.best > 0 -> tr("지금까지 {0}단계", game.best + 1)
            else -> tr("같은 말랑이끼리 붙여 보세요")
        }
    },
    gauge = { game.charge }, step = game::step, aim = null,
    drag = { h, x, y, tall ->
        val j = Jar(tall)
        val dx = 0.5f + (x - 0.5f) / j.fit - j.left; val dy = y * tall / j.fit
        game.hand(h, dx, dy < j.perch + 0.05f && dy > j.perch - 0.26f && abs(dx - game.aim) < 0.14f)
    },
) { time -> drawMerge(pet, game, time) }

private class Skin(val body: Color, val line: Color, val inner: Color)
private val SKINS = listOf(
    Skin(Color(0xFFA9DEFF), Color(0xFF4F8FBF), Color(0xFFD9F1FF)), // a dewdrop
    Skin(Color(0xFFFFE27A), Color(0xFFC08A2B), Color(0xFFFF9F4A)), // a chick
    Skin(Color(0xFFD5CDEB), Color(0xFF7F72A8), Color(0xFFFFC3D2)), // a mouse
    Skin(Color(0xFFB2E59B), Color(0xFF5C9A52), Color(0xFFE6F8D8)), // a frog
    Skin(Color(0xFFFFF6F2), Color(0xFFC58E97), Color(0xFFFFC0CF)), // a rabbit
    Skin(Color(0xFFFFB877), Color(0xFFB36A35), Color(0xFFFFE9CF)), // a cat
    Skin(Color(0xFF8FA6DE), Color(0xFF4A5C99), Color(0xFFFFFFFF)), // a penguin
    Skin(Color(0xFFD3A57F), Color(0xFF875B3E), Color(0xFFF6DEC4)), // a bear
    Skin(Color(0xFFFFFFFF), Color(0xFF5C5468), Color(0xFF6E667C)), // a panda
    Skin(Color(0xFF93E0CB), Color(0xFF3F927E), Color(0xFFFFE08A)), // a little dinosaur
    Skin(Color(0xFFFFF0B8), Color(0xFFE0A63A), Color(0xFFFFFFFF)), // the pet, in a golden bubble
)

/** One mochi, [r] pixels across its half. It is drawn upright at the origin; the caller turns it. */
internal fun DrawScope.drawMochi(kind: Int, o: Offset, r: Float, turn: Float, pet: PetState, squash: Float = 0f, along: Float = 0f, blink: Boolean = false, happy: Boolean = false) {
    val s = SKINS[kind]; val k = r / 50f
    val pen = Stroke(3.4f + 0.6f / k.coerceAtLeast(0.2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    withTransform({
        translate(o.x, o.y)
        // Pressed flat against whatever pushes it, then turned.
        rotate(along, Offset.Zero); scale(1f - squash, 1f + squash * 0.7f, Offset.Zero); rotate(-along, Offset.Zero)
        rotate(turn, Offset.Zero); scale(k, k, Offset.Zero)
    }) {
        fun ear(p: Path, fill: Color = s.body) { drawPath(p, fill); drawPath(p, s.line, style = pen) }
        fun each(f: (Float) -> Unit) { f(-1f); f(1f) }
        // Ears sit inside the circle as far as they can, because the circle is what bumps.
        when (kind) {
            0 -> ear(Path().apply { moveTo(-20f, -36f); quadraticTo(-6f, -48f, 2f, -60f); quadraticTo(10f, -46f, 22f, -36f); close() })
            1 -> each { ear(Path().apply { moveTo(it * 2f, -42f); quadraticTo(it * 4f, -58f, it * 13f, -56f); quadraticTo(it * 10f, -48f, it * 9f, -42f); close() }) }
            2 -> each { ear(Path().apply { addOval(Rect(Offset(it * 33f, -35f), 20f)) }); drawCircle(s.inner, 11f, Offset(it * 33f, -35f)) }
            3 -> each { ear(Path().apply { addOval(Rect(Offset(it * 22f, -40f), 14f)) }) }
            4 -> each { ear(Path().apply { moveTo(it * 8f, -38f); cubicTo(it * 6f, -74f, it * 34f, -76f, it * 30f, -34f); close() }); drawOval(s.inner, Offset(it * 20f - 5f, -60f), Size(10f, 22f)) }
            5 -> each { ear(Path().apply { moveTo(it * 12f, -44f); lineTo(it * 34f, -62f); quadraticTo(it * 42f, -46f, it * 42f, -24f); close() }); drawPath(Path().apply { moveTo(it * 22f, -42f); lineTo(it * 33f, -53f); lineTo(it * 36f, -34f); close() }, s.inner) }
            7 -> each { ear(Path().apply { addOval(Rect(Offset(it * 34f, -36f), 16f)) }); drawCircle(s.inner, 8f, Offset(it * 34f, -36f)) }
            8 -> each { ear(Path().apply { addOval(Rect(Offset(it * 34f, -36f), 16f)) }, s.inner) }
            9 -> for (i in -2..2) ear(Path().apply { val a = (i * 24f - 90f) * PI.toFloat() / 180f; addOval(Rect(Offset(cos(a) * 48f, sin(a) * 48f), if (i == 0) 11f else 9f)) }, s.inner)
        }
        if (kind == MergeGame.LAST) {
            drawCircle(Brush.radialGradient(0f to Color(0x66FFF6D0), 0.75f to Color(0x88FFE79A), 1f to Color(0xDDFFD55E), center = Offset.Zero, radius = 50f), 50f, Offset.Zero)
            drawPet(pet, PetPose(eyes = if (happy) Eyes.HAPPY else Eyes.SPARKLE, mouth = Mouth.OPEN, armL = 1f, armR = 1f, blush = 1f), Offset(0f, 33f), 0.44f, shadow = false)
            drawCircle(s.line, 50f, Offset.Zero, style = pen)
            drawArc(Color.White.copy(alpha = 0.9f), 200f, 46f, false, Offset(-41f, -41f), Size(82f, 82f), style = Stroke(5f, cap = StrokeCap.Round))
            return@withTransform
        }
        drawCircle(Brush.radialGradient(0f to lerp(s.body, Color.White, 0.55f), 0.6f to s.body, 1f to lerp(s.body, s.line, 0.28f), center = Offset(-14f, -18f), radius = 76f), 49f, Offset.Zero)
        when (kind) {
            3 -> drawOval(s.inner, Offset(-26f, 12f), Size(52f, 32f))
            5 -> for (i in -1..1) drawLine(s.line.copy(alpha = 0.55f), Offset(i * 10f, -44f), Offset(i * 7f, -31f), 4.5f, StrokeCap.Round)
            6 -> { drawOval(s.inner, Offset(-34f, -18f), Size(36f, 40f)); drawOval(s.inner, Offset(-2f, -18f), Size(36f, 40f)); drawOval(s.inner, Offset(-31f, -4f), Size(62f, 48f)) }
            7 -> drawOval(s.inner, Offset(-17f, 0f), Size(34f, 25f))
            8 -> each { rotate(it * 24f, Offset(it * 18f, -2f)) { drawOval(s.inner, Offset(it * 18f - 11f, -15f), Size(22f, 27f)) } }
            9 -> drawOval(Color(0xFFD9F7EC), Offset(-26f, 10f), Size(52f, 34f))
        }
        drawCircle(s.line, 49f, Offset.Zero, style = pen)
        drawArc(Color.White.copy(alpha = 0.75f), 205f, 40f, false, Offset(-39f, -39f), Size(78f, 78f), style = Stroke(6f, cap = StrokeCap.Round))
        // The face.
        val ink = Color(0xFF4A3038)
        each { side ->
            drawCircle(Color(0xFFFF8FA3).copy(alpha = 0.5f), 7.5f, Offset(side * 30f, 9f))
            val e = if (kind == 3) Offset(side * 22f, -39f) else Offset(side * 18f, -2f)
            if (happy || blink) drawArc(if (kind == 8) Color.White else ink, if (happy) 200f else 20f, 140f, false, Offset(e.x - 6f, e.y - 4f), Size(12f, 10f), style = Stroke(4f, cap = StrokeCap.Round))
            else { if (kind == 8) drawCircle(Color.White, 7.5f, e); drawCircle(ink, 6f, e); drawCircle(Color.White, 2.2f, e + Offset(-1.8f, -2.2f)) }
        }
        when (kind) {
            1 -> drawPath(Path().apply { moveTo(-8f, 5f); quadraticTo(0f, 0f, 8f, 5f); quadraticTo(0f, 16f, -8f, 5f); close() }, s.inner)
            6 -> drawPath(Path().apply { moveTo(-8f, 4f); quadraticTo(0f, -1f, 8f, 4f); quadraticTo(0f, 15f, -8f, 4f); close() }, Color(0xFFFFB14F))
            else -> {
                if (kind == 7 || kind == 8) drawOval(ink, Offset(-5f, 2f), Size(10f, 7f))
                val y = if (kind == 7 || kind == 8) 9f else 5f
                if (happy) drawArc(Color(0xFFD9576B), 0f, 180f, true, Offset(-7f, y - 5f), Size(14f, 18f))
                else each { drawArc(ink, 0f, 180f, false, Offset(if (it < 0) -9f else 0f, y - 3f), Size(9f, 7f), style = Stroke(3f, cap = StrokeCap.Round)) }
            }
        }
    }
}

private fun DrawScope.drawMerge(pet: PetState, g: MergeGame, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f; val j = Jar(h / w)
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE3EC), Color(0xFFFFF4E2), Color(0xFFE5F4FF))))
    for (i in 0 until 14) { val x = (i * 0.381f % 1f) * w; val y = ((i * 0.217f + time * 0.012f * (1 + i % 3)) % 1f) * h; drawCircle(Color.White.copy(alpha = 0.55f), (9f + i % 4 * 7f) * u, Offset(x, h - y)) }
    // A table for the jar.
    val table = (j.floor + 0.012f) * j.fit * w
    drawRect(Color(0xFFE9BE97), Offset(0f, table)); drawRect(Color(0xFFF6D6B4), Offset(0f, table), Size(w, 9f * u))
    scale(j.fit, j.fit, Offset(w / 2, 0f)) { scene(pet, g, j, time) }
    if (g.wow < 1.6f) for (i in 0 until 26) {
        // Confetti for a kind never seen before in this game.
        val t = g.wow; val a = i * 2.39996f; val v = 0.3f + i % 7 * 0.1f
        val o = Offset(w / 2 + cos(a) * v * w * t * 1.1f, h * 0.45f + (sin(a) * v * t - 0.35f * t + 0.5f * t * t) * w)
        rotate(i * 40f + t * 400f, o) { drawRoundRect(listOf(Color(0xFFFF9FB4), Color(0xFFFFD166), Color(0xFF8FD0F0), Color(0xFFB2E59B), Color(0xFFC3AEF2))[i % 5].copy(alpha = (1.6f - t).coerceIn(0f, 1f)), o - Offset(5f * u, 3f * u), Size(10f * u, 6f * u), CornerRadius(2f * u)) }
    }
}

private fun DrawScope.scene(pet: PetState, g: MergeGame, j: Jar, time: Float) {
    val w = size.width; val u = w / 400f
    val jolt = if (g.shaken < 0.5f) sin(g.shaken * 46f) * (0.5f - g.shaken) * 16f * u else 0f
    translate(jolt, 0f) {
        val l = j.left * w; val floor = j.floor * w; val top = j.top * w; val wide = MergeGame.WIDE * w; val edge = 7f * u
        fun at(x: Float, y: Float) = Offset(l + x * w, floor - y * w)
        val glass = Path().apply {
            moveTo(l - edge, top - 14f * u); lineTo(l - edge, floor - 12f * u); quadraticTo(l - edge, floor + edge, l + 14f * u, floor + edge)
            lineTo(l + wide - 14f * u, floor + edge); quadraticTo(l + wide + edge, floor + edge, l + wide + edge, floor - 12f * u); lineTo(l + wide + edge, top - 14f * u)
        }
        drawOval(Color(0x30805048), Offset(l - 12f * u, floor + edge - 7f * u), Size(wide + 24f * u, 16f * u))
        drawPath(glass, Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x99FFFFFF)), top, floor))
        // The line to stay under. It wakes up only when the pile gets near.
        val near = (g.all.filter { it.landed }.maxOfOrNull { it.y + it.r } ?: 0f) / MergeGame.HIGH
        val warn = lerp(Color(0x55B08A78), Color(0xFFFF6F86), max(g.danger, ((near - 0.8f) * 4f).coerceIn(0f, 0.6f)))
        for (i in 0 until 20) drawLine(warn, Offset(l + wide * (i + 0.2f) / 20f, top), Offset(l + wide * (i + 0.7f) / 20f, top), 3f * u, StrokeCap.Round)

        // Where the next one will land.
        if (g.ready) {
            val r = MergeGame.SIZE[g.hold]
            val stop = g.all.filter { abs(it.x - g.aim) < it.r + r }.maxOfOrNull { it.y + kotlin.math.sqrt(max(0f, (it.r + r) * (it.r + r) - (it.x - g.aim) * (it.x - g.aim))) } ?: r
            var y = j.perch * w + 24f * u; val end = at(0f, stop).y
            while (y < end) { drawCircle(Color(0x66E58FA3), 2.4f * u, Offset(l + g.aim * w, y)); y += 13f * u }
            drawCircle(Color(0x55E58FA3), r * w, at(g.aim, stop), style = Stroke(2f * u))
        }
        for ((i, m) in g.all.withIndex()) {
            val fresh = if (m.age < 0.45f && m.kind > 0 && m.landed) sin(m.age * 22f) * (0.45f - m.age) * 0.35f else 0f
            val cheer = g.full.not() && (m.age < 1f && m.landed && m.kind > 0 || g.wow < 1.6f || g.shaken < 1f)
            drawMochi(m.kind, at(m.x, m.y), m.r * w, -m.turn * 180f / PI.toFloat(), pet, (m.press * 0.16f).coerceAtMost(0.13f) + fresh, kotlin.math.atan2(-m.pressY, m.pressX) * 180f / PI.toFloat(), blink = (time * 0.37f + i * 0.271f) % 1f > 0.965f || g.full, happy = cheer)
        }
        for (p in g.puffs) {
            val a = 1f - p.age / 0.6f; val o = at(p.x, p.y); val r = MergeGame.SIZE[p.kind] * w
            drawCircle(Color.White.copy(alpha = 0.8f * a), r * (1f + p.age * 2.6f), o, style = Stroke(6f * u * a))
            for (i in 0 until 9) { val t = i * 0.698f + p.kind; val d = r * (0.9f + p.age * 3.4f); drawStar(o + Offset(cos(t) * d, sin(t) * d), (8f + p.kind) * u * a, if (i % 2 == 0) SKINS[p.kind].body else Color(0xFFFFE27A)) }
        }
        drawPath(glass, Color(0xFF9DBBD6), style = Stroke(5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(glass, Color(0xCCFFFFFF), style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawRoundRect(Color(0x77FFFFFF), Offset(l + 6f * u, top + 24f * u), Size(7f * u, (floor - top) * 0.55f), CornerRadius(4f * u))
    }

    // The pet rides a little cloud over the jar with the next one in its arms.
    val x = (j.left + g.aim) * w
    val shake = g.shaken < 0.9f
    val y = j.perch * w + sin(time * 2.6f) * 2.5f * u + if (shake) abs(sin(g.shaken * 10.5f)) * -26f * u else 0f
    val full = g.charge >= 1f && !g.full
    if (full) for (i in 0 until 8) { val a = time * 1.6f + i * 0.7854f; drawStar(Offset(x + cos(a) * 58f * u, y - 34f * u + sin(a) * 46f * u), (8f + 3f * sin(time * 7f + i)) * u, Color(0xFFFFC94A)) }
    for ((dx, r) in listOf(-36f to 15f, -16f to 20f, 8f to 21f, 32f to 16f)) drawCircle(Color(0xFFDCE6F2), r * u, Offset(x + dx * u, y + 9f * u))
    for ((dx, r) in listOf(-36f to 15f, -16f to 20f, 8f to 21f, 32f to 16f)) drawCircle(Color.White, r * u, Offset(x + dx * u, y + 5f * u))
    drawPet(pet, PetPose(
        eyes = if (g.full) Eyes.CLOSED else if (shake || g.wow < 1.4f || g.merged < 0.5f) Eyes.HAPPY else if (g.danger > 0.25f) Eyes.SQUEEZE else Eyes.OPEN,
        mouth = if (shake || g.merged < 0.5f || g.wow < 1.4f || full) Mouth.OPEN else if (g.danger > 0.25f) Mouth.SMALL_O else Mouth.OMEGA,
        lookY = 0.9f, armL = if (g.ready && !shake && !full) 0.1f else 1f, armR = if (g.ready && !shake && !full) 0.1f else 1f, squash = if (g.dropped < 0.25f) -0.08f else 0.02f * sin(time * 5f), blush = 0.9f, tailSwing = sin(time * 3f),
    ), Offset(x, y), 0.46f * u, shadow = false)
    if (!g.full) {
        val grow = ((g.dropped - 0.12f) / (MergeGame.REST - 0.12f)).coerceIn(0f, 1f)
        if (grow > 0f) drawMochi(g.hold, Offset(x, y + 17f * u), MergeGame.SIZE[g.hold] * w * grow, 0f, pet)
        // What comes after that.
        val c = Offset(w * (if (x < w * 0.5f) 0.885f else 0.115f), j.perch * w - 20f * u)
        drawCircle(Color(0xCCFFFFFF), 25f * u, c); drawCircle(Color(0xFFF2C9CF), 25f * u, c, style = Stroke(2.4f * u))
        drawMochi(g.next, c + Offset(0f, 2f * u), min(18f * u, MergeGame.SIZE[g.next] * w * 0.72f), 0f, pet)
    }
}
