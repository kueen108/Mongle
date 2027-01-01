package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawSouvenir
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Friend
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Souvenir
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Rules of hide-and-seek. The pet cannot keep still: its ears pop out now and then, and later others pop out too. */
class SeekGame(private val random: Random = Random.Default, /** How many kinds of others may be hiding in the garden. */ private val others: Int = 2) {
    enum class Phase { HIDE, LOOK, FOUND }
    enum class Cover { BUSH, BOX, POT, TENT, STUMP, BASKET }
    /** [x] and [y] are where it stands on the screen, 0..1. */
    class Spot(val cover: Cover, val x: Float, val y: Float) {
        /** Seconds since it was looked into, or negative. */
        var opened = -1f
        var shake = 0f
        var snack: Food? = null
        /** Who was in there when it was not the pet. */
        var other = -1
    }
    class Peek(val spot: Int, /** Negative for the pet. */ val who: Int, val long: Float) {
        var age = 0f
        /** 0 hidden, 1 all the way up. */
        val up get() = (sin((age / long).coerceIn(0f, 1f) * PI.toFloat()) * 1.5f).coerceAtMost(1f)
    }

    var spots: List<Spot> = emptyList(); private set
    var hider = 0; private set
    var round = 0; private set
    var phase = Phase.HIDE; private set
    /** Seconds in this phase. */
    var age = 0f; private set
    var peek: Peek? = null; private set
    var left = START; private set
    var score = 0; private set
    var combo = 0; private set
    val over get() = left <= 0f
    private var nextPeek = 0f
    private var shy = 0
    private var clean = true

    init { hide() }

    private fun hide() {
        round++
        phase = Phase.HIDE; age = 0f; peek = null; clean = true
        val n = min(3 + round, SLOTS.size)
        val covers = (Cover.entries.shuffled(random) + Cover.entries.shuffled(random)).take(n)
        spots = SLOTS.shuffled(random).take(n).mapIndexed { i, (x, y) -> Spot(covers[i], x + (random.nextFloat() - 0.5f) * 0.03f, y) }.sortedBy { it.y }
        hider = random.nextInt(n)
        for ((i, s) in spots.withIndex()) if (i != hider) {
            if (random.nextFloat() < 0.22f) s.snack = Food.entries[random.nextInt(Food.entries.size)]
            else if (random.nextFloat() < 0.35f) s.other = random.nextInt(others)
        }
        nextPeek = 0.7f
        shy = 0
    }

    fun step(dt: Float): Sfx? {
        if (over) return null
        age += dt
        for (s in spots) { if (s.opened >= 0f) s.opened += dt; s.shake = max(0f, s.shake - dt * 2.2f) }
        when (phase) {
            Phase.HIDE -> if (age > EYES_SHUT) { phase = Phase.LOOK; age = 0f }
            Phase.FOUND -> if (age > 1.25f) hide()
            Phase.LOOK -> {
                left -= dt
                if (left <= 0f) return Sfx.NOPE
                val p = peek
                if (p != null) { p.age += dt; if (p.age > p.long) peek = null }
                else {
                    nextPeek -= dt
                    if (nextPeek <= 0f) return show()
                }
            }
        }
        return null
    }

    /** Someone cannot resist looking out. The pet does so at least every third time. */
    private fun show(): Sfx {
        nextPeek = 0.55f + random.nextFloat() * 0.6f
        val shut = spots.indices.filter { it != hider && spots[it].opened < 0f }
        val fool = round >= 3 && shy < 2 && shut.isNotEmpty() && random.nextFloat() < 0.5f
        val at = if (fool) shut[random.nextInt(shut.size)] else hider
        if (fool) { shy++; if (spots[at].other < 0) { spots[at].other = random.nextInt(others); spots[at].snack = null } } else shy = 0
        peek = Peek(at, if (fool) spots[at].other else -1, max(0.42f, 1.15f - 0.07f * round))
        spots[at].shake = 1f
        return Sfx.SQUISH
    }

    /** A touch at [x], [y] with the screen [tall] times as high as it is wide. */
    fun tap(x: Float, y: Float, tall: Float): Sfx? {
        if (over || phase != Phase.LOOK) return null
        val near = spots.indices.map { it to spots[it] }.filter { (_, s) -> abs(s.x - x) < 0.16f && abs((s.y - y) * tall - 0.09f) < 0.17f }
            .minByOrNull { (_, s) -> abs(s.x - x) + abs((s.y - y) * tall - 0.09f) } ?: return null
        return look(near.first)
    }

