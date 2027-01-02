package com.kokomasoft.mongle.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kokomasoft.mongle.art.drawBuddy
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Pt
import com.kokomasoft.mongle.core.Species
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/* The pictures of the three shows. Everything is in dp of the screen, like the rest of the walk. */

private fun line(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
private fun Pt.at() = Offset(x, y)

internal fun DrawScope.drawShow(r: Roam, s: Show) = when (s) {
    is Sea -> sea(r, s)
    is Puff -> puff(r, s)
    is Night -> night(r, s)
    else -> Unit
}

private fun DrawScope.pet(r: Roam, s: Show) {
    val up = r.half * s.unit / r.scale; val a = s.angle * PI.toFloat() / 180f
    val foot = Offset(s.x - sin(a) * up, s.y + cos(a) * up)
    rotate(s.angle, foot) { drawRoamer(r, s.pose(r.anim.pose).copy(lift = 0f), foot.x, foot.y, s.unit) }
}

// ---- The sea ----

private val FISH = listOf(Color(0xFFFF9A6B), Color(0xFFFFD25E), Color(0xFFFF8FA6), Color(0xFFB9A4F5), Color(0xFF8FE3B8), Color(0xFFFFB45E))

private fun DrawScope.sea(r: Roam, s: Sea) {
    drawRect(Color(0xFF0E3A63).copy(alpha = 0.14f * s.shade), Offset.Zero, Size(r.width, r.height))
    if (s.fill <= 0.002f) { pet(r, s); return }
    val top = s.at(0f, s.level).at(); val low = s.at(0f, s.bed).at()

    // The far side of the water, a little higher and out of step with the near side.
    val back = water(s, 1f, 9f)
    drawPath(back, Brush.linearGradient(listOf(Color(0xFF9BE3FA), Color(0xFF3E9ADB)), top, low), alpha = 0.50f)
    clipPath(back) {
        for (i in 0 until 5) {
            val at = ((i + 0.5f) / 5f * 2f - 1f) * s.long + 26f * sin(s.age * 0.5f + i * 1.7f); val w = 20f + 12f * sin(s.age * 0.7f + i * 2.3f)
            val ray = Path().apply { moveTo(s.at(at - w, s.level - 20f)); lineTo(s.at(at + w, s.level - 20f)); lineTo(s.at(at + w * 2.6f + 60f, s.bed)); lineTo(s.at(at - w * 1.4f + 60f, s.bed)); close() }
            drawPath(ray, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), top, low))
        }
    }

    r.pal?.let { p ->
        val at = s.at(s.palX, s.level - s.waveAt(s.palX) + 8f).at()
        rotate(atan2(-s.gx, s.gy) * 180f / PI.toFloat() + 7f * sin(s.age * 1.9f), at) { drawBuddy(p.sprite.body, p.sprite.pose, at, p.sprite.scale * Pal.SIZE, shadow = false) }
    }
    ring(r, s, false); pet(r, s); ring(r, s, true)

    // The near side goes over the pet, so that it really sits in the water.
    val front = water(s, 0f, 0f)
    drawPath(front, Brush.linearGradient(listOf(Color(0xFF7FD6F7).copy(alpha = 0.42f), Color(0xFF2C7FC9).copy(alpha = 0.66f)), top, low))
    for (f in s.fish) fish(f, FISH[f.color % FISH.size], s)
    for (b in s.bubbles) bubble(b)
    val edge = surface(s, 0f, 0f)
    drawPath(edge, Color(0xFF59BDEB).copy(alpha = 0.55f), style = line(9f)); drawPath(edge, Color.White.copy(alpha = 0.92f), style = line(3.4f))
    for (d in s.drops) { drawCircle(Color(0xFF59BDEB), d.size + 1f, Offset(d.x, d.y)); drawCircle(Color(0xFFD5F4FF), d.size, Offset(d.x, d.y)) }
}

private fun Path.moveTo(p: Pt) = moveTo(p.x, p.y)
private fun Path.lineTo(p: Pt) = lineTo(p.x, p.y)

