package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.kokomasoft.mongle.art.DayPhase
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.FLOOR_AT
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.RoomLayer
import com.kokomasoft.mongle.art.Season
import com.kokomasoft.mongle.art.STAND_AT
import com.kokomasoft.mongle.art.frameSpot
import com.kokomasoft.mongle.art.drawBlanket
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawNightVeil
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawPoop
import com.kokomasoft.mongle.art.drawRoom
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.art.drawTub
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Slot
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/** 방 너비 400 기준 펫 배율. */
internal const val PET_SCALE = 1.30f
/** 놀러 온 마을 친구는 왼쪽 뒤에 앉는다. */
private val VISITOR_SPOT = Offset(-146f, -36f)
private val POOP_SPOTS = listOf(Offset(-122f, 12f), Offset(118f, 22f), Offset(-84f, 58f))

@Composable
fun PetStage(
    pet: PetState,
    anim: PetAnimator,
    phase: DayPhase,
    /** null이면 평소, 0..1이면 목욕 중 거품 양. */
    foam: Float?,
    onStroke: () -> Unit,
    onPoke: () -> Unit,
    onPoop: () -> Unit,
    onScrub: (Float) -> Unit,
    onVisitor: () -> Unit = {},
    onSqueeze: (Boolean) -> Unit = {},
    onBuddy: () -> Unit = {},
    /** 볼을 잡아 늘이는 동안 얼마나 늘어났는지, 놓으면 null과 놓기 전까지 늘어났던 정도. */
    onPull: (Float?, Float) -> Unit = { _, _ -> },
    /** Called at every heartbeat while the pet is held still, with how long it has been held; null when let go. */
    onHug: (Float?) -> Unit = {},
    huggable: Boolean = true,
    /** 벽의 액자를 눌렀다. */
    onFrame: () -> Unit = {},
    /** 액자에 건 펫의 그림. */
    hung: ImageBitmap? = null,
    room: Playroom = remember { Playroom() },
    depth: Depth = remember { Depth() },
    season: Season = Season.SUMMER,
    /** 홈 화면에 나가 있어 방이 비었다. */
    away: Boolean = false,
    modifier: Modifier = Modifier,
    running: Boolean = true,
) {
    val squeeze by rememberUpdatedState(onSqueeze)
    val buddyTouched by rememberUpdatedState(onBuddy)
    val framed by rememberUpdatedState(onFrame)
    val shown by rememberUpdatedState(hung)
    val pulled by rememberUpdatedState(onPull)
    val kept by rememberUpdatedState(pet)
    val held by rememberUpdatedState(onHug)
    val mayHug by rememberUpdatedState(huggable)
    val washing by rememberUpdatedState(foam != null)
    var pressed by remember { mutableStateOf(false) }
    fun live(dt: Float) {
        depth.step(dt)
        val tight = depth.pinch > if (pressed) 0.12f else 0.4f
        if (tight != pressed) { pressed = tight; squeeze(tight) }
        anim.pinch = if (kept.sleeping || washing) 0f else depth.pinch
        anim.step(dt)
        if (anim.thump) { anim.thump = false; if (anim.hugging) held(anim.hugT) }
        val shape = petShape(kept.stage)
        val hat = if (kept.worn[Slot.HAT] != null) 10f else 0f
        room.pinch = depth.pinch
        room.step(dt, anim, (shape.height * (1f - anim.pose.squash) + anim.pose.lift + hat - 6f) * PET_SCALE, kept.sleeping, washing || kept.trip != null)
    }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            if (last != 0L) live(((now - last) / 1e9f).coerceIn(0f, 0.05f))
            last = now
        }
    }
    val poops by rememberUpdatedState(pet.poops)
    val scrubbing by rememberUpdatedState(foam != null)
    val stroke by rememberUpdatedState(onStroke)
    val poke by rememberUpdatedState(onPoke)
    val poop by rememberUpdatedState(onPoop)
    val scrub by rememberUpdatedState(onScrub)
    val visitor by rememberUpdatedState(onVisitor)
    val now by rememberUpdatedState(pet)
    val gone by rememberUpdatedState(away)

    val side = LocalSpill.current
    Box(modifier) {
        // 방은 거의 바뀌지 않으므로 겹마다 한 번만 그려 두고, 기울일 때는 겹을 밀기만 한다.
        for (l in RoomLayer.entries) Canvas(
            Modifier.fillMaxSize().graphicsLayer {
                val u = size.width / 400f
                translationX = depth.x * l.slide * u
                translationY = depth.y * l.slide * 0.3f * u
                if (l == RoomLayer.WALL || l == RoomLayer.FLOOR) { scaleX = 1.07f; transformOrigin = TransformOrigin(0.5f, FLOOR_AT); scaleY = 1.03f }
                val k = depth.pinch
                if (l == RoomLayer.LEFT) { translationX += k * 62f * u; rotationZ = k * 7f; transformOrigin = TransformOrigin(0.11f, FLOOR_AT + 0.04f) }
                if (l == RoomLayer.RIGHT) { translationX -= k * 72f * u; rotationZ = -k * 6f; transformOrigin = TransformOrigin(0.89f, FLOOR_AT + 0.03f) }
            },
        ) { drawRoom(l, pet.room, phase, pet.sleeping, season, if (l == RoomLayer.VIEW) Offset(depth.x * 24f, depth.y * 12f) else Offset.Zero, side.toPx(), hung) }
        if (phase == DayPhase.SUNSET) Canvas(Modifier.fillMaxSize()) { val more = side.toPx(); drawRect(Color(0x14FF7A3C), Offset(-more, 0f), Size(size.width + more * 2, size.height)) }
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val u = size.width / 400f
                    val stand = Offset(size.width / 2f, size.height * STAND_AT)
                    val hit = POOP_SPOTS.take(poops).lastOrNull { s ->
                        hypot(down.position.x - stand.x - s.x * u, down.position.y - stand.y - (s.y - 20f) * u) < 34f * u
                    }
                    fun away(p: Offset) = Offset((p.x - stand.x) / u, (p.y - stand.y) / u)
                    val friend = if (scrubbing) null else room.touch(away(down.position).x, away(down.position).y)
                    if (friend != null) {
                        var far = 0f
                        while (true) {
                            val all = awaitPointerEvent().changes
                            val on = all.filter { it.pressed }
                            if (on.size >= 2 && friend.mode != Sprite.Mode.HELD && !scrubbing) { pinched(on[0].position, on[1].position, depth); return@awaitEachGesture }
                            val c = all.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            far += c.positionChange().getDistance()
                            val at = away(c.position)
                            if (far > 10f * u) { if (friend.mode != Sprite.Mode.HELD) friend.grab(at.x, at.y) else friend.drag(at.x, at.y) }
                            c.consume()
                        }
                        if (friend.mode == Sprite.Mode.HELD) friend.release() else friend.poke()
                        buddyTouched()
                        return@awaitEachGesture
                    }
                    if (now.trip != null || gone) return@awaitEachGesture
                    if (!scrubbing && frameSpot(size.height * FLOOR_AT / u, shown).inflate(6f).contains(down.position / u)) {
                        while (true) {
                            val all = awaitPointerEvent().changes
                            if (all.count { it.pressed } >= 2) { val on = all.filter { it.pressed }; pinched(on[0].position, on[1].position, depth); return@awaitEachGesture }
                            val c = all.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) { if ((c.position - down.position).getDistance() < 16f * u) framed(); break }
                        }
                        return@awaitEachGesture
                    }
                    if (hit != null && !scrubbing) { poop(); return@awaitEachGesture }
                    fun near(p: Offset): Boolean {
                        val dx = p.x - stand.x - anim.x * u * PET_SCALE
                        val dy = p.y - (stand.y - 62f * u * PET_SCALE)
                        anim.lookAt(dx / (90f * u), dy / (90f * u))
                        return hypot(dx, dy) < 112f * u
                    }
                    if (now.visitor != null && !now.sleeping && !scrubbing && !near(down.position) &&
                        hypot(down.position.x - stand.x - VISITOR_SPOT.x * u, down.position.y - stand.y - (VISITOR_SPOT.y - 40f) * u) < 52f * u) {
                        // 손가락 하나가 친구 위에 놓였어도 두 손가락이면 오므리는 것이다.
                        while (true) {
                            val on = awaitPointerEvent().changes.filter { it.pressed }
                            if (on.size >= 2) { pinched(on[0].position, on[1].position, depth); return@awaitEachGesture }
                            if (on.isEmpty()) break
                        }
                        visitor(); return@awaitEachGesture
                    }
                    /** 펫 좌표로 바꾼 손가락 자리. */
                    fun body(p: Offset) = Offset((p.x - stand.x) / (u * PET_SCALE) - anim.x, (p.y - stand.y) / (u * PET_SCALE) + anim.pose.lift)
                    val canPull = !scrubbing && !now.sleeping && anim.eating == null
                    var both: List<Pair<PointerId, Offset>>? = null
                    var moved = 0f
                    var inside = near(down.position)
                    val startedInside = inside
                    val canHug = inside && mayHug && !scrubbing && anim.eating == null
                    var still = canHug
                    val rest = HashMap<PointerId, Offset>()
                    rest[down.id] = down.position
                    var clock = down.uptimeMillis
                    val landed = clock
                    while (true) {
                        // A hand that stays still is a hug. No event comes while nothing moves, so wait with a limit.
                        val e = if (still) withTimeoutOrNull((HUG_AFTER - (clock - landed)).coerceAtLeast(1)) { awaitPointerEvent() } else awaitPointerEvent()
                        if (e == null) { anim.petting = false; hugged(anim, held, size.width * 0.45f); return@awaitEachGesture }
                        clock = e.changes.maxOf { it.uptimeMillis }
                        val two = e.changes.filter { it.pressed }
                        // A palm lands as several fingers, one after another.
                        if (still) {
                            for (c in two) { if (c.id !in rest) rest[c.id] = c.position; if ((c.position - rest.getValue(c.id)).getDistance() > 11f * u) still = false }
                            if (still && two.isNotEmpty() && clock - landed >= HUG_AFTER) { hugged(anim, held, size.width * 0.45f); return@awaitEachGesture }
                            if (still && two.size >= 2) { two.forEach { it.consume() }; continue }
                        }
                        if (canPull) {
                            // 볼을 바깥으로 끌기 시작하면 늘어난다. 두 손가락을 벌리면 양 볼이 함께 늘어나고, 오므리면 방이 접힌다.
                            val shape = petShape(now.stage)
                            if (two.size >= 2 && moved <= 14f * u) {
                                if (both == null) both = two.take(2).map { it.id to body(it.previousPosition) }.takeIf { (a, b) -> a.second.x * b.second.x < 0f && listOf(a, b).all { (_, p) -> abs(p.x) in shape.halfWidth * 0.4f..shape.halfWidth * 1.35f && p.y in -shape.height..8f } }
                                val cheeks = both
                                if (cheeks != null) {
                                    val at = cheeks.map { (id, _) -> two.firstOrNull { it.id == id }?.let { body(it.position) } }
                                    if (at.all { it != null }) {
                                        val wider = abs(at[0]!!.x - at[1]!!.x) - abs(cheeks[0].second.x - cheeks[1].second.x)
                                        if (wider > 8f) { anim.petting = false; stretch(cheeks.toMap(), anim, pulled, ::body); return@awaitEachGesture }
                                        if (wider > -8f) continue
                                    }
                                }
                            } else if (two.size == 1 && moved <= 14f * u && two[0].id == down.id) {
                                val a = body(down.position); val d = body(two[0].position) - a
                                if (d.getDistance() > 6f && Taffy.pulls(now.species, now.stage, a.x, a.y, d.x, d.y)) {
                                    anim.petting = false
                                    stretch(mapOf(down.id to a), anim, pulled, ::body)
                                    return@awaitEachGesture
                                }
                            }
                        }
                        if (two.size >= 2 && !scrubbing) {
                            anim.petting = false
                            pinched(two[0].position, two[1].position, depth)
                            return@awaitEachGesture
                        }
                        val c = e.changes.firstOrNull() ?: break
                        if (!c.pressed) break
                        val d = c.positionChange().getDistance()
                        inside = near(c.position)
                        if (inside && d > 0f) {
                            moved += d
                            if (moved > 14f * u) {
                                anim.petting = true
                                if (scrubbing) {
                                    scrub(d / u)
                                    if (moved.toInt() % 3 == 0) anim.burst(Spark.BUBBLE, 1, (c.position.x - stand.x) / (u * PET_SCALE), (c.position.y - stand.y) / (u * PET_SCALE))
                                } else stroke()
                            }
                        } else if (!inside) anim.petting = false
                        c.consume()
                    }
                    anim.petting = false
                    if (startedInside && moved <= 14f * u) poke()
                }
            },
        ) {
            anim.frame // 프레임마다 다시 그리기 위한 구독
            drawStage(pet, anim, foam, away, room, depth.pinch, side.toPx())
        }
    }
}

