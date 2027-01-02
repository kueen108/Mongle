package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Rules of the rainbow sled. The road is a line in space: [at] runs along it, x goes from -1 to 1 across it, and y is the height above it.
 * Bumping into a cloud only slows the sled down.
 */
class SledGame(private val random: Random = Random.Default) {
    enum class Kind { STAR, CLOUD, RING, RAMP }
    class Thing(val kind: Kind, var at: Float, val x: Float, var y: Float, val flight: Int = 0) { /** Seconds since it was touched. */ var age = -1f }

    val things = ArrayList<Thing>()
    var at = 0f; private set
    var x = 0f; private set
    var y = 0f; private set
    var target = 0f
    /** Sideways speed, for leaning. */
    var steer = 0f; private set
    var speed = 9f; private set
    var boost = 0f; private set
    var bump = 9f; private set
    var combo = 0; private set
    var score = 0; private set
    var stars = 0; private set
    /** Seconds since the combo last reached a round number. */
    var cheer = 9f; private set
    var left = SECONDS; private set
    /** Seconds since the sled left the road for the moon. Negative while it is still running. */
    var finish = -1f; private set
    val airborne get() = y > 0.01f || lift > 0f
    val over get() = finish > FINALE
    /** 0 at the start of the road and 1 at its end. */
    val gone get() = 1f - left / SECONDS
    private var lift = 0f
    private var laid = 26f
    private var flights = 0
    private var last = -1

    fun step(dt: Float): Sfx? {
        if (over) return null
        bump += dt; cheer += dt; boost = max(0f, boost - dt)
        for (t in things) if (t.age >= 0f) t.age += dt
        val wish = if (finish >= 0f) 26f else (if (bump < 0.9f) 6f else 13f + 7f * gone) * (if (boost > 0f) 1.55f else 1f)
        // In the air nothing pushes, so the stars laid along the arc are really there.
        if (!airborne || finish >= 0f) speed += (wish - speed) * (1f - exp(-(if (bump < 0.3f) 9f else 2.6f) * dt))
        val before = at; val was = x
        at += speed * dt
        x += ((if (finish >= 0f) 0f else target.coerceIn(-EDGE, EDGE)) - x) * (1f - exp(-9f * dt))
        if (dt > 0f) steer = (x - was) / dt
        if (finish >= 0f) { finish += dt; y += (0.4f + finish * 2.4f) * dt; return null }
        if (airborne) { lift -= GRAVITY * dt; y += lift * dt; if (y <= 0f) { y = 0f; lift = 0f } }
        left = max(0f, left - dt)
        while (laid < at + 75f && left > 0f) lay()
        things.removeAll { it.at < at - 4f || it.age > 0.6f }
        var sound: Sfx? = null
        for (t in things) if (t.age < 0f && t.at > before - 0.25f && t.at <= at + 0.25f) touch(t)?.let { sound = it }
        if (left <= 0f) { finish = 0f; things.removeAll { it.at > at }; return Sfx.LAUNCH }
        return sound
    }

    private fun touch(t: Thing): Sfx? {
        val dx = abs(t.x - x)
        when (t.kind) {
            Kind.STAR -> {
                if (dx > (if (boost > 0f) 0.62f else 0.34f) || abs(t.y - y) > (if (boost > 0f) 1.5f else 0.95f)) return null
                t.age = 0f; combo++; stars++; score += if (combo > 10) 2 else 1
                if (combo % 10 == 0) { cheer = 0f; return Sfx.COIN }
                return Sfx.CATCH
            }
            Kind.CLOUD -> {
                if (dx > 0.27f || y > 0.7f || bump < 1f) return null
                // Going fast blows the cloud away instead.
                t.age = 0f
                if (boost > 0f) { score += 2; return Sfx.POP }
                bump = 0f; combo = 0
                return Sfx.OUCH
            }
            Kind.RING -> { if (dx > 0.36f || y > 1.2f) return null; t.age = 0f; boost = 2.2f; score += 3; return Sfx.TWINKLE }
            Kind.RAMP -> {
                if (dx > 0.36f || airborne) return null
                t.age = 0f; lift = JUMP; y = 0.02f
                // The stars overhead move to where the sled is really going to fly.
                val own = things.filter { it.flight == t.flight && it.kind == Kind.STAR }
                own.forEachIndexed { i, s -> val sec = (i + 1f) / (own.size + 1) * 2 * JUMP / GRAVITY; s.at = at + speed * sec; s.y = JUMP * sec - GRAVITY * sec * sec / 2 }
                return Sfx.BOING
            }
        }
    }

