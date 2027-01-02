package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawGlyph
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** 간식 받기의 규칙. 화면 좌표는 0..1 가로, 0..1 세로. */
class CatchGame(private val random: Random = Random.Default) {
    class Drop(val food: Food?, val x: Float, var y: Float, val speed: Float, val spin: Float)
    class Pop(val x: Float, val y: Float, val good: Boolean, var age: Float = 0f)

    val drops = ArrayList<Drop>()
    val pops = ArrayList<Pop>()
    var petX = 0.5f; private set
    var target = 0.5f
    var velocity = 0f; private set
    var score = 0; private set
    var combo = 0; private set
    var left = SECONDS; private set
    var stun = 0f; private set
    var gulp = 0f; private set
    val over get() = left <= 0f
    private var nextDrop = 0.4f

    /** 이번 프레임에 난 소리를 돌려준다. */
    fun step(dtRaw: Float): Sfx? {
        if (over) return null
        val dt = dtRaw.coerceIn(0f, 0.05f)
        left -= dt
        stun = maxOf(0f, stun - dt)
        gulp = maxOf(0f, gulp - dt)
        val before = petX
        if (stun <= 0f) petX += (target.coerceIn(0.12f, 0.88f) - petX) * (1f - exp(-13f * dt))
        if (dt > 0f) velocity = (petX - before) / dt

        val hard = 1f - left / SECONDS
        nextDrop -= dt
        if (nextDrop <= 0f) {
            nextDrop = 0.78f - 0.36f * hard
            val burr = random.nextFloat() < 0.16f + 0.14f * hard
            drops += Drop(if (burr) null else Food.entries[random.nextInt(Food.entries.size)], 0.1f + random.nextFloat() * 0.8f, -0.06f, 0.30f + 0.24f * hard + random.nextFloat() * 0.08f, random.nextFloat() * 160f - 80f)
        }
        var sound: Sfx? = null
        val i = drops.iterator()
        while (i.hasNext()) {
            val d = i.next()
            d.y += d.speed * dt
            if (d.y in CATCH_TOP..CATCH_BOTTOM && abs(d.x - petX) < 0.135f) {
                i.remove()
                if (d.food == null) {
                    stun = 0.8f; combo = 0; score = maxOf(0, score - 2); sound = Sfx.OUCH
                } else {
                    combo++; score += if (combo >= 5) 2 else 1; gulp = 0.25f; sound = Sfx.CATCH
                }
                pops += Pop(d.x, d.y, d.food != null)
            } else if (d.y > 0.93f) {
                i.remove()
                if (d.food != null) combo = 0
            }
        }
        pops.forEach { it.age += dt }
        pops.removeAll { it.age > 0.6f }
        return sound
    }

    companion object {
        const val SECONDS = 30f
        const val CATCH_TOP = 0.66f
        const val CATCH_BOTTOM = 0.76f
    }
}

@Composable
fun GameScreen(m: GameModel, pet: PetState, game: Game, insets: PaddingValues, running: Boolean = true) = when (game) {
    Game.SPARK -> SparkScreen(m, pet, insets, running = running)
    Game.MERGE -> MergeScreen(m, pet, insets, running = running)
    Game.SLED -> SledScreen(m, pet, insets, running = running)
    Game.CATCH -> CatchScreen(m, pet, insets, running = running)
    Game.JUMP -> JumpScreen(m, pet, insets, running = running)
    Game.MATCH -> MatchScreen(m, pet, insets, running = running)
    Game.SEEK -> SeekScreen(m, pet, insets, running = running)
    Game.BEAT -> BeatScreen(m, pet, insets, running = running)
    Game.CHAM -> ChamScreen(m, pet, insets, running = running)
    Game.TOWER -> TowerScreen(m, pet, insets, running = running)
}

@Composable
fun CatchScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: CatchGame = remember { CatchGame() }, running: Boolean = true) = GameShell(
    m, pet, Game.CATCH, insets, running,
    how = tr("화면을 누른 채 좌우로 움직여\n떨어지는 간식을 받아 주세요.\n밤송이는 따가우니 조심!"),
    score = { game.score }, over = { game.over },
    status = { if (game.combo >= 5) tr("연속 {0}! 점수 두 배", game.combo) else tr("남은 시간 {0}초", kotlin.math.ceil(game.left.coerceAtLeast(0f)).toInt()) },
    gauge = { game.left / CatchGame.SECONDS }, step = game::step, aim = { game.target = it },
) { time ->
    drawSky(time)
    drawGame(pet, game, time)
}

/** What the finger did, for games that are played by drawing. */
enum class Hand { DOWN, MOVE, UP }

