package com.kokomasoft.mongle.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.DayPhase
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Paper
import com.kokomasoft.mongle.art.STAND_AT
import com.kokomasoft.mongle.art.Season
import com.kokomasoft.mongle.art.drawGlyph
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.art.roomColors
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.YARD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(m: GameModel, pet: PetState, insets: PaddingValues, ime: Dp, running: Boolean = true) {
    val top = insets.calculateTopPadding()
    val bottom = insets.calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize().background(roomColors(pet.room).floorBottom)) {
        // 키보드가 올라오면 방 전체를 밀어 올려 펫이 늘 보이게 한다.
        val raised = if (m.panel == Panel.CLOSET) maxHeight * 0.28f else if (m.singing != null) maxHeight * 0.16f else minOf(ime, maxHeight * 0.28f)
        val lift by animateDpAsState(raised)
        // 액자에 들어갈 작은 그림. 그리는 데 잠깐 걸려서 화면 밖에서 그려 온다.
        val latest = pet.drawings.lastOrNull()
        val hung by produceState<ImageBitmap?>(null, latest) { value = latest?.let { d -> withContext(Dispatchers.Default) { Paper(d, 320).finish() } } }
        PetStage(
            pet, m.anim, DayPhase.of(m.hour), m.foam,
            onStroke = m::stroke, onPoke = m::poke, onPoop = m::poop, onScrub = m::scrub, onVisitor = m::greetVisitor, season = Season.of(m.month), away = m.outside,
            onSqueeze = m::squeezed, onBuddy = m::touchBuddy, onPull = m::pulled, onFrame = m::openEasel, onHug = m::hugged, huggable = pet.trip == null && m.singing == null && m.panel != Panel.CLOSET, hung = hung, room = m.playroom, depth = m.depth,
            modifier = Modifier.fillMaxSize().offset { IntOffset(0, -lift.roundToPx()) }, running = running,
        )

        if (m.awaiting) LaunchedEffect(m.spot != null) { if (m.spot != null) m.arrive() }
        // 홈 화면으로 튀어나가고 돌아올 때 이어지는 자리.
        Box(Modifier.fillMaxSize().onGloballyPositioned { c ->
            val o = c.positionInRoot()
            m.spot = Spot(o.x + c.size.width / 2f, o.y + c.size.height * STAND_AT, c.size.width / 400f * PET_SCALE)
        })

        val u = maxWidth / 400f
        val shape = petShape(pet.stage)
        val ears = (if (pet.species == Species.BUNNY) 62f else 24f) * shape.ear
        val headTop = maxHeight * STAND_AT - u * 1.30f * (shape.height + ears + if (m.foam != null) BATH_LIFT else 0f)
        // 머리 위에 띄우되, 긴 말은 화면 위로 넘치는 대신 펫 쪽으로 내려온다.
        Box(Modifier.fillMaxWidth().layout { measurable, constraints ->
            val b = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(constraints.maxWidth, constraints.maxHeight) {
                val y = (headTop - 6.dp - lift).roundToPx() - b.height
                b.place((constraints.maxWidth - b.width) / 2, maxOf(y, (top + if (m.panel == Panel.CLOSET) 66.dp else 6.dp).roundToPx()))
            }
        }) { if (pet.trip == null && !m.outside) Bubble(m.bubble, (m.thinking || m.stirring) && m.bubble == null) }

        if (pet.sleeping && pet.trip == null && !m.outside && m.bubble == null && m.panel == null) DreamBubble(m, Modifier.align(Alignment.TopCenter).offset(y = headTop - 104.dp))

        // Something from the past to show: a letter whose day has come, or the film of the two of us.
        if (!pet.sleeping && pet.trip == null && !m.outside && m.bubble == null && m.panel == null && !m.thinking && !m.stirring && m.foam == null && !m.hugging && m.anim.eating == null) {
            val spot = Modifier.align(Alignment.TopCenter).offset(y = maxOf(headTop - 86.dp, top + 6.dp))
            val letter = m.arrived
            if (letter != null) LetterTicket(m, letter, spot) else if (m.ticket) FilmTicket(m, spot)
        }

        // 펫이 들여다보는 사진.
        AnimatedVisibility(m.photo != null && m.panel == Panel.CHAT, Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = maxHeight * STAND_AT - u * 60f - 40.dp - lift), enter = scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn(), exit = scaleOut() + fadeOut()) {
            var last by remember { mutableStateOf<Photo?>(null) }
            m.photo?.let { last = it }
            last?.let { p ->
                Box(Modifier.rotate(-7f).background(Color.White, RoundedCornerShape(8.dp)).border(2.dp, Tone.Edge, RoundedCornerShape(8.dp)).clickable { m.hidePhoto() }.padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 20.dp)) {
                    Image(p.image, tr("펫에게 보여 준 사진"), Modifier.size(92.dp).clip(RoundedCornerShape(4.dp)), contentScale = ContentScale.Crop)
                }
            }
        }

        pet.trip?.let { AwayCard(m, pet, it, Modifier.align(Alignment.Center).padding(horizontal = 34.dp)) }

        // The buttons step back while the pet is held.
        val calm = Modifier.graphicsLayer { m.anim.frame; alpha = 1f - 0.92f * m.anim.warm }
        if (m.singing != null) {
            JellyButton(m::closeSong, tr("닫기"), Modifier.align(Alignment.TopEnd).padding(top = top + 10.dp, end = 14.dp + LocalAside.current).size(52.dp), radius = 26.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 24.dp, tint = Tone.Soft) }
            SongBar(m, pet, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 12.dp))
        } else if (m.foam == null) {
            if (m.panel != Panel.CHAT || raised < 40.dp) Column(calm.fillMaxWidth().padding(start = 14.dp, end = 14.dp + LocalAside.current, top = top + 10.dp)) {
                TopBar(m, pet)
                if (raised < 40.dp) {
                    Spacer(Modifier.height(8.dp))
                    Gauges(pet)
                }
            }
            if (m.panel != Panel.CHAT && m.panel != Panel.CLOSET) Column(calm.align(Alignment.BottomCenter).padding(bottom = bottom + 10.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                JellyButton({ m.openSketch() }, tr("그리기. 그린 그림이 살아나요"), Modifier.size(66.dp, 72.dp), radius = 24.dp, padding = PaddingValues(0.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GlyphIcon(Glyph.CRAYON, 38.dp)
                        CuteText(tr("그리기"), 12, maxLines = 1)
                    }
                }
                if (pet.trip == null) JellyButton({ m.goOut() }, if (YARD) tr("마실. 마당으로 내보내기") else tr("마실. 홈 화면으로 내보내기"), Modifier.size(66.dp, 72.dp), radius = 24.dp, padding = PaddingValues(0.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.size(34.dp, 38.dp)) { drawHomeDoor(Offset(size.width / 2, size.height - 1f), size.height / 100f, 1f) }
                        CuteText(tr("마실"), 12, maxLines = 1)
                    }
                }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    SideButton(Glyph.QUEST, tr("할 일"), badge = pet.quests.count { PetEngine.ready(pet, it) }) { m.open(Panel.QUEST) }
                    SideButton(Glyph.SONG, tr("노래")) { m.openSong() }
                    SideButton(Glyph.TRAVEL, tr("여행")) { m.open(Panel.TRAVEL) }
                    SideButton(Glyph.ALBUM, tr("도감")) { m.open(Panel.ALBUM) }
                    SideButton(Glyph.DIARY, tr("일기")) { m.open(Panel.DIARY) }
                    SideButton(Glyph.CLOSET, tr("꾸미기")) { m.open(Panel.CLOSET) }
                }
                Spacer(Modifier.height(8.dp))
                Dock(m, pet)
            }
        } else {
            BathBar(m.foam ?: 0f, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 26.dp))
        }

        AnimatedVisibility(m.panel == Panel.CHAT, Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            ChatBar(m, pet, bottomPadding = maxOf(ime, bottom))
        }

        // 드나드는 짧은 동안 누른 것은 흘려보낸다.
        if (m.outside) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })

        AnimatedVisibility(m.notice != null, Modifier.align(Alignment.TopCenter).padding(top = top + 132.dp), enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            var last by remember { mutableStateOf("") }
            m.notice?.let { last = it }
            Box(Modifier.background(Tone.Ink.copy(alpha = 0.88f), RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 10.dp)) {
                CuteText(last, 14, Color.White)
            }
        }
    }
}

