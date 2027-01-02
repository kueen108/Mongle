package com.kokomasoft.mongle.ui

import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.Pt
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Something big the pet does with the whole home screen, chosen from the menu: the sea, the balloon, the starry night.
 * While one is on, it takes every touch and moves the pet; [Roam] gets the pet back where the show left it.
 * Lengths are dp, as in [Roam]. The drawing is in ShowArt.kt.
 */
abstract class Show(protected val r: Roam, protected val random: Random) {
    /** Middle of the body, how far it leans, and how large it is drawn. */
    var x = r.x; protected set
    var y = r.y; protected set
    var angle = r.angle; protected set
    var unit = r.scale; protected set
    var vx = 0f; protected set
    var vy = 0f; protected set
    var age = 0f; private set
    private var idle = 0f
    private var ending = false
    /** How much of the show is there, 0..1. */
    var shade = 0f; private set
    var touched = false; private set
    val over get() = ending && shade <= 0f && landed
    /** False while the pet is in no state to be handed back. */
    protected open val landed get() = true

    abstract val hint: String
    /** Left alone for this many seconds, the show ends by itself and gives the screen back. */
    protected open val patience = 45f
    protected open val fadeIn = 0.5f
    protected open val fadeOut = 0.5f
    protected val leaving get() = ending

    fun finish() { if (ending) return; ending = true; up(); close() }

    fun step(dt: Float) {
        age += dt; idle += dt
        if (idle > patience) finish()
        shade = if (ending) max(0f, shade - dt / fadeOut) else min(1f, shade + dt / fadeIn)
        play(dt)
    }

    fun press(px: Float, py: Float) { if (ending) return; idle = 0f; touched = true; down(px, py) }
    fun slide(px: Float, py: Float) { if (ending) return; idle = 0f; move(px, py) }
    fun lift() { idle = 0f; up() }

    protected fun stayAwake() { idle = 0f }
    protected abstract fun play(dt: Float)
    protected abstract fun down(px: Float, py: Float)
    protected abstract fun move(px: Float, py: Float)
    protected abstract fun up()
    protected open fun close() = Unit
    open fun shake() = Unit
    /** Called once when the pet gets its own legs back. */
    open fun after() = Unit
    abstract fun pose(p: PetPose): PetPose

    protected fun ease(a: Float, b: Float, speed: Float, dt: Float) = a + (b - a) * (1f - exp(-speed * dt))
    protected fun turnTo(a: Float, b: Float, speed: Float, dt: Float): Float {
        val d = ((b - a) % 360f + 540f) % 360f - 180f
        return (a + d * (1f - exp(-speed * dt)) + 540f) % 360f - 180f
    }
    protected fun deg(v: Float) = v * 180f / PI.toFloat()
    protected fun noise(k: Float) = (random.nextFloat() - 0.5f) * 2f * k
}

// ---- The sea ----

/**
 * Water fills the home screen. The surface always lies flat against real gravity, whichever way the phone is held, and the
 * amount of water never changes. [swing] is a loose spring, so the water sloshes past level before it settles.
 */
class Sea(r: Roam, random: Random) : Show(r, random) {
    class Drop(var x: Float, var y: Float, var vx: Float, var vy: Float, val size: Float) { var age = 0f }
    class Fish(var x: Float, var y: Float, val size: Float, val color: Int) { var vx = 0f; var vy = 0f; var toX = x; var toY = y; var wait = 0f; var scare = 0f; var wag = 0f }

    private var swing = atan2(-r.downX, r.downY)
    private var swingV = 0f
    /** Unit vectors: which way is down for the water, and along its surface. */
    var gx = r.downX; private set
    var gy = r.downY; private set
    val tx get() = gy
    val ty get() = -gx
    /** Surface and sea bed, measured along gravity from the middle of the screen; half the length of the surface. */
    var level = 0f; private set
    var bed = 0f; private set
    var long = 1f; private set
    var fill = 0f; private set
    /** Height of the wave at each of [N] places along the surface. */
    val wave = FloatArray(N)
    private val rise = FloatArray(N)

