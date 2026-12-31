package com.kokomasoft.mongle.platform

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.kokomasoft.mongle.art.DayPhase
import com.kokomasoft.mongle.art.Season
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.ui.drawHomeDoor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 마당의 색. 시간은 하늘을, 계절은 풀과 나무를 바꾼다. */
private class Dye(val far: Color, val near: Color, val grass: Color, val tip: Color, val leaf: Color, val leafDark: Color)

private fun dye(season: Season, night: Boolean): Dye {
    val d = when (season) {
        Season.SPRING -> Dye(Color(0xFFCDEBC2), Color(0xFFB4E0AC), Color(0xFFA2D79C), Color(0xFF8AC788), Color(0xFFFFC4D6), Color(0xFFFFABC4))
        Season.SUMMER -> Dye(Color(0xFFBDE8B4), Color(0xFFA4DBA0), Color(0xFF93D08F), Color(0xFF7ABF7C), Color(0xFF8FD193), Color(0xFF74BE7E))
        Season.AUTUMN -> Dye(Color(0xFFF7DFA6), Color(0xFFEFC987), Color(0xFFE2BC76), Color(0xFFCDA35E), Color(0xFFF6AE68), Color(0xFFE8904E))
        Season.WINTER -> Dye(Color(0xFFEAF3FB), Color(0xFFF6FBFF), Color(0xFFFFFFFF), Color(0xFFDCE9F4), Color(0xFFF3F9FF), Color(0xFFD6E5F2))
    }
    if (!night) return d
    fun dim(c: Color) = Color(c.red * 0.52f, c.green * 0.56f, c.blue * 0.74f + 0.06f)
    return Dye(dim(d.far), dim(d.near), dim(d.grass), dim(d.tip), dim(d.leaf), dim(d.leafDark))
}

private fun DrawScope.puff(o: Offset, k: Float, c: Color) {
    for ((dx, dy, r) in listOf(Triple(-26f, 2f, 15f), Triple(-5f, -9f, 22f), Triple(19f, -2f, 18f), Triple(37f, 5f, 11f))) drawCircle(c, r * k, Offset(o.x + dx * k, o.y + dy * k))
    drawRoundRect(c, Offset(o.x - 40f * k, o.y + k), Size(88f * k, 15f * k), CornerRadius(8f * k))
}