@Composable
private fun TopBar(m: GameModel, pet: PetState) = Row(verticalAlignment = Alignment.CenterVertically) {
    Row(Modifier.weight(1f).height(52.dp).card(26.dp).padding(start = 10.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(Glyph.HEART, 30.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CuteText(pet.name, 17, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                CuteText(listOfNotNull(pet.form?.label ?: pet.stage.label, pet.trait?.label.takeIf { Words.lang.wide || pet.form == null }).joinToString(" · "), 12, Tone.Soft, maxLines = 1)
            }
            Spacer(Modifier.height(3.dp))
            Bar(pet.growth, Tone.Pink, Modifier.fillMaxWidth().height(7.dp).semantics { contentDescription = tr("성장 {0}퍼센트", (pet.growth * 100).toInt()) })
        }
    }
    Spacer(Modifier.width(8.dp))
    Row(Modifier.height(52.dp).card(26.dp).padding(start = 9.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(Glyph.COIN, 28.dp)
        Spacer(Modifier.width(6.dp))
        CuteText("${pet.coins}", 17)
    }
    Spacer(Modifier.width(8.dp))
    JellyButton({ m.open(Panel.SETTINGS) }, tr("설정"), Modifier.size(52.dp), radius = 26.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.GEAR, 28.dp) }
}

@Composable
fun Bar(value: Float, color: Color, modifier: Modifier) {
    val v by animateFloatAsState(value.coerceIn(0f, 1f), spring(stiffness = Spring.StiffnessLow))
    Canvas(modifier) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Color(0xFFF6E2D6), size = size, cornerRadius = r)
        if (v > 0.01f) drawRoundRect(color, size = Size(maxOf(size.height, size.width * v), size.height), cornerRadius = r)
    }
}