    val drops = ArrayList<Drop>()
    val bubbles = ArrayList<Drop>()
    val fish = List(6) { Fish(random.nextFloat() * r.width, r.height * 1.1f, 9f + random.nextFloat() * 9f, it) }
    /** The swim ring pops on once there is water to float in. */
    var ring = 0f; private set
    var palX = 0f; private set

    private var held = false
    private var fingerX = 0f; private var fingerY = 0f; private var fingerOn = false; private var lastDeep = 0f
    private var wet = 0f
    private var talk = 9f
    private var quietSplash = 0f

    override val hint get() = tr("폰을 기울이고, 물을 만져 보세요")
    override val fadeIn = 2.4f
    override val fadeOut = 1.5f
    private val cx get() = r.width / 2
    private val cy get() = r.height / 2

    init { r.say(tr("물이다! 폰을 기울여 봐!"), 4f); settle(0f) }

    fun along(px: Float, py: Float) = (px - cx) * tx + (py - cy) * ty
    private fun deep(px: Float, py: Float) = (px - cx) * gx + (py - cy) * gy
    fun at(s: Float, d: Float) = Pt(cx + tx * s + gx * d, cy + ty * s + gy * d)
    private fun slot(s: Float) = ((s + long) / (2 * long) * (N - 1)).coerceIn(0f, N - 1.001f)
    fun waveAt(s: Float): Float { val i = slot(s); val k = i.toInt(); return wave[k] + (wave[k + 1] - wave[k]) * (i - k) }
    private fun slopeAt(s: Float): Float { val k = slot(s).toInt().coerceIn(2, N - 3); return (wave[k + 2] - wave[k - 2]) / (4 * 2 * long / (N - 1)) }
    /** How far below the surface a point is. Negative in the air. */
    fun under(px: Float, py: Float) = deep(px, py) - level + waveAt(along(px, py))

    /** Finds the level at which exactly [fill] of the screen is under water, for any direction of gravity. */
    private fun settle(dt: Float) {
        if (dt > 0f) {
            val want = atan2(-r.leanX, r.leanY)
            val d = ((want - swing) % TURN + TURN * 1.5f) % TURN - TURN / 2
            swingV += (26f * d - 2.3f * swingV) * dt
            swing += swingV * dt
        }
        gx = -sin(swing); gy = cos(swing)
        fill = FULL * shade * shade * (3f - 2f * shade)
        val p = abs(cx * gx); val q = abs(cy * gy)
        val a = max(p, q); val b = min(p, q); bed = a + b
        long = abs(cx * tx) + abs(cy * ty)
        val corner = b / (2 * a)
        level = if (fill < corner) bed - sqrt(8 * a * b * fill) else a - 2 * a * fill
    }

    private fun ripple(dt: Float) {
        val dx = 2 * long / (N - 1)
        // Small steps keep the waves stable when the surface is short.
        val n = 4; val h = dt / n; val c = min(330f, 0.8f * dx / h)
        repeat(n) {
            for (i in 0 until N) {
                val l = wave[max(0, i - 1)]; val m = wave[min(N - 1, i + 1)]
                rise[i] += (c * c * (l + m - 2 * wave[i]) / (dx * dx) - 3f * wave[i] - 0.75f * rise[i]) * h
            }
            for (i in 0 until N) wave[i] = (wave[i] + rise[i] * h).coerceIn(-90f, 90f)
        }
        val mean = wave.average().toFloat()
        for (i in 0 until N) wave[i] -= mean
    }

    /** Pushes the surface up (or down, if negative) around a place. */
    private fun shove(s: Float, power: Float, wide: Float) {
        for (i in 0 until N) { val d = (-long + 2 * long * i / (N - 1) - s) / wide; if (abs(d) < 3f) rise[i] += power * exp(-d * d) }
    }

