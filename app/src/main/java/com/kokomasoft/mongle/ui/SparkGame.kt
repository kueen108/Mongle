package com.kokomasoft.mongle.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.lerp
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Pt
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Rules of drawing fireworks. Embers float up over a lake, and a finger strings together those of one color. Lifting it sets them off one
 * after another. When the embers run out the player draws anything at all, and the sky blooms in that shape.
 * Places are fractions of the screen; lengths are in screen widths.
 */
class SparkGame(private val random: Random = Random.Default, private val species: Species = Species.CAT) {
    enum class Phase { PLAY, DRAW, RISE, BLOOM, DONE }
    enum class Shape { ROUND, RING, HEART, STAR, FLOWER, FACE, WILLOW, DRAWN }

    /** [hue] of [ANY] goes with every color. */
    class Ember(val hue: Int, private val from: Float, private val drift: Float, private val rise: Float) {
        var age = 0f
        var linked = false
        var lit = false
        val x get() = from + drift * age
        val y: Float get() { val t = min(1f, age / CLIMB); return WATER - rise * (1f - (1f - t) * (1f - t)) + max(0f, age - CLIMB) * 0.012f }
        val fade get() = ((LIFE - age) / 0.7f).coerceIn(0f, 1f)
    }

    /** One firework. [to] is where each spark goes, in screen widths from the middle. */
    class Burst(val x: Float, val y: Float, val hue: Int, val shape: Shape, val size: Float, val to: List<Pt>, val seed: Int, val life: Float) { var age = 0f }

    private class Fuse(val ember: Ember, var wait: Float, val place: Int, val last: Int)

    var phase = Phase.PLAY; private set
    /** Seconds since this phase began. */
    var since = 0f; private set
    val embers = ArrayList<Ember>()
    val chain = ArrayList<Ember>()
    val bursts = ArrayList<Burst>()
    /** Where the finger is, while it is down. */
    var finger: Pt? = null; private set
    var left = SECONDS; private set
    var score = 0; private set
    /** How many went off in the last string, and how long ago it was. */
    var strung = 0; private set
    var bravo = 9f; private set
    /** The player's own drawing. Points are in screen widths, both ways. */
    val lines = ArrayList<MutableList<Pt>>()
    val over get() = phase == Phase.DONE
    val hue get() = chain.firstOrNull { it.hue != ANY }?.hue ?: chain.firstOrNull()?.hue
    private val fuses = ArrayList<Fuse>()
    private var next = 0.2f
    private var wave = 0
    private var idle = 0f
    private var volley = 0
    private var picture: List<Pt> = emptyList()

    fun hand(h: Hand, x: Float, y: Float, tall: Float): Sfx? = when (phase) {
        Phase.PLAY -> link(h, x, y, tall)
        Phase.DRAW -> {
            idle = 0f
            when (h) {
                Hand.DOWN -> { lines += arrayListOf(Pt(x, y * tall)); finger = Pt(x, y) }
                // A finger that was already down when the page appeared starts a line here too.
                Hand.MOVE -> { val p = Pt(x, y * tall); if (finger == null || lines.isEmpty()) lines += arrayListOf(p) else lines.last().let { l -> if (hypot(l.last().x - p.x, l.last().y - p.y) > 0.008f) l += p }; finger = Pt(x, y) }
                Hand.UP -> finger = null
            }
            null
        }
        else -> { if (h == Hand.UP) finger = null; null }
    }

    private fun link(h: Hand, x: Float, y: Float, tall: Float): Sfx? {
        if (h == Hand.UP) return letGo()
        val a = finger ?: Pt(x, y)
        finger = Pt(x, y)
        var got = false
        // A quick finger skips over pixels, so the whole way it came counts.
        for (e in embers.sortedBy { hypot(it.x - a.x, (it.y - a.y) * tall) }) {
            if (e.linked || e.lit || e.age < 0.25f || e.fade < 0.15f || away(e.x, e.y * tall, a.x, a.y * tall, x, y * tall) > REACH) continue
            val now = hue
            if (now != null && now != ANY && e.hue != ANY && e.hue != now) continue
            e.linked = true; chain += e; got = true
        }
        return if (got) Sfx.POP else null
    }