/** 펫이 뛰노는 마당. [ground]는 펫의 발이 닿는 높이, [shade]는 방 위로 나타난 정도. 길이는 모두 dp. */
fun DrawScope.drawYard(phase: DayPhase, season: Season, w: Float, h: Float, ground: Float, time: Float, shade: Float) {
    if (shade <= 0f) return
    val all = Rect(0f, 0f, w, h)
    if (shade < 1f) drawContext.canvas.saveLayer(all, androidx.compose.ui.graphics.Paint().apply { alpha = shade })
    val night = phase == DayPhase.NIGHT
    val c = dye(season, night)
    val u = minOf(w, h * 0.62f) / 400f
    val sky = when (phase) {
        DayPhase.MORNING -> listOf(Color(0xFFAEDFFF), Color(0xFFE3F5FF), Color(0xFFFFF3D6))
        DayPhase.DAY -> listOf(Color(0xFF9BD8FF), Color(0xFFCDEEFF), Color(0xFFEFFAFF))
        DayPhase.SUNSET -> listOf(Color(0xFFFF9E92), Color(0xFFFFC59B), Color(0xFFFFE9B8))
        DayPhase.NIGHT -> listOf(Color(0xFF34417D), Color(0xFF5A66A8), Color(0xFF9296CF))
    }
    val lawn = ground - 58f * u
    drawRect(Brush.verticalGradient(sky, 0f, lawn), size = Size(w, h))

    val sun = Offset(w * 0.24f, h * 0.19f)
    if (night) {
        for (i in 0 until 26) drawStar(Offset((i * 137 % 401) / 401f * w, (i * 89 % 307) / 307f * lawn * 0.72f), (2.2f + i % 4) * u, Color(0xFFFFF7D9).copy(alpha = 0.55f + 0.4f * sin(time * 1.4f + i)))
        drawCircle(Color(0x2EFFF4C4), 58f * u, sun); drawCircle(Color(0xFFFFF1B8), 36f * u, sun)
        drawCircle(Color(0xFFF6E29A), 6.5f * u, sun + Offset(-11f * u, -9f * u)); drawCircle(Color(0xFFF6E29A), 4.6f * u, sun + Offset(10f * u, 10f * u))
    } else {
        val at = if (phase == DayPhase.SUNSET) Offset(w * 0.3f, h * 0.44f) else sun
        drawCircle(Color(0x4DFFF6C8), (62f + 3f * sin(time)) * u, at); drawCircle(if (phase == DayPhase.SUNSET) Color(0xFFFFF2BE) else Color(0xFFFFE68A), 38f * u, at)
    }
    val cloud = if (night) Color(0x4DFFFFFF) else Color(0xF2FFFFFF)
    for ((i, p) in listOf(Triple(0.15f, 0.12f, 1.1f), Triple(0.68f, 0.24f, 1.4f), Triple(0.38f, 0.36f, 0.9f)).withIndex()) {
        val room = w + 180f * u
        puff(Offset((p.first * w + time * (5f + i * 3f) * u) % room - 80f * u, p.second * h), p.third * u, cloud)
    }

    drawOval(c.far, Offset(-w * 0.3f, lawn - 74f * u), Size(w * 1.05f, 190f * u))
    drawOval(c.near, Offset(w * 0.32f, lawn - 52f * u), Size(w * 1.1f, 170f * u))
    house(Offset(w - 86f * u, lawn + 12f * u), 1.02f * u, night, season == Season.WINTER)
    tree(Offset(58f * u, lawn + 14f * u), 1.05f * u, c, sin(time * 0.9f) * 1.6f)

    // 낮은 울타리 뒤로 언덕이 보인다.
    val wood = if (night) Color(0xFF9C8FB5) else Color(0xFFFFFBF4); val edge = if (night) Color(0xFF7E739B) else Color(0xFFE6CDB8)
    val left = 124f * u; val right = w - 168f * u
    if (right > left) {
        for (y in listOf(-26f, -10f)) { drawRoundRect(edge, Offset(left, lawn + (y + 1.6f) * u), Size(right - left, 6.4f * u), CornerRadius(3f * u)); drawRoundRect(wood, Offset(left, lawn + y * u), Size(right - left, 6.4f * u), CornerRadius(3f * u)) }
        val n = ((right - left) / (22f * u)).toInt().coerceAtLeast(1)
        for (i in 0..n) {
            val x = left + (right - left) * i / n
            fun post(d: Float) = Path().apply { moveTo(x - 6f * u, lawn + 10f * u); lineTo(x - 6f * u, lawn - 34f * u); quadraticTo(x, lawn - 46f * u, x + 6f * u, lawn - 34f * u); lineTo(x + 6f * u, lawn + 10f * u); close(); translate(Offset(0f, d)) }
            drawPath(post(2f * u), edge); drawPath(post(0f), wood)
        }
    }

    drawRect(Brush.verticalGradient(listOf(c.grass, c.tip), lawn, h), Offset(0f, lawn), Size(w, h - lawn))
    var x = -6f * u; var i = 0
    while (x < w + 8f * u) { drawCircle(c.grass, (7f + i * 5 % 4) * u, Offset(x, lawn + 3f * u)); x += 11f * u; i++ }
    path(w, h, lawn, ground, u, night, season)
    flowers(w, h, lawn, u, season, night, time)
    drift(w, lawn, u, season, night, time)
    if (shade < 1f) drawContext.canvas.restore()
}

/** 문에서 앞마당으로 이어지는 징검돌. */
private fun DrawScope.path(w: Float, h: Float, lawn: Float, ground: Float, u: Float, night: Boolean, season: Season) {
    val stone = if (night) Color(0xFF8F8DB8) else if (season == Season.WINTER) Color(0xFFDDE6EF) else Color(0xFFF6E8D2)
    val side = if (night) Color(0xFF7775A2) else if (season == Season.WINTER) Color(0xFFC6D4E1) else Color(0xFFDDC7A6)
    for ((k, s) in listOf(0.12f to 0.8f, 0.36f to 0.95f, 0.62f to 1.1f, 0.9f to 1.25f)) {
        val o = Offset(w - (86f + 62f * k * k + 10f * sin(k * 7f)) * u, lawn + (h - lawn) * k * 0.9f + 8f * u)
        val r = Size(38f * s * u, 13f * s * u)
        drawOval(side, Offset(o.x - r.width / 2, o.y - r.height / 2 + 2.4f * u), r); drawOval(stone, Offset(o.x - r.width / 2, o.y - r.height / 2), r)
    }
}