    private fun splash(px: Float, py: Float, power: Float) {
        val s = along(px, py)
        shove(s, -power, 26f)
        val k = (power / 60f).toInt().coerceIn(3, 16)
        val top = at(s, level - waveAt(s))
        repeat(k) { if (drops.size < 90) { val up = power * (0.5f + random.nextFloat() * 0.8f); val out = noise(power * 0.5f); drops += Drop(top.x + tx * noise(18f), top.y + ty * noise(18f), -gx * up + tx * out, -gy * up + ty * out, 2.5f + random.nextFloat() * 4f) } }
        if (quietSplash <= 0f) { quietSplash = 0.16f; r.play(if (power > 260f) Sfx.SPLASH else Sfx.BUBBLE) }
    }

    override fun play(dt: Float) {
        quietSplash -= dt
        settle(dt)
        ripple(dt)
        // A light breeze, so that the water never looks frozen.
        if (fill > 0.05f && random.nextInt(14) == 0) shove(noise(long), noise(16f), 40f)
        if (shade < 1f && random.nextInt(3) == 0) bubble(noise(long), 0f)
        swim(dt)
        ring = ease(ring, if (fill > 0.2f && !leaving) 1f else 0f, 7f, dt)
        palX = ease(palX, (along(x, y) + if (along(x, y) > 0f) -96f else 96f).coerceIn(-long + 30f, long - 30f), 1.4f, dt)

        val each = drops.iterator()
        while (each.hasNext()) {
            val d = each.next()
            d.age += dt; d.vx += gx * G * dt; d.vy += gy * G * dt; d.x += d.vx * dt; d.y += d.vy * dt
            if (d.age > 0.12f && d.vx * gx + d.vy * gy > 0f && under(d.x, d.y) > 0f) { shove(along(d.x, d.y), -d.size * 7f, 12f); each.remove() } else if (d.age > 4f) each.remove()
        }
        bubbles.forEach { it.age += dt; it.x += (-gx * it.vy + tx * sin(it.age * 6f + it.size) * 16f) * dt; it.y += (-gy * it.vy + ty * sin(it.age * 6f + it.size) * 16f) * dt }
        bubbles.removeAll { it.age > 6f || under(it.x, it.y) < 4f }
        for (f in fish) swim(f, dt)

        talk -= dt
        if (talk <= 0f && !leaving && r.bubble == null) {
            talk = 11f + random.nextFloat() * 8f
            r.say(listOf(tr("둥실둥실~ 여기가 바다야?"), tr("나를 들어서 퐁당 빠뜨려 봐!"), tr("물고기가 간지럽혀!"), tr("파도 만들어 줘!")).random(random), 3f)
        }
    }

    private fun bubble(s: Float, up: Float) { if (bubbles.size < 40) at(s, bed - 8f - up).let { bubbles += Drop(it.x, it.y, 0f, 60f + random.nextFloat() * 70f, 2f + random.nextFloat() * 5f) } }