    private fun letGo(): Sfx? {
        finger = null
        val n = chain.size
        if (n >= 2) { chain.forEachIndexed { i, e -> e.lit = true; fuses += Fuse(e, i * 0.12f, i, n) }; strung = n; bravo = 0f }
        chain.forEach { it.linked = false }
        chain.clear()
        return null
    }

    fun step(dt: Float): Sfx? {
        if (over) return null
        since += dt; bravo += dt
        bursts.forEach { it.age += dt }
        bursts.removeAll { it.age > it.life }
        return when (phase) {
            Phase.PLAY -> play(dt)
            Phase.DRAW -> {
                if (finger == null) idle += dt
                if (since > DRAWING || lines.isNotEmpty() && finger == null && idle > 1.3f) { finger = null; picture = spread(lines); enter(Phase.RISE); Sfx.LAUNCH } else null
            }
            Phase.RISE -> if (since > RISING) { enter(Phase.BLOOM); score += PRIZE; bloom() } else null
            Phase.BLOOM -> {
                if (volley < AFTER.size && since > AFTER[volley].first) { volley++; bloom() } else { if (since > 5.6f) enter(Phase.DONE); null }
            }
            Phase.DONE -> null
        }
    }

    private fun enter(p: Phase) { phase = p; since = 0f }

    private fun play(dt: Float): Sfx? {
        left = max(0f, left - dt)
        next -= dt
        if (next <= 0f && left > 1.5f) send()
        // Embers on the string wait for the finger.
        for (e in embers) if (!e.lit) e.age += if (e.linked && e.age > CLIMB) dt * 0.25f else dt
        embers.removeAll { e -> !e.lit && e.age > LIFE && !e.linked }
        var sound: Sfx? = null
        val due = fuses.filter { it.wait -= dt; it.wait <= 0f }
        for (f in due) { fuses -= f; blow(f); sound = Sfx.BOOM }
        if (left <= 0f && fuses.isEmpty() && bursts.none { it.age < 0.8f }) { if (chain.isNotEmpty()) letGo() else { embers.clear(); finger = null; enter(Phase.DRAW) } }
        return sound
    }

    private fun send() {
        wave++
        val hard = 1f - left / SECONDS
        next = 1.75f - 0.45f * hard
        val colors = if (hard < 0.35f) 3 else 4
        val lead = random.nextInt(colors)
        val n = 3 + (if (hard > 0.3f) 1 else 0) + random.nextInt(2)
        val slots = (0 until n).shuffled(random)
        for (i in 0 until n) {
            val h = if (i == 0 && wave % 4 == 0) ANY else if (i < 2 || random.nextFloat() < 0.4f) lead else random.nextInt(colors)
            embers += Ember(h, 0.12f + 0.76f * (slots[i] + 0.2f + 0.6f * random.nextFloat()) / n, (random.nextFloat() - 0.5f) * 0.03f, 0.22f + random.nextFloat() * 0.36f)
        }
    }

    private fun blow(f: Fuse) {
        val e = f.ember
        embers -= e
        score += f.place + 1
        val end = f.place == f.last - 1
        val shape = if (!end) (if (f.place % 3 == 2) Shape.RING else Shape.ROUND) else when { f.last >= 7 -> Shape.FACE; f.last == 6 -> Shape.FLOWER; f.last == 5 -> Shape.STAR; f.last == 4 -> Shape.HEART; else -> Shape.ROUND }
        val size = if (end && f.last >= 4) min(0.34f, 0.21f + f.last * 0.018f) else 0.15f + min(f.place, 6) * 0.014f
        burst(e.x, e.y, e.hue, shape, size)
        // Its sparks set off others of the same color close by. They count as part of the string.
        for (o in embers) if (!o.lit && !o.linked && o.age > 0.4f && (o.hue == e.hue || o.hue == ANY || e.hue == ANY) && hypot(o.x - e.x, (o.y - e.y) * 1.9f) < 0.2f) { o.lit = true; strung++; bravo = 0f; fuses += Fuse(o, 0.22f, f.place + 1, 0) }
    }

