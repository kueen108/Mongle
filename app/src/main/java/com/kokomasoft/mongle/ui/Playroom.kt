package com.kokomasoft.mongle.ui

import com.kokomasoft.mongle.art.BUDDY_LEG
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Buddy
import com.kokomasoft.mongle.core.Nature
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/** 방에 나와 노는 그림 친구 하나. 길이는 방 너비 400 기준, 원점은 펫이 서는 자리. */
class Sprite(val buddy: Buddy, private val random: Random = Random.Default) {
    enum class Mode { IDLE, WALK, HELD, AIR, ON_HEAD, DANCE, NAP }

    val body = Body.of(buddy.ink)
    /** 방에서의 크기. */
    val scale = 0.74f
    var x = 0f; var z = 0f
    /** 바닥에서 떠오른 높이. */
    var up = 0f; private set
    /** 여기까지만 갈 수 있다. */
    var edge = EDGE
    var mode = Mode.IDLE; private set
    private var vx = 0f; private var vup = 0f
    private var squash = 0f; private var squashV = 0f
    private var lean = 0f; private var leanV = 0f
    private var spin = 0f; private var spinV = 0f
    private var step = 0f
    private var time = random.nextFloat() * 10f
    private var goal = 0f
    private var wait = 1f + random.nextFloat() * 2f
    private var blink = 1f; private var nextBlink = 2f
    private var lookX = 0f; private var lookY = 0f; private var gazeX = 0f; private var gazeY = 0f
    private var joy = 0f; private var dizzy = 0f; private var modeFor = 0f
    private var fx = 0f; private var fy = 0f
    val particles = ArrayList<Particle>()

    val height get() = (body.height + BUDDY_LEG) * scale
    private val quick get() = when (buddy.nature) { Nature.ZIPPY -> 150f; Nature.ROLLY -> 95f; Nature.BOUNCY -> 70f; Nature.SWAYING -> 46f; Nature.WIGGLY -> 32f }
    /** 노래의 박자. 음수면 노래가 없다. [chant]면 함께 부른다. */
    var groove = -1f
    var chant = false
    /** 다리를 접고 몸으로 구른다. */
    private val rolling get() = buddy.nature == Nature.ROLLY && mode == Mode.WALK

    val pose get() = BuddyPose(
        squash = squash.coerceIn(-0.35f, 0.4f) + 0.02f * sin(time * 3f),
        lean = lean.coerceIn(-0.6f, 0.6f),
        wave = when { mode == Mode.DANCE -> 1f; mode == Mode.HELD -> 0.8f; buddy.nature == Nature.SWAYING -> 0.6f; buddy.nature == Nature.WIGGLY && mode == Mode.WALK -> 1f; else -> 0.15f },
        time = time, lift = up / scale, spin = spin, step = step,
        lookX = lookX, lookY = lookY, blink = if (blink < 1f) sin(blink * PI.toFloat()) else 0f,
        eyes = when { mode == Mode.NAP -> Eyes.CLOSED; dizzy > 0f -> Eyes.DIZZY; mode == Mode.HELD || joy > 0f || mode == Mode.DANCE && !(chant && sin(time * 1.3f) > 0f) -> Eyes.HAPPY; else -> Eyes.OPEN },
        mouthOpen = if (mode == Mode.HELD || mode == Mode.AIR) 0.9f else if (groove >= 0f) (if (chant) 0.35f + 0.5f * abs(sin(groove * PI.toFloat())) else 0f) else if (joy > 0f || mode == Mode.DANCE) 0.5f + 0.4f * sin(time * 9f) else 0f,
        arms = if (mode == Mode.HELD || mode == Mode.AIR || mode == Mode.DANCE || joy > 0f || mode == Mode.ON_HEAD) 1f else 0f,
        legs = if (rolling) 0f else 1f,
    )

    fun hit(px: Float, py: Float) = abs(px - x) < body.halfWidth * scale + 14f && py - z in -(up + height + 14f)..(-up + 14f)

