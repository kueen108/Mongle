package com.kokomasoft.mongle.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.BuddyPose
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.cloud
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawPlace
import com.kokomasoft.mongle.art.drawSouvenir
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Body
import com.kokomasoft.mongle.core.Doodle
import com.kokomasoft.mongle.core.DoodleReader
import com.kokomasoft.mongle.core.Dream
import com.kokomasoft.mongle.core.DreamBit
import com.kokomasoft.mongle.core.Dreams
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Souvenir
import com.kokomasoft.mongle.core.Vision
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** 꿈속을 나는 펫. 길이는 화면 너비 400 기준. */
class DreamFlight(private val dream: Dream, val tall: Float, /** 넓은 화면에서 양옆으로 더 보이는 하늘. */ val spill: Float = 0f) {
    var x = 200f; private set
    var y = tall * 0.62f; private set
    private var vx = 0f; private var vy = 0f
    var time = 0f; private set
    var aim: Offset? = null
    /** 지금까지 잡은 조각의 수와, 마지막으로 잡고 나서 흐른 시간. */
    var caught = 0; private set
    var since = 0f; private set
    var orbX = 460f + spill; private set
    var orbY = tall * 0.45f; private set
    private var orbAge = 0f
    class Mote(var x: Float, var y: Float, val vx: Float, val vy: Float, val size: Float, val hue: Int) { var age = 0f }
    val trail = ArrayList<Mote>()
    val waiting get() = caught < dream.bits.size && (caught == 0 || since > REST)
    val done get() = caught >= dream.bits.size && since > REST + 1.2f
    val tilt get() = (vx * 0.06f).coerceIn(-26f, 26f)
    val rise get() = (vy / 260f).coerceIn(-1f, 1f)

    /** 조각을 잡은 순간 true. */
    fun step(dt: Float): Boolean {
        time += dt; since += dt
        val a = aim
        val tx = a?.x ?: (200f + sin(time * 0.7f) * 46f); val ty = a?.y ?: (tall * 0.62f + sin(time * 1.1f) * 26f)
        val pull = if (a != null) 9f else 2.2f
        vx += ((tx - x) * pull - vx * 4.6f) * dt; vy += ((ty - y) * pull - vy * 4.6f) * dt
        x += vx * dt; y += vy * dt
        if ((time * 26f).toInt() != ((time - dt) * 26f).toInt()) trail += Mote(x + sin(time * 40f) * 22f, y + 20f, -vx * 0.15f + sin(time * 23f) * 18f, 26f + cos(time * 17f) * 12f, 4f + (time * 10f).toInt() % 4 * 1.6f, (time * 5f).toInt())
        val i = trail.iterator()
        while (i.hasNext()) { val m = i.next(); m.age += dt; m.x += m.vx * dt; m.y += m.vy * dt; if (m.age > 1.3f) i.remove() }
        if (!waiting) return false
        orbAge += dt
        // 오래 못 잡으면 조각이 스스로 다가온다.
        val shy = (orbAge / 7f).coerceIn(0f, 1f)
        val wantX = 200f + 118f * sin(orbAge * 0.8f + caught * 2f); val wantY = tall * (0.40f + 0.13f * sin(orbAge * 1.1f + caught))
        val ease = min(1f, 1.8f * dt)
        orbX += ((wantX + (x - wantX) * shy * shy) - orbX) * ease; orbY += ((wantY + (y - 40f - wantY) * shy * shy) - orbY) * ease
        if (orbAge < 0.7f || hypot(orbX - x, orbY - (y - 40f)) > 58f) return false
        repeat(16) { val r = it * PI.toFloat() / 8; trail += Mote(orbX, orbY, cos(r) * 130f, sin(r) * 130f, 8f, it) }
        caught++; since = 0f; orbAge = 0f; orbX = if (caught % 2 == 0) 460f + spill else -60f - spill; orbY = tall * 0.4f
        return true
    }

