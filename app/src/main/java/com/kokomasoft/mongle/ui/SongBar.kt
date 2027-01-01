package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.Ear
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import kotlin.math.PI
import kotlin.math.sin

/** 노래를 가르치고 듣는 동안 방 아래쪽에 놓이는 판. */
@Composable
fun SongBar(m: GameModel, pet: PetState, modifier: Modifier) = Column(modifier.padding(horizontal = 14.dp).fillMaxWidth().card(30.dp).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    when (m.singing) {
        Singing.READY -> {
            CuteText(tr("노래를 가르쳐 주세요"), 22, align = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            CuteText(m.micTrouble ?: tr("아무 노래나 \"나나나\" 하고 흥얼거리면 {0} 따라 불러요.", com.kokomasoft.mongle.core.Korean.i(pet.name)), 15, if (m.micTrouble != null) Tone.Berry else Tone.Soft, align = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Wide(tr("흥얼거리기"), Glyph.SONG, true, m::listenSong)
            if (pet.song != null) { Spacer(Modifier.height(8.dp)); Wide(tr("지난번 노래 듣기"), null, false, m::sing) }
            Spacer(Modifier.height(10.dp))
            CuteText(tr("소리는 이 폰 안에서만 듣고, 녹음하거나 보내지 않아요."), 12, Tone.Soft, align = TextAlign.Center)
        }
        Singing.LISTEN -> {
            CuteText(tr("듣고 있어요…"), 20)
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.fillMaxWidth().height(112.dp).background(Color(0xFFF3EEFF), RoundedCornerShape(20.dp)).clipToBounds()) { m.anim.frame; ribbon(m.ear, m.anim.time) }
            Spacer(Modifier.height(12.dp))
            Wide(tr("다 불렀어요"), null, true, m::heardAll)
        }
        Singing.LEARN -> {
            CuteText(tr("음을 외우고 있어요…"), 20)
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.fillMaxWidth().height(112.dp).background(Color(0xFFF3EEFF), RoundedCornerShape(20.dp)).clipToBounds()) {
                m.anim.frame
                for (i in 0..4) drawNote(Offset(size.width * (0.22f + 0.14f * i), size.height * (0.56f - 0.16f * maxOf(0f, sin(m.anim.time * 7f - i * 0.8f)))), size.height / 9f, Color(NOTE_COLORS[i]))
            }
        }
        Singing.SING, Singing.DONE -> {
            Canvas(Modifier.fillMaxWidth().height(112.dp).background(Color(0xFFF3EEFF), RoundedCornerShape(20.dp)).clipToBounds()) { m.anim.frame; val show = m.anim.show; if (show != null) score(show, m.anim.showT * 1000f) else for (i in 0..4) drawStar(Offset(size.width * (0.18f + 0.16f * i), size.height * (0.5f + 0.07f * sin(m.anim.time * 3f + i))), size.height * 0.13f, Color(NOTE_COLORS[i])) }
            Spacer(Modifier.height(12.dp))
            if (m.singing == Singing.SING) Wide(tr("그만 듣기"), Glyph.STOP, false, m::closeSong)
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                JellyButton(m::sing, tr("한 번 더 듣기"), Modifier.weight(1f), padding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)) { CuteText(tr("한 번 더 듣기"), 16, maxLines = 1) }
                JellyButton(m::listenSong, tr("새로 부르기"), Modifier.weight(1f), Tone.Pink, Tone.PinkDeep, padding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)) { CuteText(tr("새로 부르기"), 16, maxLines = 1) }
            }
        }
        null -> Unit
    }
}

@Composable
private fun Wide(text: String, glyph: Glyph?, strong: Boolean, onClick: () -> Unit) =
    JellyButton(onClick, text, Modifier.fillMaxWidth(), if (strong) Tone.Pink else Tone.Paper, if (strong) Tone.PinkDeep else Tone.Edge) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (glyph != null) { Box(Modifier.size(26.dp)) { GlyphIcon(glyph, 26.dp) }; Spacer(Modifier.width(8.dp)) }
            CuteText(text, 18, maxLines = 1)
        }
    }

/** 음높이를 색으로. 낮으면 파랑, 높으면 분홍. */
private fun hue(high: Float): Color {
    val c = listOf(Color(0xFF4BA3E3), Color(0xFF4FB286), Color(0xFFFFB03A), Color(0xFFFF7F93))
    val at = high.coerceIn(0f, 1f) * (c.size - 1); val i = at.toInt().coerceAtMost(c.size - 2)
    return lerp(c[i], c[i + 1], at - i)
}