    /** Lays the next stretch of road. There is always a clear way through. */
    private fun lay() {
        val lanes = listOf(-LANE, 0f, LANE)
        var what = random.nextInt(10)
        if (what >= 8 && last >= 8) what = random.nextInt(8)
        when {
            what < 3 -> { val a = random.nextFloat() * 6f; for (i in 0 until 7) things += Thing(Kind.STAR, laid + i * 2.3f, sin(a + i * 0.5f) * LANE, 0.25f); laid += 17f }
            what < 7 -> {
                val free = random.nextInt(3)
                val two = gone > 0.3f && random.nextFloat() < 0.35f + gone * 0.4f
                val shut = lanes.indices.filter { it != free }.shuffled(random).take(if (two) 2 else 1)
                for (i in shut) things += Thing(Kind.CLOUD, laid + 3f, lanes[i], 0f)
                for (i in 0 until 4) things += Thing(Kind.STAR, laid + i * 2f, lanes[free], 0.25f)
                laid += 12f - 2f * gone
            }
            what == 7 || what == 8 -> {
                val n = ++flights; val lane = lanes[random.nextInt(3)]
                things += Thing(Kind.RAMP, laid, lane, 0f, n)
                for (i in 1..6) { val sec = i / 7f * 2 * JUMP / GRAVITY; things += Thing(Kind.STAR, laid + 16f * sec, lane, JUMP * sec - GRAVITY * sec * sec / 2, n) }
                laid += 26f
            }
            else -> { things += Thing(Kind.RING, laid, lanes[random.nextInt(3)], 0f); laid += 11f }
        }
        last = what
        laid += 3f
    }

    companion object {
        const val SECONDS = 50f
        const val FINALE = 4.2f
        const val EDGE = 0.86f
        const val LANE = 0.6f
        const val JUMP = 7f
        const val GRAVITY = 12.5f

        /** Where the middle of the road runs, and how high. */
        fun bend(s: Float) = 9f * sin(s * 0.021f) + 5f * sin(s * 0.047f + 1f)
        fun hill(s: Float) = 2.6f * sin(s * 0.034f) + 1.4f * sin(s * 0.081f + 2f)
    }
}

@Composable
fun SledScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: SledGame = remember { SledGame() }, running: Boolean = true) = GameShell(
    m, pet, Game.SLED, insets, running,
    how = tr("누른 채 좌우로 움직여 썰매를 몰아요.\n별을 줍고, 황금 고리를 지나면 쌩 빨라져요.\n먹구름에 부딪혀도 잠깐 느려질 뿐이에요."),
    score = { game.score }, over = { game.over },
    status = {
        when {
            game.finish >= 0f -> tr("달까지 날아간다!")
            game.boost > 0f -> tr("쌩! 먹구름도 날려 버려요")
            game.combo > 10 -> tr("별 {0}개 연속! 점수 두 배", game.combo)
            else -> tr("달까지 {0}초", kotlin.math.ceil(game.left).toInt())
        }
    },
    gauge = { game.gone }, step = game::step, aim = { game.target = (it - 0.5f) * 2.5f },
) { time -> drawSled(pet, game, time) }

private class Air(val high: Color, val mid: Color, val low: Color, val sea: Color, val deep: Color)
private val AIRS = listOf(
    Air(Color(0xFF8FC9FF), Color(0xFFCDE8FF), Color(0xFFFFF0E0), Color(0xFFFFFFFF), Color(0xFFBFE0FA)),
    Air(Color(0xFF6D6BC4), Color(0xFFF59AAE), Color(0xFFFFD9A0), Color(0xFFFFC7C2), Color(0xFFB57FC0)),
    Air(Color(0xFF0E1F4D), Color(0xFF1F4F7D), Color(0xFF58A6A6), Color(0xFF5C86B8), Color(0xFF1B2F66)),
    Air(Color(0xFF0B0A2A), Color(0xFF2B1B5E), Color(0xFF7A3F98), Color(0xFF55358F), Color(0xFF140F3D)),
)
private val LANES = listOf(Color(0xFFFF8C9E), Color(0xFFFFB472), Color(0xFFFFE07A), Color(0xFFA4E59A), Color(0xFF86D3F7), Color(0xFF9FA8F5), Color(0xFFD3A4F2))
private val GOLD = Color(0xFFFFD35C)

private const val FOCUS = 0.9f
private const val EYE = 1.6f
private const val AHEAD = 2.2f

/** The camera: follows the sled, and looks where the road is going. Screen places are in screen widths. */
private class View(val g: SledGame, val tall: Float) {
    /** A screen that is nearly square sees everything a little smaller, or the sled would slide out at the bottom. */
    val fit = min(1f, tall / 1.7f)
    val s0 = g.at - AHEAD
    private val bend0 = SledGame.bend(s0); private val turn = (SledGame.bend(s0 + 1f) - SledGame.bend(s0 - 1f)) / 2
    private val hill0 = SledGame.hill(s0); val pitch = (SledGame.hill(s0 + 4f) - SledGame.hill(s0 - 1f)) / 5
    val heading = turn
    private val rise = g.y * 0.45f
    val horizon = tall * 0.42f + pitch * 0.12f + min(0.12f, g.y * 0.04f)
    private val side = g.x * 0.55f