/** 모든 놀이가 함께 쓰는 틀. 시계, 점수판, 시작 안내, 결과를 맡는다. [aim]은 누르고 있는 가로 자리, [tap]은 누른 순간의 자리와, [drag]는 한 손가락이 지나간 자리와 화면의 세로 비율을 받는다. */
@Composable
internal fun GameShell(
    m: GameModel, pet: PetState, kind: Game, insets: PaddingValues, running: Boolean,
    how: String, score: () -> Int, over: () -> Boolean, status: () -> String, gauge: () -> Float,
    step: (Float) -> Sfx?, aim: ((Float) -> Unit)?, tap: ((Float, Float, Float) -> Sfx?)? = null, drag: ((Hand, Float, Float, Float) -> Sfx?)? = null,
    content: @Composable androidx.compose.foundation.layout.BoxScope.(started: Boolean, frame: () -> Long) -> Unit = { _, _ -> },
    draw: DrawScope.(Float) -> Unit,
) {
    var frame by remember { mutableStateOf(0L) }
    var started by remember { mutableStateOf(!running) }
    var time by remember { mutableStateOf(0f) }
    val before = remember { PetEngine.best(pet, kind) }
    // A game may arrive after the screen does, so the loops below must not hold on to the first ones.
    val nowStep by rememberUpdatedState(step); val nowOver by rememberUpdatedState(over); val nowTap by rememberUpdatedState(tap); val nowDrag by rememberUpdatedState(drag)
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            if (last != 0L) {
                // 앱을 나갔다 오면 시간이 훌쩍 뛰므로 한 프레임으로만 친다.
                val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
                time += dt
                if (started && !nowOver()) nowStep(dt)?.let(m::gameSound)
            }
            last = now
            frame++
        }
    }
    val touch = if (drag != null) Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            var held: PointerId? = null
            while (true) for (c in awaitPointerEvent().changes) {
                // Only the first finger draws. Resting the other hand on the screen changes nothing.
                val what = when {
                    held == null && c.changedToDown() && started -> { held = c.id; Hand.DOWN }
                    c.id != held -> continue
                    c.pressed -> Hand.MOVE
                    else -> { held = null; Hand.UP }
                }
                if (!nowOver()) nowDrag?.invoke(what, c.position.x / size.width, c.position.y / size.height, size.height / size.width.toFloat())?.let(m::gameSound)
            }
        }
    } else if (tap != null) Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                // Every finger counts, so two thumbs can drum together.
                for (c in awaitPointerEvent().changes) if (c.changedToDown() && started && !nowOver()) nowTap?.invoke(c.position.x / size.width, c.position.y / size.height, size.height / size.width.toFloat())?.let(m::gameSound)
            }
        }
    } else if (aim == null) Modifier else Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent()
                e.changes.firstOrNull { it.pressed }?.let { started = true; aim(it.position.x / size.width) }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().then(touch)) {
            frame
            draw(time)
        }
        content(started) { frame }
        Row(Modifier.fillMaxWidth().padding(top = insets.calculateTopPadding() + 10.dp, start = 14.dp, end = 14.dp + LocalAside.current), verticalAlignment = Alignment.CenterVertically) {
            frame
            Row(Modifier.height(52.dp).card(26.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.HEART, 24.dp); Spacer(Modifier.width(6.dp)); CuteText("${score()}", 21)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).height(52.dp).card(26.dp).padding(horizontal = 18.dp), verticalArrangement = Arrangement.Center) {
                CuteText(status(), 13, Tone.Soft, maxLines = 1)
                Bar(gauge(), Color(0xFFFFB877), Modifier.fillMaxWidth().height(8.dp))
            }
            Spacer(Modifier.width(8.dp))
            JellyButton({ m.back() }, tr("그만하기"), Modifier.size(52.dp), radius = 26.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 24.dp, tint = Tone.Soft) }
        }
        if (!started) Column(Modifier.align(Alignment.Center).padding(horizontal = 32.dp).card(28.dp).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CuteText(kind.label, 24)
            Spacer(Modifier.height(8.dp))
            CuteText(how, 16, Tone.Soft, align = TextAlign.Center)
            if (before > 0) { Spacer(Modifier.height(6.dp)); CuteText(tr("최고 기록 {0}점", before), 15, Tone.Berry) }
            Spacer(Modifier.height(14.dp))
            JellyButton({ started = true }, tr("시작"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep) { CuteText(tr("시작!"), 18, maxLines = 1) }
        }
        frame
        if (over()) Column(Modifier.align(Alignment.Center).padding(horizontal = 32.dp).fillMaxWidth().card(28.dp).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val s = score()
            CuteText(if (s > before) tr("신기록!") else tr("잘했어요!"), 26, Tone.Berry)
            Spacer(Modifier.height(6.dp))
            CuteText(tr("{0}점", s), 40)
            CuteText(tr("최고 기록 {0}점", maxOf(before, s)), 14, Tone.Soft)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.COIN, 24.dp); Spacer(Modifier.width(6.dp)); CuteText("+${PetEngine.coinsFor(kind, s)}", 20)
            }
            PetEngine.wishGift(pet, kind).let { if (it > 0) CuteText(tr("오늘 하고 싶던 놀이라서 +{0}", it), 14, Tone.Berry, align = TextAlign.Center) }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JellyButton({ m.endPlay(kind, s) }, tr("집으로 가기"), Modifier.weight(1f), padding = PaddingValues(8.dp)) { CuteText(tr("집으로"), 17, maxLines = 1) }
                JellyButton({ m.endPlay(kind, s, again = true) }, tr("한 판 더 하기"), Modifier.weight(1f), Tone.Pink, Tone.PinkDeep, padding = PaddingValues(8.dp)) { CuteText(tr("한 판 더"), 17, maxLines = 1) }
            }
        }
    }
}