/** How long a hand must rest on the pet before it counts as a hug. */
private const val HUG_AFTER = 750L

/** Stays until every finger leaves, or the hand wanders further than [far]. */
private suspend fun AwaitPointerEventScope.hugged(anim: PetAnimator, tell: (Float?) -> Unit, far: Float) {
    anim.hug(true)
    val from = HashMap<PointerId, Offset>()
    try {
        while (true) {
            val on = awaitPointerEvent().changes.filter { it.pressed }
            if (on.isEmpty()) break
            on.forEach { it.consume() }
            if (on.all { (it.position - from.getOrPut(it.id) { it.position }).getDistance() > far }) break
        }
    } finally {
        anim.hug(false)
        tell(null)
    }
}

/** 볼을 잡은 손가락을 따라 몸을 늘인다. 잡은 손가락을 모두 떼거나 너무 멀리 당기면 놓친다. */
private suspend fun AwaitPointerEventScope.stretch(from: Map<PointerId, Offset>, anim: PetAnimator, tell: (Float?, Float) -> Unit, body: (Offset) -> Offset) {
    val grips = from.mapValues { (_, p) -> anim.taffy.grab(p.x, p.y) }.toMutableMap()
    var most = 0f
    try {
        while (grips.isNotEmpty()) {
            val e = awaitPointerEvent()
            for (c in e.changes) {
                val at = body(c.position)
                // 다른 손가락이 반대쪽 볼을 잡으면 그쪽도 늘어난다.
                if (c.pressed && !c.previousPressed && grips.size == 1 && grips.values.first().ax * at.x < 0f && abs(at.x) in 20f..120f) { grips[c.id] = anim.taffy.grab(at.x, at.y); continue }
                val g = grips[c.id] ?: continue
                if (!c.pressed) { anim.taffy.letGo(g); grips.remove(c.id); continue }
                val slipped = anim.taffy.pull(g, at.x - g.ax, at.y - g.ay)
                anim.lookAt((at.x) / 90f, (at.y + 62f) / 90f)
                c.consume()
                if (slipped) { anim.taffy.letGo(g); grips.remove(c.id) }
            }
            most = maxOf(most, anim.taffy.reach)
            if (grips.isNotEmpty()) tell(anim.taffy.reach, most)
        }
    } finally {
        anim.taffy.letGo()
        tell(null, most)
    }
}

