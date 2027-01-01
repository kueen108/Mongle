package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kokomasoft.mongle.core.RoomTheme

enum class DayPhase { MORNING, DAY, SUNSET, NIGHT;
    companion object {
        fun of(hour: Int) = when (hour) {
            in 5..9 -> MORNING
            in 10..16 -> DAY
            in 17..19 -> SUNSET
            else -> NIGHT
        }
    }
}

class RoomColors(
    val wallTop: Color, val wallBottom: Color, val motif: Color,
    val floorTop: Color, val floorBottom: Color, val plank: Color,
    val board: Color, val curtain: Color, val curtainLine: Color,
    val rug: Color, val rugRing: Color, val wood: Color, val woodLine: Color,
)

fun roomColors(t: RoomTheme) = when (t) {
    RoomTheme.PEACH -> RoomColors(
        Color(0xFFFFE9DC), Color(0xFFFFDACB), Color(0xFFFFF5EC),
        Color(0xFFF6D3AF), Color(0xFFEDBE93), Color(0xFFE3AF82),
        Color(0xFFFFF8F0), Color(0xFFFFAFA8), Color(0xFFDE8580),
        Color(0xFFFFF6EA), Color(0xFFFFC3B8), Color(0xFFE9B483), Color(0xFFB37C50),
    )
    RoomTheme.MINT -> RoomColors(
        Color(0xFFE1F5E8), Color(0xFFC9ECD6), Color(0xFFF3FCF5),
        Color(0xFFEBD8B6), Color(0xFFDCC297), Color(0xFFCDB083),
        Color(0xFFFAFFF8), Color(0xFFFFE08F), Color(0xFFD9AD4C),
        Color(0xFFFBFFF5), Color(0xFFA5DDB6), Color(0xFFDDB889), Color(0xFFA17C50),
    )
    RoomTheme.LAVENDER -> RoomColors(
        Color(0xFFECE5FF), Color(0xFFDACFFB), Color(0xFFFAF6FF),
        Color(0xFFE6CFE0), Color(0xFFD5B6D0), Color(0xFFC5A2C1),
        Color(0xFFFDFAFF), Color(0xFFA9B8F5), Color(0xFF7584CB),
        Color(0xFFFDF8FF), Color(0xFFC9B4F4), Color(0xFFDDB6C6), Color(0xFF9F7389),
    )
    RoomTheme.OCEAN -> RoomColors(
        Color(0xFFE0F5FF), Color(0xFFC3E7FA), Color(0xFFF4FCFF),
        Color(0xFFF7E3BE), Color(0xFFECCF9E), Color(0xFFDDBB86),
        Color(0xFFFBFEFF), Color(0xFF8CCBEA), Color(0xFF4F97BD),
        Color(0xFFFAFEFF), Color(0xFF9FD8EC), Color(0xFFE6C595), Color(0xFFA9824F),
    )
    RoomTheme.COCOA -> RoomColors(
        Color(0xFFF6E3D0), Color(0xFFEBCFB4), Color(0xFFFFF4E6),
        Color(0xFFC79873), Color(0xFFB07F5C), Color(0xFF99694A),
        Color(0xFFFFF7EC), Color(0xFFD9695F), Color(0xFFA5433D),
        Color(0xFFFFF6EA), Color(0xFFE8A18A), Color(0xFFB98458), Color(0xFF7A5136),
    )
}

/** 바닥이 시작되는 높이와 펫이 서는 높이(화면 비율). */
const val FLOOR_AT = 0.60f
const val STAND_AT = 0.735f

/** 창밖 계절. */
enum class Season { SPRING, SUMMER, AUTUMN, WINTER;
    companion object { fun of(month: Int) = when (month) { in 3..5 -> SPRING; in 6..8 -> SUMMER; in 9..11 -> AUTUMN; else -> WINTER } }
}

/** 방을 깊이에 따라 나눈 겹. 폰을 기울이면 겹마다 다르게 밀려 입체로 보인다. */
enum class RoomLayer {
    WALL, VIEW, WINDOW, SHELF, FLOOR, LEFT, RIGHT, RUG;
}

fun DrawScope.drawRoom(theme: RoomTheme, phase: DayPhase, dark: Boolean, season: Season = Season.SUMMER) {
    for (l in RoomLayer.entries) drawRoom(l, theme, phase, dark, season)
    if (phase == DayPhase.SUNSET) drawRect(Color(0x14FF7A3C), size = size)
}