    fun k(z: Float) = FOCUS * fit / z
    fun x(s: Float, across: Float): Float { val z = s - s0; return 0.5f + (SledGame.bend(s) - bend0 - turn * z + across - side) * k(z) }
    fun y(s: Float, up: Float): Float { val z = s - s0; return horizon + (EYE + rise - (SledGame.hill(s) - hill0 - pitch * z) - up) * k(z) }
}

private fun DrawScope.drawSled(pet: PetState, g: SledGame, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    val v = View(g, h / w); val horizon = v.horizon * w
    val zone = (g.gone * 3.25f).coerceIn(0f, 2.999f); val i = zone.toInt()
    // Each sky stays for a while and then melts into the next.
    val f = ((zone - i - 0.55f) / 0.45f).coerceIn(0f, 1f); val a = AIRS[i]; val b = AIRS[i + 1]
    fun mix(c: (Air) -> Color) = lerp(c(a), c(b), f)
    val night = (if (i == 0) 0f else if (i == 1) 0.25f + 0.75f * f else 1f); val aurora = if (i == 1) f else if (i == 2) 1f - f * 0.6f else 0f; val space = if (i == 2) f else 0f
    val end = if (g.finish >= 0f) (g.finish / SledGame.FINALE).coerceIn(0f, 1f) else 0f

    drawRect(Brush.verticalGradient(0f to mix { it.high }, 0.6f to mix { it.mid }, 1f to mix { it.low }, startY = 0f, endY = horizon))
    val slide = -v.heading * 0.55f * w
    if (night > 0f) for (n in 0 until 60) { val x = ((n * 0.3819f + slide / w * 0.5f).mod(1f)) * w; drawCircle(Color.White.copy(alpha = night * (0.45f + 0.35f * sin(time * 2f + n * 1.7f))), (0.8f + n % 4 * 0.5f) * u, Offset(x, (n * 0.2361f % 1f) * horizon)) }
    if (aurora > 0f) for (r in 0 until 3) {
        val p = Path(); val c = listOf(Color(0xFF6CF5C2), Color(0xFF7FD8FF), Color(0xFFC59BFF))[r]; val base = horizon * (0.52f + r * 0.11f)
        fun wave(x: Float) = base + (sin(x * 5f + time * 0.5f + r * 2f) * 24f + sin(x * 11f - time * 0.8f + r) * 9f) * u
        for (n in 0..28) { val x = n / 28f; if (n == 0) p.moveTo(0f, wave(x)) else p.lineTo(x * w, wave(x)) }
        for (n in 28 downTo 0) { val x = n / 28f; p.lineTo(x * w, wave(x) - (95f + 28f * sin(x * 8f + time + r)) * u) }
        p.close()
        drawPath(p, Brush.verticalGradient(listOf(c.copy(alpha = 0f), c.copy(alpha = 0.16f * aurora), c.copy(alpha = 0.42f * aurora)), base - 125f * u, base + 30f * u), blendMode = BlendMode.Plus)
    }
    if (space > 0f) {
        for ((x, y, r) in listOf(Triple(0.22f, 0.36f, 150f), Triple(0.8f, 0.55f, 170f), Triple(0.55f, 0.2f, 120f))) { val o = Offset(x * w + slide * 0.3f, y * horizon); val c = if (r > 160f) Color(0xFFFF7FC3) else Color(0xFF6FA8FF); drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.34f * space), c.copy(alpha = 0f)), o, r * u), r * u, o, blendMode = BlendMode.Plus) }
        planet(Offset(w * 0.17f + slide * 0.5f, horizon * 0.56f), 30f * u, Color(0xFFFFB98A), Color(0xFFE57F8F), space)
    }
    // The sun, which sets, and the moon, where the road ends.
    if (i < 2 && night < 1f) { val o = Offset(w * 0.3f + slide * 0.5f, horizon - (150f - zone * 92f) * u); drawCircle(Brush.radialGradient(listOf(Color(0xAAFFF3C4), Color(0x00FFF3C4)), o, 100f * u), 100f * u, o); drawCircle(Color(0xFFFFF0B8).copy(alpha = 1f - night), 31f * u, o) }
    if (night > 0.2f) {
        val r = (20f + 30f * g.gone.pow(3) + 128f * end * end) * u
        moon(Offset(w * (0.72f - 0.22f * end) + slide * 0.4f * (1f - end), horizon * (0.44f + 0.20f * end)), r, ((night - 0.2f) / 0.5f).coerceIn(0f, 1f), time)
    }

    // A sea of clouds underneath.
    drawRect(Brush.verticalGradient(listOf(mix { it.sea }, mix { it.deep }), horizon, h), Offset(0f, horizon))
    for (row in 0 until 4) {
        val y = horizon + (2f + row * row * 17f) * u; val r = (15f + row * 15f) * u; val gap = r * 1.45f; val n = (w / gap).toInt() + 3
        val off = (slide * (0.6f + row * 0.5f) + time * (3f + row * 4f) * u).mod(gap)
        val c = lerp(mix { it.sea }, mix { it.deep }, row * 0.2f); val top = lerp(c, Color.White, 0.35f - night * 0.2f)
        for (k in -1 until n) { val o = Offset(k * gap + off, y + (k * 7 % 3) * 3f * u); drawCircle(top, r, o); drawCircle(c, r, o + Offset(0f, 6f * u)) }
        drawRect(c, Offset(0f, y + 4f * u), Size(w, h))
    }

    // The road, from near to far. What a crest hides is folded away onto the crest.
    val steps = 54; val ss = FloatArray(steps) { v.s0 + 0.75f * 1.088f.pow(it) }; val ys = FloatArray(steps); val seen = FloatArray(steps)
    var low = Float.MAX_VALUE
    for (n in 0 until steps) { val y = v.y(ss[n], 0f) * w; ys[n] = y; seen[n] = low; low = min(low, y) }
    fun hidden(s: Float, y: Float): Boolean { val n = ss.indexOfFirst { it >= s }; return n > 0 && y > seen[n] + 3f * u }
    val cut = if (g.finish >= 0f) max(0.02f, 1f - end * 1.5f) else 1f
    val far = (steps * cut).toInt().coerceAtLeast(2)
    fun strip(from: Float, to: Float) = Path().apply {
        for (n in 0 until far) { val x = v.x(ss[n], from) * w; val y = min(ys[n], seen[n]); if (n == 0) moveTo(x, y) else lineTo(x, y) }
        for (n in far - 1 downTo 0) lineTo(v.x(ss[n], to) * w, min(ys[n], seen[n]))
        close()
    }
    if (cut > 0.05f) {
        val road = 1f - (end * 2f).coerceIn(0f, 1f)
        drawPath(strip(-1.16f, 1.16f), Color.White.copy(alpha = (0.35f + 0.25f * night) * road))
        for (n in 0 until 7) drawPath(strip(-1f + n * 2f / 7, -1f + (n + 1) * 2f / 7), LANES[n].copy(alpha = road))
        // Bands of light that rush past show the speed.
        var s = (kotlin.math.floor(v.s0 / 5f) + 1) * 5f
        while (s < v.s0 + 55f) {
            val y0 = v.y(max(s, v.s0 + 0.75f), 0f) * w; val y1 = v.y(s + 1.7f, 0f) * w
            if (s > v.s0 + 0.2f && !hidden(s, y0) && y1 < y0) { val p = max(s, v.s0 + 0.75f); drawPath(Path().apply { moveTo(v.x(p, -1f) * w, y0); lineTo(v.x(p, 1f) * w, y0); lineTo(v.x(s + 1.7f, 1f) * w, y1); lineTo(v.x(s + 1.7f, -1f) * w, y1); close() }, Color.White.copy(alpha = 0.22f * road)) }
            s += 5f
        }
    }

    // Everything that stands along the road, far things first.
    class Piece(val s: Float, val draw: () -> Unit)
    val pieces = ArrayList<Piece>()
    if (g.finish < 0f || end < 0.5f) {
        val first = kotlin.math.floor(v.s0 / 4f).toInt() + 1
        if (g.finish < 0f) for (n in first until first + 16) for (side in listOf(-1f, 1f)) {
            val s = n * 4f; val z = s - v.s0; if (z < 0.9f) continue
            pieces += Piece(s) { val o = Offset(v.x(s, side * 1.08f) * w, v.y(s, 0.10f) * w); if (!hidden(s, o.y)) { val r = 0.085f * v.k(z) * w; val c = LANES[(n * 2 + if (side > 0) 1 else 0).mod(7)]; if (night > 0f) drawCircle(c.copy(alpha = 0.35f * night), r * 2.4f, o); drawCircle(Color.White, r, o); drawCircle(c, r * 0.7f, o) } }
        }
        val deco = kotlin.math.floor(v.s0 / 7f).toInt() + 1
        for (n in deco until deco + 9) {
            val s = n * 7f; val z = s - v.s0; if (z < 1.3f) continue
            val side = if (n.mod(2) == 0) -1f else 1f; val across = side * (2.1f + (n * 7).mod(5) * 0.45f)
            pieces += Piece(s) { val o = Offset(v.x(s, across) * w, v.y(s, 0f) * w); if (!hidden(s, o.y)) scenery(n, o, v.k(z) * w, ((62f - z) / 10f).coerceIn(0f, 1f), zone, time) }
        }
    }
    for (t in g.things) { val z = t.at - v.s0; if (z > 0.95f && z < 62f) pieces += Piece(t.at) { thing(t, v, w, u, time, ((62f - z) / 8f).coerceIn(0f, 1f)) { s, y -> hidden(s, y) } } }
    pieces += Piece(g.at) { rider(pet, g, v, time, end) }
    pieces.sortByDescending { it.s }
    pieces.forEach { it.draw() }

    // Stardust streaming past.
    val rush = if (g.boost > 0f) 1f else if (g.finish >= 0f) 0.8f else 0.28f
    val dust = ArrayList<Offset>(); val mid = Offset(w / 2 + slide * 0.2f, horizon)
    for (n in 0 until (if (rush > 0.5f) 56 else 26)) {
        val a = n * 2.39996f; val z = 1f - ((n * 0.618f + g.at * 0.035f) % 1f); val r0 = (0.10f + n % 5 * 0.05f) * w
        val near = r0 / (z + 0.06f); val back = r0 / (z + 0.06f + 0.05f + 0.10f * rush)
        if (near > w * 1.6f || near < w * 0.3f) continue
        val d = Offset(cos(a), sin(a)); dust += mid + d * back; dust += mid + d * near
    }
    drawPoints(dust, PointMode.Lines, Color.White.copy(alpha = 0.18f + 0.38f * rush), 2f * u, StrokeCap.Round)
}