private fun DrawScope.house(foot: Offset, u: Float, night: Boolean, snow: Boolean) {
    val wall = if (night) Color(0xFFB9A9C8) else Color(0xFFFFF4E4); val line = if (night) Color(0xFF80709B) else Color(0xFFD9A98C)
    val roof = if (night) Color(0xFFA3678F) else Color(0xFFFF9FAE); val roofLine = if (night) Color(0xFF7E4E77) else Color(0xFFE77B8E)
    fun at(x: Float, y: Float) = Offset(foot.x + x * u, foot.y + y * u)
    drawRoundRect(line, at(38f, -176f), Size(19f * u, 46f * u), CornerRadius(5f * u)); drawRoundRect(wall, at(40f, -174f), Size(15f * u, 44f * u), CornerRadius(4f * u))
    drawRoundRect(line, at(-66f, -104f), Size(132f * u, 106f * u), CornerRadius(20f * u)); drawRoundRect(wall, at(-63f, -101f), Size(126f * u, 100f * u), CornerRadius(17f * u))
    fun top(g: Float) = Path().apply {
        moveTo(foot.x - (84f + g) * u, foot.y + (-88f + g) * u)
        cubicTo(foot.x - 60f * u, foot.y - 120f * u, foot.x - 34f * u, foot.y - (176f + g) * u, foot.x, foot.y - (176f + g) * u)
        cubicTo(foot.x + 34f * u, foot.y - (176f + g) * u, foot.x + 60f * u, foot.y - 120f * u, foot.x + (84f + g) * u, foot.y + (-88f + g) * u)
        quadraticTo(foot.x, foot.y + (-74f + g) * u, foot.x - (84f + g) * u, foot.y + (-88f + g) * u); close()
    }
    drawPath(top(3f), roofLine); drawPath(top(0f), roof)
    if (snow) {
        // 지붕 꼭대기에 소복이 쌓여 물결처럼 흘러내린다.
        val white = if (night) Color(0xFFC9CDEB) else Color.White
        clipPath(top(0f)) {
            drawRect(white, at(-90f, -182f), Size(180f * u, 34f * u))
            for ((x, r) in listOf(-46f to 12f, -28f to 15f, -5f to 11f, 15f to 14f, 38f to 13f)) drawCircle(white, r * u, at(x, -149f))
        }
        drawRoundRect(white, at(36f, -181f), Size(23f * u, 10f * u), CornerRadius(5f * u))
    }
    val glass = at(0f, -122f)
    drawCircle(roofLine, 16f * u, glass); drawCircle(if (night) Color(0xFFFFE08A) else Color(0xFFD8F1FF), 12.5f * u, glass)
    drawRect(roofLine, Offset(glass.x - 1.3f * u, glass.y - 12f * u), Size(2.6f * u, 24f * u)); drawRect(roofLine, Offset(glass.x - 12f * u, glass.y - 1.3f * u), Size(24f * u, 2.6f * u))
    drawHomeDoor(foot, 0.72f * u, 0f)
}

private fun DrawScope.tree(foot: Offset, u: Float, c: Dye, sway: Float) = rotate(sway * 0.4f, foot) {
    val bark = Color(0xFFB98A68)
    drawPath(Path().apply { moveTo(foot.x - 11f * u, foot.y); quadraticTo(foot.x - 5f * u, foot.y - 50f * u, foot.x - 7f * u, foot.y - 96f * u); lineTo(foot.x + 7f * u, foot.y - 96f * u); quadraticTo(foot.x + 5f * u, foot.y - 50f * u, foot.x + 12f * u, foot.y); close() }, bark)
    rotate(sway, Offset(foot.x, foot.y - 90f * u)) {
        val top = listOf(Triple(0f, -150f, 42f), Triple(-32f, -120f, 34f), Triple(33f, -122f, 35f), Triple(0f, -106f, 34f))
        for ((x, y, r) in top) drawCircle(c.leafDark, (r + 3f) * u, Offset(foot.x + x * u, foot.y + (y + 3f) * u))
        for ((x, y, r) in top) drawCircle(c.leaf, r * u, Offset(foot.x + x * u, foot.y + y * u))
        for ((x, y) in listOf(-18f to -152f, 20f to -138f, -36f to -118f, 6f to -112f, 38f to -110f)) drawCircle(Color.White.copy(alpha = 0.35f), 5f * u, Offset(foot.x + x * u, foot.y + y * u))
    }
}