    private fun burst(x: Float, y: Float, hue: Int, shape: Shape, size: Float) {
        // Keep the whole picture on the screen.
        val at = if (shape == Shape.ROUND || shape == Shape.RING || shape == Shape.WILLOW) x else x.coerceIn(size * 0.95f, max(size * 0.95f, 1f - size * 0.95f))
        bursts += Burst(at, y, hue, shape, size, if (shape == Shape.DRAWN) picture else points(shape, species, random), random.nextInt(1000), when (shape) { Shape.WILLOW, Shape.DRAWN -> 3.0f; Shape.ROUND, Shape.RING -> 1.7f; else -> 2.3f })
    }

    /** The finale: the drawing, large, and then again with company. */
    private fun bloom(): Sfx {
        if (volley == 0) burst(0.5f, 0.36f, ANY, Shape.DRAWN, 0.43f)
        else for ((x, y, k) in AFTER[volley - 1].second) burst(x, y, if (k == Shape.DRAWN) ANY else random.nextInt(4), k, if (k == Shape.DRAWN) 0.24f else if (k == Shape.WILLOW) 0.30f else 0.2f)
        return Sfx.BOOM
    }

    companion object {
        const val SECONDS = 45f
        const val ANY = 9
        const val REACH = 0.085f
        const val LIFE = 5.2f
        const val CLIMB = 1.5f
        /** Where the lake begins. */
        const val WATER = 0.79f
        const val DRAWING = 12f
        const val RISING = 1.15f
        const val PRIZE = 20
        private val AFTER = listOf(
            1.1f to listOf(Triple(0.24f, 0.56f, Shape.ROUND), Triple(0.78f, 0.52f, Shape.ROUND)),
            1.7f to listOf(Triple(0.27f, 0.30f, Shape.DRAWN), Triple(0.73f, 0.40f, Shape.DRAWN)),
            2.5f to listOf(Triple(0.5f, 0.26f, Shape.WILLOW), Triple(0.2f, 0.42f, Shape.RING), Triple(0.8f, 0.44f, Shape.RING)),
        )

        private fun away(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
            val dx = bx - ax; val dy = by - ay; val l = dx * dx + dy * dy
            val t = if (l == 0f) 0f else (((x - ax) * dx + (y - ay) * dy) / l).coerceIn(0f, 1f)
            return hypot(x - ax - dx * t, y - ay - dy * t)
        }

        /** Spreads [COUNT] sparks evenly along the drawing, in a box from -1 to 1. An empty page, or a mere dot, becomes a heart. */
        fun spread(lines: List<List<Pt>>): List<Pt> {
            val all = lines.flatten()
            val w = if (all.isEmpty()) 0f else all.maxOf { it.x } - all.minOf { it.x }; val h = if (all.isEmpty()) 0f else all.maxOf { it.y } - all.minOf { it.y }
            val half = max(w, h) / 2
            if (half < 0.02f) return points(Shape.HEART, Species.CAT, Random(1), COUNT)
            val cx = all.minOf { it.x } + w / 2; val cy = all.minOf { it.y } + h / 2
            fun long(l: List<Pt>) = l.zipWithNext().sumOf { (a, b) -> hypot(b.x - a.x, b.y - a.y).toDouble() }.toFloat()
            val gap = max(lines.sumOf { long(it).toDouble() }.toFloat() / COUNT, 0.0005f)
            val out = ArrayList<Pt>()
            for (l in lines) {
                if (l.isEmpty()) continue
                out += l[0]
                var need = gap
                for ((a, b) in l.zipWithNext()) {
                    val d = hypot(b.x - a.x, b.y - a.y); var at = need
                    while (at <= d) { out += Pt(a.x + (b.x - a.x) * at / d, a.y + (b.y - a.y) * at / d); at += gap }
                    need = at - d
                }
            }
            return out.map { Pt((it.x - cx) / half, (it.y - cy) / half) }
        }

        private const val COUNT = 240

        internal fun points(s: Shape, species: Species, random: Random, count: Int = 0): List<Pt> {
            val turn = 2 * PI.toFloat()
            fun along(n: Int, f: (Float) -> Pt) = List(n) { f(it / n.toFloat()) }
            return when (s) {
                // Seen from below a ball of sparks is dense at the rim and even inside.
                Shape.ROUND -> List(74) { val z = random.nextFloat() * 2 - 1; val a = random.nextFloat() * turn; val r = sqrt(1 - z * z) * (0.86f + random.nextFloat() * 0.14f); Pt(cos(a) * r, sin(a) * r) }
                Shape.WILLOW -> List(90) { val a = random.nextFloat() * turn; val r = 0.35f + random.nextFloat() * 0.65f; Pt(cos(a) * r, sin(a) * r * 0.7f - 0.2f) }
                Shape.RING -> { val lean = 0.45f + random.nextFloat() * 0.4f; val c = cos(lean); along(44) { Pt(cos(it * turn), sin(it * turn) * c) } + List(26) { val a = random.nextFloat() * turn; val r = sqrt(random.nextFloat()) * 0.5f; Pt(cos(a) * r, sin(a) * r) } }
                Shape.HEART -> along(if (count > 0) count else 92) { val a = it * turn; val q = sin(a); Pt(q * q * q, -(13 * cos(a) - 5 * cos(2 * a) - 2 * cos(3 * a) - cos(4 * a)) / 16f - 0.08f) }
                Shape.STAR -> along(100) { val k = it * 10; val i = k.toInt(); val f = k - i; fun p(j: Int): Pt { val r = if (j % 2 == 0) 1f else 0.44f; val a = j * turn / 10 - turn / 4; return Pt(cos(a) * r, sin(a) * r) }; val a = p(i); val b = p(i + 1); Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f) }
                Shape.FLOWER -> along(120) { val a = it * turn; val r = 0.62f + 0.38f * cos(a * 5); Pt(cos(a - turn / 4) * r, sin(a - turn / 4) * r) } + along(16) { Pt(cos(it * turn) * 0.16f, sin(it * turn) * 0.16f) }
                Shape.FACE -> face(species)
                Shape.DRAWN -> emptyList()
            }
        }