private fun surface(s: Sea, sway: Float, up: Float) = Path().apply {
    var last: Pt? = null
    for (i in 0 until Sea.N) {
        val a = -s.long - 12f + (2 * s.long + 24f) * i / (Sea.N - 1)
        val swell = 2.4f * sin(a * 0.030f + s.age * 1.7f) + 1.5f * sin(a * 0.071f - s.age * 2.6f) + sway * 5f * sin(a * 0.022f - s.age * 1.2f)
        val p = s.at(a, s.level - up - s.waveAt(a) * (1f - 0.4f * sway) - swell)
        val l = last
        if (l == null) moveTo(p) else quadraticTo(l.x, l.y, (l.x + p.x) / 2, (l.y + p.y) / 2)
        last = p
    }
    last?.let { lineTo(it) }
}

private fun water(s: Sea, sway: Float, up: Float) = surface(s, sway, up).apply { lineTo(s.at(s.long + 12f, s.bed + 20f)); lineTo(s.at(-s.long - 12f, s.bed + 20f)); close() }

private fun DrawScope.bubble(b: Sea.Drop) {
    drawCircle(Color.White.copy(alpha = 0.30f), b.size, Offset(b.x, b.y)); drawCircle(Color.White.copy(alpha = 0.85f), b.size, Offset(b.x, b.y), style = line(1.1f))
    drawCircle(Color.White, b.size * 0.24f, Offset(b.x - b.size * 0.35f, b.y - b.size * 0.35f))
}

/** Seen from the side, always with its back away from gravity. */
private fun DrawScope.fish(f: Sea.Fish, c: Color, s: Sea) {
    val along = f.vx * s.tx + f.vy * s.ty; val sink = f.vx * s.gx + f.vy * s.gy
    val face = if (along < 0f) -1f else 1f
    val nose = (atan2(sink, kotlin.math.abs(along) + 20f) * 180f / PI.toFloat()).coerceIn(-50f, 50f)
    val o = Offset(f.x, f.y); val z = f.size; val dark = Color(0xFF7A4A3C)
    rotate(atan2(-s.gx, s.gy) * 180f / PI.toFloat(), o) { scale(face, 1f, o) { rotate(nose, o) {
        val wag = 5f * sin(f.wag * 2f) * z / 12f
        val tail = Path().apply { moveTo(o.x - z * 0.9f, o.y); lineTo(o.x - z * 1.9f, o.y - z * 0.7f + wag); quadraticTo(o.x - z * 1.5f, o.y, o.x - z * 1.9f, o.y + z * 0.7f + wag); close() }
        drawPath(tail, c); drawPath(tail, dark, style = line(1.5f))
        val body = Path().apply { moveTo(o.x + z * 1.2f, o.y); cubicTo(o.x + z * 0.6f, o.y - z * 0.95f, o.x - z * 0.7f, o.y - z * 0.75f, o.x - z * 1.1f, o.y); cubicTo(o.x - z * 0.7f, o.y + z * 0.75f, o.x + z * 0.6f, o.y + z * 0.95f, o.x + z * 1.2f, o.y); close() }
        drawPath(body, c); drawPath(body, dark, style = line(1.5f))
        drawOval(Color.White.copy(alpha = 0.45f), Offset(o.x - z * 0.55f, o.y - z * 0.5f), Size(z * 0.9f, z * 0.3f))
        drawCircle(dark, z * 0.15f, Offset(o.x + z * 0.62f, o.y - z * 0.12f)); drawCircle(Color(0xFFFF7D93).copy(alpha = 0.6f), z * 0.15f, Offset(o.x + z * 0.5f, o.y + z * 0.22f))
    } } }
}