private fun DrawScope.moon(o: Offset, r: Float, alpha: Float, time: Float) {
    drawCircle(Brush.radialGradient(0f to Color(0xFFFFF2BE).copy(alpha = 0.5f * alpha), 0.5f to Color(0xFFFFF2BE).copy(alpha = 0.22f * alpha), 1f to Color(0x00FFF2BE), center = o, radius = r * 2.3f), r * 2.3f, o)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFBE2), Color(0xFFFFE9A6)), o - Offset(r * 0.3f, r * 0.3f), r * 1.5f), r, o, alpha = alpha)
    for ((x, y, k) in listOf(Triple(-0.5f, -0.42f, 0.16f), Triple(0.48f, -0.52f, 0.11f), Triple(0.58f, 0.34f, 0.17f), Triple(-0.44f, 0.55f, 0.10f))) drawCircle(Color(0xFFF3D27E).copy(alpha = 0.55f * alpha), r * k, o + Offset(x * r, y * r))
    // It is asleep, and smiles.
    val pen = Stroke(r * 0.055f, cap = StrokeCap.Round); val ink = Color(0xFFB98443).copy(alpha = alpha)
    for (s in listOf(-1f, 1f)) { drawArc(ink, 15f, 150f, false, o + Offset(s * r * 0.3f - r * 0.12f, -r * 0.14f), Size(r * 0.24f, r * 0.17f), style = pen); drawCircle(Color(0xFFFFA9A0).copy(alpha = 0.55f * alpha), r * 0.1f, o + Offset(s * r * 0.5f, r * 0.14f)) }
    drawArc(ink, 20f, 140f, false, o + Offset(-r * 0.12f, r * (0.06f + 0.01f * sin(time * 2f))), Size(r * 0.24f, r * 0.18f), style = pen)
}