    private fun swim(dt: Float) {
        val half = r.half; val side = r.side
        if (held) {
            val k = 1f - exp(-22f * dt); val nx = x + (fingerX - x) * k; val ny = y + (fingerY - y) * k
            vx = ease(vx, (nx - x) / dt, 18f, dt); vy = ease(vy, (ny - y) / dt, 18f, dt); x = nx; y = ny
        } else {
            val s = along(x, y); val slope = slopeAt(s)
            val sunk = ((under(x, y) + half) / (2 * half)).coerceIn(0f, 1f)
            // Floats high enough to keep its face dry, without being shot out of deep water.
            val lift = 1f - min(1.75f, 2.7f * sunk)
            vx += (gx * lift - tx * slope * 0.55f * sunk) * G * dt; vy += (gy * lift - ty * slope * 0.55f * sunk) * G * dt
            // Water holds on harder at the surface, or the pet and its own waves would rock each other higher and higher.
            val drag = exp(-(if (sunk < 0.98f) 5f else 2.2f) * sunk * dt); vx *= drag; vy *= drag
            // Drifts off the sides: a touch that starts at the very edge goes to the system's back gesture, and the pet could not be picked up.
            val room = half + 44f
            if (x < room) vx += (room - x) * 16f * sunk * dt else if (x > r.width - room) vx -= (x - r.width + room) * 16f * sunk * dt
            x += vx * dt; y += vy * dt
        }
        // The screen edges are the sides of the tank.
        if (x < side) { x = side; if (vx < 0) vx *= -0.4f }; if (x > r.width - side) { x = r.width - side; if (vx > 0) vx *= -0.4f }
        val low = r.floor - half
        if (y < half) { y = half; if (vy < 0) vy *= -0.4f }; if (y > low) { y = low; if (vy > 0) vy *= -0.3f }

        val s = along(x, y); val fall = vx * gx + vy * gy
        val now = ((under(x, y) + half) / (2 * half)).coerceIn(0f, 1f)
        if (wet < 0.12f && now >= 0.12f && fall > 260f) { splash(x, y, min(900f, fall * 0.75f)); r.anim.bump(3f); if (fall > 700f && !held) { r.say(tr("풍덩!"), 1.4f); repeat(10) { bubble(s + noise(40f), 30f) } } }
        else if (wet > 0.5f && now <= 0.5f && fall < -420f) splash(x, y, min(420f, -fall * 0.4f))
        else if (now in 0.05f..0.95f) shove(s, -fall * 0.9f * dt, 34f)
        wet = now
        val lean = if (held) (vx * tx + vy * ty) * 0.03f else -deg(atan(slopeAt(s))) * 0.85f * min(1f, now * 3f)
        angle = turnTo(angle, deg(atan2(-gx, gy)) + lean.coerceIn(-42f, 42f), 9f, dt)
    }

    private fun swim(f: Fish, dt: Float) {
        f.wait -= dt; f.scare = max(0f, f.scare - dt); f.wag += dt * (5f + hypot(f.vx, f.vy) * 0.09f)
        if (fingerOn && !held && hypot(f.x - fingerX, f.y - fingerY) < 90f) { f.scare = 0.9f; val d = max(1f, hypot(f.x - fingerX, f.y - fingerY)); f.toX = f.x + (f.x - fingerX) / d * 200f; f.toY = f.y + (f.y - fingerY) / d * 200f; f.wait = 1f }
        if (f.wait <= 0f || hypot(f.toX - f.x, f.toY - f.y) < 16f) {
            f.wait = 3f + random.nextFloat() * 4f
            for (i in 0 until 12) { f.toX = 24f + random.nextFloat() * (r.width - 48f); f.toY = 24f + random.nextFloat() * (r.height - 48f); if (under(f.toX, f.toY) > 46f) break }
        }
        val d = max(1f, hypot(f.toX - f.x, f.toY - f.y)); val v = if (f.scare > 0f) 320f else 46f
        f.vx = ease(f.vx, (f.toX - f.x) / d * v, 3f, dt); f.vy = ease(f.vy, (f.toY - f.y) / d * v, 3f, dt)
        // A fish left dry by the tilting water slides back in.
        val u = under(f.x, f.y)
        if (u < 22f) { f.vx += gx * 900f * dt; f.vy += gy * 900f * dt; if (u < -10f) { f.x += gx * (-u) * min(1f, 5f * dt); f.y += gy * (-u) * min(1f, 5f * dt) } }
        f.x += f.vx * dt; f.y += f.vy * dt
        if (fill > 0.1f) { f.x = f.x.coerceIn(8f, r.width - 8f); f.y = f.y.coerceIn(8f, r.height - 8f) }
    }

    override fun down(px: Float, py: Float) {
        fingerX = px; fingerY = py; fingerOn = true
        lastDeep = under(px, py)
        if (hypot(px - x, py - y) < r.half + 14f) { held = true; r.anim.poke(); r.play(Sfx.POP); return }
        if (lastDeep > -24f) { splash(px, py, 230f); repeat(3) { if (bubbles.size < 40) bubbles += Drop(px + noise(12f), py + noise(12f), 0f, 80f + random.nextFloat() * 60f, 2f + random.nextFloat() * 4f) } }
        else drops += Drop(px, py, 0f, 0f, 7f)
    }