private fun DrawScope.flowers(w: Float, h: Float, lawn: Float, u: Float, season: Season, night: Boolean, time: Float) {
    if (season == Season.WINTER) return
    val petals = when (season) {
        Season.SPRING -> listOf(Color(0xFFFFFFFF), Color(0xFFFFC2D4), Color(0xFFFFE08A))
        Season.AUTUMN -> listOf(Color(0xFFFFFFFF), Color(0xFFFF9F7A), Color(0xFFE0A5F0))
        else -> listOf(Color(0xFFFFFFFF), Color(0xFFFFB3C0), Color(0xFFB9D4FF))
    }
    val n = (w / u / 26f).toInt()
    for (i in 0 until n) {
        val o = Offset(w * (i + 0.5f) / n + (i * 37 % 17 - 8) * u, lawn + (h - lawn) * (0.24f + (i * 5 % 7) * 0.1f))
        val sway = sin(time * 1.6f + i) * 1.6f * u
        val p = petals[i % 3].let { if (night) it.copy(alpha = 0.72f) else it }
        for (a in 0..4) drawCircle(p, 3.6f * u, Offset(o.x + sway + cos(a * 2 * PI.toFloat() / 5) * 4.3f * u, o.y + sin(a * 2 * PI.toFloat() / 5) * 4.3f * u))
        drawCircle(Color(0xFFFFCE58), 3f * u, Offset(o.x + sway, o.y))
    }
}

/** 공기에 떠다니는 것. 봄에는 꽃잎, 여름에는 나비와 밤의 반딧불이, 가을에는 낙엽, 겨울에는 눈. */
private fun DrawScope.drift(w: Float, lawn: Float, u: Float, season: Season, night: Boolean, time: Float) {
    if (season == Season.SUMMER) {
        if (night) for (i in 0 until 9) {
            val o = Offset(w * ((i * 0.137f + 0.08f) % 1f) + sin(time * 0.6f + i * 2f) * 26f * u, lawn - (20f + i * 23 % 130) * u + cos(time * 0.8f + i) * 14f * u)
            val a = 0.5f + 0.5f * sin(time * 2f + i * 1.7f)
            drawCircle(Color(0xFFF6FF9A).copy(alpha = 0.25f * a), 9f * u, o); drawCircle(Color(0xFFFBFFC4).copy(alpha = a), 3f * u, o)
        } else for (i in 0..1) {
            val o = Offset(w * (0.42f + 0.22f * i) + sin(time * 0.5f + i * 3f) * 60f * u, lawn - (92f + i * 40f) * u + sin(time * 1.3f + i) * 22f * u)
            val flap = 0.35f + 0.65f * kotlin.math.abs(sin(time * 7f + i))
            val c = if (i == 0) Color(0xFFFFF3B0) else Color(0xFFFFD0DE)
            for (s in listOf(-1f, 1f)) { drawOval(c, Rect(o.x + minOf(0f, s * 11f * flap) * u, o.y - 9f * u, o.x + maxOf(0f, s * 11f * flap) * u, o.y + 2f * u).topLeft, Size(11f * flap * u, 11f * u)); drawOval(c, Offset(o.x + minOf(0f, s * 7f * flap) * u, o.y), Size(7f * flap * u, 7f * u)) }
            drawRoundRect(Color(0xFF8A5F52), Offset(o.x - 1.1f * u, o.y - 7f * u), Size(2.2f * u, 13f * u), CornerRadius(1.1f * u))
        }
        return
    }
    val n = if (season == Season.WINTER) 34 else 14
    for (i in 0 until n) {
        val fall = (i * 0.0731f + time * (if (season == Season.WINTER) 0.05f else 0.035f) * (1f + i % 3 * 0.25f)) % 1f
        val o = Offset((i * 0.618f % 1f) * w + sin(time * 0.8f + i) * 18f * u, fall * (lawn + 40f * u))
        when (season) {
            Season.WINTER -> drawCircle(Color.White.copy(alpha = 0.9f), (2f + i % 3) * u, o)
            Season.SPRING -> rotate(time * 40f + i * 50f, o) { drawOval(Color(0xFFFFA9C6), Offset(o.x - 3f * u, o.y - 5f * u), Size(6f * u, 10f * u)) }
            else -> rotate(time * 50f + i * 50f, o) { drawOval(if (i % 2 == 0) Color(0xFFE8834A) else Color(0xFFF2B34F), Offset(o.x - 3.4f * u, o.y - 5.6f * u), Size(6.8f * u, 11.2f * u)) }
        }
    }
}