/** [peek]는 창밖 풍경이 벽보다 더 밀리는 만큼, [spill]은 펼친 폰에서 벽과 바닥이 양옆으로 더 이어지는 너비, [hung]은 액자에 건 펫의 그림. */
fun DrawScope.drawRoom(layer: RoomLayer, theme: RoomTheme, phase: DayPhase, dark: Boolean, season: Season, peek: Offset = Offset.Zero, spill: Float = 0f, hung: ImageBitmap? = null) {
    val c = roomColors(theme)
    val w = size.width
    val h = size.height
    val u = w / 400f
    val floor = h * FLOOR_AT
    when (layer) {
        RoomLayer.WALL -> inset(-spill, 0f, -spill, 0f) {
            val all = size.width
            wallpaper(theme, c, u, floor); drawRect(c.board, Offset(0f, floor - 13f * u), Size(all, 13f * u)); drawRect(c.plank.copy(alpha = 0.55f), Offset(0f, floor - 1f * u), Size(all, 2.5f * u))
        }
        RoomLayer.FLOOR -> { inset(-spill, 0f, -spill, 0f) { planks(c, u, floor) }; if (!dark) sunbeam(u, floor, phase) }
        else -> withTransform({ scale(u, u, Offset.Zero) }) {
            val f = floor / u
            val rugY = h / u * STAND_AT - 4f
            when (layer) {
                RoomLayer.VIEW -> drawView(Offset(130f, f - 268f), phase, season, peek)
                RoomLayer.WINDOW -> drawWindow(Offset(130f, f - 268f), c)
                RoomLayer.SHELF -> drawShelf(Offset(314f, f - 160f), c, hung)
                RoomLayer.LEFT -> drawPottedPlant(Offset(45f, f + 34f))
                RoomLayer.RIGHT -> drawLamp(Offset(356f, f + 26f), c, lit = phase == DayPhase.NIGHT && !dark)
                else -> { drawRug(Offset(200f, rugY), c); drawToys(Offset(104f, rugY + 66f), Offset(300f, rugY + 68f)) }
            }
        }
    }
}

/** 창문 모양 그대로 바닥에 누운 빛. */
private fun DrawScope.sunbeam(u: Float, floor: Float, phase: DayPhase) {
    val (light, slant) = when (phase) {
        DayPhase.MORNING -> Color(0xFFFFF3C4).copy(alpha = 0.55f) to 70f
        DayPhase.DAY -> Color(0xFFFFF8DC).copy(alpha = 0.50f) to 36f
        DayPhase.SUNSET -> Color(0xFFFFC08A).copy(alpha = 0.42f) to 104f
        DayPhase.NIGHT -> Color(0xFFBFD0FF).copy(alpha = 0.20f) to 44f
    }
    for (k in 0..1) for (j in 0..1) {
        val x = 58f + k * 76f
        val a = 14f + j * 46f; val b = a + 40f
        fun at(px: Float, py: Float) = Offset((px + slant * py / 100f + (px - 130f) * py / 260f) * u, floor + py * u)
        drawPath(Path().apply { val p = listOf(at(x, a), at(x + 68f, a), at(x + 68f, b), at(x, b)); moveTo(p[0].x, p[0].y); p.drop(1).forEach { lineTo(it.x, it.y) }; close() }, light)
    }
}

private fun DrawScope.wallpaper(theme: RoomTheme, c: RoomColors, u: Float, floor: Float) {
    val w = size.width
    drawRect(Brush.verticalGradient(listOf(c.wallTop, c.wallBottom), 0f, floor), size = Size(w, floor))
    // 벽지 무늬
    var row = 0
    var y = 26f * u
    while (y < floor - 20f * u) {
        var x = (if (row % 2 == 0) 22f else 52f) * u
        while (x < w) {
            when (theme) {
                RoomTheme.PEACH -> drawHeart(Offset(x, y), 5.2f * u, c.motif)
                RoomTheme.MINT -> {
                    rotate(-35f, Offset(x, y)) { drawOval(c.motif, Offset(x - 7f * u, y - 3f * u), Size(8f * u, 5f * u)) }
                    rotate(35f, Offset(x, y)) { drawOval(c.motif, Offset(x - 1f * u, y - 3f * u), Size(8f * u, 5f * u)) }
                }
                RoomTheme.LAVENDER -> drawStar(Offset(x, y), 6.5f * u, c.motif)
                RoomTheme.OCEAN -> drawPath(Path().apply {
                    moveTo(x - 11f * u, y); quadraticTo(x - 5.5f * u, y - 8f * u, x, y); quadraticTo(x + 5.5f * u, y + 8f * u, x + 11f * u, y)
                }, c.motif, style = Stroke(3.4f * u, cap = StrokeCap.Round))
                RoomTheme.COCOA -> { drawCircle(c.motif, 6f * u, Offset(x, y)); drawCircle(c.wallBottom, 1.3f * u, Offset(x - 2f * u, y - 1.5f * u)); drawCircle(c.wallBottom, 1.3f * u, Offset(x + 2.2f * u, y + 1.4f * u)) }
            }
            x += 60f * u
        }
        y += 44f * u
        row++
    }

}