/** 두 손가락으로 방을 오므리면 접는 폰처럼 펫이 끼인다. 한 손가락이라도 떼면 풀린다. */
private suspend fun AwaitPointerEventScope.pinched(a: Offset, b: Offset, depth: Depth) {
    var most = (a - b).getDistance()
    while (true) {
        val n = awaitPointerEvent().changes.filter { it.pressed }
        if (n.size < 2) break
        val d = (n[0].position - n[1].position).getDistance()
        most = maxOf(most, d)
        depth.squeeze((1f - d / most) * 1.7f)
        n.forEach { it.consume() }
    }
    depth.squeeze(0f)
}

/** 펫보다 가까운 것은 기울일 때 반대쪽으로 밀린다. */
private val RoomLayer.slide get() = when (this) {
    RoomLayer.WALL, RoomLayer.VIEW, RoomLayer.WINDOW -> 13f
    RoomLayer.SHELF -> 8.5f
    RoomLayer.FLOOR -> 6f
    RoomLayer.LEFT, RoomLayer.RIGHT -> 5f
    RoomLayer.RUG -> 1.5f
}

private fun DrawScope.drawSprite(s: Sprite, stand: Offset, u: Float) {
    val k = u * s.scale
    // 떠 있어도 그림자는 바닥에 남는다.
    drawBuddy(s.body, s.pose, Offset(stand.x + s.x * u, stand.y + s.z * u), k, shadow = s.mode != Sprite.Mode.ON_HEAD)
    withTransform({ translate(stand.x + s.x * u, stand.y + (s.z - s.up) * u); scale(u, u, Offset.Zero) }) { for (p in s.particles) drawSpark(p) }
}