    companion object { const val REST = 3.6f }
}

private val SKIES = mapOf(
    null to listOf(0xFF3A3F86, 0xFF7C74C4, 0xFFF0B9D6),
    Vision.FOOD to listOf(0xFF8C5FB8, 0xFFFF9FB8, 0xFFFFE0B0),
    Vision.TRIP to listOf(0xFF2E6A9E, 0xFF74C4D8, 0xFFFFE9B8),
    Vision.BUDDY to listOf(0xFF4B58B4, 0xFF9FA8F2, 0xFFFFD2E4),
    Vision.OWNER to listOf(0xFF1E2458, 0xFF43408E, 0xFF9A70B8),
    Vision.FRIEND to listOf(0xFF4F7FC0, 0xFFA8D8EE, 0xFFFFE4EE),
    Vision.SKY to listOf(0xFF2B3174, 0xFF6A62B8, 0xFFFFB4A8),
).mapValues { (_, v) -> v.map { Color(it) } }

@Composable
fun DreamScreen(m: GameModel, pet: PetState, dream: Dream, insets: PaddingValues, running: Boolean = true, flight: DreamFlight? = null) {
    val spill = LocalSpill.current
    var tick by remember { mutableLongStateOf(0L) }
    var room by remember { mutableStateOf(flight) }
    var caught by remember { mutableIntStateOf(flight?.caught ?: 0) }
    var over by remember { mutableStateOf(flight?.done == true) }
    val bodies = remember(dream.day) { pet.buddies.associate { it.name to Body.of(it.ink) } }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            val f = room
            if (last != 0L && f != null && f.step(((now - last) / 1e9f).coerceAtMost(0.05f))) { caught = f.caught; m.gameSound(Sfx.DREAM); if (f.caught == dream.bits.size) m.dreamt() }
            if (f?.done == true) over = true
            last = now
            tick = now
        }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val k = 400f / size.width
                room?.aim = down.position * k + Offset(0f, 30f)
                while (true) { val e = awaitPointerEvent().changes.firstOrNull() ?: break; if (!e.pressed) break; room?.aim = e.position * k + Offset(0f, 30f); e.consume() }
                room?.aim = null
            }
        }) {
            tick
            val f = room ?: DreamFlight(dream, size.height / size.width * 400f, spill.toPx() / size.width * 400f).also { room = it }
            drawDream(pet, dream, f, bodies)
        }
        val bit = dream.bits.getOrNull(caught - 1)
        // 별자리 가운데 뜨는 이름
        AnimatedVisibility(bit?.vision == Vision.OWNER && pet.ownerName != null && !over, Modifier.align(Alignment.TopCenter), enter = fadeIn(androidx.compose.animation.core.tween(1200, 1400)), exit = fadeOut()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) { Spacer(Modifier.weight(0.335f)); CuteText(pet.ownerName.orEmpty(), 34, Color(0xFFFFF3C4)); Spacer(Modifier.weight(0.665f)) }
        }
        Column(Modifier.fillMaxWidth().padding(top = insets.calculateTopPadding() + 14.dp, start = 24.dp, end = 74.dp + LocalAside.current)) {
            CuteText(dream.title, 22, Color.White, maxLines = 1)
            Canvas(Modifier.size(150.dp, 26.dp)) {
                for (i in dream.bits.indices) drawStar(Offset((13f + i * 27f).dp.toPx(), size.height / 2), 9.dp.toPx(), if (i < caught) Color(0xFFFFE27A) else Color.White.copy(alpha = 0.28f))
            }
        }
        JellyButton({ m.closeDream() }, tr("살며시 나가기"), Modifier.align(Alignment.TopEnd).padding(top = insets.calculateTopPadding() + 10.dp, end = 14.dp + LocalAside.current).size(52.dp), radius = 26.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 24.dp, tint = Tone.Soft) }

        if (!over) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = insets.calculateBottomPadding() + 34.dp, start = 26.dp, end = 26.dp)) {
            androidx.compose.runtime.key(caught) {
                var shown by remember { mutableStateOf(!running) }
                LaunchedEffect(Unit) { shown = true }
                AnimatedVisibility(shown, enter = fadeIn() + scaleIn(initialScale = 0.8f)) {
                    Box(Modifier.fillMaxWidth().background(Color(0xFFFFFDF8).copy(alpha = 0.92f), RoundedCornerShape(26.dp)).padding(horizontal = 22.dp, vertical = 16.dp), contentAlignment = Alignment.Center) {
                        CuteText(bit?.line ?: tr("손가락으로 이끌어 꿈 조각을 잡아 보세요"), 18, align = TextAlign.Center)
                    }
                }
            }
        }
        AnimatedVisibility(over, Modifier.align(Alignment.BottomCenter), enter = fadeIn() + scaleIn(initialScale = 0.8f)) {
            Column(Modifier.padding(horizontal = 28.dp).padding(bottom = insets.calculateBottomPadding() + 34.dp).fillMaxWidth().card(28.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CuteText(tr("좋은 꿈이었어요"), 23)
                Spacer(Modifier.height(4.dp))
                CuteText(tr("깨어나면 {0}도 이 꿈을 기억할 거예요.", pet.name), 15, Tone.Soft, align = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                JellyButton({ m.closeDream() }, tr("살며시 나가기"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep) { CuteText(tr("살며시 나가기"), 18, maxLines = 1) }
            }
        }
    }
}

private fun DrawScope.drawDream(pet: PetState, dream: Dream, f: DreamFlight, bodies: Map<String, Body>) {
    val now = dream.bits.getOrNull(f.caught - 1)
    val before = dream.bits.getOrNull(f.caught - 2)
    val mix = (f.since / 1.1f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    val a = SKIES.getValue(before?.vision); val b = SKIES.getValue(now?.vision)
    val u = size.width / 400f
    drawRect(Brush.verticalGradient(List(3) { lerp(a[it], b[it], mix) }), Offset(-f.spill * u, 0f), Size(size.width + f.spill * u * 2, size.height))
    val t = f.time
    scale(u, u, Offset.Zero) {
        val tall = f.tall
        // 손을 따라 하늘 전체가 겹겹이 밀린다.
        val lean = (f.x - 200f) * -0.06f
        val sky = 400f + f.spill * 2
        for (i in 0 until (46 * sky / 400f).toInt()) {
            val x = i * 0.618f * sky + lean * (1 + i % 3); val y = (i * 61.7f) % (tall * 0.8f)
            val tw = 0.35f + 0.65f * abs(sin(t * (0.8f + i % 5 * 0.25f) + i))
            drawCircle(Color.White.copy(alpha = 0.75f * tw), 1f + i % 3 * 0.7f, Offset(x.mod(sky) - f.spill, y))
        }
        clouds(tall, t, 0, lean, f.spill)
        if (now != null) vision(now, f, mix, pet, bodies) else moon(tall, t, 1f)
        if (before != null && mix < 1f) vision(before, f, 1f - mix, pet, bodies, leaving = true)
        clouds(tall, t, 1, lean * 2f, f.spill)

        for (p in f.trail) { val k = 1f - p.age / 1.3f; drawStar(Offset(p.x, p.y), p.size * k, HUES[p.hue.mod(HUES.size)].copy(alpha = k)) }
        if (f.waiting) orb(Offset(f.orbX, f.orbY), t)
        rotate(f.tilt, Offset(f.x, f.y - 40f)) {
            drawPet(
                pet.species, pet.stage,
                PetPose(squash = -0.05f + 0.03f * sin(t * 3f), eyes = if (f.since < 1.6f && f.caught > 0) Eyes.SPARKLE else Eyes.HAPPY, mouth = if (f.since < 2f && f.caught > 0) Mouth.OPEN else Mouth.OMEGA, armL = 0.8f + 0.2f * sin(t * 6f), armR = 0.8f - 0.2f * sin(t * 6f), earSwing = -f.rise, tailSwing = sin(t * 5f), blush = 0.95f),
                Offset(f.x, f.y), 0.62f, Accessory.NIGHTCAP, pet.worn[Slot.NECK], null, shadow = false, form = pet.form,
            )
        }
        clouds(tall, t, 2, lean * 4f, f.spill)
    }
}

private val HUES = listOf(Color(0xFFFFF3B8), Color(0xFFFFC4DA), Color(0xFFBFE6FF), Color(0xFFE2D2FF), Color(0xFFFFFFFF))

private fun DrawScope.clouds(tall: Float, t: Float, layer: Int, lean: Float, spill: Float) {
    val c = Color.White.copy(alpha = listOf(0.16f, 0.34f, 0.80f)[layer])
    val k = listOf(1.5f, 2.3f, 3.6f)[layer]
    val v = listOf(5f, 11f, 22f)[layer]
    val wide = 640f + spill * 2
    for (i in 0 until ceil(listOf(5, 4, 6)[layer] * wide / 640f).toInt()) {
        val x = (i * 173f + 60f - t * v + lean).mod(wide) - 120f - spill
        val y = when (layer) { 0 -> tall * (0.12f + 0.15f * (i % 5)); 1 -> tall * (0.30f + 0.17f * (i % 4)); else -> tall * 0.985f + (i % 3) * 16f }
        cloud(Offset(x, y + sin(t * 0.6f + i) * 5f), k * (0.8f + i % 3 * 0.18f), c)
    }
}

private fun DrawScope.moon(tall: Float, t: Float, a: Float) {
    val o = Offset(292f, tall * 0.24f + sin(t * 0.8f) * 6f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF4C4).copy(alpha = 0.45f * a), Color(0x00FFF4C4)), o, 120f), 120f, o)
    drawCircle(Color(0xFFFFF1B8).copy(alpha = a), 52f, o)
    drawCircle(Color(0xFFF4DF98).copy(alpha = a), 9f, Offset(o.x - 18f, o.y - 12f)); drawCircle(Color(0xFFF4DF98).copy(alpha = a), 6f, Offset(o.x + 16f, o.y + 18f))
    // 자는 달
    for (s in listOf(-1f, 1f)) drawArc(Color(0xFFB08A4A).copy(alpha = a), 10f, 160f, false, Offset(o.x + s * 15f - 7f, o.y - 6f), Size(14f, 10f), style = Stroke(3f, cap = StrokeCap.Round))
}

