package com.kokomasoft.mongle.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.core.Act
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Mood
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** 욕조 거품 위로 얼굴이 보이도록 띄우는 높이. */
const val BATH_LIFT = 64f

enum class Spark { HEART, NOTE, CRUMB, BUBBLE, STAR, ZZZ, SWEAT }

/** 위치 단위는 펫 좌표(몸 너비 약 160), 원점은 방석 가운데 바닥. */
class Particle(val kind: Spark, var x: Float, var y: Float, var vx: Float, var vy: Float, val life: Float, val size: Float, val spin: Float) {
    var age = 0f
    val alpha get() = min(1f, (life - age) / (life * 0.4f)).coerceIn(0f, 1f) * min(1f, age / 0.08f)
}

/**
 * 펫의 움직임. 용수철 두 개(몸의 눌림, 귀의 흔들림)를 물리로 돌려서
 * 어떤 동작이든 끝에 말랑한 출렁임이 남는다.
 */
class PetAnimator(private val random: Random = Random.Default) {
    /** 그릴 것이 바뀔 때마다 증가한다. Canvas는 이 값만 읽으면 다시 그려진다. */
    var frame by mutableStateOf(0L)
        private set

    var pose = PetPose(); private set
    var x = 0f; private set
    var time = 0f; private set
    val particles = ArrayList<Particle>()

    var mood = Mood.CALM
    var sleeping = false
    var bathing = false
    var talking = false
    var dirt = 0f
    /** 쓰다듬는 손가락. 시선이 따라가고 눈을 감고 좋아한다. */
    var petting = false
    /** 홈 화면에 나가 있을 때. 어디로 갈지는 밖에서 정하므로 스스로 돌아다니지 않는다. */
    var roaming = false
    /** 양옆에서 눌린 정도. 1이면 꽉 끼어 위로 길쭉해진다. */
    var pinch = 0f
    private var pinned = 0f

    private var squash = 0f
    private var squashV = 0f
    private var ear = 0f
    private var earV = 0f
    private var lookX = 0f
    private var lookY = 0f
    private var gazeX = 0f
    private var gazeY = 0f
    private var nextGaze = 1f
    private var nextBlink = 2f
    private var blinkT = 1f
    private var nextIdle = 5f
    private var targetX = 0f
    private var hopT = 1f
    private var hopHigh = 0f
    private var hopFrom = 0f
    private var hopTo = 0f
    private var clip = Clip.NONE
    private var clipT = 0f
    private var hopsLeft = 0
    private var emotion: Mood? = null
    private var emotionLeft = 0f
    private var sparkClock = 0f
    private var petAmount = 0f

    /** 지금 입으로 들어가는 음식과 0..1 진행도. */
    var eating: Food? = null; private set
    var eatT = 0f; private set

    private enum class Clip(val seconds: Float) { NONE(0f), WAVE(1.6f), WIGGLE(1.3f), NOD(1.0f), REFUSE(1.0f), YAWN(1.8f) }

    fun act(a: Act) {
        when (a) {
            Act.NONE -> Unit
            Act.HOP -> { hopsLeft = 3; startHop(x, 34f) }
            Act.WIGGLE -> start(Clip.WIGGLE)
            Act.WAVE -> start(Clip.WAVE)
            Act.NOD -> start(Clip.NOD)
        }
    }

    fun feel(m: Mood, seconds: Float = 4f) { emotion = m; emotionLeft = seconds }

    fun refuse() { feel(Mood.SULKY, 1.4f); start(Clip.REFUSE) }

    fun eat(f: Food) { eating = f; eatT = 0f; targetX = x }

    fun poke() {
        squashV += 3.4f
        earV += 5f
        if (!sleeping) burst(Spark.HEART, 1, 0f, -110f)
    }

    fun celebrate() {
        feel(Mood.EXCITED, 3f)
        act(Act.HOP)
        burst(Spark.STAR, 9, 0f, -70f)
    }

