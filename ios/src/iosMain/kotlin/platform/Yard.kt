package com.kokomasoft.mongle.platform

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.nowMillis
import com.kokomasoft.mongle.ui.JellyButton
import com.kokomasoft.mongle.ui.Pal
import com.kokomasoft.mongle.ui.Roam
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Spot
import com.kokomasoft.mongle.ui.drawHomeDoor
import com.kokomasoft.mongle.ui.drawRoamer
import com.kokomasoft.mongle.ui.drawStageLayer
import com.kokomasoft.mongle.ui.drawToy
import kotlinx.coroutines.delay
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.isOtherAudioPlaying
import platform.UIKit.UIDevice
import platform.UIKit.UIDeviceBatteryState
import kotlin.math.abs
import kotlin.math.hypot

/** 앱 안의 마당으로 마실 나온 펫. 규칙은 Android의 홈 화면 마실과 같은 [Roam]에 있고, 여기서는 화면과 센서만 다룬다. */
class Yard(start: PetState, private val from: Spot, private val device: IosDevice) : Roam.Host {
    val roam = Roam(start, this)
    var frame by mutableIntStateOf(0); private set
    /** 풍경이 방 위로 나타난 정도. */
    var shade = 0f; private set
    private var going = false
    private var placed = false
    var time = 0f; private set

    /** 화면 크기를 잰 다음에야 나올 자리를 정할 수 있다. 길이는 dp. */
    fun world(w: Float, h: Float, top: Float, ground: Float, density: Float) {
        roam.world(w, h, 0f, top, w, ground)
        if (placed) return
        placed = true
        roam.enter(Spot(from.x / density, from.y / density, from.unit / density))
    }

    fun step(dt: Float) {
        time += dt
        shade = (shade + (if (going) -2.4f else 2.4f) * dt).coerceIn(0f, 1f)
        var left = dt.coerceAtMost(0.1f)
        while (left > 0f) { roam.step(minOf(left, 0.03f)); left -= 0.03f }
        frame++
    }

    /** 방 안의 [to]로 날아 들어간다. 좌표는 dp. */
    fun callIn(to: Spot?, end: (PetState) -> Unit) {
        if (going) return
        going = true
        if (to == null) { end(roam.pet); return }
        roam.goInside(Spot(to.x / scale, to.y / scale, to.unit / scale)) { end(roam.pet) }
    }
    var scale = 1f

    // ---- 기울기와 흔들기 ----

    private var candidate = 0 to 1
    private var since = 0L
    private var jolts = 0
    private var joltAt = 0L

    fun lean(sx: Float, sy: Float, jolt: Float) {
        val t = nowMillis()
        if (jolt > 14f) {
            jolts = if (t - joltAt < 500) jolts + 1 else 1
            joltAt = t
            if (jolts >= 4) { jolts = 0; roam.shaken() }
            return
        }
        roam.lean(-sx, sy)
        val way = when {
            !roam.pet.settings.tilt -> 0 to 1
            abs(sy) > 5f && abs(sy) > abs(sx) * 1.5f -> 0 to if (sy > 0) 1 else -1
            abs(sx) > 6f && abs(sx) > abs(sy) * 1.5f -> (if (sx < 0) 1 else -1) to 0
            else -> return // 눕혀 놓은 폰은 지금 바닥을 그대로 둔다.
        }
        if (way != candidate) { candidate = way; since = t }
        if (t - since > 300) roam.gravity(way.first.toFloat(), way.second.toFloat())
    }

    override fun save(p: PetState) = device.save(p)
    override fun sound(s: Sfx, p: PetState) = device.playOutside(s, p)
    override fun now() = nowMillis()
    override fun gone() { if (!going) { going = true; onMain { device.cameIn(roam.pet) } } }
}

private const val SLOP = 9f