/** The swim ring, the half behind the pet and the half before it. */
private fun DrawScope.ring(r: Roam, s: Sea, front: Boolean) {
    if (s.ring < 0.03f) return
    val w = r.side * 1.34f * s.ring; val h = w * 0.34f
    rotate(s.angle, Offset(s.x, s.y)) {
        val o = Offset(s.x, s.y + r.half * 0.42f); val from = if (front) 0f else 180f
        val at = Offset(o.x - w, o.y - h); val size = Size(w * 2, h * 2)
        drawArc(Color(0xFFC94F68), from, 180f, false, at, size, style = Stroke(20f * s.ring, cap = StrokeCap.Butt))
        drawArc(Color(0xFFFF8CA0), from, 180f, false, at, size, style = Stroke(16.4f * s.ring, cap = StrokeCap.Butt))
        for (i in 0 until 3) drawArc(Color(0xFFFFF6EE), from + 14f + i * 60f, 28f, false, at, size, style = Stroke(16.4f * s.ring, cap = StrokeCap.Butt))
        drawArc(Color.White.copy(alpha = 0.6f), from + 8f, 164f, false, Offset(at.x, at.y - 4f), size, style = line(2.2f))
    }
}

// ---- The balloon ----

private fun DrawScope.puff(r: Roam, s: Puff) {
    drawRect(Tone.Ink.copy(alpha = 0.22f * s.shade), Offset.Zero, Size(r.width, r.height))
    for (c in s.clouds) {
        val a = (1f - c.age / 0.9f).coerceIn(0f, 1f); val o = Offset(c.x + c.vx * c.age, c.y + c.vy * c.age); val z = c.size * (0.6f + 1.1f * c.age)
        drawCircle(Color(0xFFE9CFC4).copy(alpha = 0.7f * a), z + 1.6f, o); drawCircle(Color.White.copy(alpha = 0.95f * a), z, o)
    }
    if (s.act == Puff.Act.SWELL && s.air > 0.72f) {
        // Lines of strain all around when it can hardly take more.
        val k = (s.air - 0.72f) / 0.28f; val b = r.half * s.unit / r.scale * 1.28f
        for (i in 0 until 14) { val a = i * 2 * PI.toFloat() / 14 + 0.2f * sin(s.age * 7f); val d = b * 1.22f + 8f * sin(s.age * 30f + i); drawLine(Color.White.copy(alpha = 0.8f * k), Offset(s.x + cos(a) * d, s.y + sin(a) * d), Offset(s.x + cos(a) * (d + 22f * k), s.y + sin(a) * (d + 22f * k)), 4f, StrokeCap.Round) }
    }
    withTransform({ scale(1f + 0.16f * s.air, 1f + 0.02f * s.air, Offset(s.x, s.y)) }) {
        pet(r, s)
        // A rubbery shine.
        val w = r.side * s.unit / r.scale; val h = r.half * s.unit / r.scale
        if (s.air > 0.05f) rotate(s.angle, Offset(s.x, s.y)) { rotate(-38f, Offset(s.x - w * 0.58f, s.y - h * 0.48f)) {
            drawOval(Color.White.copy(alpha = 0.62f * s.air), Offset(s.x - w * 0.80f, s.y - h * 0.56f), Size(w * 0.44f, h * 0.15f))
        } }
    }
}

// ---- The starry night ----

private val GOLD = Color(0xFFFFE08A)
private val DUST = listOf(Color(0xFFFFE9A8), Color(0xFFFFB9CC), Color(0xFFB9E2FF), Color(0xFFD8C6FF))