/** 방금까지 들은 음높이가 리본처럼 흘러간다. */
private fun DrawScope.ribbon(ear: Ear?, time: Float) {
    val seen = ear?.heard.orEmpty()
    val mid = size.height / 2
    val n = 300; val step = size.width * 0.86f / n
    val from = maxOf(0, seen.size - n)
    val notes = seen.mapNotNull { it.note }.sorted()
    if (notes.isEmpty()) {
        // 아직 조용하면 잔물결로 기다린다.
        for (i in 0..40) drawCircle(Color(0xFFCDBFF6), 2.4.dp.toPx(), Offset(size.width * i / 40f, mid + sin(i * 0.5f + time * 4f) * 5.dp.toPx()))
        return
    }
    val low = minOf(notes[notes.size / 20], notes[notes.size / 2] - 5f) - 1f; val top = maxOf(notes[notes.size - 1 - notes.size / 20], notes[notes.size / 2] + 5f) + 1f
    fun y(v: Float) = size.height * (0.88f - 0.76f * ((v - low) / (top - low)).coerceIn(0f, 1f))
    var last: Offset? = null
    for (i in from until seen.size) {
        val v = seen[i].note
        if (v == null) { last = null; continue }
        val o = Offset((i - from) * step, y(v))
        val fade = ((i - from) / 40f).coerceIn(0.15f, 1f)
        last?.let { if (kotlin.math.abs(it.y - o.y) < size.height * 0.3f) drawLine(hue((v - low) / (top - low)).copy(alpha = fade), it, o, (4f + seen[i].loud.coerceAtMost(0.2f) * 45f).dp.toPx(), StrokeCap.Round) }
        last = o
    }
    last?.let { drawCircle(Color.White, 9.dp.toPx(), it); drawCircle(Color(0xFFFF7F93), 6.dp.toPx(), it) }
}

/** 부르는 중인 악보가 왼쪽으로 흘러가고, 지금 부르는 음이 부풀어 빛난다. */
private fun DrawScope.score(s: Synth.Show, ms: Float) {
    val here = size.width * 0.28f
    val k = size.width / 5_200f
    for (b in (ms / s.beat).toInt() - 3..(ms / s.beat).toInt() + 12) { val x = here + (b * s.beat - ms) * k; drawLine(Color(0xFFDCD2F8), Offset(x, 0f), Offset(x, size.height), (if (b % 4 == 0) 2.4f else 1f).dp.toPx()) }
    val tall = 15.dp.toPx()
    for (n in s.sung) {
        val x = here + (n.at - ms) * k; val w = n.long * k
        if (x > size.width || x + w < 0f) continue
        val y = size.height * (0.82f - 0.64f * n.high)
        val on = ms >= n.at && ms < n.at + n.long
        val h = if (on) tall * (1.25f + 0.35f * sin(((ms - n.at) / 90f).coerceAtMost(PI.toFloat()))) else tall
        val c = hue(n.high)
        if (n.at >= s.chorus) drawRoundRect(c.copy(alpha = 0.4f), Offset(x, y + tall * 0.75f), Size((w - 3.dp.toPx()).coerceAtLeast(6.dp.toPx()), tall * 0.55f), CornerRadius(tall))
        drawRoundRect(if (on) c else c.copy(alpha = if (ms > n.at) 0.35f else 0.8f), Offset(x, y - h / 2), Size((w - 3.dp.toPx()).coerceAtLeast(6.dp.toPx()), h), CornerRadius(h / 2))
        if (on) drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.Transparent), y - h / 2, y), Offset(x + h * 0.2f, y - h * 0.4f), Size((w - 3.dp.toPx() - h * 0.4f).coerceAtLeast(2f), h * 0.4f), CornerRadius(h / 4))
    }
    drawLine(Color(0xFFFF7F93), Offset(here, 0f), Offset(here, size.height), 2.5.dp.toPx())
}

private fun DrawScope.drawNote(o: Offset, r: Float, c: Color) {
    drawOval(c, Offset(o.x - r, o.y - r * 0.75f), Size(r * 2, r * 1.5f))
    drawLine(c, Offset(o.x + r * 0.8f, o.y), Offset(o.x + r * 0.8f, o.y - r * 3f), r * 0.45f, StrokeCap.Round)
    drawLine(c, Offset(o.x + r * 0.8f, o.y - r * 3f), Offset(o.x + r * 1.9f, o.y - r * 2.1f), r * 0.45f, StrokeCap.Round)
}
