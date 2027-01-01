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

/** 음표의 색. */
val NOTE_COLORS = listOf(0xFF8C7BD8, 0xFFFF7F93, 0xFFFFB03A, 0xFF4FB286, 0xFF4BA3E3)

/** Held this long (seconds), the pet falls asleep in the hand. */
const val HUG_SLEEP = 24f

/** 위치 단위는 펫 좌표(몸 너비 약 160), 원점은 방석 가운데 바닥. */
class Particle(val kind: Spark, var x: Float, var y: Float, var vx: Float, var vy: Float, val life: Float, val size: Float, val spin: Float) {
    var age = 0f
    var tint = 0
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
    /** 볼이나 귀를 잡아 늘인 몸. */
    val taffy = Taffy()


    /** 부르고 있는 노래와, 어디까지 불렀는지(초). */
    var show: Synth.Show? = null; private set
    var showT = 0f; private set
    private var sungNow = -1
    /** 무대 조명. 노래하는 동안 방이 어두워지고 펫에게 빛이 모인다. */
    var glow = 0f; private set
    var lights = false
    /** 보호자의 콧노래를 듣는 중이면 지금 들리는 음높이(0..1), 조용하면 음수. */
    var hearing: Float? = null
    private var heardHigh = 0.5f
    /** 전주부터 센 박자. 부르고 있지 않으면 음수. */
    val beat get() = show?.let { showT * 1000f / it.beat } ?: -1f
    /** 친구들이 함께 부르는 부분인지. */
    val chorus get() = show?.let { showT * 1000f >= it.chorus && showT * 1000f < it.sung.last().let { s -> s.at + s.long } } ?: false

    fun sing(s: Synth.Show?) { show = s; showT = 0f; sungNow = -1; if (s != null) { clip = Clip.NONE; hopsLeft = 0; targetX = 0f } }
    /** 실제로 소리 난 자리에 맞춘다. 조금 어긋난 것은 스르르 따라붙는다. */
    fun hearAt(ms: Int) { val t = ms / 1000f; showT = if (abs(t - showT) > 0.12f) t else showT + (t - showT) * 0.08f }

    /** Held still in the owner's hand. [hugT] is for how long, [warm] how dark and warm the room has become. */
    var hugging = false; private set
    var hugT = 0f; private set
    var warm = 0f; private set
    /** Rises with each heartbeat and falls right after. */
    var pulse = 0f; private set
    private var heart = 0f
    /** Set at each heartbeat; whoever reads it plays it. */
    var thump = false

    fun hug(on: Boolean) { if (on == hugging) return; hugging = on; if (on) { hugT = 0f; heart = 0.7f; petting = false; hopsLeft = 0; clip = Clip.NONE; targetX = x; squashV += 1.2f } }