    override fun move(px: Float, py: Float) {
        if (!fingerOn) return
        val ax = px - fingerX; val ay = py - fingerY
        fingerX = px; fingerY = py
        if (held) return
        val u = under(px, py); val s = along(px, py)
        // The finger drags the surface with it, more when it is near the surface.
        if (u > -14f) {
            val near = exp(-max(0f, u) / 90f)
            shove(s, -(ax * gx + ay * gy) * 9f * near, 28f)
            val push = (ax * tx + ay * ty) * 9f * near
            shove(s + 26f, push, 24f); shove(s - 26f, -push, 24f)
            if (random.nextInt(5) == 0 && u > 20f && bubbles.size < 40) bubbles += Drop(px, py, 0f, 80f, 2f + random.nextFloat() * 3f)
        }
        if (lastDeep <= 0f && u > 0f) splash(px, py, min(420f, 120f + 16f * hypot(ax, ay)))
        lastDeep = u
    }

    override fun up() { fingerOn = false; held = false; val k = min(1f, 1900f / max(1f, hypot(vx, vy))); vx *= k; vy *= k }
    override fun shake() { stayAwake(); repeat(5) { shove(noise(long), 420f * if (random.nextBoolean()) 1f else -1f, 50f) }; swingV += if (random.nextBoolean()) 3.2f else -3.2f; if (r.bubble == null) r.say(tr("파도다아아!"), 2f); r.play(Sfx.SPLASH) }
    override fun close() { r.say(tr("아, 시원했다!"), 2.5f) }
    override fun after() { r.anim.feel(Mood.HAPPY, 4f) }
    override fun pose(p: PetPose) = when {
        held -> p.copy(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, armL = 1f, armR = 1f, squash = -0.08f, blink = 0f)
        wet < 0.12f && vx * gx + vy * gy > 300f -> p.copy(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, armL = 1f, armR = 1f)
        under(x, y) > r.half -> p.copy(eyes = Eyes.SQUEEZE, mouth = Mouth.PUFF, armL = 0.6f, armR = 0.6f)
        else -> p.copy(armL = 0.35f + 0.2f * sin(age * 3.1f), armR = 0.35f - 0.2f * sin(age * 3.1f), mouth = Mouth.OMEGA, blush = 0.9f)
    }

    companion object {
        const val N = 72
        private const val G = 1500f
        private const val FULL = 0.46f
        private const val TURN = 2 * PI.toFloat()
    }
}

// ---- The balloon ----

/** Hold the screen and the pet swells until it fills it. Let go and it flies off like a balloon nobody tied. */
class Puff(r: Roam, random: Random) : Show(r, random) {
    class Cloud(val x: Float, val y: Float, val vx: Float, val vy: Float, val size: Float) { var age = 0f }
    enum class Act { REST, SWELL, FLY, FALL }

    var act = Act.FALL; private set
    /** How full of air, 0..1. */
    var air = 0f; private set
    val clouds = ArrayList<Cloud>()
    private val big = r.width * 0.50f / (petShape(r.pet.stage).halfWidth * 1.16f)
    private var breath = 0f
    private var full = 0f
    private var heading = 0f; private var bend = 0f; private var nextBend = 0f
    private var puffed = 0f
    private var best = 0f
    /** Flights so far, and how many walls the last one hit. */
    var flights = 0; private set
    var hits = 0; private set

    override val hint get() = tr("화면을 꾹 누르고 있으면 커져요")
    override val patience get() = if (flights > 0) 7f else 16f

    override val landed get() = air < 0.05f

    init { r.say(tr("후~ 나를 불어 줘!"), 3f) }

    override fun down(px: Float, py: Float) { if (act == Act.REST || act == Act.FALL) { act = Act.SWELL; breath = 0f; full = 0f } }
    override fun move(px: Float, py: Float) = Unit
    override fun up() {
        if (act != Act.SWELL) return
        if (air < 0.06f) { act = Act.FALL; return }
        act = Act.FLY; best = air; hits = 0; puffed = 0f; flights++
        heading = -PI.toFloat() / 2 + noise(0.7f); nextBend = 0f
        r.play(Sfx.WHEEZE)
    }