private fun DrawScope.drawStage(pet: PetState, anim: PetAnimator, foam: Float?, away: Boolean, room: Playroom, pinch: Float, spill: Float) {
    val u = size.width / 400f
    val k = u * PET_SCALE
    val stand = Offset(size.width / 2f, size.height * STAND_AT)
    val o = Offset(stand.x + anim.x * k, stand.y)

    if (pet.sleeping) drawNightVeil(1f, spill)
    if (anim.glow > 0.01f) drawStageLights(anim.glow, anim.beat, anim.time, spill)
    if (anim.warm > 0.01f) drawWarmth(anim, o, k, spill)
    for (s in POOP_SPOTS.take(pet.poops).filter { it.y < 30f }) drawPoop(Offset(stand.x + s.x * u, stand.y + s.y * u), 1.15f * u, anim.time)

    val (front, back) = room.sprites.sortedBy { it.z }.partition { it.z > 0f || it.mode == Sprite.Mode.ON_HEAD || it.mode == Sprite.Mode.HELD }
    for (s in back) drawSprite(s, stand, u)
    if (pet.trip != null || away) { for (s in front) drawSprite(s, stand, u); return }
    if (!pet.sleeping && foam == null) pet.visitor?.let { v ->
        val t = anim.time
        drawPet(
            v.species, v.stage, PetPose(squash = 0.03f * sin(t * 2.2f), tilt = 3f * sin(t * 1.3f), armR = (sin(t * 0.7f) * 3f - 2f).coerceIn(0f, 1f), eyes = if (sin(t * 0.7f) > 0.6f) Eyes.HAPPY else Eyes.OPEN, lookX = 0.7f, blush = 0.8f),
            Offset(stand.x + VISITOR_SPOT.x * u, stand.y + VISITOR_SPOT.y * u), 0.66f * u, v.worn[Slot.HAT], v.worn[Slot.NECK], v.worn[Slot.FACE], form = v.form,
        )
    }

    fun DrawScope.body(at: Offset, unit: Float, shadow: Boolean) = drawPet(
        pet.species, pet.stage, anim.pose, at, unit,
        hat = if (pet.sleeping) Accessory.NIGHTCAP else pet.worn[Slot.HAT].takeIf { foam == null },
        neck = pet.worn[Slot.NECK].takeIf { foam == null && !pet.sleeping },
        face = pet.worn[Slot.FACE].takeIf { foam == null && !pet.sleeping },
        shadow = shadow, form = pet.form,
    )
    if (anim.taffy.active) with(anim.taffy) { stretched(o, k) { at, unit -> body(at, unit, true) } } else body(o, k, foam == null)
    if (pet.sleeping) {
        val shape = petShape(pet.stage)
        drawBlanket(o, k, shape.halfWidth, shape.height, anim.pose.squash * 20f)
    }
    if (anim.warm > 0.01f) drawHeartlight(anim, petShape(pet.stage).height, o, k)
    if (foam != null) drawTub(stand, k, foam, anim.time)
    for (s in front) drawSprite(s, stand, u)
    for (s in POOP_SPOTS.take(pet.poops).filter { it.y >= 30f }) drawPoop(Offset(stand.x + s.x * u, stand.y + s.y * u), 1.15f * u, anim.time)

    anim.eating?.let { f ->
        val t = anim.eatT
        val mouth = petShape(pet.stage).let { it.height * it.eyeY - 14f }
        val y = if (t < 0.22f) -mouth - 150f * (1f - (t / 0.22f) * (t / 0.22f)) else -mouth
        val shrink = if (t < 0.22f) 1f else (1f - (t - 0.22f) / 0.5f).coerceIn(0f, 1f)
        if (shrink > 0.05f && t < 0.24f) drawFood(f, Offset(o.x, o.y + y * k), 62f * k * shrink)
    }

    withTransform({ translate(stand.x, stand.y); scale(k, k, Offset.Zero) }) {
        for (p in anim.particles) drawSpark(p)
    }
    if (pinch > 0.02f) {
        // 책장이 접히듯 양쪽에서 그늘이 다가온다.
        val a = (0.30f * pinch).coerceIn(0f, 0.36f)
        drawRect(Brush.horizontalGradient(0f to Color(0xFF6B4034).copy(alpha = a), 0.34f to Color.Transparent, 0.66f to Color.Transparent, 1f to Color(0xFF6B4034).copy(alpha = a), startX = -spill, endX = size.width + spill), Offset(-spill, 0f), Size(size.width + spill * 2, size.height))
    }
}