private fun DrawScope.planks(c: RoomColors, u: Float, floor: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(c.floorTop, c.floorBottom), floor, h), Offset(0f, floor), Size(w, h - floor))
    for (i in 1..5) {
        val t = i / 5f
        val py = floor + (h - floor) * t * t
        drawLine(c.plank.copy(alpha = 0.45f), Offset(0f, py), Offset(w, py), 2f * u)
        val prev = floor + (h - floor) * ((i - 1) / 5f) * ((i - 1) / 5f)
        for (k in 0..2) {
            val px = w * ((k * 0.37f + i * 0.19f) % 1f)
            drawLine(c.plank.copy(alpha = 0.45f), Offset(px, prev), Offset(px + (px - w / 2) * 0.05f, py), 2f * u)
        }
    }
}

private fun outlined(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun windowGlass() = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, 156f, 178f, CornerRadius(76f), CornerRadius(76f), CornerRadius(12f), CornerRadius(12f))) }

/** 창밖 풍경. 멀리 있는 것일수록 많이 밀린다. */
private fun DrawScope.drawView(o: Offset, phase: DayPhase, season: Season, peek: Offset) = translate(o.x - 78f, o.y) {
    val glass = windowGlass()
    val sky = when (phase) {
        DayPhase.MORNING -> listOf(Color(0xFFBFE6FF), Color(0xFFFFF3D6))
        DayPhase.DAY -> listOf(Color(0xFF9BD8FF), Color(0xFFDDF3FF))
        DayPhase.SUNSET -> listOf(Color(0xFFFFA98F), Color(0xFFFFE0A8))
        DayPhase.NIGHT -> listOf(Color(0xFF41508F), Color(0xFF8A8FCB))
    }
    clipPath(glass) {
        drawRect(Brush.verticalGradient(sky, 0f, 178f), size = Size(156f, 178f))
        translate(peek.x, peek.y) { when (phase) {
            DayPhase.NIGHT -> {
                drawCircle(Color(0x33FFF4C4), 30f, Offset(112f, 52f))
                drawCircle(Color(0xFFFFF1B8), 19f, Offset(112f, 52f))
                drawCircle(Color(0xFFF6E29A), 3.6f, Offset(106f, 47f))
                drawCircle(Color(0xFFF6E29A), 2.6f, Offset(117f, 58f))
                for ((x, y, r) in listOf(Triple(36f, 48f, 6f), Triple(62f, 26f, 4.5f), Triple(24f, 92f, 4.5f), Triple(128f, 100f, 5f), Triple(88f, 84f, 3.6f))) {
                    drawStar(Offset(x, y), r, Color(0xFFFFF7D9))
                }
            }
            DayPhase.SUNSET -> drawCircle(Color(0xFFFFF2BE), 24f, Offset(110f, 104f))
            else -> {
                drawCircle(Color(0x55FFF6C8), 32f, Offset(116f, 48f))
                drawCircle(Color(0xFFFFE68A), 20f, Offset(116f, 48f))
            }
        } }
        val cloud = if (phase == DayPhase.NIGHT) Color(0x55FFFFFF) else Color(0xEEFFFFFF)
        cloud(Offset(46f + peek.x * 0.75f, 70f + peek.y * 0.75f), 1f, cloud)
        cloud(Offset(106f + peek.x * 0.6f, 100f + peek.y * 0.6f), 0.68f, cloud)
        val night = phase == DayPhase.NIGHT
        val (hill, hill2) = when (season) {
            Season.SPRING -> if (night) Color(0xFF8A7BAA) to Color(0xFF66699A) else Color(0xFFFFCBDA) to Color(0xFFA9DFA4)
            Season.SUMMER -> if (night) Color(0xFF55709A) to Color(0xFF486189) else Color(0xFFA9DFA4) to Color(0xFF8ED193)
            Season.AUTUMN -> if (night) Color(0xFF7F6B8E) to Color(0xFF695C86) else Color(0xFFFFC98A) to Color(0xFFF0A46A)
            Season.WINTER -> if (night) Color(0xFFB9C4EA) to Color(0xFFA3B0DE) else Color(0xFFFFFFFF) to Color(0xFFE6F1FA)
        }
        drawOval(hill, Offset(-40f + peek.x * 0.45f, 128f + peek.y * 0.3f), Size(140f, 90f))
        drawOval(hill2, Offset(58f + peek.x * 0.25f, 138f + peek.y * 0.2f), Size(140f, 90f))
        if (season != Season.SUMMER) for (i in 0 until 16) {
            val p = Offset((i * 47 % 150) + 4f, (i * 71 % 150) + 8f)
            when (season) {
                Season.WINTER -> drawCircle(Color.White.copy(alpha = 0.95f), 2.2f + i % 3, p)
                Season.SPRING -> if (i % 2 == 0) rotate(i * 40f, p) { drawOval(Color(0xFFFFA9C6), Offset(p.x - 2.4f, p.y - 4.2f), Size(4.8f, 8.4f)) }
                else -> if (i % 2 == 0) rotate(i * 40f, p) { drawOval(Color(0xFFE8834A), Offset(p.x - 2.8f, p.y - 4.6f), Size(5.6f, 9.2f)) }
            }
        }
    }
}