    override fun play(dt: Float) {
        clouds.forEach { it.age += dt }; clouds.removeAll { it.age > 0.9f }
        when (act) {
            Act.SWELL -> {
                stayAwake()
                breath -= dt
                if (breath <= 0f && air < 1f) { breath = 0.42f; r.play(Sfx.BLOW); r.anim.bump(-1.1f) }
                // Each breath goes in fast and then slows down.
                air = min(1f, air + dt * 0.29f * (0.35f + 2.2f * (breath / 0.42f).coerceIn(0f, 1f) * (breath / 0.42f).coerceIn(0f, 1f)))
                val k = smooth(air)
                x = ease(x, x + (r.width / 2 - x) * k, 8f, dt); y = ease(y, min(y + (r.height * 0.5f - y) * k, r.floor - halfNow()), 8f, dt)
                angle = turnTo(angle, 2.2f * sin(age * 34f) * max(0f, air - 0.72f) / 0.28f, 14f, dt)
                if (air >= 1f) { full += dt; if (full > 1.6f) up() }
            }
            Act.FLY -> {
                stayAwake()
                air = max(0f, air - dt / (0.8f + 3.4f * best) * (0.6f + best * 0.8f))
                nextBend -= dt
                if (nextBend <= 0f) { nextBend = 0.12f + random.nextFloat() * 0.34f; bend = noise(8.5f) }
                heading += bend * dt
                val v = 620f + 760f * (1f - air)
                vx = cos(heading) * v; vy = sin(heading) * v
                x += vx * dt; y += vy * dt
                // While it is larger than the screen it can only shudder in place.
                val a = min(halfNow(), r.width / 2 - 1f); val b = min(halfNow(), r.height / 2 - 1f)
                if (x < a || x > r.width - a) { x = x.coerceIn(a, r.width - a); heading = PI.toFloat() - heading; hit() }
                if (y < b || y > r.floor - b) { y = y.coerceIn(b, max(b, r.floor - b)); heading = -heading; hit() }
                angle = turnTo(angle, deg(heading) + 90f, 13f, dt)
                puffed -= dt
                if (puffed <= 0f) { puffed = 0.035f; val h = halfNow(); clouds += Cloud(x - cos(heading) * h, y - sin(heading) * h, -cos(heading) * 90f + noise(40f), -sin(heading) * 90f + noise(40f), 7f + 16f * air + random.nextFloat() * 6f) }
                if (air <= 0f) {
                    act = Act.FALL; r.anim.bump(3f)
                    r.say(if (hits >= 8) listOf(tr("벽에 {0}번 부딪혔어!", hits), tr("띠용… 한 번 더!")).random(random) else listOf(tr("푸슈우우… 바람 다 빠졌다"), tr("나 방금 로켓이었어!")).random(random), 2.8f)
                }
            }
            Act.FALL, Act.REST -> {
                air = ease(air, 0f, 9f, dt)
                angle = turnTo(angle, 0f, 7f, dt)
                vx *= exp(-2f * dt); vy += 2400f * dt
                x = (x + vx * dt).coerceIn(r.side, r.width - r.side); y += vy * dt
                val ground = r.floor - halfNow()
                if (y >= ground) { if (act == Act.FALL && vy > 300f) { r.anim.bump(min(4f, vy / 420f)); r.play(Sfx.POP) }; y = ground; vx = 0f; vy = 0f; act = Act.REST }
                else if (y < halfNow()) { y = halfNow(); vy = max(0f, vy) }
            }
        }
        unit = r.scale + (max(big, r.scale * 1.4f) - r.scale) * smooth(air)
    }

    private var lastHit = 0f
    private fun hit() { if (age - lastHit < 0.08f) return; lastHit = age; hits++; r.anim.bump(2f); r.play(Sfx.BOING) }
    private fun smooth(v: Float) = v * v * (3f - 2f * v) * 0.6f + v * 0.4f
    private fun halfNow() = r.half * unit / r.scale