fun DrawScope.drawSky(time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    drawRect(Brush.verticalGradient(listOf(Color(0xFFAEE0FF), Color(0xFFE4F6FF), Color(0xFFFFF3E0)), 0f, h * 0.8f))
    for ((i, c) in listOf(Triple(0.2f, 0.20f, 1.2f), Triple(0.75f, 0.30f, 0.9f), Triple(0.45f, 0.46f, 1.0f)).withIndex()) {
        val x = ((c.first * w + time * (6f + i * 3f) * u + 80f * u) % (w + 160f * u)) - 80f * u
        val y = c.second * h; val k = c.third * u
        for ((dx, dy, r) in listOf(Triple(-26f, 2f, 15f), Triple(-5f, -9f, 22f), Triple(19f, -2f, 18f), Triple(37f, 5f, 11f))) drawCircle(Color.White.copy(alpha = 0.95f), r * k, Offset(x + dx * k, y + dy * k))
        drawRoundRect(Color.White.copy(alpha = 0.95f), Offset(x - 40f * k, y + 1f * k), Size(88f * k, 15f * k), androidx.compose.ui.geometry.CornerRadius(8f * k))
    }
    drawOval(Color(0xFFBDE8B4), Offset(-w * 0.35f, h * 0.70f), Size(w * 1.1f, h * 0.30f))
    drawOval(Color(0xFFAADFA4), Offset(w * 0.30f, h * 0.71f), Size(w * 1.1f, h * 0.32f))
    drawRect(Color(0xFF9AD699), Offset(0f, h * 0.835f))
    for (i in 0..11) {
        val x = w * (i * 0.0873f + 0.03f); val y = h * (0.865f + (i * 5 % 4) * 0.03f)
        for (a in 0..4) drawCircle(if (i % 2 == 0) Color.White else Color(0xFFFFD5DC), 3.4f * u, Offset(x + kotlin.math.cos(a * 1.2566f) * 4f * u, y + sin(a * 1.2566f) * 4f * u))
        drawCircle(Color(0xFFFFCE58), 2.8f * u, Offset(x, y))
    }
}

private fun DrawScope.drawGame(pet: PetState, g: CatchGame, time: Float) {
    val w = size.width; val h = size.height; val u = w / 400f
    val ground = h * 0.855f
    for (d in g.drops) {
        val o = Offset(d.x * w, d.y * h)
        rotate(d.spin * d.y, o) { if (d.food == null) drawGlyph(Glyph.BURR, o, 50f * u) else drawFood(d.food, o, 52f * u) }
    }
    val run = (abs(g.velocity) * 1.4f).coerceIn(0f, 1f)
    val near = g.drops.any { it.food != null && it.y > 0.45f && abs(it.x - g.petX) < 0.2f }
    val pose = when {
        g.stun > 0f -> PetPose(eyes = Eyes.SQUEEZE, mouth = Mouth.FROWN, tilt = sin(time * 34f) * 5f, squash = 0.12f)
        else -> PetPose(
            squash = -0.02f + 0.04f * sin(time * 7f) + if (g.gulp > 0f) 0.12f else 0f,
            lift = run * abs(sin(time * 14f)) * 13f, tilt = (g.velocity * 9f).coerceIn(-11f, 11f),
            lookX = (g.velocity * 1.4f).coerceIn(-1f, 1f), lookY = -0.9f,
            eyes = if (g.gulp > 0f) Eyes.HAPPY else Eyes.SPARKLE, mouth = if (g.gulp > 0f) Mouth.CHEW else Mouth.OPEN,
            mouthOpen = if (near) 1f else 0.35f, armL = 0.95f, armR = 0.95f, tailSwing = sin(time * 12f), blush = 0.85f,
        )
    }
    drawPet(pet, pose, Offset(g.petX * w, ground), 0.94f * u)
    for (p in g.pops) {
        val a = 1f - p.age / 0.6f
        for (i in 0..5) {
            val ang = i * 1.0472f; val r = (16f + p.age * 80f) * u
            drawStar(Offset(p.x * w + kotlin.math.cos(ang) * r, p.y * h + sin(ang) * r), 9f * u * a, (if (p.good) Color(0xFFFFCB52) else Color(0xFFE2737F)).copy(alpha = a))
        }
    }
}