private fun DrawScope.planet(o: Offset, r: Float, a: Color, b: Color, alpha: Float) {
    val ring = Stroke(r * 0.16f)
    rotate(-18f, o) {
        drawArc(Color(0xFFFFE9C4).copy(alpha = alpha * 0.9f), 180f, 180f, false, o - Offset(r * 1.75f, r * 0.42f), Size(r * 3.5f, r * 0.84f), style = ring)
        drawCircle(Brush.linearGradient(listOf(a, b), o - Offset(r, r), o + Offset(r, r)), r, o, alpha = alpha)
        drawArc(Color(0xFFFFE9C4).copy(alpha = alpha * 0.9f), 0f, 180f, false, o - Offset(r * 1.75f, r * 0.42f), Size(r * 3.5f, r * 0.84f), style = ring)
    }
}

/** Something beside the road. [k] is how many pixels one unit of the road is there. */
private fun DrawScope.scenery(n: Int, o: Offset, k: Float, alpha: Float, zone: Float, time: Float) {
    val sway = sin(time * 1.5f + n * 1.3f)
    when {
        zone < 0.9f && n.mod(3) != 0 -> {
            // A cotton candy tree on a small cloud.
            val c = listOf(Color(0xFFFFC2D4), Color(0xFFCBE8FF), Color(0xFFD9F2C4))[n.mod(3)]
            for (d in -1..1) drawCircle(Color.White.copy(alpha = alpha), k * (0.32f - 0.08f * d * d), o + Offset(d * k * 0.34f, 0f))
            drawLine(Color(0xFFD9A77F).copy(alpha = alpha), o - Offset(0f, k * 0.15f), o - Offset(0f, k * 0.9f), k * 0.12f, StrokeCap.Round)
            val t = o - Offset(-sway * k * 0.04f, k * 1.35f)
            for ((x, y, r) in listOf(Triple(-0.34f, 0.14f, 0.36f), Triple(0.34f, 0.14f, 0.36f), Triple(0f, -0.2f, 0.46f), Triple(0f, 0.2f, 0.36f))) drawCircle(c.copy(alpha = alpha), k * r, t + Offset(x * k, y * k))
            drawCircle(Color.White.copy(alpha = 0.5f * alpha), k * 0.16f, t + Offset(-0.16f * k, -0.34f * k))
        }
        zone < 1.75f -> {
            // A hot-air balloon drifting by.
            val t = o - Offset(0f, k * (1.9f + 0.12f * sway)); val c = LANES[(n * 3).mod(7)]
            drawLine(Color(0xFF8C6A5A).copy(alpha = alpha), t + Offset(-0.3f * k, 0.45f * k), t + Offset(-0.13f * k, 1.0f * k), k * 0.03f); drawLine(Color(0xFF8C6A5A).copy(alpha = alpha), t + Offset(0.3f * k, 0.45f * k), t + Offset(0.13f * k, 1.0f * k), k * 0.03f)
            drawPath(Path().apply { moveTo(t.x, t.y - 0.72f * k); cubicTo(t.x + 0.9f * k, t.y - 0.72f * k, t.x + 0.72f * k, t.y + 0.3f * k, t.x + 0.16f * k, t.y + 0.68f * k); lineTo(t.x - 0.16f * k, t.y + 0.68f * k); cubicTo(t.x - 0.72f * k, t.y + 0.3f * k, t.x - 0.9f * k, t.y - 0.72f * k, t.x, t.y - 0.72f * k); close() }, c.copy(alpha = alpha))
            drawOval(Color.White.copy(alpha = 0.65f * alpha), t - Offset(0.2f * k, 0.72f * k), Size(0.4f * k, 1.38f * k))
            drawRoundRect(Color(0xFFC98F5E).copy(alpha = alpha), t + Offset(-0.17f * k, 0.98f * k), Size(0.34f * k, 0.26f * k), CornerRadius(0.07f * k))
        }
        zone < 2.5f -> {
            // Crystals that glow in the aurora.
            val c = listOf(Color(0xFF8CF5D8), Color(0xFF9AD0FF), Color(0xFFD3B0FF))[n.mod(3)]
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.5f * alpha), c.copy(alpha = 0f)), o - Offset(0f, k * 0.6f), k * 1.3f), k * 1.3f, o - Offset(0f, k * 0.6f), blendMode = BlendMode.Plus)
            for ((x, tall, lean) in listOf(Triple(-0.34f, 0.9f, -16f), Triple(0.32f, 1.05f, 14f), Triple(0f, 1.6f, 0f))) rotate(lean, o) {
                val q = o + Offset(x * k, 0f); val r = 0.2f * k; val t = tall * k
                drawPath(Path().apply { moveTo(q.x - r, q.y); lineTo(q.x - r, q.y - t * 0.74f); lineTo(q.x, q.y - t); lineTo(q.x + r, q.y - t * 0.74f); lineTo(q.x + r, q.y); close() }, c.copy(alpha = 0.92f * alpha))
                drawPath(Path().apply { moveTo(q.x - r, q.y); lineTo(q.x - r, q.y - t * 0.74f); lineTo(q.x, q.y - t); lineTo(q.x - r * 0.1f, q.y); close() }, Color.White.copy(alpha = 0.5f * alpha))
            }
        }
        else -> planet(o - Offset(0f, k * (1.5f + 0.15f * sway)), k * (0.42f + n.mod(3) * 0.14f), LANES[(n * 2).mod(7)], lerp(LANES[(n * 2 + 3).mod(7)], Color(0xFF3B2A78), 0.3f), alpha)
    }
}