/** The room goes dark and only the warmth around the pet is left. It breathes with the heartbeat. */
private fun DrawScope.drawWarmth(anim: PetAnimator, o: Offset, k: Float, spill: Float) {
    val a = anim.warm
    drawRect(Color(0xFF2A1420).copy(alpha = 0.80f * a), Offset(-spill, -size.height * 0.3f), Size(size.width + spill * 2, size.height * 1.6f))
    val c = Offset(o.x, o.y - 62f * k); val r = (185f + 26f * anim.pulse) * k
    drawCircle(Brush.radialGradient(0f to Color(0xFFFFD9B0).copy(alpha = 0.85f * a), 0.45f to Color(0xFFFF9F8A).copy(alpha = 0.42f * a), 1f to Color(0x00FF8A80), center = c, radius = r), r, c)
}

/** The heart shows faintly through the soft body. */
private fun DrawScope.drawHeartlight(anim: PetAnimator, height: Float, o: Offset, k: Float) {
    val a = anim.warm; val b = anim.pulse
    val c = Offset(o.x, o.y - (height * 0.17f + anim.pose.lift) * k); val r = (34f + 22f * b) * k
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFF6F86).copy(alpha = (0.26f + 0.34f * b) * a), Color(0x00FF6F86)), c, r), r, c)
    drawHeart(c, (9.5f + 4f * b) * k, Color(0xFFFF5F7C).copy(alpha = (0.34f + 0.46f * b) * a))
}