    /** Beats per second. Fast at first, slower the longer it is held, slowest in sleep. */
    private val rate get() = if (sleeping) 0.82f else 1.62f - 0.72f * (hugT / HUG_SLEEP).coerceIn(0f, 1f)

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
            Spark.NOTE -> Particle(kind, px + s * 40f, py, s * 16f, -36f, 1.7f, 12f, s * 14f).apply { tint = if (show == null) 0 else random.nextInt(NOTE_COLORS.size) }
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
        } else if (!taffy.active && abs(targetX - x) > 3f && !sleeping && !bathing && eating == null && squash < 0.06f) {
            val d = (targetX - x).coerceIn(-26f, 26f)
            startHop(x + d, 13f)
        }

        squashV += (-150f * squash - 11f * squashV) * dt
        squash += squashV * dt
        earV += (-90f * ear - 6f * earV) * dt
        ear += earV * dt

        taffy.step(dt)
        warm = ease(warm, if (hugging) 1f else 0f, if (hugging) 1.6f else 2.6f, dt)
        if (hugging) {
            hugT += dt; heart += dt * rate
            if (heart >= 1f) { heart -= 1f; thump = true; if (hugT > 2f && !sleeping && random.nextInt(2) == 0) burst(Spark.HEART, 1, x, -112f) }
        }
        // Lub, then a softer dub.
        pulse = if (!hugging) ease(pulse, 0f, 6f, dt) else { val s = heart / rate; exp(-9f * s) * min(1f, s / 0.03f) + if (s > 0.19f) 0.6f * exp(-9f * (s - 0.19f)) else 0f }
        glow = ease(glow, if (lights) 1f else 0f, 3f, dt)
        if (show != null) { showT += dt; x = ease(x, 0f, 4f, dt) }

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
        if (hugging) { targetX = x; return }
        if (roaming || pinch > 0.3f || taffy.active || show != null || hearing != null) return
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
            return base.copy(squash = base.squash + 0.10f + 0.022f * pulse * warm, lookX = 0f, lookY = 0.3f, eyes = Eyes.CLOSED, mouth = Mouth.SMILE, blush = 0.75f)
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
        if (hugging) {
            // First it looks up in surprise, then melts, then its eyes close.
            val melt = ((hugT - 1.2f) / 2f).coerceIn(0f, 1f); val drowsy = hugT > HUG_SLEEP * 0.55f
            p = p.copy(eyes = if (melt < 0.3f) Eyes.SPARKLE else if (drowsy) Eyes.CLOSED else Eyes.HAPPY, mouth = if (drowsy) Mouth.SMILE else Mouth.OMEGA, mouthOpen = 0f, blush = 1f, blink = 0f, squash = p.squash + 0.07f * melt + 0.030f * pulse, tilt = 2.4f * sin(time * 1.1f) * melt, armL = 0.25f * melt, armR = 0.25f * melt, lookX = 0f, lookY = -0.5f * (1f - melt))
        }
        hearing?.let { h ->
            // 귀를 쫑긋하고, 들리는 음을 따라 몸이 늘었다 줄었다 한다.
            if (h >= 0f) heardHigh = ease(heardHigh, h, 10f, dt)
            val on = h >= 0f
            p = p.copy(eyes = Eyes.SPARKLE, mouth = if (on) Mouth.SMALL_O else Mouth.OMEGA, mouthOpen = 0.35f, earSwing = p.earSwing - 0.5f + if (on) 0.35f * sin(time * 9f) else 0f, squash = p.squash - if (on) 0.10f * (heardHigh - 0.3f) else 0f, tilt = 5f * sin(time * 2.1f), blush = 0.9f)
        }
        show?.let { p = singing(it, p) }
        if (pinch > 0.02f) {
            val k = pinch.coerceIn(0f, 1.25f)
            pinned += dt
            // 처음엔 버둥거리다가, 오래 끼어 있으면 포근해한다.
            val calm = pinned > 4f
            p = p.copy(squash = p.squash - 0.40f * k, lift = p.lift * (1f - 0.7f * k), tilt = if (calm) 1.5f * sin(time * 1.6f) else 3.5f * sin(time * 15f) * k, earSwing = p.earSwing - 0.8f * k)
            if (k > 0.35f) p = p.copy(eyes = if (calm) Eyes.HAPPY else Eyes.SQUEEZE, mouth = if (calm) Mouth.OMEGA else Mouth.PUFF, armL = if (calm) 0f else 0.55f + 0.35f * sin(time * 17f), armR = if (calm) 0f else 0.55f - 0.35f * sin(time * 17f), blush = 1f, lookX = 0f)
            if (k > 0.4f) x += (0f - x) * min(1f, 8f * dt)
        } else pinned = 0f
        if (taffy.held) {
            // 조금 늘어나면 어리둥절하다가, 많이 늘어나면 눈을 꼭 감고 버틴다.
            val k = taffy.reach.coerceIn(0f, 1f)
            p = p.copy(eyes = if (k > 0.55f) Eyes.SQUEEZE else Eyes.OPEN, blink = if (k > 0.55f) p.blink else 0f, mouth = if (k > 0.3f) Mouth.PUFF else Mouth.SMALL_O, mouthOpen = 0.3f, blush = 1f, tilt = 1.6f * sin(time * 21f) * k, armL = 0.35f * k + 0.3f * k * sin(time * 19f), armR = 0.35f * k - 0.3f * k * sin(time * 19f))
        } else if (taffy.active) p = p.copy(eyes = Eyes.DIZZY, mouth = Mouth.OPEN, mouthOpen = 0.6f, blush = 1f)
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

    /** 악보에 맞춰 입을 벌리고, 박자에 맞춰 몸을 흔든다. */
    private fun singing(s: Synth.Show, from: PetPose): PetPose {
        val ms = (showT * 1000f).toInt()
        val b = beat; val whole = kotlin.math.floor(b); val tap = b - whole
        // 박마다 통 하고 눌렸다가 펴진다.
        val bob = exp(-5f * tap) * sin(tap * 9f)
        val side = (if (whole.toInt() % 2 == 0) 1f else -1f) * sin(min(1f, tap * 1.6f) * PI.toFloat() / 2f) + (if (whole.toInt() % 2 == 0) -1f else 1f) * (1f - sin(min(1f, tap * 1.6f) * PI.toFloat() / 2f))
        var p = from.copy(squash = from.squash + 0.07f * bob, tilt = 5.5f * side, earSwing = from.earSwing + 0.5f * side, eyes = Eyes.HAPPY, mouth = Mouth.OMEGA, blush = 1f, lookX = 0f, lookY = 0f, armL = 0f, armR = 0f)
        val k = s.sung.indexOfLast { it.at <= ms }
        val n = s.sung.getOrNull(k)
        if (n == null) return p
        if (k != sungNow) {
            sungNow = k
            if (ms < n.at + n.long) burst(Spark.NOTE, if (chorus) 2 else 1, x + (if (k % 2 == 0) 46f else -46f), -60f - 60f * n.high)
        }
        val t = (ms - n.at) / 1000f; val left = (n.at + n.long - ms) / 1000f
        if (left > -0.04f) {
            val open = min(1f, t / 0.06f) * min(1f, (left + 0.04f) / 0.08f).coerceAtLeast(0f)
            val held = n.long > s.beat * 1.4f
            val reach = if (held) min(1f, t / 0.35f) * open else 0.35f * n.high * open
            p = p.copy(mouth = Mouth.OPEN, mouthOpen = (0.30f + 0.45f * n.high + if (held) 0.2f else 0f) * open, squash = p.squash - (0.04f + 0.13f * n.high) * open, eyes = if (held || n.high > 0.75f) Eyes.HAPPY else Eyes.OPEN, blink = 0f, armL = reach, armR = reach, lookY = -0.4f * n.high)
        } else if (ms > s.sung.last().let { it.at + it.long }) p = p.copy(armL = 1f, armR = 1f, mouth = Mouth.OPEN, mouthOpen = 0.8f, eyes = Eyes.HAPPY)
        return p
    }

    /** 부딪히거나 튕길 때 몸을 출렁이게 한다. */
    fun bump(power: Float) { squashV += power; earV += power * 1.6f }

    fun yawn() = start(Clip.YAWN)

    fun lookAt(dx: Float, dy: Float) { gazeX = dx.coerceIn(-1f, 1f); gazeY = dy.coerceIn(-1f, 1f); nextGaze = 1.4f }

    private fun ease(a: Float, b: Float, speed: Float, dt: Float) = a + (b - a) * (1f - exp(-speed * dt))
}