private fun DrawScope.thing(t: SledGame.Thing, v: View, w: Float, u: Float, time: Float, alpha: Float, hidden: (Float, Float) -> Boolean) {
    val z = t.at - v.s0; val k = v.k(z) * w
    val ground = Offset(v.x(t.at, t.x) * w, v.y(t.at, 0f) * w)
    if (t.y < 0.5f && hidden(t.at, ground.y)) return
    val age = t.age
    when (t.kind) {
        SledGame.Kind.STAR -> {
            val o = Offset(ground.x, v.y(t.at, t.y + 0.16f) * w)
            if (age >= 0f) { val f = 1f - age / 0.6f; for (i in 0 until 6) { val a = i * 1.0472f; val r = min(0.12f + age, 0.5f) * k * 0.8f; drawStar(o + Offset(cos(a) * r, sin(a) * r), 0.075f * k * f, Color(0xFFFFF3C0)) }; return }
            if (t.y < 0.5f) drawOval(Color(0x33402050), ground - Offset(0.13f * k, 0.03f * k), Size(0.26f * k, 0.06f * k))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0A8).copy(alpha = 0.55f * alpha), Color(0x00FFF0A8)), o, 0.34f * k), 0.34f * k, o)
            // It spins, so it gets narrow and wide again.
            withTransform({ scale(0.45f + 0.55f * abs(cos(time * 3.2f + t.at * 0.3f)), 1f, o) }) { five(o, 0.205f * k, Color(0xFFD08A22).copy(alpha = alpha)); five(o, 0.165f * k, Color(0xFFFFDD66).copy(alpha = alpha)) }
        }
        SledGame.Kind.CLOUD -> {
            val f = if (age >= 0f) 1f - age / 0.6f else 1f; val big = if (age >= 0f) 1f + age * 1.5f else 1f + 0.03f * sin(time * 4f + t.at)
            val o = ground - Offset(0f, 0.24f * k)
            drawOval(Color(0x40302050).copy(alpha = 0.25f * f), ground - Offset(0.3f * k, 0.05f * k), Size(0.6f * k, 0.1f * k))
            for (pass in 0..1) for ((x, y, r) in listOf(Triple(-0.20f, 0.04f, 0.17f), Triple(0.20f, 0.04f, 0.17f), Triple(0f, -0.08f, 0.24f), Triple(0f, 0.08f, 0.17f))) drawCircle((if (pass == 0) Color(0xFF59607F) else Color(0xFF8E97B8)).copy(alpha = alpha * f), (r * big + if (pass == 0) 0.022f else 0f) * k, o + Offset(x * k * big, y * k * big))
            if (age < 0f) {
                for (s in listOf(-1f, 1f)) { drawCircle(Color(0xFF363C58).copy(alpha = alpha), 0.028f * k, o + Offset(s * 0.09f * k, 0.01f * k)); drawLine(Color(0xFF363C58).copy(alpha = alpha), o + Offset(s * 0.05f * k, -0.045f * k), o + Offset(s * 0.13f * k, -0.075f * k), 0.022f * k, StrokeCap.Round) }
                drawArc(Color(0xFF363C58).copy(alpha = alpha), 200f, 140f, false, o + Offset(-0.05f * k, 0.06f * k), Size(0.1f * k, 0.07f * k), style = Stroke(0.022f * k, cap = StrokeCap.Round))
            }
        }
        SledGame.Kind.RING -> {
            val f = if (age >= 0f) 1f - age / 0.6f else alpha; val r = (0.42f + if (age >= 0f) age * 0.9f else 0.015f * sin(time * 6f)) * k; val o = ground - Offset(0f, 0.44f * k)
            drawCircle(Brush.radialGradient(0.55f to Color(0x00FFE48A), 0.82f to Color(0xFFFFE48A).copy(alpha = 0.55f * f), 1f to Color(0x00FFE48A), center = o, radius = r * 1.35f), r * 1.35f, o)
            drawCircle(Color(0xFFD98F1F).copy(alpha = f), r, o, style = Stroke(0.105f * k)); drawCircle(GOLD.copy(alpha = f), r, o, style = Stroke(0.075f * k)); drawCircle(Color(0xFFFFF6CF).copy(alpha = f), r * 1.01f, o, style = Stroke(0.02f * k))
            for (i in 0 until 5) { val a = time * 2f + i * 1.2566f; drawStar(o + Offset(cos(a) * r, sin(a) * r), 0.09f * k, Color.White.copy(alpha = f)) }
        }
        SledGame.Kind.RAMP -> {
            val s = t.at; val back = max(s - 1.3f, v.s0 + 0.8f)
            fun p(x: Float, d: Float, up: Float) = Offset(v.x(d, t.x + x) * w, v.y(d, up) * w)
            val a = p(-0.34f, back, 0f); val b = p(0.34f, back, 0f); val c = p(0.34f, s, 0.42f); val d = p(-0.34f, s, 0.42f)
            val face = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }
            drawPath(face, Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFA9CF)), min(c.y, d.y), max(a.y, b.y) + 1f), alpha = alpha); drawPath(face, Color(0xFFE0679C).copy(alpha = alpha), style = Stroke(max(1f, 0.03f * k), join = StrokeJoin.Round))
            val lit = (time * 3f) % 1f
            for (i in 0 until 3) { val q = (i + lit) / 3f; val l = a + (d - a) * q; val r = b + (c - b) * q; val n = min(1f, q + 0.22f); val m = (a + (d - a) * n + (b + (c - b) * n)) / 2f; drawPath(Path().apply { moveTo(l.x + (r.x - l.x) * 0.2f, l.y); lineTo(m.x, m.y); lineTo(l.x + (r.x - l.x) * 0.8f, r.y) }, Color(0xFFFF6FA6).copy(alpha = alpha * (1f - abs(q - 0.5f))), style = Stroke(max(1f, 0.05f * k), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        }
    }
}