/** 조각 하나가 불러온 꿈. [a]는 떠오른 정도. */
private fun DrawScope.vision(bit: DreamBit, f: DreamFlight, a: Float, pet: PetState, bodies: Map<String, Body>, leaving: Boolean = false) {
    val t = f.time; val tall = f.tall
    // 들어올 때는 아래에서 부풀어 오르고, 나갈 때는 위로 떠난다.
    val dy = if (leaving) -(1f - a) * 260f else (1f - a) * 260f
    fun grow(i: Int) = (a * 1.7f - i * 0.12f).coerceIn(0f, 1f).let { if (leaving) it else it * (1.45f - 0.45f * it) }
    when (bit.vision) {
        Vision.FOOD -> for (i in 0 until (9 * (560f + f.spill * 2) / 560f).toInt()) {
            val far = i % 3
            val x = (i * 131f + 30f - t * (10f + far * 9f)).mod(560f + f.spill * 2) - 80f - f.spill
            val y = tall * (0.16f + (i * 0.37f % 1f) * 0.56f) + sin(t * 1.2f + i * 2f) * 14f + dy
            rotate(sin(t * 0.8f + i) * 16f, Offset(x, y)) { drawFood(bit.food ?: pet.favorite, Offset(x, y), (58f + far * 44f) * grow(i % 5)) }
        }
        Vision.TRIP -> {
            val place = bit.place ?: return
            val r = 142f * grow(0); val o = Offset(200f, tall * 0.36f + dy + sin(t * 0.9f) * 8f)
            if (r > 4f) {
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f), Color(0x00FFFFFF)), o, r * 1.4f), r * 1.4f, o)
                clipPath(Path().apply { addOval(Rect(o, r)) }) {
                    // 유리구슬 속에 여행지가 통째로 들어 있다. drawPlace는 자리의 크기에 맞춰 그린다.
                    inset(o.x - r * 1.35f, o.y - r, size.width - o.x - r * 1.35f, size.height - o.y - r) { drawPlace(place); drawPlace(place, front = true) }
                }
                drawCircle(Color.White.copy(alpha = 0.85f), r, o, style = Stroke(5f))
                drawArc(Color.White.copy(alpha = 0.75f), 200f, 46f, false, Offset(o.x - r * 0.84f, o.y - r * 0.84f), Size(r * 1.68f, r * 1.68f), style = Stroke(9f, cap = StrokeCap.Round))
            }
            Souvenir.entries.filter { it.place == place }.forEachIndexed { i, s -> val p = Offset(if (i == 0) 66f else 334f, tall * (0.60f - i * 0.03f) + dy + sin(t * 1.4f + i * 2) * 12f); drawSouvenir(s, p, 74f * grow(2 + i)) }
        }
        Vision.BUDDY -> {
            val b = bodies[bit.buddy] ?: return
            val k = min(3.4f, 330f / (b.halfWidth * 2)) * grow(0)
            if (k > 0.05f) drawBuddy(b, BuddyPose(lean = 0.07f * sin(t * 1.6f), wave = 0.6f, time = t * 0.6f, step = t * 3.4f, lift = abs(sin(t * 3.4f)) * 5f, lookX = (f.x - 200f) / 200f, lookY = ((f.y - tall * 0.5f) / 200f).coerceIn(-1f, 1f), eyes = if (sin(t * 0.8f) > 0.6f) Eyes.HAPPY else Eyes.OPEN, arms = 1f, mouthOpen = 0.6f), Offset(200f, tall * 0.86f + dy), k, shadow = false)
        }
        Vision.FRIEND -> {
            val v = pet.friends.lastOrNull() ?: return
            val o = Offset(268f + sin(t * 0.7f) * 10f, tall * 0.44f + dy + sin(t) * 8f)
            val g = grow(0)
            cloud(Offset(o.x, o.y + 10f), 3.1f * g, Color.White.copy(alpha = 0.9f))
            if (g > 0.05f) drawPet(v.species, v.stage, PetPose(armR = 0.8f + 0.25f * sin(t * 11f), eyes = Eyes.HAPPY, mouth = Mouth.OPEN, mouthOpen = 0.7f, blush = 0.9f, tilt = 4f * sin(t * 2f)), Offset(o.x, o.y), 0.86f * g, v.worn[Slot.HAT], v.worn[Slot.NECK], v.worn[Slot.FACE], shadow = false, form = v.form)
            for (i in 0 until 4) { val q = (t * 0.4f + i * 0.25f) % 1f; drawHeart(Offset(o.x - 50f + i * 34f + sin(q * 9f) * 8f, o.y - 90f - q * 110f), 9f * g, Color(0xFFFF9FB4).copy(alpha = (1 - q) * a)) }
        }
        Vision.OWNER -> {
            val p = HEART.map { Offset(200f + it.x * 128f, tall * 0.345f + it.y * 122f + sin(t * 0.8f) * 5f) }
            val c = Offset(200f, tall * 0.34f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB4D0).copy(alpha = 0.34f * a), Color(0x00FFB4D0)), c, 210f), 210f, c)
            // 별이 하나씩 켜지고 선이 이어진다.
            val lit = if (leaving) p.size.toFloat() else f.since * 9f
            for (i in p.indices) {
                val k = (lit - i).coerceIn(0f, 1f); if (k <= 0f) continue
                val z = p[(i + 1) % p.size]
                val go = (lit - i - 0.5f).coerceIn(0f, 1f)
                drawLine(Color(0xFFFFF3C4).copy(alpha = 0.7f * a), p[i], Offset(p[i].x + (z.x - p[i].x) * go, p[i].y + (z.y - p[i].y) * go), 2.2f, StrokeCap.Round)
                val tw = 1f + 0.22f * sin(t * 5f + i * 1.7f)
                drawCircle(Color(0xFFFFF3C4).copy(alpha = 0.25f * a), 16f * k * tw, p[i])
                drawStar(p[i], 9.5f * k * tw, Color(0xFFFFF6D0).copy(alpha = a))
            }
        }
        Vision.SKY -> {
            moon(tall, t, a)
            for (i in 0 until 5) {
                val q = (t * 0.34f + i * 0.21f) % 1f
                val o = Offset(430f - q * 520f + i * 30f, tall * (0.06f + i * 0.09f) + q * 230f)
                val e = Offset(o.x + 74f, o.y - 33f); val k = sin(q * PI.toFloat()) * a
                drawLine(Brush.linearGradient(listOf(Color(0xFFFFF6D0).copy(alpha = k), Color(0x00FFF6D0)), o, e), o, e, 5f, StrokeCap.Round)
                drawStar(o, 11f, Color(0xFFFFF6D0).copy(alpha = k))
            }
        }
    }
}