/** Outline of the pet's head for its constellation: x from -1 to 1, y upwards from 0. The last point joins the first. */
private fun outline(s: Species) = when (s) {
    Species.CAT -> listOf(-0.52f to 0.02f, -0.96f to 0.34f, -0.90f to 0.92f, -0.74f to 1.58f, -0.30f to 1.22f, 0.30f to 1.22f, 0.74f to 1.58f, 0.90f to 0.92f, 0.96f to 0.34f, 0.52f to 0.02f)
    Species.BUNNY -> listOf(-0.52f to 0.02f, -0.96f to 0.36f, -0.78f to 0.92f, -0.66f to 1.78f, -0.36f to 1.84f, -0.18f to 1.12f, 0.18f to 1.12f, 0.36f to 1.84f, 0.66f to 1.78f, 0.78f to 0.92f, 0.96f to 0.36f, 0.52f to 0.02f)
    Species.BEAR -> listOf(-0.52f to 0.02f, -0.96f to 0.36f, -0.88f to 0.94f, -0.98f to 1.32f, -0.66f to 1.50f, -0.36f to 1.22f, 0.36f to 1.22f, 0.66f to 1.50f, 0.98f to 1.32f, 0.88f to 0.94f, 0.96f to 0.36f, 0.52f to 0.02f)
    Species.DINO -> listOf(-0.52f to 0.02f, -0.96f to 0.36f, -0.84f to 0.92f, -0.56f to 1.16f, -0.46f to 1.50f, -0.18f to 1.24f, 0f to 1.62f, 0.18f to 1.24f, 0.46f to 1.50f, 0.56f to 1.16f, 0.84f to 0.92f, 0.96f to 0.36f, 0.52f to 0.02f)
}

private fun DrawScope.night(r: Roam, s: Night) {
    val w = r.width; val h = r.height; val a = s.shade
    drawRect(Brush.verticalGradient(listOf(Color(0xFF12143A), Color(0xFF2B2C6B), Color(0xFF6A4E93), Color(0xFFB8728F)), 0f, h * 1.12f), Offset.Zero, Size(w, h), alpha = 0.93f * a)
    // The Milky Way.
    for (i in 0 until 7) { val o = Offset(w * (1.02f - i * 0.17f) + s.leanX * 8f, h * (0.05f + i * 0.085f)); val z = w * (0.26f + 0.05f * sin(i * 2.1f)); drawCircle(Brush.radialGradient(listOf(Color(0xFFBFB4FF).copy(alpha = 0.17f * a), Color.Transparent), o, z), z, o) }
    fun place(t: Night.Star) = Offset((t.x * w + s.leanX * 34f * t.near), t.y * h + (s.leanY - 1f) * 22f * t.near)
    for (t in s.far) drawCircle(Color.White.copy(alpha = a * (0.45f + 0.35f * sin(s.age * 1.6f + t.beat))), t.size, place(t))
    val lit = s.lit
    for (i in s.ours.indices) {
        val k = (lit - i).coerceIn(0f, 1f); if (k <= 0f) break
        val t = s.ours[i]; val o = place(t); val glow = 0.72f + 0.28f * sin(s.age * 2.1f + t.beat)
        // Today's star is the largest.
        val z = t.size * (if (i == s.ours.lastIndex) 2.1f else 1f) * (2f - k)
        drawCircle(GOLD.copy(alpha = 0.20f * a * glow), z * 1.7f, o); drawStar(o, z * (0.9f + 0.2f * glow), GOLD.copy(alpha = a * glow * k))
    }
    constellation(r, s, a)

    for (m in s.meteors) {
        val k = m.age / m.long; val o = Offset(m.x + m.vx * m.age, m.y + m.vy * m.age); val v = hypot(m.vx, m.vy); val long = min(170f, v * m.age)
        val tail = Offset(o.x - m.vx / v * long, o.y - m.vy / v * long); val b = a * (1f - k * k)
        drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha = b), Color(0x00BFD8FF)), o, tail), o, tail, 3.6f, StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.3f * b), 9f, o); drawStar(o, 9f, Color.White.copy(alpha = b))
    }
    moon(s, a)
    r.pal?.let { p ->
        val m = s.moon; val z = s.moonSize
        rotate(s.rock, m.at()) { val at = Offset(m.x + z * 0.72f, m.y + z * 0.16f); if (s.age > 1.2f) rotate(-26f, at) { drawBuddy(p.sprite.body, p.sprite.pose, at, p.sprite.scale * Pal.SIZE * 0.72f, shadow = false) } }
    }
    pet(r, s)
    for (d in s.dust) { val k = 1f - d.age / 1.5f; drawStar(Offset(d.x + 7f * sin(d.age * 4f + d.size), d.y + 26f * d.age * d.age), d.size * (0.5f + k), DUST[d.tint].copy(alpha = k * a)) }
}

