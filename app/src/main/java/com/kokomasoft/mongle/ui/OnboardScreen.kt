package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawEgg
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.art.formColors
import com.kokomasoft.mongle.art.petColors
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import kotlin.math.exp
import kotlin.math.sin

private const val TAPS = 4

/** 알 고르기 -> 이름 짓기 -> 두드려 깨우기. */
@Composable
fun OnboardScreen(m: GameModel, insets: PaddingValues, ime: Dp, startStep: Int = 0, startEgg: Species? = null, running: Boolean = true) {
    var step by remember { mutableStateOf(startStep) }
    var egg by remember { mutableStateOf(startEgg) }
    var name by remember { mutableStateOf("") }
    var taps by remember { mutableStateOf(0) }
    var time by remember { mutableStateOf(0f) }
    var shake by remember { mutableStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            if (last != 0L) { val dt = ((now - last) / 1e9f).coerceAtMost(0.05f); time += dt; shake *= exp(-3.2f * dt) }
            last = now
        }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { drawSky(time) }
        Column(Modifier.fillMaxSize().padding(top = insets.calculateTopPadding() + 36.dp, start = 20.dp, end = 20.dp, bottom = maxOf(ime, insets.calculateBottomPadding()) + 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CuteText(when (step) { 0 -> if (m.hatching) tr("새 알") else tr("몽글"); 1 -> tr("이름을 지어 주세요"); else -> tr("톡톡 두드려 깨워 주세요") }, if (step == 0) 44 else 27, align = TextAlign.Center)
            if (step == 0) CuteText(tr("함께 자랄 알을 골라 주세요"), 18, Tone.Soft)
            when (step) {
                0 -> {
                    Spacer(Modifier.height(22.dp))
                    Species.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { s ->
                                val on = egg == s
                                JellyButton({ egg = s }, "${s.label}. ${s.blurb}", Modifier.weight(1f).height(196.dp), if (on) Color(0xFFFFE9EC) else Tone.Paper, if (on) Tone.Pink else Tone.Edge, 28.dp, padding = PaddingValues(8.dp)) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Canvas(Modifier.fillMaxWidth().height(94.dp)) {
                                            val o = Offset(center.x, size.height * 0.95f)
                                            if (on) drawPet(s, Stage.BABY, PetPose(eyes = Eyes.HAPPY, squash = 0.03f * sin(time * 6f)), o, size.height / 140f)
                                            else drawEgg(s, o, size.height / 128f, tilt = sin(time * 2.4f + s.ordinal * 1.7f) * 4f)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        CuteText(s.label, 18, maxLines = 1)
                                        CuteText(s.blurb, 12, Tone.Soft, align = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    JellyButton({ step = 1 }, tr("이 알로 할래요"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep, enabled = egg != null) { CuteText(tr("이 알로 할래요"), 19, maxLines = 1) }
                    if (!m.hatching) {
                        Spacer(Modifier.height(8.dp))
                        m.notice?.let { CuteText(it, 15, Tone.Berry); Spacer(Modifier.height(6.dp)) }
                        JellyButton({ m.openPet() }, tr("키우던 펫 불러오기"), Modifier.fillMaxWidth()) { CuteText(tr("키우던 펫 불러오기"), 16, Tone.Soft, maxLines = 1) }
                    }
                }
                1 -> {
                    val done = { if (name.isNotBlank()) step = 2 }
                    Spacer(Modifier.weight(1f))
                    Egg(egg ?: Species.CAT, sin(time * 2.4f) * 4f, 0f, 0)
                    Spacer(Modifier.weight(1f))
                    Field(name, { name = it.trimStart().take(if (Words.lang.wide) 8 else 12) }, tr("예: 몽이"), Modifier.fillMaxWidth(), align = TextAlign.Center, onDone = { done() })
                    Spacer(Modifier.height(12.dp))
                    JellyButton({ done() }, tr("이 이름이 좋아요"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep, enabled = name.isNotBlank()) { CuteText(tr("이 이름이 좋아요"), 19, maxLines = 1) }
                }
                else -> {
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                        taps++
                        shake = 1f
                        if (taps >= TAPS) m.hatch(name.trim().ifEmpty { tr("몽이") }, egg ?: Species.CAT)
                    }.semantics { contentDescription = tr("알 두드리기") }) {
                        Egg(egg ?: Species.CAT, sin(time * 30f) * 9f * shake + sin(time * 2.4f) * 2f, 0.09f * shake * sin(time * 24f), taps)
                    }
                    Spacer(Modifier.height(20.dp))
                    val n = name.trim()
                    CuteText(when (taps) { 0 -> tr("{0} 안에서 자고 있어요", Korean.i(n)); 1 -> tr("어? 움직였어요!"); 2 -> tr("거의 다 됐어요!"); else -> tr("한 번만 더!") }, 18, Tone.Soft)
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        if (m.hatching) JellyButton({ m.back() }, tr("그만두기"), Modifier.align(Alignment.TopEnd).padding(top = insets.calculateTopPadding() + 10.dp, end = 14.dp + LocalAside.current).size(52.dp), radius = 26.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 24.dp, tint = Tone.Soft) }
    }
}

@Composable
private fun Egg(s: Species, tilt: Float, squash: Float, crack: Int) = Canvas(Modifier.size(250.dp)) {
    drawEgg(s, Offset(center.x, size.height * 0.95f), size.height / 135f, tilt, squash, crack)
}

/** 자랐을 때의 축하 화면. */
@Composable
fun GrowthScreen(pet: PetState, stage: Stage, onClose: () -> Unit, onShare: () -> Unit, running: Boolean = true) {
    var time by remember { mutableStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now -> if (last != 0L) time += (now - last) / 1e9f; last = now }
    }
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onClose), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = pet.form?.let(::formColors) ?: petColors(pet.species)
            drawRect(c.light)
            for (i in 0 until 12) rotate(i * 30f + time * 9f, center) {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(center.x, center.y); lineTo(center.x - size.width * 0.14f, center.y - size.height); lineTo(center.x + size.width * 0.14f, center.y - size.height); close() }, c.body.copy(alpha = 0.85f))
            }
            val u = size.width / 400f
            for (i in 0 until 14) drawStar(Offset(size.width * ((i * 0.37f + 0.08f) % 1f), size.height * ((i * 0.23f + 0.1f) % 1f)), (9f + 5f * sin(time * 4f + i)) * u, Color(0xFFFFCB52))
            val hop = kotlin.math.abs(sin(time * 4.5f))
            drawPet(pet.copy(stage = stage), PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, lift = hop * 26f, squash = if (hop < 0.2f) 0.10f else -0.03f, armL = 1f, armR = 1f, tailSwing = sin(time * 9f), blush = 0.9f), Offset(center.x, size.height * 0.60f), 1.55f * u)
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 28.dp, vertical = 72.dp).fillMaxWidth().card(28.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CuteText(tr("{0} 자랐어요!", Korean.i(pet.name)), 26)
            Spacer(Modifier.height(4.dp))
            val f = pet.form
            if (f != null) {
                CuteText(f.label, 21, Tone.Berry)
                CuteText(tr("{0}.\n{1}로 자라서 이 모습이 됐어요.", f.blurb, f.trait.label), 16, Tone.Soft, align = TextAlign.Center)
            } else CuteText(tr("이제 {0}예요. 어떻게 돌봐 주느냐에 따라\n어른이 된 모습이 달라져요.", stage.label), 16, Tone.Soft, align = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JellyButton(onShare, tr("자랑하기"), Modifier.weight(1f), padding = PaddingValues(8.dp)) { CuteText(tr("자랑하기"), 17, maxLines = 1) }
                JellyButton(onClose, tr("꼭 안아 주기"), Modifier.weight(1f), Tone.Pink, Tone.PinkDeep, padding = PaddingValues(8.dp)) { CuteText(tr("꼭 안아 주기"), 17, maxLines = 1) }
            }
        }
    }
}