    override fun after() { if (flights > 0) r.anim.feel(Mood.EXCITED, 3f) }
    override fun pose(p: PetPose) = when (act) {
        Act.SWELL -> if (air < 0.72f) p.copy(eyes = if (breath > 0.2f) Eyes.SQUEEZE else Eyes.OPEN, mouth = Mouth.SMALL_O, mouthOpen = 0.4f, armL = 0.4f + 0.5f * air, armR = 0.4f + 0.5f * air, blush = 1f, blink = 0f)
        else p.copy(eyes = Eyes.SPARKLE, mouth = Mouth.SMALL_O, mouthOpen = 0.25f, armL = 0.9f + 0.1f * sin(age * 40f), armR = 0.9f - 0.1f * sin(age * 40f), blush = 1f, blink = 0f)
        Act.FLY -> p.copy(eyes = Eyes.DIZZY, blink = age * 2f, mouth = Mouth.SMALL_O, armL = 0.6f + 0.4f * sin(age * 31f), armR = 0.6f - 0.4f * sin(age * 31f), squash = p.squash - 0.10f * (1f - air))
        else -> if (flights > 0 && age - lastHit < 3f) p.copy(eyes = Eyes.DIZZY, blink = age, mouth = Mouth.SMALL_O, tilt = p.tilt + 5f * sin(age * 5f)) else p
    }
}

// ---- The starry night ----

/** The home screen turns into the night sky, with one star for every day together. The pet watches from the moon. */
class Night(r: Roam, random: Random) : Show(r, random) {
    /** A star at ([x], [y]) of the sky, 0..1. Nearer ones move more when the phone tilts. */
    class Star(val x: Float, val y: Float, val size: Float, val near: Float, val beat: Float)
    class Meteor(val x: Float, val y: Float, val vx: Float, val vy: Float, val long: Float) { var age = 0f }
    class Dust(val x: Float, val y: Float, val size: Float, val tint: Int) { var age = 0f }

    /** Days together, which is how many gold stars there are. */
    val days = r.days
    val far: List<Star>
    val ours: List<Star>
    val meteors = ArrayList<Meteor>()
    val dust = ArrayList<Dust>()
    private var wishes = 0
    private var said = 0
    private var rung = 0
    private var nextMeteor = 11f
    private var fingerX = 0f; private var fingerY = 0f
    var leanX = 0f; private set
    var leanY = 0f; private set

    override val hint get() = tr("하늘을 톡, 쓱 만져 보세요")
    override val fadeIn = 1.4f
    override val fadeOut = 0.9f
    override val patience = 60f

    init {
        // The same pet always has the same sky.
        val sky = Random(r.pet.bornAt)
        far = List(150) { Star(sky.nextFloat(), sky.nextFloat(), 0.6f + sky.nextFloat() * 1.1f, 0.2f + sky.nextFloat() * 0.3f, sky.nextFloat() * 6.3f) }
        ours = List(days.coerceAtMost(MOST)) { Star(0.04f + sky.nextFloat() * 0.92f, 0.03f + sky.nextFloat() * 0.90f, 3.2f + sky.nextFloat() * 2.6f, 0.6f + sky.nextFloat() * 0.5f, sky.nextFloat() * 6.3f) }
    }

    /** How many of our stars have come out. */
    val lit get() = ours.size * ((age - 1.4f) / 2.6f).coerceIn(0f, 1f)
    /** How much of the constellation is joined up. */
    val joined get() = ((age - 6.2f) / 2.8f).coerceIn(0f, 1f)
    val moonSize get() = min(r.width, r.height) * 0.19f
    val moon: Pt get() { val k = ((age - 0.3f) / 2.2f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }; return Pt(r.width * (0.16f + 0.34f * k) + leanX * 10f, r.height * (1.15f - 0.50f * k) + 5f * sin(age * 0.8f)) }
    val rock get() = 4f * sin(age * 0.9f) + leanX * 9f