    fun burst(kind: Spark, count: Int) = repeat(count) {
        val s = random.nextFloat() * 2 - 1
        particles += Particle(kind, s * 26f, -height * 0.9f, s * 40f, -40f - random.nextFloat() * 30f, 1.2f, 6f + random.nextFloat() * 5f, s * 40f)
    }

    /** 새로 태어나거나 스케치북에서 나올 때 위에서 폴짝 내려온다. */
    fun drop(from: Float) { mode = Mode.AIR; up = from; vup = 60f; vx = 0f; burst(Spark.STAR, 6) }

    fun poke() {
        if (mode == Mode.NAP) { mode = Mode.IDLE }
        burst(Spark.HEART, 2)
        joy = 1.6f
        when (buddy.nature) {
            Nature.ROLLY -> { spinV = 620f * if (random.nextBoolean()) 1 else -1; hop(150f) }
            Nature.ZIPPY -> { hop(120f); goal = -x.sign.let { if (it == 0f) 1f else it } * 160f; modeAfter = Mode.WALK }
            Nature.SWAYING, Nature.WIGGLY -> { enter(Mode.DANCE, 2.6f); squashV += 3f }
            Nature.BOUNCY -> hop(230f)
        }
    }
    private var modeAfter: Mode? = null

    private fun hop(v: Float) { mode = Mode.AIR; vup = v; squashV -= 3f }
    private fun enter(m: Mode, seconds: Float) { mode = m; modeFor = seconds }

    fun grab(px: Float, py: Float) { mode = Mode.HELD; fx = px; fy = py; squashV -= 3f; joy = 0f }
    fun drag(px: Float, py: Float) { fx = px; fy = py }
    fun release() { if (mode == Mode.HELD) { mode = Mode.AIR; vx = vx.coerceIn(-900f, 900f); vup = vup.coerceIn(-700f, 900f); spinV = vx * 0.5f } }

    fun nap(on: Boolean) { if (on && (mode == Mode.IDLE || mode == Mode.WALK || mode == Mode.DANCE)) mode = Mode.NAP else if (!on && mode == Mode.NAP) enter(Mode.IDLE, 0f) }
    /** 바닥이 바뀌어 그 자리에서 떨어진다. */
    fun fall(from: Float) { if (mode != Mode.HELD) { mode = Mode.AIR; up = up.coerceAtLeast(from); vup = 0f; vx = 0f; modeAfter = null } }
    /** 1보다 크면 서둘러 간다. */
    var hurry = 1f
    fun rideOn() { mode = Mode.AIR; vup = 420f; modeAfter = Mode.ON_HEAD; squashV -= 3f }
    fun getOff() { if (mode == Mode.ON_HEAD) { mode = Mode.AIR; vup = 160f; vx = if (random.nextBoolean()) 150f else -150f } }
    fun cheer() { if (mode == Mode.IDLE || mode == Mode.WALK) { joy = 2f; hop(170f) } }
    fun look(px: Float, py: Float) { gazeX = ((px - x) / 80f).coerceIn(-1f, 1f); gazeY = ((py - (z - height)) / 90f).coerceIn(-1f, 1f) }
    fun go(to: Float) { goal = to; mode = Mode.WALK }
    val busy get() = mode != Mode.IDLE && mode != Mode.WALK