private fun DrawScope.drawWindow(o: Offset, c: RoomColors) = translate(o.x - 78f, o.y) {
    val glass = windowGlass()
    drawPath(glass, c.woodLine, style = Stroke(15f))
    drawPath(glass, c.board, style = Stroke(10f))
    drawLine(c.woodLine, Offset(78f, 5f), Offset(78f, 173f), 10f)
    drawLine(c.woodLine, Offset(5f, 92f), Offset(151f, 92f), 10f)
    drawLine(c.board, Offset(78f, 3f), Offset(78f, 175f), 5.5f)
    drawLine(c.board, Offset(3f, 92f), Offset(153f, 92f), 5.5f)
    drawRoundRect(c.woodLine, Offset(-17f, 175f), Size(190f, 17f), CornerRadius(8f))
    drawRoundRect(c.board, Offset(-14f, 178f), Size(184f, 11f), CornerRadius(5.5f))
    // 양쪽으로 묶은 커튼
    for (s in listOf(false, true)) withTransform({ if (s) scale(-1f, 1f, Offset(78f, 0f)) }) {
        val cur = Path().apply {
            moveTo(-22f, -16f)
            lineTo(62f, -16f)
            cubicTo(54f, 40f, 22f, 84f, -6f, 102f)
            cubicTo(4f, 122f, 8f, 146f, 4f, 166f)
            quadraticTo(-12f, 172f, -26f, 166f)
            close()
        }
        drawPath(cur, c.curtain)
        clipPath(cur) {
            for (x in listOf(-6f, 14f, 36f)) {
                drawPath(Path().apply { moveTo(x + 4f, -16f); cubicTo(x, 40f, x - 14f, 80f, -14f, 102f) }, c.curtainLine.copy(alpha = 0.35f), style = outlined(3f))
            }
            drawLine(c.curtainLine.copy(alpha = 0.35f), Offset(-8f, 112f), Offset(-6f, 166f), 3f)
        }
        drawPath(cur, c.curtainLine, style = outlined(3f))
        drawRoundRect(c.curtainLine, Offset(-26f, 95f), Size(26f, 13f), CornerRadius(6f))
        drawRoundRect(c.board, Offset(-23.5f, 97.5f), Size(21f, 8f), CornerRadius(4f))
    }
    drawRoundRect(c.woodLine, Offset(-36f, -25f), Size(228f, 13f), CornerRadius(6.5f))
    drawRoundRect(c.wood, Offset(-33.5f, -22.5f), Size(223f, 8f), CornerRadius(4f))
    drawCircle(c.woodLine, 10f, Offset(-36f, -18.5f)); drawCircle(c.wood, 7.4f, Offset(-36f, -18.5f))
    drawCircle(c.woodLine, 10f, Offset(192f, -18.5f)); drawCircle(c.wood, 7.4f, Offset(192f, -18.5f))
}