/** 방이 어두워지고 색색의 조명이 박자에 맞춰 흔들린다. 펫과 친구들은 이 위에 그려서 빛을 받는다. */
private fun DrawScope.drawStageLights(a: Float, beat: Float, time: Float, spill: Float) {
    val w = size.width; val floor = size.height * STAND_AT; val u = w / 400f
    drawRect(Brush.verticalGradient(0f to Color(0xFF2B2358).copy(alpha = 0.74f * a), 0.62f to Color(0xFF47346F).copy(alpha = 0.60f * a), 1f to Color(0xFF2B2358).copy(alpha = 0.66f * a)), Offset(-spill, 0f), Size(w + spill * 2, size.height * 1.3f))
    val b = if (beat >= 0f) beat else time * 0.8f
    val hit = if (beat >= 0f) kotlin.math.exp(-3.5f * (beat - kotlin.math.floor(beat))) else 0f
    for ((i, c) in listOf(Color(0xFFFF8FB0), Color(0xFFFFE08A), Color(0xFF8FD8FF)).withIndex()) {
        val from = Offset(w * (0.12f + 0.38f * i), -30f * u)
        val to = w * (0.5f + 0.30f * sin(b * kotlin.math.PI.toFloat() / 2f + i * 2.1f))
        val half = 62f * u
        val cone = Path().apply { moveTo(from.x - 7f * u, from.y); lineTo(from.x + 7f * u, from.y); lineTo(to + half, floor + 8f * u); lineTo(to - half, floor + 8f * u); close() }
        drawPath(cone, Brush.verticalGradient(listOf(c.copy(alpha = (0.34f + 0.12f * hit) * a), c.copy(alpha = 0.05f * a)), 0f, floor))
        withTransform({ scale(1f, 0.26f, Offset(to, floor + 8f * u)) }) { drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.50f * a), c.copy(alpha = 0f)), Offset(to, floor + 8f * u), half * 1.5f), half * 1.5f, Offset(to, floor + 8f * u)) }
    }
    // 가운데로 모이는 하얀 빛.
    val o = Offset(w / 2f, floor - 70f * u)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF6DC).copy(alpha = (0.46f + 0.14f * hit) * a), Color(0x00FFF6DC)), o, 190f * u), 190f * u, o)
    // 미러볼에서 흩어진 빛 조각.
    for (i in 0 until 26) {
        val x = ((i * 0.618f + time * 0.018f * (1 + i % 3)) % 1f) * (w + spill * 2) - spill; val y = ((i * 0.377f) % 1f) * floor * 0.92f
        drawCircle(Color.White.copy(alpha = (0.10f + 0.22f * kotlin.math.abs(sin(time * 1.4f + i * 1.9f))) * a), (2.4f + i % 4) * u, Offset(x, y))
    }
}