    fun burst(kind: Spark, count: Int, px: Float, py: Float) = repeat(count) {
        if (particles.size > 70) return@repeat
        val s = random.nextFloat() * 2 - 1
        particles += when (kind) {
            Spark.HEART -> Particle(kind, px + s * 46f, py, s * 14f, -46f - random.nextFloat() * 22f, 1.5f, 8f + random.nextFloat() * 6f, s * 16f)
            Spark.NOTE -> Particle(kind, px + s * 40f, py, s * 16f, -36f, 1.7f, 12f, s * 14f)
            Spark.CRUMB -> Particle(kind, px + s * 12f, py, s * 95f, -18f - random.nextFloat() * 26f, 0.5f, 2.2f + random.nextFloat() * 1.8f, 0f)
            Spark.BUBBLE -> Particle(kind, px + s * 30f, py + s * 14f, s * 16f, -26f - random.nextFloat() * 30f, 1.8f, 6f + random.nextFloat() * 9f, 0f)
            Spark.STAR -> Particle(kind, px + s * 70f, py - random.nextFloat() * 60f, s * 50f, -30f - random.nextFloat() * 30f, 1.0f, 8f + random.nextFloat() * 6f, s * 60f)
            Spark.ZZZ -> Particle(kind, px, py, 11f, -20f, 2.8f, 15f, 8f)
            Spark.SWEAT -> Particle(kind, px + s * 60f, py, s * 20f, -20f, 0.8f, 7f, 0f)
        }
    }

    private fun start(c: Clip) { clip = c; clipT = 0f }

    private fun startHop(to: Float, high: Float) {
        hopFrom = x; hopTo = to; hopHigh = high; hopT = 0f
        squashV -= 2.2f
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        time += dt

        if (emotionLeft > 0f) { emotionLeft -= dt; if (emotionLeft <= 0f) emotion = null }
        val feel = emotion ?: mood

        idle(dt, feel)

        // 폴짝 뛰어 이동한다. 걷는 대신 통통 튀는 것이 이 몸에 어울린다.
        var lift = 0f
        if (hopT < 1f) {
            hopT = min(1f, hopT + dt / (0.30f + hopHigh * 0.004f))
            lift = sin(hopT * PI.toFloat()) * hopHigh
            x = hopFrom + (hopTo - hopFrom) * hopT
            if (hopT >= 1f) {
                squashV += 1.9f + hopHigh * 0.04f
                earV -= hopHigh * 0.12f
                if (hopsLeft > 0 && --hopsLeft > 0) startHop(x, hopHigh)
            }
        } else if (abs(targetX - x) > 3f && !sleeping && !bathing && eating == null && squash < 0.06f) {
            val d = (targetX - x).coerceIn(-26f, 26f)
            startHop(x + d, 13f)
        }

        squashV += (-150f * squash - 11f * squashV) * dt
        squash += squashV * dt
        earV += (-90f * ear - 6f * earV) * dt
        ear += earV * dt

        val gx = if (hopT < 1f) ((hopTo - hopFrom) / 26f).coerceIn(-1f, 1f) else gazeX
        lookX = ease(lookX, gx, 9f, dt)
        lookY = ease(lookY, gazeY, 9f, dt)
        petAmount = ease(petAmount, if (petting) 1f else 0f, 8f, dt)

        nextBlink -= dt
        if (nextBlink <= 0f) { blinkT = 0f; nextBlink = 1.8f + random.nextFloat() * 3.6f }
        blinkT = min(1f, blinkT + dt / 0.17f)

        pose = compose(feel, lift, dt)

        val each = particles.iterator()
        while (each.hasNext()) {
            val p = each.next()
            p.age += dt
            if (p.kind == Spark.CRUMB) p.vy += 260f * dt
            p.x += (p.vx + if (p.kind == Spark.HEART || p.kind == Spark.BUBBLE || p.kind == Spark.ZZZ) sin(p.age * 5f) * 9f else 0f) * dt
            p.y += p.vy * dt
            if (p.age >= p.life) each.remove()
        }
        frame++
    }