internal fun DrawScope.cloud(o: Offset, k: Float, c: Color) {
    val p = Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(o.x - 26f * k, o.y - 6f * k, o.x + 28f * k, o.y + 10f * k, CornerRadius(8f * k)))
    }
    val b = Path().apply { addOval(Rect(Offset(o.x - 6f * k, o.y - 6f * k), 14f * k)) }
    val d = Path().apply { addOval(Rect(Offset(o.x + 12f * k, o.y - 2f * k), 10f * k)) }
    drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Union, Path.combine(androidx.compose.ui.graphics.PathOperation.Union, p, b), d), c)
}

/** 방의 액자가 걸린 자리. 바닥선([FLOOR_AT])의 가운데 x가 200인 400 너비 좌표에서 [floor]는 바닥의 y. */
fun frameSpot(floor: Float, hung: ImageBitmap?): Rect {
    val (w, h) = frameSize(hung)
    return Rect(Offset(315f - w / 2, floor - 160f - 50f - h), Size(w, h))
}

/** 그림을 걸면 그림 모양에 맞춰 액자가 커진다. */
private fun frameSize(hung: ImageBitmap?): Size {
    if (hung == null) return Size(74f, 62f)
    val k = 80f / maxOf(hung.width, hung.height)
    return Size(hung.width * k + 16f, hung.height * k + 16f)
}

private fun DrawScope.drawShelf(o: Offset, c: RoomColors, hung: ImageBitmap?) = translate(o.x, o.y) {
    // 액자
    val s = frameSize(hung)
    val at = Offset(1f - s.width / 2, -50f - s.height)
    drawRoundRect(c.woodLine, at, s, CornerRadius(12f))
    drawRoundRect(c.wood, at + Offset(3f, 3f), Size(s.width - 6f, s.height - 6f), CornerRadius(9.5f))
    if (hung == null) {
        drawRoundRect(Color(0xFFFFFBF3), at + Offset(9f, 9f), Size(s.width - 18f, s.height - 18f), CornerRadius(6f))
        drawHeart(Offset(1f, -81f), 12f, Color(0xFFFFA0AC))
    } else {
        val room = Size(s.width - 16f, s.height - 16f)
        withTransform({ translate(at.x + 8f, at.y + 8f); scale(room.width / hung.width, room.height / hung.height, Offset.Zero) }) { drawImage(hung, filterQuality = FilterQuality.High) }
        drawRect(c.woodLine, at + Offset(8f, 8f), room, style = outlined(1.6f))
    }
    // 선반 위 소품
    val books = listOf(Triple(-48f, 34f, Color(0xFF9CCBE8)), Triple(-35f, 40f, Color(0xFFFFC978)), Triple(-22f, 31f, Color(0xFFF59CA9)))
    for ((x, bh, col) in books) {
        drawRoundRect(c.woodLine, Offset(x, -bh), Size(13.5f, bh + 2f), CornerRadius(4f))
        drawRoundRect(col, Offset(x + 2f, -bh + 2f), Size(9.5f, bh), CornerRadius(2.5f))
        drawLine(Color.White.copy(alpha = 0.7f), Offset(x + 4.5f, -bh + 8f), Offset(x + 9f, -bh + 8f), 2f, StrokeCap.Round)
    }
    translate(26f, 0f) {
        val leaf = Color(0xFF93CF8B); val leafL = Color(0xFF55935A)
        for (a in listOf(-50f, 50f, -18f, 18f)) rotate(a, Offset(0f, -16f)) {
            drawOval(leafL, Offset(-6.8f, -46f), Size(13.6f, 32f)); drawOval(leaf, Offset(-4.6f, -43.8f), Size(9.2f, 28f))
        }
        val pot = Path().apply { moveTo(-15f, -20f); lineTo(15f, -20f); quadraticTo(14f, 0f, 9f, 0f); lineTo(-9f, 0f); quadraticTo(-14f, 0f, -15f, -20f); close() }
        drawPath(pot, Color(0xFFFFFDF8)); drawPath(pot, c.woodLine, style = outlined(2.8f))
        drawCircle(InkBrown, 1.4f, Offset(-4.5f, -11f)); drawCircle(InkBrown, 1.4f, Offset(4.5f, -11f))
        drawArc(InkBrown, 20f, 140f, false, Offset(-2.4f, -11.5f), Size(4.8f, 4.4f), style = outlined(1.5f))
    }
    drawRoundRect(c.woodLine, Offset(-62f, -1f), Size(126f, 13f), CornerRadius(6.5f))
    drawRoundRect(c.wood, Offset(-59.5f, 1.5f), Size(121f, 8f), CornerRadius(4f))
}