        /** The pet itself, written in sparks. */
        private fun face(species: Species): List<Pt> {
            val out = ArrayList<Pt>()
            fun line(n: Int, vararg p: Pt) { val each = n / (p.size - 1); for ((a, b) in p.toList().zipWithNext()) for (i in 0 until each) { val f = i / each.toFloat(); out += Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f) } }
            fun arc(n: Int, x: Float, y: Float, rx: Float, ry: Float, from: Float, to: Float) { for (i in 0..n) { val a = (from + (to - from) * i / n) * PI.toFloat() / 180f; out += Pt(x + cos(a) * rx, y + sin(a) * ry) } }
            arc(64, 0f, 0.14f, 0.92f, 0.72f, 0f, 354f)
            for (k in listOf(-1f, 1f)) {
                when (species) {
                    Species.CAT -> line(20, Pt(k * 0.82f, -0.22f), Pt(k * 0.74f, -0.92f), Pt(k * 0.26f, -0.56f))
                    Species.BUNNY -> arc(22, k * 0.36f, -0.52f, 0.17f, 0.48f, 150f, 390f)
                    Species.BEAR -> arc(18, k * 0.66f, -0.50f, 0.26f, 0.26f, 130f + 40f * (1 - k), 330f + 40f * (1 - k))
                    Species.DINO -> line(10, Pt(k * 0.50f, -0.46f), Pt(k * 0.34f, -0.80f), Pt(k * 0.16f, -0.58f))
                }
                arc(8, k * 0.36f, 0.10f, 0.10f, 0.13f, 200f, 340f)
                arc(5, k * 0.11f, 0.30f, 0.11f, 0.09f, 0f, 180f)
                arc(4, k * 0.62f, 0.30f, 0.08f, 0.05f, 0f, 288f)
            }
            return out
        }
    }
}