@Composable
private fun Gauges(pet: PetState) = Row(Modifier.fillMaxWidth().card(24.dp, Tone.Paper.copy(alpha = 0.94f)).padding(horizontal = 6.dp, vertical = 8.dp)) {
    Gauge(Glyph.FOOD, tr("배부름"), pet.fullness, Color(0xFFFFB877), Modifier.weight(1f))
    Gauge(Glyph.SMILE, tr("기분"), pet.joy, Color(0xFFFF9FAE), Modifier.weight(1f))
    Gauge(Glyph.BOLT, tr("기운"), pet.energy, Color(0xFFF7CF55), Modifier.weight(1f))
    Gauge(Glyph.DROP, tr("깨끗함"), pet.clean, Color(0xFF8CCFF2), Modifier.weight(1f))
}

@Composable
private fun Gauge(g: Glyph, label: String, value: Float, color: Color, modifier: Modifier) {
    val low = value < 25f
    Row(modifier.padding(horizontal = 5.dp).semantics { contentDescription = "$label ${value.toInt()}" }, verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(g, 26.dp)
        Spacer(Modifier.width(5.dp))
        Column(Modifier.weight(1f)) {
            CuteText(label, 11, if (low) Tone.Berry else Tone.Soft, maxLines = 1)
            Bar(value / 100f, if (low) Color(0xFFFF7A7A) else color, Modifier.fillMaxWidth().height(8.dp))
        }
    }
}