private fun DrawScope.drawPottedPlant(o: Offset) = translate(o.x, o.y) {
    groundShadow(0f, 0f, 36f)
    val leaf = Color(0xFF9AD596); val line = Color(0xFF55935A)
    for ((a, l) in listOf(-46f to 66f, 44f to 62f, -20f to 86f, 20f to 82f, 0f to 96f)) rotate(a, Offset(0f, -42f)) {
        drawOval(line, Offset(-13f, -42f - l), Size(26f, l)); drawOval(leaf, Offset(-10.2f, -42f - l + 2.8f), Size(20.4f, l - 5.6f))
        drawLine(Color(0xFFCDEFC5), Offset(0f, -42f - l * 0.8f), Offset(0f, -50f), 2.6f, StrokeCap.Round)
    }
    val pot = Path().apply { moveTo(-27f, -46f); lineTo(27f, -46f); cubicTo(28f, -14f, 20f, 0f, 14f, 0f); lineTo(-14f, 0f); cubicTo(-20f, 0f, -28f, -14f, -27f, -46f); close() }
    drawPath(pot, Color(0xFFFFB79B)); drawPath(pot, Color(0xFFB8694F), style = outlined(3f))
    drawRoundRect(Color(0xFFB8694F), Offset(-32f, -53f), Size(64f, 15f), CornerRadius(7f))
    drawRoundRect(Color(0xFFFFC7AF), Offset(-29.2f, -50.2f), Size(58.4f, 9.4f), CornerRadius(4.6f))
}

private fun DrawScope.drawLamp(o: Offset, c: RoomColors, lit: Boolean) = translate(o.x, o.y) {
    groundShadow(0f, 0f, 24f)
    if (lit) drawCircle(Brush.radialGradient(listOf(Color(0x88FFE9A0), Color(0x00FFE9A0)), Offset(0f, -112f), 120f), 120f, Offset(0f, -112f))
    drawLine(c.woodLine, Offset(0f, -4f), Offset(0f, -100f), 9f, StrokeCap.Round)
    drawLine(c.wood, Offset(0f, -4f), Offset(0f, -100f), 4f, StrokeCap.Round)
    drawOval(c.woodLine, Offset(-23f, -11f), Size(46f, 14f)); drawOval(c.wood, Offset(-20f, -8.6f), Size(40f, 9f))
    val shade = Path().apply { moveTo(-18f, -138f); lineTo(18f, -138f); quadraticTo(24f, -138f, 26f, -132f); lineTo(37f, -98f); quadraticTo(0f, -86f, -37f, -98f); lineTo(-26f, -132f); quadraticTo(-24f, -138f, -18f, -138f); close() }
    drawPath(shade, if (lit) Color(0xFFFFEBA6) else c.curtain.copy(alpha = 1f))
    drawPath(shade, c.woodLine, style = outlined(3f))
}

private fun DrawScope.drawRug(o: Offset, c: RoomColors) {
    drawOval(Color(0x22805048), Offset(o.x - 152f, o.y - 35f), Size(304f, 84f))
    drawOval(c.rugRing, Offset(o.x - 152f, o.y - 40f), Size(304f, 84f))
    drawOval(c.rug, Offset(o.x - 141f, o.y - 34.5f), Size(282f, 73f))
    drawOval(c.rugRing.copy(alpha = 0.8f), Offset(o.x - 114f, o.y - 26f), Size(228f, 56f), style = Stroke(4f))
    drawOval(c.rugRing.copy(alpha = 0.35f), Offset(o.x - 82f, o.y - 18f), Size(164f, 40f))
}