    private fun idle(dt: Float, feel: Mood) {
        sparkClock += dt
        if (sleeping) {
            targetX = 0f
            if (abs(x) > 0.5f && hopT >= 1f) x = ease(x, 0f, 6f, dt)
            if (sparkClock > 1.7f) { sparkClock = 0f; burst(Spark.ZZZ, 1, 46f, -96f) }
            return
        }
        if (bathing) {
            targetX = 0f
            if (hopT >= 1f) x = ease(x, 0f, 8f, dt)
        }
        if (petting && sparkClock > 0.28f) { sparkClock = 0f; burst(Spark.HEART, 1, x, -104f) }
        nextGaze -= dt
        if (nextGaze <= 0f && !petting) {
            gazeX = if (random.nextInt(3) == 0) 0f else random.nextFloat() * 1.8f - 0.9f
            gazeY = random.nextFloat() * 0.9f - 0.5f
            nextGaze = 0.9f + random.nextFloat() * 2.6f
        }
        nextIdle -= dt
        if (roaming || pinch > 0.3f) return
        if (nextIdle > 0f || eating != null || bathing || petting || talking || clip != Clip.NONE) return
        nextIdle = 3.2f + random.nextFloat() * 4.5f
        when (feel) {
            Mood.SLEEPY -> start(Clip.YAWN)
            Mood.SAD, Mood.SULKY -> burst(Spark.SWEAT, 1, x, -80f)
            else -> when (random.nextInt(6)) {
                0, 1 -> targetX = random.nextFloat() * 120f - 60f
                2 -> { start(Clip.WIGGLE); burst(Spark.NOTE, 2, x, -110f) }
                3 -> { hopsLeft = 2; startHop(x, 18f) }
                4 -> earV += 5f
                else -> targetX = 0f
            }
        }
    }