/** 손가락이 어디를 짚었는지 보고 펫, 장난감, 친구, 메뉴 가운데 하나에 넘긴다. */
private suspend fun PointerInputScope.touches(r: Roam) = awaitEachGesture {
    val first = awaitFirstDown(requireUnconsumed = false)
    val dx = first.position.x / density; val dy = first.position.y / density
    val pal = r.pal?.takeIf { !r.palHidden && !r.stageTouch && maxOf(abs(it.x - dx), abs(it.y - dy)) < Pal.BOX / 2 }
    val toy = r.toy?.takeIf { !r.stageTouch && maxOf(abs(it.x - dx), abs(it.y - dy)) < it.r * 1.5f }
    val body = !r.drawing && !r.bodyHidden && !r.menu && maxOf(abs(r.x - dx), abs(r.y - dy)) < Roam.BODY / 2
    when {
        pal != null -> follow(dx, dy, null, r::palDrag, r::palRelease, r::palTap)
        body -> { r.grab(dx, dy); follow(dx, dy, r::press, r::drag, r::release, r::tap) }
        toy != null -> follow(dx, dy, null, r::toyDrag, r::toyRelease, r::toyTap)
        r.stageTouch -> {
            r.stageDown(dx, dy)
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                c.historical.forEach { r.stageMove(it.position.x / density, it.position.y / density) }
                r.stageMove(c.position.x / density, c.position.y / density)
                c.consume()
                if (!c.pressed) break
            }
            r.stageUp()
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.follow(x0: Float, y0: Float, press: (() -> Unit)?, drag: (Float, Float) -> Unit, release: () -> Unit, tap: () -> Unit) {
    var moved = false; var pressed = false
    val until = nowMillis() + 420
    while (true) {
        val wait = until - nowMillis()
        val e = if (press != null && !moved && !pressed) (if (wait > 0) withTimeoutOrNull(wait) { awaitPointerEvent() } else null) else awaitPointerEvent()
        if (e == null) { pressed = true; press?.invoke(); continue }
        val c = e.changes.first()
        val x = c.position.x / density; val y = c.position.y / density
        if (!moved && hypot(x - x0, y - y0) > SLOP) moved = true
        if (moved && !pressed && c.pressed) drag(x, y)
        c.consume()
        if (!c.pressed) { if (moved && !pressed) release() else if (!pressed) tap(); return }
    }
}

@Composable
fun YardScreen(yard: Yard, device: IosDevice, font: FontFamily, insets: PaddingValues, callHome: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val r = yard.roam
    val density = LocalDensity.current.density
    val w = maxWidth.value; val h = maxHeight.value
    val top = insets.calculateTopPadding().value
    val ground = h - maxOf(insets.calculateBottomPadding().value, 12f) - h * 0.045f
    SideEffect { yard.scale = density; yard.world(w, h, top, ground, density) }

    LaunchedEffect(yard) {
        var last = 0L
        while (true) withFrameNanos { now -> if (last != 0L) yard.step((now - last) / 1e9f); last = now }
    }
    LaunchedEffect(yard) { while (true) { delay(60_000); r.tick(); if (com.kokomasoft.mongle.core.Moment(nowMillis()).hour < 6) r.night() } }
    LaunchedEffect(yard) {
        val phone = UIDevice.currentDevice
        phone.batteryMonitoringEnabled = true
        fun plugged() = phone.batteryState != UIDeviceBatteryState.UIDeviceBatteryStateUnplugged
        var was = plugged(); var low = phone.batteryLevel in 0f..0.2f
        while (true) {
            delay(2_000)
            r.music(AVAudioSession.sharedInstance().isOtherAudioPlaying())
            val now = plugged()
            if (now != was) { was = now; r.power(now) }
            val lowNow = phone.batteryLevel in 0f..0.2f
            if (lowNow && !low && !now) r.lowBattery()
            low = lowNow
        }
    }
    DisposableEffect(yard) { device.feel(yard::lean); onDispose { device.feel(null) } }

    val resolver = LocalFontFamilyResolver.current
    val text = remember(resolver) { TextMeasurer(resolver, Density(1f), LayoutDirection.Ltr, 24) }
    val (phase, season) = remember(yard) { Glances.scene(nowMillis()) }
    val label = tr("{0}. 톡 치면 대답하고, 길게 누르면 메뉴가 열려요.", r.pet.name)
    Canvas(
        Modifier.fillMaxSize().pointerInput(yard) { touches(r) }.semantics { contentDescription = label; onClick { r.tap(); true } },
    ) {
        yard.frame
        scale(density, density, Offset.Zero) {
            drawYard(phase, season, w, h, ground, yard.time, yard.shade)
            drawStageLayer(r, text, font)
            if (r.toy != null) drawToy(r)
            if (!r.bodyHidden) drawRoamer(r)
            if (!r.palHidden) r.pal?.draw(this)
        }
    }
    JellyButton(callHome, tr("집으로 보내기"), Modifier.align(Alignment.TopEnd).padding(top = insets.calculateTopPadding() + 10.dp, end = 14.dp + insets.calculateRightPadding(LayoutDirection.Ltr)).size(62.dp, 64.dp), radius = 22.dp, padding = PaddingValues(0.dp)) {
        Canvas(Modifier.size(34.dp, 38.dp)) { drawHomeDoor(Offset(size.width / 2, size.height - 1f), size.height / 112f, 1f) }
    }
}