internal fun DrawScope.drawSpark(p: Particle) {
    val o = Offset(p.x, p.y)
    val a = p.alpha
    rotate(p.spin * p.age, o) {
        when (p.kind) {
            Spark.HEART -> { drawHeart(o, p.size + 2f, Color.White.copy(alpha = a)); drawHeart(o, p.size, Color(0xFFFF7F93).copy(alpha = a)) }
            Spark.STAR -> { drawStar(o, p.size + 3f, Color.White.copy(alpha = a)); drawStar(o, p.size, Color(0xFFFFCB52).copy(alpha = a)) }
            Spark.CRUMB -> drawCircle(Color(0xFFE2A86B).copy(alpha = a), p.size, o)
            Spark.SWEAT -> drawOval(Color(0xFF9EDBFA).copy(alpha = a), Offset(o.x - p.size * 0.4f, o.y - p.size * 0.6f), Size(p.size * 0.8f, p.size * 1.2f))
            Spark.BUBBLE -> {
                drawCircle(Color(0xFFE6F6FF).copy(alpha = a * 0.75f), p.size, o)
                drawCircle(Color(0xFF9CC8E8).copy(alpha = a), p.size, o, style = Stroke(1.8f))
                drawCircle(Color.White.copy(alpha = a), p.size * 0.24f, Offset(o.x - p.size * 0.4f, o.y - p.size * 0.4f))
            }
            Spark.NOTE -> {
                val c = Color(NOTE_COLORS[p.tint]).copy(alpha = a)
                drawOval(c, Offset(o.x - 5f, o.y - 3.5f), Size(9f, 7f))
                drawLine(c, Offset(o.x + 3f, o.y), Offset(o.x + 3f, o.y - 15f), 2.6f, StrokeCap.Round)
                drawPath(Path().apply { moveTo(o.x + 3f, o.y - 15f); quadraticTo(o.x + 9f, o.y - 13f, o.x + 9f, o.y - 7f) }, c, style = Stroke(2.6f, cap = StrokeCap.Round))
            }
            Spark.ZZZ -> {
                val s = p.size * (0.45f + 0.55f * p.age / p.life) * 0.5f
                val z = Path().apply { moveTo(o.x - s, o.y - s); lineTo(o.x + s, o.y - s); lineTo(o.x - s, o.y + s); lineTo(o.x + s, o.y + s) }
                drawPath(z, Color(0xFF6A78B8).copy(alpha = a), style = Stroke(6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(z, Color.White.copy(alpha = a), style = Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