    fun look(i: Int): Sfx? {
        val s = spots[i]
        if (over || phase != Phase.LOOK || s.opened >= 0f) return null
        s.opened = 0f; s.shake = 1f
        if (i == hider) {
            combo = if (clean) combo + 1 else 1
            score += 4 + max(0, 4 - age.toInt()) + min(combo, 5)
            // The garden is kind at first and lets go little by little.
            left = min(START, left + max(0.5f, 4.5f - round * 0.35f))
            phase = Phase.FOUND; age = 0f; peek = null
            return Sfx.CATCH
        }
        clean = false; combo = 0
        if (peek?.spot == i) peek = null
        if (s.snack != null) { score += 2; return Sfx.COIN }
        // The pet giggles at the wrong guess and gives itself away.
        nextPeek = min(nextPeek, 0.35f); shy = 2
        return Sfx.CHIRP
    }

    companion object {
        const val START = 40f
        const val EYES_SHUT = 1.5f
        private val SLOTS = listOf(0.18f to 0.50f, 0.50f to 0.47f, 0.82f to 0.51f, 0.19f to 0.66f, 0.51f to 0.64f, 0.82f to 0.67f, 0.18f to 0.83f, 0.50f to 0.82f, 0.82f to 0.84f)
    }
}

/** Others who hide in the garden: a duck and a ladybird, friends the owner drew, and grown friends from the village. */
private class Guests(val bodies: List<Body>, val friends: List<Friend>) { val size get() = 2 + bodies.size + friends.size }

@Composable
fun SeekScreen(m: GameModel, pet: PetState, insets: PaddingValues, given: SeekGame? = null, running: Boolean = true) {
    val guests = remember { Guests(pet.buddies.take(3).map { Body.of(it.ink) }, pet.friends.take(3)) }
    val game = remember { given ?: SeekGame(others = guests.size) }
    GameShell(
        m, pet, Game.SEEK, insets, running,
        how = tr("눈을 감은 사이에 펫이 숨어요.\n삐죽 나온 귀를 보고 눌러서 찾아요.\n가끔 다른 친구가 장난을 쳐요."),
        score = { game.score }, over = { game.over },
        status = { if (game.phase == SeekGame.Phase.FOUND && game.combo >= 2) tr("{0}번 연속 한 번에 찾았어요!", game.combo) else tr("{0}번째 숨기 · {1}초", game.round, game.left.toInt().coerceAtLeast(0)) },
        gauge = { game.left / SeekGame.START }, step = game::step, aim = null, tap = game::tap,
    ) { time -> drawSeek(pet, game, guests, time) }
}