@Composable
fun SparkScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: SparkGame = remember { SparkGame(species = pet.species) }, running: Boolean = true) {
    val band = remember { pet.buddies.filter { it.out }.take(2).map { Body.of(it.ink) } }
    GameShell(
        m, pet, Game.SPARK, insets, running,
        how = tr("같은 색 불씨를 손가락으로 이어 보세요.\n손을 떼면 줄줄이 터져요.\n마지막엔 직접 그린 불꽃이 하늘에 피어나요."),
        score = { game.score }, over = { game.over },
        status = {
            when (game.phase) {
                SparkGame.Phase.PLAY -> if (game.chain.size >= 2) tr("{0}개 이었어요", game.chain.size) else if (game.bravo < 1.8f && game.strung >= 3) tr("{0}개가 줄줄이!", game.strung) else tr("남은 시간 {0}초", kotlin.math.ceil(game.left).toInt())
                SparkGame.Phase.DRAW -> tr("하늘에 무엇이든 그려 보세요")
                SparkGame.Phase.RISE -> tr("내가 그린 불꽃, 올라간다!")
                else -> tr("우리가 그린 불꽃이야!")
            }
        },
        gauge = { if (game.phase == SparkGame.Phase.DRAW) 1f - game.since / SparkGame.DRAWING else if (game.phase == SparkGame.Phase.PLAY) game.left / SparkGame.SECONDS else 1f },
        step = game::step, aim = null, drag = game::hand,
    ) { time -> drawSparks(pet, game, band, time) }
}

private val HUES = listOf(Color(0xFFFF7FA8), Color(0xFFFFD166), Color(0xFF6FD8FF), Color(0xFF9CF08C))
private val RAINBOW = listOf(Color(0xFFFF8FA8), Color(0xFFFFB46B), Color(0xFFFFE27A), Color(0xFF9CF08C), Color(0xFF7FDCFF), Color(0xFFC7A6FF))
internal fun sparkColor(hue: Int, time: Float): Color = HUES.getOrNull(hue) ?: (time * 3f).let { lerp(RAINBOW[it.toInt().mod(6)], RAINBOW[(it.toInt() + 1).mod(6)], it - kotlin.math.floor(it)) }

/** A summer night by a lake, without anyone in it. */
private fun DrawScope.shore(time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f; val water = h * SparkGame.WATER
    drawRect(Brush.verticalGradient(0f to Color(0xFF0D1136), 0.5f to Color(0xFF262A66), 0.8f to Color(0xFF5B4A8C), 1f to Color(0xFFA06C97), startY = 0f, endY = water))
    for (i in 0 until 46) drawCircle(Color.White.copy(alpha = 0.32f + 0.28f * sin(time * 1.6f + i * 2f)), (0.8f + i % 3 * 0.5f) * u, Offset((i * 0.3819f % 1f) * w, (i * 0.2361f % 1f) * water * 0.86f))
    for ((k, c) in listOf(Color(0xFF3B356F), Color(0xFF2A2757)).withIndex()) drawPath(Path().apply {
        moveTo(0f, water)
        for (i in 0..20) { val x = i / 20f; lineTo(x * w, water - (28f - k * 12f + (20f - k * 7f) * sin(x * 7f + k * 2.2f) + 7f * sin(x * 17f + k)) * u) }
        lineTo(w, water); close()
    }, c)
    // Windows of a village on the far side.
    for (i in 0 until 16) { val x = (i * 0.0617f + 0.03f) * w; val y = water - (4f + i * 7 % 5 * 2.2f) * u; drawCircle(Color(0x40FFD98A), 4f * u, Offset(x, y)); drawCircle(Color(0xFFFFE0A0), 1.3f * u, Offset(x, y)) }
    drawRect(Brush.verticalGradient(listOf(Color(0xFF6B568F), Color(0xFF2B2A60), Color(0xFF171A45)), water, h), Offset(0f, water))
    for (i in 0 until 16) { val x = (i * 0.0617f + 0.03f) * w; drawLine(Color(0x50FFE0A0), Offset(x + sin(time * 2f + i) * u, water + 3f * u), Offset(x - sin(time * 2f + i) * u, water + (12f + i % 4 * 5f) * u), 1.6f * u, StrokeCap.Round) }
}

/** On a screen that is nearly square everything is drawn a little smaller, so that a firework still fits in the sky. */
private val DrawScope.fit get() = min(1f, size.height / size.width / 1.7f)