private val HEART = DoodleReader.resample(DoodleReader.outline(Doodle.HEART), true, 16)

private fun DrawScope.orb(o: Offset, t: Float) {
    val r = 25f + 2f * sin(t * 4f)
    drawCircle(Brush.radialGradient(listOf(Color(0xCCFFF6C8), Color(0x00FFF6C8)), o, r * 2.4f), r * 2.4f, o)
    drawCircle(Color.White.copy(alpha = 0.35f), r, o)
    drawCircle(Color.White.copy(alpha = 0.95f), r, o, style = Stroke(2.6f))
    rotate(sin(t * 2f) * 14f, o) { drawStar(o, r * 0.62f, Color(0xFFFFD65C)) }
    drawCircle(Color.White, 3.4f, Offset(o.x - r * 0.45f, o.y - r * 0.5f))
}

/** 잠든 펫 위에 떠오른 꿈 풍선. 누르면 꿈속으로 들어간다. */
@Composable
fun DreamBubble(m: GameModel, modifier: Modifier) = Box(modifier) {
    JellyButton({ m.openDream() }, tr("꿈속 들여다보기"), Modifier.graphicsLayer { m.anim.frame; val s = 1f + 0.02f * sin(m.anim.time * 1.6f); scaleX = s; scaleY = s }, Color(0xFFFFFFFF), Color(0xFFBFB2E8), 30.dp, padding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(74.dp, 44.dp)) {
                m.anim.frame
                val t = m.anim.time
                cloud(Offset(size.width * 0.5f, size.height * 0.62f), size.width / 62f, Color(0xFFE8E2FB))
                val i = (t / 2.2f).toInt() % 3; val q = (t / 2.2f) % 1f
                val k = sin(q * PI.toFloat()).coerceAtLeast(0f)
                val o = Offset(size.width / 2, size.height * (0.56f - 0.08f * q))
                when (i) { 0 -> drawStar(o, 15.dp.toPx() * k, Color(0xFFFFCB52)); 1 -> drawHeart(o, 13.dp.toPx() * k, Color(0xFFFF8E9E)); else -> m.pet?.let { drawFood(it.favorite, o, 30.dp.toPx() * k) } }
            }
            CuteText(tr("꿈속 들여다보기"), 14, maxLines = 1)
        }
    }
}
