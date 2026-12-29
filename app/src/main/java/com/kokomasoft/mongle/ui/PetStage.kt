package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.kokomasoft.mongle.art.DayPhase
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.Season
import com.kokomasoft.mongle.art.STAND_AT
import com.kokomasoft.mongle.art.drawBlanket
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
    season: Season = Season.SUMMER,
    /** 홈 화면에 나가 있어 방이 비었다. */
    away: Boolean = false,
    modifier: Modifier = Modifier,
    running: Boolean = true,
) {
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            if (last != 0L) anim.step((now - last) / 1e9f)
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

    Box(modifier) {
        // 방은 거의 바뀌지 않으므로 따로 그려 매 프레임 다시 그리지 않는다.
        Canvas(Modifier.fillMaxSize()) { drawRoom(pet.room, phase, pet.sleeping, season) }
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val u = size.width / 400f
                    val stand = Offset(size.width / 2f, size.height * STAND_AT)
                    val hit = POOP_SPOTS.take(poops).lastOrNull { s ->
                        hypot(down.position.x - stand.x - s.x * u, down.position.y - stand.y - (s.y - 20f) * u) < 34f * u
                    }
                    if (now.trip != null || gone) return@awaitEachGesture
                    if (hit != null && !scrubbing) { poop(); return@awaitEachGesture }
                    fun near(p: Offset): Boolean {
                        val dx = p.x - stand.x - anim.x * u * PET_SCALE
                        val dy = p.y - (stand.y - 62f * u * PET_SCALE)
                        anim.lookAt(dx / (90f * u), dy / (90f * u))
                        return hypot(dx, dy) < 112f * u
                    }
                    if (now.visitor != null && !now.sleeping && !scrubbing && !near(down.position) &&
                        hypot(down.position.x - stand.x - VISITOR_SPOT.x * u, down.position.y - stand.y - (VISITOR_SPOT.y - 40f) * u) < 52f * u) { visitor(); return@awaitEachGesture }
                    var moved = 0f
                    var inside = near(down.position)
                    val startedInside = inside
                    while (true) {
                        val e = awaitPointerEvent()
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
            drawStage(pet, anim, foam, away)
        }
    }
}

private fun DrawScope.drawStage(pet: PetState, anim: PetAnimator, foam: Float?, away: Boolean) {
    val u = size.width / 400f
    val k = u * PET_SCALE
    val stand = Offset(size.width / 2f, size.height * STAND_AT)
    val o = Offset(stand.x + anim.x * k, stand.y)

    if (pet.sleeping) drawNightVeil(1f)
    for (s in POOP_SPOTS.take(pet.poops).filter { it.y < 30f }) drawPoop(Offset(stand.x + s.x * u, stand.y + s.y * u), 1.15f * u, anim.time)

    if (pet.trip != null || away) return
    if (!pet.sleeping && foam == null) pet.visitor?.let { v ->
        val t = anim.time
        drawPet(
            v.species, v.stage, PetPose(squash = 0.03f * sin(t * 2.2f), tilt = 3f * sin(t * 1.3f), armR = (sin(t * 0.7f) * 3f - 2f).coerceIn(0f, 1f), eyes = if (sin(t * 0.7f) > 0.6f) Eyes.HAPPY else Eyes.OPEN, lookX = 0.7f, blush = 0.8f),
            Offset(stand.x + VISITOR_SPOT.x * u, stand.y + VISITOR_SPOT.y * u), 0.66f * u, v.worn[Slot.HAT], v.worn[Slot.NECK], v.worn[Slot.FACE], form = v.form,
        )
    }

    drawPet(
        pet.species, pet.stage, anim.pose, o, k,
        hat = if (pet.sleeping) Accessory.NIGHTCAP else pet.worn[Slot.HAT].takeIf { foam == null },
        neck = pet.worn[Slot.NECK].takeIf { foam == null && !pet.sleeping },
        face = pet.worn[Slot.FACE].takeIf { foam == null && !pet.sleeping },
        shadow = foam == null, form = pet.form,
    )
    if (pet.sleeping) {
        val shape = petShape(pet.stage)
        drawBlanket(o, k, shape.halfWidth, shape.height, anim.pose.squash * 20f)
    }
    if (foam != null) drawTub(stand, k, foam, anim.time)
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
                val c = Color(0xFF8C7BD8).copy(alpha = a)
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