/** All the sparks of one firework at once. Nothing is remembered between frames: every place follows from the age. */
private fun DrawScope.drawBurst(b: SparkGame.Burst, glow: Boolean = true) {
    val w = size.width; val h = size.height; val u = w / 400f * fit; val water = h * SparkGame.WATER
    val shaped = b.shape != SparkGame.Shape.ROUND && b.shape != SparkGame.Shape.RING && b.shape != SparkGame.Shape.WILLOW
    val quick = if (shaped) 4.6f else 3.1f; val drop = when (b.shape) { SparkGame.Shape.WILLOW -> 0.055f; SparkGame.Shape.DRAWN -> 0.010f; else -> if (shaped) 0.018f else 0.05f }
    val o = Offset(b.x * w, b.y * h)
    fun at(p: Pt, t: Float): Offset { val r = (1f - exp(-quick * t)) * b.size * w * fit; return Offset(o.x + p.x * r, o.y + p.y * r + drop * t * t * w * fit) }
    val t = b.age; val gone = (t / b.life).coerceIn(0f, 1f)
    val fade = (1f - ((gone - 0.5f) / 0.5f).coerceIn(0f, 1f)).let { it * it }
    val tail = if (b.shape == SparkGame.Shape.WILLOW) 0.42f else if (shaped) 0.05f else 0.13f
    if (glow) {
        val flash = (1f - t / 0.5f).coerceIn(0f, 1f)
        val c = if (b.shape == SparkGame.Shape.WILLOW) Color(0xFFFFC96B) else sparkColor(b.hue, b.seed * 0.11f)
        val r = b.size * w * fit * 2.1f
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.16f * fade + 0.42f * flash), c.copy(alpha = 0f)), o, r), r, o, blendMode = BlendMode.Plus)
        if (flash > 0.55f) drawCircle(Color.White.copy(alpha = flash), b.size * w * fit * 0.24f * flash, o)
    }
    // Groups share a color so that hundreds of sparks need only a few calls.
    val groups = if (b.hue == SparkGame.ANY && b.shape != SparkGame.Shape.WILLOW) 6 else 2
    for (g in 0 until groups) {
        val c = when { b.shape == SparkGame.Shape.WILLOW -> if (g == 0) Color(0xFFFFD27A) else Color(0xFFFFF0C4); groups == 6 -> RAINBOW[g]; g == 0 -> HUES[b.hue]; else -> lerp(HUES[b.hue], Color.White, 0.55f) }
        val trail = ArrayList<Offset>(); val dots = ArrayList<Offset>(); val mirror = ArrayList<Offset>()
        for ((i, p) in b.to.withIndex()) {
            // A drawing keeps its colors in bands, the way it was drawn. The rest mixes them.
            if ((if (b.shape == SparkGame.Shape.DRAWN) i * 6 / b.to.size.coerceAtLeast(1) else i % groups) != g) continue
            // Near the end they flicker out one at a time.
            if (gone > 0.55f && sin(i * 12.9f + b.seed + t * 34f) < (gone - 0.55f) * 3.6f - 1f) continue
            val a = at(p, t)
            if (a.y < water) { dots += a; trail += at(p, max(0f, t - tail)); trail += a }
            val deep = water + (water - min(a.y, water)) * 0.34f
            if (i % 2 == 0 && deep < h) mirror += Offset(a.x + sin(deep * 0.08f + t * 7f) * 2.6f * u, deep)
        }
        if (glow) {
            drawPoints(trail, PointMode.Lines, c.copy(alpha = 0.50f * fade), 2.1f * u, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawPoints(dots, PointMode.Points, c.copy(alpha = 0.30f * fade), (if (shaped) 9f else 7f) * u, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawPoints(dots, PointMode.Points, lerp(c, Color.White, 0.35f + 0.4f * (1f - gone)).copy(alpha = fade), (if (shaped) 3.9f else 3.1f) * u, StrokeCap.Round)
        } else drawPoints(mirror, PointMode.Points, c.copy(alpha = 0.34f * fade), 3.6f * u, StrokeCap.Round)
    }
}

private fun DrawScope.ember(o: Offset, hue: Int, k: Float, time: Float, alpha: Float, held: Boolean) {
    val c = sparkColor(hue, time); val beat = 1f + 0.08f * sin(time * 6f + o.x)
    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = (if (held) 0.75f else 0.48f) * alpha), c.copy(alpha = 0f)), o, 34f * k * beat), 34f * k * beat, o, blendMode = BlendMode.Plus)
    drawCircle(c.copy(alpha = alpha), (if (held) 15f else 12.5f) * k * beat, o)
    drawCircle(lerp(c, Color.White, 0.72f).copy(alpha = alpha), (if (held) 9.5f else 7.5f) * k * beat, o)
    // Shapes differ as well as colors, for eyes that cannot tell the colors apart.
    val dark = lerp(c, Color(0xFF3A2450), 0.62f).copy(alpha = alpha)
    when (hue) {
        0 -> drawHeart(o + Offset(0f, 0.5f * k), 4.6f * k, dark)
        1 -> drawStar(o, 6.5f * k, dark)
        2 -> drawCircle(dark, 3.6f * k, o, style = Stroke(2f * k))
        3 -> drawPath(Path().apply { moveTo(o.x, o.y - 5f * k); lineTo(o.x + 5f * k, o.y); lineTo(o.x, o.y + 5f * k); lineTo(o.x - 5f * k, o.y); close() }, dark)
        else -> for (i in 0..5) drawCircle(RAINBOW[i].copy(alpha = alpha), 2.6f * k, o + Offset(cos(i * 1.0472f + time * 2f) * 16f * k, sin(i * 1.0472f + time * 2f) * 16f * k))
    }
}