private fun DrawScope.drawToys(ball: Offset, blocks: Offset) {
    groundShadow(ball.x, ball.y, 24f)
    val b = Path().apply { addOval(Rect(Offset(ball.x, ball.y - 19f), 20f)) }
    drawPath(b, Color(0xFFFFFDF6))
    clipPath(b) {
        drawOval(Color(0xFFFF97A0), Offset(ball.x - 34f, ball.y - 42f), Size(28f, 46f))
        drawOval(Color(0xFF8FD0F0), Offset(ball.x + 6f, ball.y - 42f), Size(28f, 46f))
    }
    drawPath(b, Color(0xFFB37C6A), style = Stroke(3f))
    drawCircle(Color.White, 3.4f, Offset(ball.x - 8f, ball.y - 28f))

    groundShadow(blocks.x, blocks.y, 30f)
    fun block(x: Float, y: Float, col: Color, line: Color, deg: Float) = rotate(deg, Offset(x, y)) {
        drawRoundRect(line, Offset(x - 13f, y - 26f), Size(26f, 26f), CornerRadius(7f))
        drawRoundRect(col, Offset(x - 10.4f, y - 23.4f), Size(20.8f, 20.8f), CornerRadius(4.8f))
    }
    block(blocks.x - 14f, blocks.y, Color(0xFFFFD583), Color(0xFFBE8B35), 0f)
    block(blocks.x + 13f, blocks.y, Color(0xFFA9DDB5), Color(0xFF5B9A70), 0f)
    block(blocks.x, blocks.y - 26f, Color(0xFFFFABB5), Color(0xFFBE6272), -7f)
    drawHeart(Offset(blocks.x - 1.4f, blocks.y - 39f), 5.5f, Color(0xFFFFF7F3))
}

private fun DrawScope.groundShadow(x: Float, y: Float, r: Float) {
    withTransform({ scale(1f, 0.24f, Offset(x, y)) }) {
        drawCircle(Brush.radialGradient(0f to Color(0x44805048), 0.7f to Color(0x22805048), 1f to Color(0x00805048), center = Offset(x, y), radius = r * 1.15f), r * 1.15f, Offset(x, y))
    }
}

fun heartPath(o: Offset, r: Float) = Path().apply {
    moveTo(o.x, o.y + r * 0.95f)
    cubicTo(o.x - r * 1.55f, o.y - r * 0.05f, o.x - r * 1.0f, o.y - r * 1.15f, o.x - r * 0.45f, o.y - r * 0.92f)
    cubicTo(o.x - r * 0.18f, o.y - r * 0.82f, o.x, o.y - r * 0.62f, o.x, o.y - r * 0.42f)
    cubicTo(o.x, o.y - r * 0.62f, o.x + r * 0.18f, o.y - r * 0.82f, o.x + r * 0.45f, o.y - r * 0.92f)
    cubicTo(o.x + r * 1.0f, o.y - r * 1.15f, o.x + r * 1.55f, o.y - r * 0.05f, o.x, o.y + r * 0.95f)
    close()
}

fun DrawScope.drawHeart(o: Offset, r: Float, c: Color) = drawPath(heartPath(o, r), c)

/** 불 끈 방의 푸른 어둠. 펫 위에도 덮인다. */
fun DrawScope.drawNightVeil(amount: Float, spill: Float = 0f) {
    if (amount <= 0.01f) return
    drawRect(Color(0xFF333A78).copy(alpha = 0.40f * amount), Offset(-spill, 0f), Size(size.width + spill * 2, size.height))
    val o = Offset(size.width * 0.5f, size.height * STAND_AT - size.width * 0.16f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE7B0).copy(alpha = 0.20f * amount), Color.Transparent), o, size.width * 0.55f), size.width * 0.55f, o)
}

/** 잠든 펫을 덮는 이불. 펫 좌표계. */
fun DrawScope.drawBlanket(center: Offset, unit: Float, halfWidth: Float, height: Float, breath: Float) {
    withTransform({ translate(center.x, center.y); scale(unit, unit, Offset.Zero) }) {
        val w = halfWidth * 1.2f
        val top = -height * 0.24f - breath * 2f
        val p = Path().apply {
            moveTo(-w * 0.86f, top + 6f)
            cubicTo(-w * 0.4f, top - 7f, w * 0.4f, top - 7f, w * 0.86f, top + 6f)
            cubicTo(w * 1.12f, top + 22f, w * 1.20f, 2f, w * 1.12f, 9f)
            quadraticTo(w * 0.94f, 17f, w * 0.75f, 9f)
            quadraticTo(w * 0.56f, 18f, w * 0.375f, 10f)
            quadraticTo(w * 0.19f, 19f, 0f, 10f)
            quadraticTo(-w * 0.19f, 19f, -w * 0.375f, 10f)
            quadraticTo(-w * 0.56f, 18f, -w * 0.75f, 9f)
            quadraticTo(-w * 0.94f, 17f, -w * 1.12f, 9f)
            cubicTo(-w * 1.20f, 2f, -w * 1.12f, top + 22f, -w * 0.86f, top + 6f)
            close()
        }
        drawPath(p, Color(0xFFFFC9CF))
        clipPath(p) {
            for (i in -4..4) for (j in 0..2) {
                val x = i * 28f + (if (j % 2 == 0) 0f else 14f)
                drawHeart(Offset(x, top + 24f + j * 17f), 4f, Color(0xFFFFF1F1))
            }
            drawPath(Path().apply { moveTo(-w, top + 9f); cubicTo(-w * 0.4f, top - 4f, w * 0.4f, top - 4f, w, top + 9f) }, Color(0xFFFFF6F2), style = Stroke(15f))
        }
        drawPath(p, Color(0xFFCB7F8B), style = outlined(3.2f))
    }
}