    /** [seat]은 펫 머리 꼭대기의 (가로, 높이). */
    fun move(dt: Float, seatX: Float, seatUp: Float) {
        time += dt
        joy -= dt; dizzy -= dt
        val before = vx
        if (groove >= 0f && (mode == Mode.IDLE || mode == Mode.WALK || mode == Mode.DANCE)) {
            // 생김새대로 박자를 탄다.
            enter(Mode.DANCE, 0.3f); vx = 0f
            val b = groove; val s = sin(b * PI.toFloat())
            when (buddy.nature) {
                Nature.BOUNCY -> up = abs(s) * 26f
                Nature.ZIPPY -> { up = abs(sin(b * 2f * PI.toFloat())) * 11f; step = b * 6.28f }
                Nature.ROLLY -> { up = abs(s) * 7f; spin = 24f * sin(b * PI.toFloat() / 2f) }
                Nature.SWAYING -> { up = abs(s) * 4f; leanV += 5f * cos(b * PI.toFloat()) * dt }
                Nature.WIGGLY -> up = abs(sin(b * PI.toFloat() / 2f)) * 8f
            }
        }
        when (mode) {
            Mode.HELD -> {
                val wx = fx; val wu = z - fy - height * 0.5f
                vx = (wx - x) * 14f; vup = (wu.coerceAtLeast(0f) - up) * 14f
                x += vx * dt; up += vup * dt
                spin += (vx * 0.03f - spin) * min(1f, 10f * dt)
            }
            Mode.AIR -> {
                vup -= 900f * dt
                x += vx * dt; up += vup * dt
                spin += spinV * dt
                if (abs(x) > edge) { x = x.sign * edge; vx = -vx * 0.7f; squashV += 2f; spinV = -spinV }
                if (modeAfter == Mode.ON_HEAD) {
                    x += (seatX - x) * min(1f, 7f * dt)
                    if (vup < 0 && up <= seatUp) { modeAfter = null; enter(Mode.ON_HEAD, 7f + random.nextFloat() * 5f); squashV += 3f; spin = 0f; spinV = 0f; landedOnHead = true }
                } else if (up <= 0f) {
                    up = 0f
                    if (vup < -330f) { squashV += min(6f, -vup / 110f); if (vup < -560f) dizzy = 1.6f; vup *= -0.42f; vx *= 0.7f; spinV *= 0.5f; thud = true }
                    else {
                        squashV += 3f; vup = 0f; vx = 0f; spinV = 0f; spin = 0f
                        val next = modeAfter; modeAfter = null
                        enter(next ?: Mode.IDLE, 0f); wait = 0.8f + random.nextFloat()
                    }
                }
            }
            Mode.ON_HEAD -> { modeFor -= dt; x += (seatX - x) * min(1f, 18f * dt); up = seatUp; if (modeFor <= 0f) getOff() }
            Mode.WALK -> {
                val d = goal - x
                if (abs(d) < 3f) { enter(Mode.IDLE, 0f); wait = 1.2f + random.nextFloat() * 3.5f; if (buddy.nature == Nature.ROLLY) spin = 0f }
                else {
                    val v = d.sign * min(quick * hurry, abs(d) * 4f + 12f)
                    x += v * dt; vx = v
                    step += abs(v) * dt * 0.28f
                    if (rolling) spin += v * dt / (body.halfWidth * scale) * 57f
                    if (buddy.nature == Nature.BOUNCY || buddy.nature == Nature.ZIPPY) up = abs(sin(step * 1.0f)) * if (buddy.nature == Nature.BOUNCY) 12f else 4f
                    gazeX = d.sign * 0.8f
                }
            }
            Mode.DANCE -> { modeFor -= dt; if (modeFor <= 0f) enter(Mode.IDLE, 0f) }
            Mode.IDLE -> { vx = 0f; up += (0f - up) * min(1f, 14f * dt); wait -= dt; spin += (kotlin.math.floor(spin / 360f + 0.5f) * 360f - spin) * min(1f, 9f * dt) }
            Mode.NAP -> { up += (0f - up) * min(1f, 14f * dt); if (random.nextFloat() < dt * 0.4f) particles += Particle(Spark.ZZZ, 16f, -height, 9f, -16f, 2.4f, 10f, 6f) }
        }
        if (mode != Mode.HELD && mode != Mode.AIR && abs(x) > edge) { x = x.sign * edge; squashV -= 14f * dt }
        // 몸이 늦게 따라오며 휜다.
        leanV += (-120f * lean - 9f * leanV - (vx - before) * 0.35f / 1f - vx * 0.10f) * dt
        lean += leanV * dt
        squashV += (-170f * squash - 11f * squashV) * dt
        squash += squashV * dt
        val e = 1f - exp(-9f * dt)
        lookX += (gazeX - lookX) * e; lookY += (gazeY - lookY) * e
        nextBlink -= dt
        if (nextBlink <= 0f) { blink = 0f; nextBlink = 1.6f + random.nextFloat() * 3.4f }
        blink = min(1f, blink + dt / 0.16f)
        val each = particles.iterator()
        while (each.hasNext()) { val p = each.next(); p.age += dt; p.x += p.vx * dt; p.y += p.vy * dt; if (p.age >= p.life) each.remove() }
    }