private fun DrawScope.drawSparks(pet: PetState, g: SparkGame, band: List<Body>, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f * fit; val water = h * SparkGame.WATER
    shore(time)
    for (b in g.bursts) drawBurst(b, false)
    for (e in g.embers) {
        val o = Offset(e.x * w, e.y * h)
        if (e.age < SparkGame.CLIMB) drawLine(Brush.verticalGradient(listOf(sparkColor(e.hue, time).copy(alpha = 0.5f), Color.Transparent), o.y, min(water, o.y + 60f * u)), o, Offset(o.x, min(water, o.y + 60f * u)), 5f * u, StrokeCap.Round)
    }
    if (g.chain.isNotEmpty()) {
        val c = sparkColor(g.hue ?: SparkGame.ANY, time)
        val p = Path().apply { g.chain.forEachIndexed { i, e -> if (i == 0) moveTo(e.x * w, e.y * h) else lineTo(e.x * w, e.y * h) }; g.finger?.let { lineTo(it.x * w, it.y * h) } }
        for ((wide, a) in listOf(16f to 0.22f, 7f to 0.6f)) drawPath(p, c.copy(alpha = a), style = Stroke(wide * u, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
        drawPath(p, Color.White, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    for (e in g.embers) ember(Offset(e.x * w, e.y * h), e.hue, u, time + e.x * 3f, if (e.lit) 1f else e.fade * min(1f, e.age * 3f), e.linked || e.lit)
    for (b in g.bursts) drawBurst(b)

    // The page in the sky, and the drawing on it.
    val rocket = Offset(w / 2, h * (0.86f - 0.50f * (g.since / SparkGame.RISING).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }))
    if (g.phase == SparkGame.Phase.DRAW || g.phase == SparkGame.Phase.RISE) {
        val rise = g.phase == SparkGame.Phase.RISE
        // The drawing folds up into the pet's rocket before it leaves.
        val k = if (rise) (1f - g.since / 0.35f).coerceIn(0f, 1f) else 1f
        if (!rise && g.lines.isEmpty()) {
            val a = 0.35f + 0.2f * sin(time * 3f)
            for (i in 0 until 40) { val t = i / 40f * 2 * PI.toFloat(); val q = sin(t); drawCircle(Color.White.copy(alpha = a * (0.4f + 0.6f * ((i / 40f + time * 0.5f) % 1f))), 2f * u, Offset(w / 2 + q * q * q * 92f * u, h * 0.42f - (13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) / 16f * 92f * u)) }
        }
        if (k > 0f) for ((n, l) in g.lines.withIndex()) {
            fun q(p: Pt) = Offset(w / 2 + (p.x * w - w / 2) * k, rocket.y * (1 - k) + p.y * w * k)
            val c = sparkColor(SparkGame.ANY, n * 0.5f + time * 0.4f)
            if (l.size == 1) { drawCircle(c, 5f * u * k, q(l[0])); continue }
            val p = Path().apply { l.forEachIndexed { i, pt -> val o = q(pt); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
            for ((wide, a) in listOf(20f to 0.16f, 10f to 0.45f)) drawPath(p, c.copy(alpha = a), style = Stroke(wide * u * k, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
            drawPath(p, Color.White, style = Stroke(3.4f * u * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (rise && g.since > 0.15f) {
            drawLine(Brush.verticalGradient(listOf(Color(0xFFFFE9B0), Color(0x00FFB46B)), rocket.y, rocket.y + 120f * u), rocket, rocket + Offset(sin(time * 20f) * 3f * u, 120f * u), 6f * u, StrokeCap.Round, blendMode = BlendMode.Plus)
            for (i in 0 until 9) { val a = (time * 2.3f + i * 0.111f) % 1f; drawCircle(Color(0xFFFFD27A).copy(alpha = 1f - a), 2.4f * u * (1f - a), rocket + Offset(sin(i * 4.1f) * 15f * u * a, (16f + 105f * a) * u)) }
            drawStar(rocket, 21f * u, Color(0xFFFFF6D8)); drawStar(rocket, 12f * u, Color.White)
        }
    }

    // Everyone watches from the near shore, lit by whatever is in the sky.
    val fresh = g.bursts.minByOrNull { it.age }
    val light = g.bursts.maxOfOrNull { (1f - it.age / 0.7f).coerceIn(0f, 1f) * min(1f, it.size * 3.2f) } ?: 0f
    val tint = fresh?.let { sparkColor(it.hue, it.seed * 0.11f) } ?: Color.White
    drawOval(lerp(Color(0xFF1E3A4C), tint, light * 0.28f), Offset(-w * 0.25f, h * 0.905f), Size(w * 1.5f, h * 0.3f))
    drawOval(lerp(Color(0xFF26495A), tint, light * 0.34f), Offset(-w * 0.18f, h * 0.915f), Size(w * 1.36f, h * 0.3f))
    val wow = g.bravo < 1.4f && g.strung >= 3 || g.phase == SparkGame.Phase.BLOOM
    val look = (fresh?.let { it.x - 0.5f } ?: g.finger?.let { it.x - 0.5f } ?: (0.3f * sin(time * 0.5f))) * 2f
    val hop = if (wow) abs(sin(time * 8f)) else 0f
    for ((i, b) in band.withIndex()) { val s = if (i == 0) -1f else 1f; drawBuddy(b, BuddyPose(time = time, arms = if (wow) 1f else 0.2f, lift = hop * 12f, lookX = look, lookY = -1f, mouthOpen = light), Offset(w / 2 + s * 118f * u, h * 0.955f), 56f * u / b.height) }
    val foot = Offset(w / 2, h * 0.965f)
    drawPet(pet, PetPose(
        eyes = if (wow && g.bravo > 0.5f && g.phase == SparkGame.Phase.PLAY) Eyes.HAPPY else Eyes.SPARKLE, mouth = if (light > 0.15f || wow) Mouth.OPEN else Mouth.SMILE, mouthOpen = 0.5f + 0.5f * light,
        lookX = look.coerceIn(-1f, 1f), lookY = -1f, lift = hop * 16f, squash = 0.02f * sin(time * 2.4f), armL = if (wow) 1f else 0.1f, armR = if (wow || g.phase == SparkGame.Phase.RISE) 1f else 0.1f,
        tailSwing = sin(time * 2f), blush = 0.9f,
    ), foot, 0.72f * u)
    // Night settles on them, and the fireworks lift it.
    val up = foot - Offset(0f, 45f * u)
    drawCircle(Brush.radialGradient(0f to Color(0xFF1A1D4A).copy(alpha = 0.26f * (1f - light)), 0.7f to Color(0xFF1A1D4A).copy(alpha = 0.22f * (1f - light)), 1f to Color(0x001A1D4A), center = up, radius = 190f * u), 190f * u, up)
    if (light > 0.02f) drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.26f * light), tint.copy(alpha = 0f)), up, 210f * u), 210f * u, up, blendMode = BlendMode.Plus)
}