    private fun compose(feel: Mood, lift: Float, dt: Float): PetPose {
        val breath = sin(time * (if (sleeping) 1.5f else 2.6f)) * (if (sleeping) 0.022f else 0.013f)
        val blink = if (blinkT < 1f) sin(blinkT * PI.toFloat()) else 0f
        val tail = sin(time * if (feel == Mood.HAPPY || feel == Mood.EXCITED || petting) 9f else 2.6f)
        val base = PetPose(
            squash = squash.coerceIn(-0.28f, 0.34f) + breath,
            lift = lift + if (bathing) BATH_LIFT else 0f,
            lookX = lookX, lookY = lookY, blink = blink,
            earSwing = ear.coerceIn(-1.6f, 1.6f), tailSwing = tail, dirt = dirt,
        )
        if (sleeping) {
            return base.copy(squash = base.squash + 0.10f, lookX = 0f, lookY = 0.3f, eyes = Eyes.CLOSED, mouth = Mouth.SMILE, blush = 0.75f)
        }

        var p = when (feel) {
            Mood.CALM -> base
            Mood.HAPPY -> base.copy(eyes = if (sin(time * 0.9f) > 0.72f) Eyes.HAPPY else Eyes.OPEN, mouth = Mouth.OMEGA, blush = 0.75f)
            Mood.EXCITED -> base.copy(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, mouthOpen = 0.8f + 0.2f * sin(time * 8f), armL = 0.9f + 0.12f * sin(time * 11f), armR = 0.9f - 0.12f * sin(time * 11f), blush = 0.85f)
            Mood.SHY -> base.copy(eyes = Eyes.HAPPY, mouth = Mouth.OMEGA, blush = 1f, tilt = 2.5f * sin(time * 3f))
            Mood.CURIOUS -> base.copy(mouth = Mouth.SMALL_O, mouthOpen = 0.35f, tilt = 6f, lookY = -0.6f)
            Mood.SLEEPY -> base.copy(blink = maxOf(blink, 0.5f + 0.16f * sin(time * 1.3f)), mouth = Mouth.SMILE, lookY = 0.5f)
            Mood.SAD -> base.copy(eyes = Eyes.SAD, mouth = Mouth.FROWN, squash = base.squash + 0.05f, lookY = 0.4f)
            Mood.SULKY -> base.copy(eyes = Eyes.SULK, mouth = Mouth.PUFF, lookX = 0.7f, blush = 0.85f)
        }
        if (talking) p = p.copy(mouth = Mouth.OPEN, mouthOpen = 0.25f + 0.55f * abs(sin(time * 9f)))
        if (petAmount > 0.35f) {
            p = p.copy(eyes = Eyes.HAPPY, mouth = Mouth.OMEGA, blush = 1f, squash = p.squash + 0.05f * petAmount, tilt = 4f * sin(time * 5f) * petAmount, armL = 0f, armR = 0f)
        }
        if (pinch > 0.02f) {
            val k = pinch.coerceIn(0f, 1.25f)
            pinned += dt
            // 처음엔 버둥거리다가, 오래 끼어 있으면 포근해한다.
            val calm = pinned > 4f
            p = p.copy(squash = p.squash - 0.40f * k, lift = p.lift * (1f - 0.7f * k), tilt = if (calm) 1.5f * sin(time * 1.6f) else 3.5f * sin(time * 15f) * k, earSwing = p.earSwing - 0.8f * k)
            if (k > 0.35f) p = p.copy(eyes = if (calm) Eyes.HAPPY else Eyes.SQUEEZE, mouth = if (calm) Mouth.OMEGA else Mouth.PUFF, armL = if (calm) 0f else 0.55f + 0.35f * sin(time * 17f), armR = if (calm) 0f else 0.55f - 0.35f * sin(time * 17f), blush = 1f, lookX = 0f)
            if (k > 0.4f) x += (0f - x) * min(1f, 8f * dt)
        } else pinned = 0f
        if (bathing) p = p.copy(eyes = if (petting) Eyes.SQUEEZE else Eyes.HAPPY, mouth = Mouth.OPEN, mouthOpen = 0.45f)

        eating?.let {
            eatT += dt / 2.4f
            p = when {
                eatT < 0.22f -> p.copy(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, mouthOpen = 1f, lookX = 0f, lookY = -0.8f, armL = 0.7f, armR = 0.7f, tilt = 0f)
                eatT < 0.90f -> {
                    val q = abs(sin(eatT * 34f))
                    if (sparkClock > 0.16f) { sparkClock = 0f; burst(Spark.CRUMB, 2, x, -26f) }
                    p.copy(eyes = Eyes.HAPPY, mouth = Mouth.CHEW, mouthOpen = q, squash = p.squash + 0.035f * q, armL = 0f, armR = 0f, tilt = 0f, blush = 0.9f)
                }
                else -> { eating = null; burst(Spark.HEART, 4, x, -100f); squashV += 2f; feel(Mood.HAPPY, 2.5f); p }
            }
        }

        if (clip != Clip.NONE) {
            clipT += dt
            val t = clipT / clip.seconds
            val fade = min(1f, min(t, 1f - t) * 5f).coerceAtLeast(0f)
            p = when (clip) {
                Clip.WAVE -> p.copy(armR = (0.85f + 0.2f * sin(clipT * 16f)) * fade, tilt = -3f * fade)
                Clip.WIGGLE -> p.copy(tilt = 7f * sin(clipT * 13f) * fade, squash = p.squash + 0.03f * abs(sin(clipT * 13f)), eyes = if (p.eyes == Eyes.OPEN) Eyes.HAPPY else p.eyes)
                Clip.NOD -> p.copy(squash = p.squash + 0.07f * abs(sin(clipT * 7f)) * fade, lookY = 0.9f * abs(sin(clipT * 7f)))
                Clip.REFUSE -> p.copy(lookX = sin(clipT * 18f) * fade, tilt = 4f * sin(clipT * 18f) * fade, eyes = Eyes.SQUEEZE, mouth = Mouth.PUFF)
                Clip.YAWN -> p.copy(eyes = Eyes.CLOSED, mouth = Mouth.OPEN, mouthOpen = 0.9f * fade, squash = p.squash - 0.06f * fade)
                Clip.NONE -> p
            }
            if (t >= 1f) clip = Clip.NONE
        }
        return p
    }

    /** 부딪히거나 튕길 때 몸을 출렁이게 한다. */
    fun bump(power: Float) { squashV += power; earV += power * 1.6f }

    fun yawn() = start(Clip.YAWN)

    fun lookAt(dx: Float, dy: Float) { gazeX = dx.coerceIn(-1f, 1f); gazeY = dy.coerceIn(-1f, 1f); nextGaze = 1.4f }

    private fun ease(a: Float, b: Float, speed: Float, dt: Float) = a + (b - a) * (1f - exp(-speed * dt))
}