/** 욕조 앞면과 거품. */
fun DrawScope.drawTub(center: Offset, unit: Float, foam: Float, time: Float) {
    withTransform({ translate(center.x, center.y); scale(unit, unit, Offset.Zero) }) {
        val line = Color(0xFF7FA3C4)
        val p = Path().apply {
            moveTo(-118f, -46f); lineTo(118f, -46f)
            cubicTo(116f, 2f, 96f, 18f, 70f, 18f); lineTo(-70f, 18f)
            cubicTo(-96f, 18f, -116f, 2f, -118f, -46f); close()
        }
        for (s in listOf(-1f, 1f)) { drawCircle(line, 11f, Offset(s * 62f, 20f)); drawCircle(Color(0xFFFFD98A), 7.8f, Offset(s * 62f, 20f)) }
        drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFDFEFF), Color(0xFFD8EAFA)), -46f, 18f))
        drawPath(p, line, style = outlined(3.4f))
        drawHeart(Offset(0f, -12f), 11f, Color(0xFFFFB3BE))
        drawRoundRect(line, Offset(-127f, -58f), Size(254f, 19f), CornerRadius(9.5f))
        drawRoundRect(Color(0xFFFFFFFF), Offset(-124f, -55f), Size(248f, 13f), CornerRadius(6.5f))
        val n = 13
        for (pass in 0..1) for (i in 0 until n) {
            val x = -108f + i * 18f
            val r = (9f + (i * 7 % 5) * 1.6f) * (0.55f + foam * 0.75f) + kotlin.math.sin(time * 2f + i) * 0.8f
            val o = Offset(x, -58f - (i * 5 % 3) * 4f * foam)
            if (pass == 0) drawCircle(Color(0xFFA9CBE6), r + 2.6f, o) else { drawCircle(Color(0xFFF9FDFF), r, o); drawCircle(Color.White, r * 0.3f, Offset(o.x - r * 0.35f, o.y - r * 0.35f)) }
        }
    }
}

/** 미워할 수 없는 응가. */
fun DrawScope.drawPoop(o: Offset, u: Float, time: Float) {
    withTransform({ translate(o.x, o.y); scale(u, u, Offset.Zero) }) {
        groundShadow(0f, 0f, 20f)
        val line = Color(0xFF7D5340); val col = Color(0xFFC08A68)
        for (pass in 0..1) for ((y, rx, ry) in listOf(Triple(-8f, 19f, 9.5f), Triple(-19f, 13.5f, 8.5f), Triple(-29f, 7.5f, 7f))) {
            val e = if (pass == 0) 2.8f else 0f
            drawOval(if (pass == 0) line else col, Offset(-rx - e, y - ry - e), Size((rx + e) * 2, (ry + e) * 2))
        }
        drawOval(Color.White.copy(alpha = 0.4f), Offset(-11f, -24f), Size(7f, 4f))
        drawCircle(InkBrown, 1.9f, Offset(-6f, -10f)); drawCircle(InkBrown, 1.9f, Offset(6f, -10f))
        drawArc(InkBrown, 10f, 160f, false, Offset(-3f, -10.5f), Size(6f, 5f), style = outlined(1.8f))
        for (s in listOf(-1f, 1f)) {
            val x = s * 17f
            val d = kotlin.math.sin(time * 2.4f + s) * 2f
            drawPath(Path().apply { moveTo(x, -32f + d); cubicTo(x + 4f, -37f + d, x - 4f, -41f + d, x, -46f + d) }, Color(0x88B79A6A), style = outlined(2.4f))
        }
    }
}