    var thud = false
    var landedOnHead = false
    val idle get() = mode == Mode.IDLE && wait <= 0f
    fun rest(seconds: Float) { wait = seconds }
    fun dance() = enter(Mode.DANCE, 2.4f + random.nextFloat() * 2f)

    companion object { const val EDGE = 178f }
}

/** 펫과 그림 친구들이 함께 노는 방. */
class Playroom(private val random: Random = Random.Default) {
    val sprites = ArrayList<Sprite>()
    /** 방이 접혀 좁아진 정도. */
    var pinch = 0f
    /** 저장된 친구들과 방에 나온 친구들을 맞춘다. 새로 온 친구는 위에서 내려온다. */
    fun settle(all: List<Buddy>) {
        val now = all.filter { it.out }
        if (sprites.map { it.buddy } == now) return
        val first = sprites.isEmpty() && now.size > 1
        val kept = sprites.associateBy { it.buddy.bornAt }
        val next = now.mapIndexed { i, b ->
            kept[b.bornAt]?.takeIf { it.buddy == b } ?: Sprite(b, random).apply {
                x = SPOTS[i % SPOTS.size].first; z = SPOTS[i % SPOTS.size].second
                if (!first) drop(330f)
            }
        }
        next.forEachIndexed { i, s -> s.z = SPOTS[i % SPOTS.size].second }
        sprites.clear(); sprites += next
    }

    /** 새로 내려앉은 충격. 펫이 놀라서 돌아본다. */
    fun step(dt: Float, anim: PetAnimator, petTop: Float, asleep: Boolean, busy: Boolean) {
        val petX = anim.x * PET_SCALE
        for (s in sprites) {
            s.groove = anim.beat; s.chant = anim.chorus
            if (asleep) { s.getOff(); s.nap(true) } else s.nap(false)
            s.edge = Sprite.EDGE * (1f - 0.34f * pinch.coerceIn(0f, 1f))
            // 앞이나 뒤에 서는 친구도 펫의 머리 높이에 맞춰 앉는다.
            s.move(dt, petX, petTop + s.z)
            if (s.thud) { s.thud = false; if (abs(s.x - petX) < 130f && !asleep) anim.bump(0.9f) }
            if (s.landedOnHead) { s.landedOnHead = false; anim.bump(2.4f); anim.burst(Spark.HEART, 3, anim.x, -110f) }
            if (s.mode == Sprite.Mode.HELD || s.mode == Sprite.Mode.AIR) anim.lookAt((s.x - petX) / 90f, (s.z - s.up - 40f + 60f) / 90f)
            if (!s.idle || asleep || anim.beat >= 0f) continue
            when (random.nextInt(10)) {
                0, 1, 2, 3 -> s.go(home(s) + (random.nextFloat() - 0.5f) * 60f)
                4 -> { s.go(-home(s) + (random.nextFloat() - 0.5f) * 40f) }
                5 -> s.dance()
                6 -> if (!busy && sprites.none { it.mode == Sprite.Mode.ON_HEAD }) s.rideOn() else s.rest(2f)
                7 -> { s.cheer(); if (!busy) anim.bump(1.6f) }
                else -> { s.look(petX, -70f); s.rest(1.5f + random.nextFloat() * 2f) }
            }
        }
    }

    /** 앞쪽 양 끝에는 버튼이 있어서 앞에 사는 친구는 가운데에서 논다. */
    private fun home(s: Sprite) = (if (s.z > 0) 58f else 138f) * if (s.x >= 0) 1 else -1

    fun touch(x: Float, y: Float): Sprite? = sprites.sortedByDescending { it.z }.firstOrNull { it.hit(x, y) }
    fun cheer() = sprites.forEach { it.cheer() }

    private companion object {
        /** 펫보다 뒤에 하나, 앞에 둘. */
        val SPOTS = listOf(140f to -36f, -58f to 46f, 62f to 54f)
    }
}