private fun DrawScope.five(o: Offset, r: Float, c: Color) {
    val p = Path()
    for (i in 0 until 10) { val a = i * 0.628319f - 1.570796f; val q = if (i % 2 == 0) r else r * 0.52f; val x = o.x + cos(a) * q; val y = o.y + sin(a) * q; if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
    p.close(); drawPath(p, c); drawPath(p, c, style = Stroke(r * 0.22f, join = StrokeJoin.Round))
}

/** The pet on its sled, seen from behind. It turns around when it is proud of itself. */
private fun DrawScope.rider(pet: PetState, g: SledGame, v: View, time: Float, end: Float) {
    val w = size.width; val u = w / 400f * v.fit
    val road = Offset(v.x(g.at, g.x) * w, v.y(g.at, 0f) * w)
    val k = 1f - 0.45f * end
    val foot = if (g.finish < 0f) Offset(road.x, v.y(g.at, g.y) * w) else Offset(w / 2 + sin(g.finish * 2f) * 16f * u * (1f - end), (v.tall * (0.72f - 0.33f * end)) * w)
    val hurt = g.bump < 0.7f
    val lean = (g.steer * 7f).coerceIn(-16f, 16f) + if (hurt) sin(time * 40f) * 7f else 0f
    val bob = if (g.airborne || g.finish >= 0f) 0f else abs(sin(time * 17f)) * 1.6f * u
    if (g.finish < 0f) drawOval(Color(0xFF402050).copy(alpha = 0.24f / (1f + g.y)), road - Offset(50f * u, 3f * u), Size(100f * u, 13f * u))
    // Ribbons of light behind the runners.
    val fast = g.boost > 0f || g.finish >= 0f || g.combo > 10
    if (fast) for (i in 0 until 7) { val x = foot.x + (i - 3) * 9f * u; val tail = Offset(x + (i - 3) * 9f * u - g.steer * 12f * u, foot.y + (88f + 10f * sin(time * 14f + i)) * u); drawLine(Brush.verticalGradient(listOf(LANES[i].copy(alpha = 0.95f), LANES[i].copy(alpha = 0f)), foot.y, tail.y), Offset(x, foot.y), tail, 10f * u * k, StrokeCap.Round) }
    else if (!g.airborne) for (i in 0 until 8) { val a = (time * 3.4f + i * 0.125f) % 1f; val s = if (i % 2 == 0) -1f else 1f; drawCircle(Color.White.copy(alpha = 0.8f * (1f - a)), (3f + a * 5f) * u, foot + Offset(s * (34f + a * 26f) * u - g.steer * a * 20f * u, (4f + a * 24f - sin(a * PI.toFloat()) * 20f) * u)) }
    val o = foot - Offset(0f, bob)
    val proud = g.cheer < 0.9f || g.finish > 0.5f
    rotate(lean, o) {
        // The sled: a crescent moon with two runners.
        for (s in listOf(-1f, 1f)) drawLine(Color(0xFFC98A3A), o + Offset(s * 27f * u * k, -6f * u * k), o + Offset(s * 30f * u * k, 2f * u * k), 6f * u * k, StrokeCap.Round)
        withTransform({ translate(o.x, o.y); scale(u * k, u * k, Offset.Zero) }) {
            val p = Path().apply { moveTo(-50f, -30f); quadraticTo(-46f, -6f, 0f, -4f); quadraticTo(46f, -6f, 50f, -30f); quadraticTo(36f, -17f, 0f, -17f); quadraticTo(-36f, -17f, -50f, -30f); close() }
            drawPath(p, GOLD); drawPath(p, Color(0xFFC98A3A), style = Stroke(3.2f, join = StrokeJoin.Round))
        }
        drawPet(pet, PetPose(
            turned = !proud && !hurt, eyes = if (hurt) Eyes.DIZZY else Eyes.HAPPY, blink = time * 0.6f % 1f, mouth = if (hurt) Mouth.SMALL_O else Mouth.OPEN,
            armL = if (g.airborne || g.boost > 0f || proud) 1f else 0.5f, armR = if (g.airborne || g.boost > 0f || proud) 1f else 0.5f,
            squash = if (g.airborne) -0.06f else 0.05f + 0.02f * sin(time * 17f), tilt = lean * 0.35f, earSwing = (-g.steer * 0.5f).coerceIn(-1f, 1f) + 0.3f * sin(time * 15f), tailSwing = sin(time * (if (fast) 16f else 7f)), blush = 0.9f,
        ), o - Offset(0f, 9f * u * k), 0.62f * u * k, shadow = false)
        // The front rim of the sled, over the pet's feet.
        withTransform({ translate(o.x, o.y); scale(u * k, u * k, Offset.Zero) }) { val p = Path().apply { moveTo(-43f, -15f); quadraticTo(0f, 3f, 43f, -15f); quadraticTo(30f, -1f, 0f, 0f); quadraticTo(-30f, -1f, -43f, -15f); close() }; drawPath(p, Color(0xFFFFE08A)); drawPath(p, Color(0xFFC98A3A), style = Stroke(2.6f, join = StrokeJoin.Round)) }
    }
    if (g.cheer < 0.8f) for (i in 0 until 10) { val a = i * 0.628f; val r = (44f + g.cheer * 150f) * u; drawStar(o + Offset(cos(a) * r, -45f * u + sin(a) * r), 11f * u * (1f - g.cheer / 0.8f), Color(0xFFFFF0A0)) }
}