@Composable
private fun SideButton(g: Glyph, label: String, badge: Int = 0, onClick: () -> Unit) = Box {
    JellyButton(onClick, if (badge > 0) tr("{0}, 받을 보상 {1}개", label, badge) else label, Modifier.size(56.dp, 58.dp), radius = 22.dp, padding = PaddingValues(0.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlyphIcon(g, 28.dp)
            CuteText(label, 11, Tone.Soft, maxLines = 1)
        }
    }
    if (badge > 0) Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(22.dp).background(Tone.Berry, CircleShape), contentAlignment = Alignment.Center) { CuteText("$badge", 12, Color.White) }
}

@Composable
private fun Dock(m: GameModel, pet: PetState) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 12.dp).card(32.dp).padding(horizontal = 8.dp, vertical = 9.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    @Composable
    fun item(g: Glyph, label: String, c: Color, e: Color, onClick: () -> Unit) =
        JellyButton(onClick, label, Modifier.weight(1f).height(74.dp), c, e, 22.dp, padding = PaddingValues(0.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphIcon(g, 36.dp)
                CuteText(label, 13, maxLines = 1)
            }
        }
    item(Glyph.FOOD, tr("밥 주기"), Color(0xFFFFE4C7), Color(0xFFEFBE8E)) { m.open(Panel.FOOD) }
    item(Glyph.PLAY, tr("놀기"), Color(0xFFFFDDE1), Color(0xFFF0AAB4)) { m.open(Panel.PLAY) }
    item(Glyph.BATH, tr("씻기"), Color(0xFFDCF0FD), Color(0xFFA7CFE9)) { m.bath() }
    if (pet.sleeping) item(Glyph.SUN, tr("깨우기"), Color(0xFFFFF1C4), Color(0xFFE8CC7A)) { m.toggleSleep() }
    else item(Glyph.SLEEP, tr("재우기"), Color(0xFFE8E2FB), Color(0xFFBFB2E8)) { m.toggleSleep() }
    item(Glyph.CHAT, tr("대화"), Color(0xFFDDF4E2), Color(0xFFA6D8B3)) { m.open(Panel.CHAT) }
}

@Composable
private fun BathBar(foam: Float, modifier: Modifier) = Column(modifier.padding(horizontal = 40.dp).card(26.dp).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    CuteText(tr("손가락으로 문질러서 씻겨 주세요"), 16)
    Spacer(Modifier.height(10.dp))
    Bar(foam, Color(0xFF8CCFF2), Modifier.fillMaxWidth().height(14.dp))
}

/** 펫 머리 위 말풍선. */
@Composable
private fun Bubble(text: String?, thinking: Boolean) {
    var last by remember { mutableStateOf("") }
    if (thinking) last = tr("음…") else if (text != null) last = text
    AnimatedVisibility(
        text != null || thinking,
        enter = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), 0.3f, TransformOrigin(0.5f, 1f)) + fadeIn(),
        exit = scaleOut(targetScale = 0.6f, transformOrigin = TransformOrigin(0.5f, 1f)) + fadeOut(),
    ) {
        Box(
            Modifier.widthIn(min = 72.dp, max = 292.dp).drawBehind {
                val tail = 11.dp.toPx()
                val b = size.height - tail
                val body = Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, size.width, b), CornerRadius(minOf(24.dp.toPx(), b / 2)))) }
                val t = Path().apply {
                    moveTo(center.x - 11.dp.toPx(), b - 3.dp.toPx())
                    quadraticTo(center.x - 1.dp.toPx(), b + 4.dp.toPx(), center.x - 2.dp.toPx(), size.height)
                    quadraticTo(center.x + 9.dp.toPx(), b + 5.dp.toPx(), center.x + 11.dp.toPx(), b - 3.dp.toPx())
                    close()
                }
                val p = Path.combine(PathOperation.Union, body, t)
                drawPath(p, Tone.Paper)
                drawPath(p, Color(0xFFD9B5A5), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }.padding(start = 18.dp, end = 18.dp, top = 11.dp, bottom = 22.dp),
            contentAlignment = Alignment.Center,
        ) { CuteText(last, if (last.length > 110) 13 else if (last.length > 60) 15 else 17, align = TextAlign.Center) }
    }
}