private fun DrawScope.constellation(r: Roam, s: Night, a: Float) {
    val j = s.joined; if (j <= 0f) return
    val size = min(r.width * 0.25f, r.height * 0.125f); val o = Offset(r.width * 0.5f + s.leanX * 22f, r.height * 0.36f)
    val p = outline(r.pet.species).map { (x, y) -> Offset(o.x + x * size, o.y - y * size) }
    val all = j * p.size
    for (i in p.indices) {
        val k = (all - i).coerceIn(0f, 1f); if (k <= 0f) break
        val q = p[(i + 1) % p.size]; val to = Offset(p[i].x + (q.x - p[i].x) * k, p[i].y + (q.y - p[i].y) * k)
        drawLine(Color(0xFFBFD8FF).copy(alpha = 0.25f * a), p[i], to, 6f, StrokeCap.Round); drawLine(Color(0xFFE4EEFF).copy(alpha = 0.85f * a), p[i], to, 1.7f, StrokeCap.Round)
    }
    for (i in p.indices) { val k = (all - i + 0.6f).coerceIn(0f, 1f); if (k > 0f) { val z = (7f + 1.6f * sin(s.age * 2.3f + i)) * k; drawCircle(Color.White.copy(alpha = 0.18f * a), z * 1.5f, p[i]); drawStar(p[i], z, Color.White.copy(alpha = a)) } }
    // The face comes last.
    val face = ((s.age - 9.0f) / 0.7f).coerceIn(0f, 1f) * a
    if (face > 0f) {
        for (k in listOf(-1f, 1f)) drawStar(Offset(o.x + k * size * 0.40f, o.y - size * 0.62f), 8f, Color.White.copy(alpha = face))
        for (k in listOf(-1f, 1f)) drawArc(Color(0xFFE4EEFF).copy(alpha = 0.9f * face), 10f, 160f, false, Offset(o.x + k * size * 0.10f - size * 0.10f, o.y - size * 0.50f), Size(size * 0.20f, size * 0.14f), style = line(1.8f))
        for (k in listOf(-1f, 1f)) drawCircle(Color(0xFFFFB0C4).copy(alpha = 0.55f * face), size * 0.10f, Offset(o.x + k * size * 0.64f, o.y - size * 0.44f))
    }
}

private fun DrawScope.moon(s: Night, a: Float) {
    val m = s.moon; val z = s.moonSize; val o = Offset(m.x, m.y)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0B8).copy(alpha = 0.42f * a), Color.Transparent), o, z * 2.3f), z * 2.3f, o)
    rotate(s.rock, o) {
        // The upper circle is cut away; its lowest point is where the pet sits.
        val cut = z * 0.94f; val cy = o.y + z * Night.MOON_SEAT - cut
        val crescent = Path.combine(PathOperation.Difference, Path().apply { addOval(Rect(o.x - z, o.y - z, o.x + z, o.y + z)) }, Path().apply { addOval(Rect(o.x - cut, cy - cut, o.x + cut, cy + cut)) })
        drawPath(crescent, Brush.verticalGradient(listOf(Color(0xFFFFF6D0), Color(0xFFFFD873)), o.y - z * 0.2f, o.y + z), alpha = a)
        clipPath(crescent) { for ((x, y, q) in listOf(Triple(-0.52f, 0.66f, 0.11f), Triple(0.18f, 0.80f, 0.09f), Triple(0.60f, 0.52f, 0.08f))) drawCircle(Color(0xFFF2BE55).copy(alpha = 0.55f * a), z * q, Offset(o.x + x * z, o.y + y * z)) }
        drawPath(crescent, Color(0xFFE0A94A).copy(alpha = a), style = line(2.2f))
    }
}