private fun line(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** A thing to hide behind, about 100 wide and 84 high. The origin is the middle of its foot. */
internal fun DrawScope.drawCover(c: SeekGame.Cover) {
    fun shape(p: Path, fill: Color, edge: Color) { drawPath(p, fill); drawPath(p, edge, style = line(3.4f)) }
    when (c) {
        SeekGame.Cover.BUSH -> {
            val leaf = Color(0xFF8ED08A); val dark = Color(0xFF4C9560)
            val balls = listOf(Triple(-36f, -24f, 23f), Triple(36f, -24f, 23f), Triple(-20f, -50f, 25f), Triple(20f, -50f, 25f), Triple(0f, -30f, 31f))
            for ((x, y, r) in balls) drawCircle(dark, r + 1.8f, Offset(x, y))
            for ((x, y, r) in balls) drawCircle(leaf, r - 1.6f, Offset(x, y))
            drawRoundRect(leaf, Offset(-44f, -24f), Size(88f, 24f), CornerRadius(12f)); drawLine(dark, Offset(-46f, 0f), Offset(46f, 0f), 3.4f, StrokeCap.Round)
            for ((x, y) in listOf(-30f to -32f, 8f to -52f, 30f to -20f, -6f to -18f)) { drawCircle(Color(0xFFFF8FA3), 4.6f, Offset(x, y)); drawCircle(Color.White, 1.5f, Offset(x - 1.4f, y - 1.4f)) }
        }
        SeekGame.Cover.BOX -> {
            val edge = Color(0xFF9A6B3E)
            shape(Path().apply { moveTo(-46f, -64f); lineTo(-58f, -78f); lineTo(-10f, -74f); lineTo(0f, -64f); close() }, Color(0xFFF0CD9C), edge)
            shape(Path().apply { moveTo(46f, -64f); lineTo(58f, -78f); lineTo(10f, -74f); lineTo(0f, -64f); close() }, Color(0xFFF0CD9C), edge)
            drawRoundRect(edge, Offset(-48f, -66f), Size(96f, 68f), CornerRadius(7f)); drawRoundRect(Color(0xFFE5B67B), Offset(-44.8f, -62.8f), Size(89.6f, 61.6f), CornerRadius(4.5f))
            drawRect(Color(0xFFF7E0B5), Offset(-9f, -62.8f), Size(18f, 61.6f)); drawStar(Offset(-27f, -24f), 9f, Color(0xFFC88F52))
        }
        SeekGame.Cover.POT -> {
            val edge = Color(0xFF9C4F3C)
            for ((x, y, col) in listOf(Triple(-24f, -74f, 0xFFFFC2D0), Triple(24f, -74f, 0xFFFFE08A), Triple(0f, -78f, 0xFFFFFFFF))) {
                drawLine(Color(0xFF5BA56B), Offset(x * 0.7f, -52f), Offset(x, y), 4f, StrokeCap.Round)
                for (a in 0..4) drawCircle(Color(col), 7f, Offset(x + kotlin.math.cos(a * 1.2566f) * 7.4f, y + sin(a * 1.2566f) * 7.4f)); drawCircle(Color(0xFFF2A33C), 5f, Offset(x, y))
            }
            shape(Path().apply { moveTo(-43f, -44f); lineTo(43f, -44f); lineTo(32f, 0f); lineTo(-32f, 0f); close() }, Color(0xFFEB9575), edge)
            drawRoundRect(edge, Offset(-51f, -62f), Size(102f, 23f), CornerRadius(8f)); drawRoundRect(Color(0xFFF5AC8D), Offset(-47.6f, -58.6f), Size(95.2f, 16.2f), CornerRadius(5f))
        }
        SeekGame.Cover.TENT -> {
            val edge = Color(0xFF4F7FB0)
            shape(Path().apply { moveTo(0f, -88f); quadraticTo(18f, -40f, 54f, 0f); lineTo(-54f, 0f); quadraticTo(-18f, -40f, 0f, -88f); close() }, Color(0xFFBFE0FA), edge)
            drawPath(Path().apply { moveTo(0f, -86f); quadraticTo(-8f, -40f, -26f, -2f); lineTo(-4f, -2f); close() }, Color.White); drawPath(Path().apply { moveTo(0f, -86f); quadraticTo(8f, -40f, 26f, -2f); lineTo(4f, -2f); close() }, Color.White)
            drawLine(edge, Offset(0f, -86f), Offset(0f, -2f), 3f, StrokeCap.Round); drawLine(edge, Offset(0f, -88f), Offset(0f, -100f), 3.4f, StrokeCap.Round); drawPath(Path().apply { moveTo(0f, -101f); lineTo(18f, -95f); lineTo(0f, -89f); close() }, Color(0xFFFF9FAE))
        }
        SeekGame.Cover.STUMP -> {
            val edge = Color(0xFF7C5238)
            shape(Path().apply { moveTo(-40f, -62f); cubicTo(-38f, -30f, -42f, -14f, -54f, 0f); lineTo(54f, 0f); cubicTo(42f, -14f, 38f, -30f, 40f, -62f); close() }, Color(0xFFC08A5E), edge)
            drawOval(edge, Offset(-42f, -78f), Size(84f, 30f)); drawOval(Color(0xFFF3D5A6), Offset(-38.6f, -74.6f), Size(77.2f, 23.2f)); drawOval(Color(0xFFD9AC74), Offset(-22f, -69f), Size(44f, 12f), style = line(2.4f))
            drawCircle(edge, 9f, Offset(14f, -26f)); drawCircle(Color(0xFF59382A), 6f, Offset(14f, -26f)); drawLine(edge, Offset(-20f, -40f), Offset(-22f, -16f), 3f, StrokeCap.Round)
        }
        SeekGame.Cover.BASKET -> {
            val edge = Color(0xFFA9743B)
            shape(Path().apply { moveTo(-46f, -58f); lineTo(46f, -58f); cubicTo(44f, -26f, 40f, -8f, 34f, 0f); lineTo(-34f, 0f); cubicTo(-40f, -8f, -44f, -26f, -46f, -58f); close() }, Color(0xFFF0C988), edge)
            for (r in 0..2) for (x in -2..2) drawArc(edge.copy(alpha = 0.55f), 200f, 140f, false, Offset(x * 17f - 9f + (r % 2) * 7f, -44f + r * 14f), Size(17f, 12f), style = line(2.6f))
            drawRoundRect(edge, Offset(-52f, -70f), Size(104f, 19f), CornerRadius(9f)); drawRoundRect(Color(0xFFFFDFA8), Offset(-48.6f, -66.6f), Size(97.2f, 12.2f), CornerRadius(6f))
        }
    }
}

private fun DrawScope.drawSeek(pet: PetState, g: SeekGame, guests: Guests, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    drawSky(time)
    drawOval(Color(0xFFA9DD9F), Offset(-w * 0.3f, h * 0.345f), Size(w * 1.6f, h * 0.4f)); drawRect(Brush.verticalGradient(listOf(Color(0xFFA9DD9F), Color(0xFF8CCB8B)), h * 0.5f, h), Offset(0f, h * 0.5f))
    for (i in 0 until 26) {
        val x = (i * 0.381f % 1f) * w; val y = h * (0.45f + (i * 0.217f % 1f) * 0.53f)
        for (a in -1..1) drawLine(Color(0xFF74B878), Offset(x, y), Offset(x + a * 5f * u, y - (9f - abs(a) * 2f) * u), 2.6f * u, StrokeCap.Round)
        if (i % 3 == 0) { drawCircle(Color.White, 4f * u, Offset(x + 12f * u, y)); drawCircle(Color(0xFFFFCE58), 2f * u, Offset(x + 12f * u, y)) }
    }
    for ((i, s) in g.spots.withIndex()) {
        // Farther things are a little smaller.
        val k = u * (0.82f + (s.y - 0.47f) * 0.85f)
        val foot = Offset(s.x * w, s.y * h)
        val p = g.peek?.takeIf { it.spot == i }
        val found = g.phase == SeekGame.Phase.FOUND && i == g.hider
        drawOval(Color(0x33457A4C), Offset(foot.x - 58f * k, foot.y - 9f * k), Size(116f * k, 20f * k))
        /** [up] 0 is out of sight and 1 shows everything above the eyes. */
        fun rise(up: Float, who: Int) = clipRect(0f, 0f, w, foot.y - 3f * k) {
            val tall = if (who < 0 || who >= 2 + guests.bodies.size) 70f else 60f
            // The pet is a little smaller here so that its sides stay behind the cover.
            val at = Offset(foot.x + sin(time * 22f) * 1.4f * k, foot.y - (up * (if (who < 0) 74f else 62f) - (1f - up) * tall) * k)
            when {
                who < 0 -> drawPet(pet, PetPose(eyes = Eyes.OPEN, lookX = sin(time * 9f), earSwing = sin(time * 16f), armL = 0.4f, armR = 0.4f), at, 0.47f * k, shadow = false)
                who == 0 -> drawSouvenir(Souvenir.DUCK, at + Offset(0f, -30f * k), 62f * k)
                who == 1 -> drawSouvenir(Souvenir.LADYBUG, at + Offset(0f, -30f * k), 62f * k)
                who < 2 + guests.bodies.size -> guests.bodies[who - 2].let { drawBuddy(it, BuddyPose(time = time, arms = 1f), at, 62f * k / it.height, shadow = false) }
                else -> guests.friends[who - 2 - guests.bodies.size].let { drawPet(it.species, it.stage, PetPose(eyes = Eyes.HAPPY), at, 0.56f * k, it.worn[Slot.HAT], it.worn[Slot.NECK], it.worn[Slot.FACE], false, it.form) }
            }
        }
        if (p != null) rise(p.up * 0.62f, p.who)
        // After a wrong guess the one inside looks out and goes back.
        if (s.opened in 0f..1.3f && !found) {
            val up = sin((s.opened / 1.3f) * PI.toFloat()).coerceIn(0f, 1f)
            s.snack?.let { clipRect(0f, 0f, w, foot.y - 3f * k) { drawFood(it, foot + Offset(0f, -(up * 88f) * k), 52f * k) } } ?: if (s.other >= 0) rise(up * 0.8f, s.other) else butterfly(foot + Offset(sin(s.opened * 6f) * 22f * k, -(40f + s.opened * 90f) * k), k, time, 1.3f - s.opened)
        }
        val wob = s.shake * sin(time * 38f)
        withTransform({ translate(foot.x, foot.y); rotate(wob * 4.5f, Offset.Zero); scale(k * (1f + 0.05f * s.shake), k * (1f - 0.05f * s.shake), Offset.Zero) }) { drawCover(s.cover) }
        if (s.opened > 0.3f && !found) { val o = foot + Offset(40f * k, -12f * k); drawCircle(Color.White, 11f * k, o); for (a in listOf(-1f, 1f)) drawLine(Color(0xFFB39A90), o + Offset(-4.5f * k, -4.5f * k * a), o + Offset(4.5f * k, 4.5f * k * a), 3f * k, StrokeCap.Round) }
    }
    if (g.phase == SeekGame.Phase.FOUND) {
        val s = g.spots[g.hider]; val t = g.age
        val hop = abs(sin(min(t, 1f) * PI.toFloat() * 2f)) * (if (t < 0.5f) 90f else 34f)
        val foot = Offset(s.x * w + (w / 2 - s.x * w) * min(1f, t * 1.2f) * 0.35f, s.y * h + 16f * u)
        drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, lift = hop, blush = 1f, tailSwing = sin(time * 14f), squash = if (hop < 6f) 0.12f else -0.06f), foot, 0.78f * u)
        for (i in 0 until 8) { val a = i * 0.7854f; val r = (40f + t * 90f) * u; drawStar(foot + Offset(kotlin.math.cos(a) * r, -60f * u + sin(a) * r), 11f * u * (1f - t / 1.3f).coerceAtLeast(0f), Color(0xFFFFCB52)) }
    }
    if (g.phase == SeekGame.Phase.HIDE) drawLids(g.age, pet, time)
}