    override fun play(dt: Float) {
        leanX = ease(leanX, r.leanX, 3f, dt); leanY = ease(leanY, r.leanY, 3f, dt)
        val m = moon; val a = rock / 180f * PI.toFloat()
        // Feet on the inside of the crescent, turning with it.
        val up = moonSize * MOON_SEAT
        val k = (age / 0.9f).coerceIn(0f, 1f)
        val px = m.x + sin(a) * (r.half - up); val py = m.y - cos(a) * (r.half - up)
        val arc = 90f * 4f * k * (1f - k) * if (age < 0.9f) 1f else 0f
        x += (px - x) * if (k >= 1f) 1f else k * k; y += (py - y) * if (k >= 1f) 1f else k * k
        if (k < 1f) y -= arc * dt
        angle = turnTo(angle, rock, 10f, dt)

        meteors.forEach { it.age += dt }; meteors.removeAll { it.age > it.long }
        dust.forEach { it.age += dt }; dust.removeAll { it.age > 1.5f }
        nextMeteor -= dt
        if (nextMeteor <= 0f && !leaving) { nextMeteor = 6f + random.nextFloat() * 7f; fall(r.width * (0.3f + random.nextFloat() * 0.8f), r.height * random.nextFloat() * 0.3f) }

        val out = lit.toInt()
        if (out > rung && rung < 6) { rung = max(rung + 1, min(6, out)); r.play(Sfx.TWINKLE) }
        if (said == 0 && age > 3.6f) { said = 1; r.say(if (days <= 1) tr("첫 번째 별이야! 날마다 하나씩 늘어날 거야!") else tr("금빛 별이 {0}개! 우리가 함께한 날만큼이야!", days), 4.2f) }
        if (said == 1 && age > 9.2f) { said = 2; r.play(Sfx.DREAM); r.anim.burst(Spark.HEART, 4, 0f, -90f); r.say(tr("저기 봐! 내 별자리야!"), 3.5f) }
    }

    private fun fall(px: Float, py: Float) { val v = 620f + random.nextFloat() * 320f; val a = 2.35f + noise(0.16f); meteors += Meteor(px, py, cos(a) * v, sin(a) * v, 0.75f + random.nextFloat() * 0.35f) }

    override fun down(px: Float, py: Float) {
        fingerX = px; fingerY = py
        if (hypot(px - x, py - y) < r.half + 10f) { r.anim.poke(); r.play(Sfx.CHIRP); return }
        fall(px, py); r.play(Sfx.TWINKLE)
        repeat(8) { sprinkle(px + noise(16f), py + noise(16f)) }
        if (++wishes == 3) r.say(tr("별똥별 세 개! 소원도 세 개!"), 3f)
    }

    override fun move(px: Float, py: Float) {
        val n = (hypot(px - fingerX, py - fingerY) / 6f).toInt().coerceIn(0, 24)
        for (i in 1..n) sprinkle(fingerX + (px - fingerX) * i / n + noise(7f), fingerY + (py - fingerY) * i / n + noise(7f))
        if (n > 0) { fingerX = px; fingerY = py }
    }

    private fun sprinkle(px: Float, py: Float) { if (dust.size > 320) dust.removeAt(0); dust += Dust(px, py, 1.6f + random.nextFloat() * 4.2f, random.nextInt(4)) }

    override fun up() = Unit
    override fun close() { r.say(tr("잘 자, 별들아!"), 2.5f) }
    override fun shake() { stayAwake(); repeat(7) { fall(r.width * (0.2f + random.nextFloat()), r.height * random.nextFloat() * 0.5f) }; r.play(Sfx.TWINKLE) }
    override fun after() { r.anim.feel(Mood.HAPPY, 4f) }
    override fun pose(p: PetPose): PetPose = when {
        meteors.any { it.age < 0.9f } -> p.copy(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, lookX = 0.2f, lookY = -1f, armL = 0.7f, armR = 0.7f)
        age < 1f -> p.copy(armL = 1f, armR = 1f, mouth = Mouth.OPEN)
        else -> p.copy(lookX = 0.35f * sin(age * 0.5f), lookY = -0.9f, tilt = p.tilt + 2f * sin(age * 0.9f), blush = 0.9f)
    }

    companion object {
        const val MOST = 365
        /** Height of the inside of the crescent below the middle of the moon, in radii. */
        const val MOON_SEAT = 0.56f
    }
}
