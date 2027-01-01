package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import com.kokomasoft.mongle.art.FLOOR_AT
import com.kokomasoft.mongle.art.roomColors
import com.kokomasoft.mongle.core.RoomTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import com.kokomasoft.mongle.core.tr

/** 펼친 폰이나 태블릿에서 폰 비율 화면의 양옆에 남는 너비. 방과 하늘은 여기까지 이어 그린다. */
internal val LocalSpill = compositionLocalOf { 0.dp }

/** 카메라와 시각이 오른쪽 위에 있는 기기(iPhone Duo)에서 위쪽 단추가 비켜설 너비. */
internal val LocalAside = compositionLocalOf { 0.dp }

@Composable
fun MongleApp(m: GameModel, font: FontFamily, insets: PaddingValues, ime: Dp, running: Boolean = true) {
    CompositionLocalProvider(LocalCuteFont provides font) {
        // 태블릿이나 가로 화면에서도 폰 비율을 지켜 그림이 잘리지 않게 한다.
        // 남는 자리는 방의 벽과 바닥이 이어져 보이게 칠한다.
        val room = roomColors(m.pet?.room ?: RoomTheme.PEACH)
        val veil by animateFloatAsState(if (m.pet != null && m.panel != null && m.panel != Panel.CHAT && m.panel != Panel.CLOSET) 0.28f else 0f)
        BoxWithConstraints(
            Modifier.fillMaxSize().drawBehind {
                val f = size.height * FLOOR_AT
                drawRect(Brush.verticalGradient(listOf(room.wallTop, room.wallBottom), 0f, f))
                drawRect(Brush.verticalGradient(listOf(room.floorTop, room.floorBottom), f, size.height), Offset(0f, f))
                val board = 13f * minOf(size.width, size.height * 0.62f) / 400f
                drawRect(room.board, Offset(0f, f - board), Size(size.width, board))
            },
            contentAlignment = Alignment.Center,
        ) {
            val pet = m.pet
            val grown = m.grewTo
            val card = m.postcard
            val spill = ((maxWidth - maxHeight * 0.62f) / 2).coerceAtLeast(0.dp)
            // 방과 스케치북과 꿈은 화면 끝까지 스스로 채운다.
            val open = pet != null && !m.hatching && (m.sketching || m.drawingOpen || m.film != null || m.desk != null || m.dreaming != null || m.playing == null && card == null && grown == null)
            val aside = (insets.calculateRightPadding(LayoutDirection.Ltr) - spill).coerceAtLeast(0.dp)
            CompositionLocalProvider(LocalSpill provides spill, LocalAside provides aside) { Box(Modifier.fillMaxHeight().widthIn(max = maxHeight * 0.62f).then(if (open) Modifier else Modifier.clipToBounds())) {
                when {
                    !m.loaded -> Unit
                    pet == null || m.hatching -> OnboardScreen(m, insets, ime, running = running)
                    m.sketching -> SketchScreen(m, pet, insets, ime, running)
                    m.drawingOpen -> PaintScreen(m, pet, insets, running)
                    m.film != null -> FilmScreen(m, pet, m.film!!, insets, running)
                    m.desk != null -> LetterScreen(m, pet, insets, ime, running)
                    m.dreaming != null -> key(m.dreaming!!.day) { DreamScreen(m, pet, m.dreaming!!, insets, running) }
                    m.playing != null -> key(m.playing, pet.bests) { GameScreen(m, pet, m.playing!!, insets, running) }
                    card != null -> PostcardScreen(card, m::closePostcard, { m.share(card) }, insets)
                    grown != null -> GrowthScreen(pet, grown, m::closeGrowth, { m.share() }, running)
                    else -> {
                        HomeScreen(m, pet, insets, ime, running)
                        // 판 뒤의 그늘을 양옆에도 드리운다.
                        if (spill > 0.dp) Canvas(Modifier.fillMaxSize()) { val s = Size(spill.toPx(), size.height); for (x in listOf(-s.width, size.width)) drawRect(Tone.Ink.copy(alpha = veil), Offset(x, 0f), s) }
                        PanelHost(m, pet, insets, ime)
                        if (m.welcome) PlanWelcome(m)
                    }
                }
            } }
        }
    }
}

/** ChatGPT 플랜을 처음 쓰기 시작할 때 한 번 보여 준다. */
@Composable
private fun PlanWelcome(m: GameModel) = Box(
    Modifier.fillMaxSize().background(Tone.Ink.copy(alpha = 0.35f)).clickable(remember { MutableInteractionSource() }, null, onClick = m::closeWelcome),
    contentAlignment = Alignment.Center,
) {
    Column(Modifier.padding(28.dp).fillMaxWidth().card(28.dp).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CuteText(tr("ChatGPT 플랜을 사용하고 있어요"), 21, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        CuteText(tr("몽글에서 나누는 AI 대화는 내 ChatGPT 플랜 사용량에서 차감돼요. 설정의 '사용량 관리'에서 언제든 볼 수 있어요."), 15, Tone.Soft, align = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        JellyButton(m::closeWelcome, tr("알겠어요"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep) { CuteText(tr("알겠어요"), 17, maxLines = 1) }
    }
}