private fun DrawScope.butterfly(o: Offset, k: Float, time: Float, fade: Float) {
    val a = fade.coerceIn(0f, 1f); val flap = 0.35f + 0.65f * abs(sin(time * 16f))
    for (side in listOf(-1f, 1f)) { drawOval(Color(0xFFFFB3C6).copy(alpha = a), Offset(o.x + (if (side < 0) -16f * flap else 0f) * k, o.y - 13f * k), Size(16f * flap * k, 15f * k)); drawOval(Color(0xFFFFD98A).copy(alpha = a), Offset(o.x + (if (side < 0) -12f * flap else 0f) * k, o.y), Size(12f * flap * k, 11f * k)) }
    drawLine(Color(0xFF7A5148).copy(alpha = a), o + Offset(0f, -11f * k), o + Offset(0f, 9f * k), 3.4f * k, StrokeCap.Round)
}

/** The player's own eyelids. They close while the pet runs off to hide, and open again. */
private fun DrawScope.drawLids(t: Float, pet: PetState, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    val shut = min((t / 0.3f).coerceIn(0f, 1f), ((SeekGame.EYES_SHUT - t) / 0.28f).coerceIn(0f, 1f))
    val skin = Color(0xFFFFC9B8); val edge = Color(0xFF8A5A50)
    val mid = h * 0.56f
    for (top in listOf(true, false)) {
        val y = if (top) mid * shut else h - (h - mid) * shut
        val bow = (if (top) 1f else -1f) * 60f * u * (1f - shut)
        val p = Path().apply { if (top) { moveTo(0f, 0f); lineTo(w, 0f) } else { moveTo(0f, h); lineTo(w, h) }; lineTo(w, y); quadraticTo(w / 2, y - bow, 0f, y); close() }
        drawPath(p, skin)
        if (top) { drawPath(Path().apply { moveTo(0f, y); quadraticTo(w / 2, y - bow, w, y) }, edge, style = line(7f * u)); for (i in 1..6) { val x = w * i / 7f; drawLine(edge, Offset(x, y), Offset(x + (i - 3.5f) * 7f * u, y + 22f * u), 5f * u, StrokeCap.Round) } }
    }
    // Little steps are heard, and three dots count down.
    if (shut > 0.9f) for (i in 0..2) { val on = t > 0.35f + i * 0.3f; drawStar(Offset(w * (0.36f + i * 0.14f), h * 0.36f), (if (on) 20f else 9f) * u, if (on) Color(0xFFFF8FA3) else Color(0xFFEBA594)) }
}
