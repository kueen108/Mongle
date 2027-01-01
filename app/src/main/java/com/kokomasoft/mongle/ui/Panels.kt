package com.kokomasoft.mongle.ui

import com.kokomasoft.mongle.port.YARD
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawAccessoryIcon
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.roomColors
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.ChatLine
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.Letters
import com.kokomasoft.mongle.core.Mind
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.RoomTheme
import com.kokomasoft.mongle.core.SKIP_QUESTION
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.oneDecimal

/** 아래에서 올라오는 종이 판. */
@Composable
fun PanelHost(m: GameModel, pet: PetState, insets: PaddingValues, ime: Dp) {
    val shown = m.panel?.takeIf { it != Panel.CHAT }
    var last by remember { mutableStateOf(Panel.FOOD) }
    if (shown != null) last = shown
    val source = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(shown != null, enter = fadeIn(), exit = fadeOut()) {
            // 꾸미기에서는 펫이 바로 보여야 하므로 배경을 어둡게 하지 않는다.
            val veil = if (last == Panel.CLOSET) Color.Transparent else Tone.Ink.copy(alpha = 0.28f)
            Box(Modifier.fillMaxSize().background(veil).clickable(source, null, onClickLabel = tr("닫기")) { m.open(null) })
        }
        AnimatedVisibility(shown != null, Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            val title = when (last) {
                Panel.FOOD -> tr("뭐 먹을까?")
                Panel.CLOSET -> tr("꾸미기")
                Panel.DIARY -> tr("{0}의 그림일기", pet.name)
                Panel.SETTINGS -> tr("설정")
                Panel.PLAY -> tr("뭐 하고 놀까?")
                Panel.ALBUM -> tr("도감")
                Panel.QUEST -> tr("오늘의 할 일")
                Panel.TRAVEL -> tr("여행 보내기")
                Panel.ROAM -> tr("홈 화면으로 마실")
                Panel.CHAT -> ""
            }
            val max = if (last == Panel.CLOSET) 292.dp else 560.dp
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Tone.Paper)
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = maxOf(insets.calculateBottomPadding(), ime) + 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CuteText(title, 21, modifier = Modifier.weight(1f))
                    JellyButton({ m.open(null) }, tr("닫기"), Modifier.size(48.dp), Tone.Cream, radius = 24.dp, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CLOSE, 24.dp, tint = Tone.Soft) }
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.heightIn(max = max)) {
                    when (last) {
                        Panel.FOOD -> FoodPanel(m, pet)
                        Panel.CLOSET -> ClosetPanel(m, pet)
                        Panel.DIARY -> DiaryPanel(m, pet)
                        Panel.SETTINGS -> SettingsPanel(m, pet)
                        Panel.PLAY -> PlayPanel(m, pet)
                        Panel.ALBUM -> AlbumPanel(m, pet)
                        Panel.QUEST -> QuestPanel(m, pet)
                        Panel.TRAVEL -> TravelPanel(m, pet)
                        Panel.ROAM -> RoamPanel(m, pet)
                        Panel.CHAT -> Unit
                    }
                }
            }
        }
    }
}

@Composable
internal fun Price(coins: Int, size: Int = 14) = Row(verticalAlignment = Alignment.CenterVertically) {
    if (coins == 0) CuteText(tr("언제나 공짜"), size - 2, Tone.Soft) else {
        GlyphIcon(Glyph.COIN, (size + 2).dp)
        Spacer(Modifier.width(3.dp))
        CuteText("$coins", size, Tone.Soft)
    }
}

@Composable
internal fun <T> Grid(all: List<T>, columns: Int, cell: @Composable (T, Modifier) -> Unit) = Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    all.chunked(columns).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { cell(it, Modifier.weight(1f)) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun FoodPanel(m: GameModel, pet: PetState) = Grid(Food.entries, 4) { f, mod ->
    JellyButton({ m.feed(f) }, tr("{0}, {1}코인", f.label, f.price), mod.height(116.dp), Color(0xFFFFF4E8), Color(0xFFF0D3B8), 20.dp, enabled = pet.coins >= f.price, padding = PaddingValues(2.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(50.dp)) { drawFood(f, center, size.minDimension) }
            Spacer(Modifier.height(4.dp))
            CuteText(f.label, 13, maxLines = 1)
            Price(f.price, 13)
        }
        if (pet.favoriteFound && f == pet.favorite) GlyphIcon(Glyph.HEART, 20.dp, Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 4.dp))
    }
}

@Composable
private fun ClosetPanel(m: GameModel, pet: PetState) {
    var rooms by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, r) in listOf(tr("옷장") to false, tr("방") to true)) {
            JellyButton({ rooms = r }, label, Modifier.weight(1f), if (rooms == r) Tone.Pink else Tone.Cream, if (rooms == r) Tone.PinkDeep else Tone.Edge, padding = PaddingValues(6.dp)) {
                CuteText(label, 16, if (rooms == r) Tone.Ink else Tone.Soft, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    if (rooms) Grid(RoomTheme.entries, 3) { r, mod ->
        val c = roomColors(r)
        Choice({ m.decorate(r) }, r.label, r in pet.rooms, pet.room == r, r.price, pet.coins, mod) {
            Canvas(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(54.dp).clip(RoundedCornerShape(14.dp))) {
                drawRect(c.wallTop); drawRect(c.floorTop, Offset(0f, size.height * 0.66f)); drawRect(c.board, Offset(0f, size.height * 0.6f), androidx.compose.ui.geometry.Size(size.width, size.height * 0.07f))
                drawOval(c.rugRing, Offset(size.width * 0.2f, size.height * 0.74f), androidx.compose.ui.geometry.Size(size.width * 0.6f, size.height * 0.2f))
                drawRoundRect(c.curtain, Offset(size.width * 0.32f, size.height * 0.12f), androidx.compose.ui.geometry.Size(size.width * 0.36f, size.height * 0.36f), androidx.compose.ui.geometry.CornerRadius(12f))
            }
        }
    } else Grid(Accessory.entries.filter { it.price > 0 }, 3) { a, mod ->
        Choice({ m.wear(a) }, a.label, a in pet.owned, pet.worn[a.slot] == a, a.price, pet.coins, mod) {
            Canvas(Modifier.size(54.dp)) {
                val k = when (a) { Accessory.SCARF, Accessory.BELL, Accessory.GLASSES, Accessory.BERET, Accessory.STRAWBERRY, Accessory.STRAW, Accessory.SANTA, Accessory.FROG, Accessory.HEADPHONE, Accessory.SUNGLASSES, Accessory.HEARTS, Accessory.PEARLS -> 0.0085f; else -> 0.0125f }
                drawAccessoryIcon(a, center, size.minDimension * k)
            }
        }
    }
}

@Composable
private fun Choice(onClick: () -> Unit, label: String, owned: Boolean, on: Boolean, price: Int, coins: Int, modifier: Modifier, art: @Composable () -> Unit) =
    JellyButton(onClick, if (owned) "$label, ${if (on) tr("사용 중") else tr("가지고 있음")}" else tr("{0}, {1}코인", label, price), modifier.height(116.dp), if (on) Color(0xFFFFE3E7) else Color(0xFFFFF7F0), if (on) Tone.Pink else Tone.Edge, 20.dp, enabled = owned || coins >= price, padding = PaddingValues(2.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            art()
            Spacer(Modifier.height(3.dp))
            CuteText(label, 13, maxLines = 1)
            if (owned) CuteText(if (on) tr("사용 중") else tr("갈아입기"), 12, if (on) Tone.Berry else Tone.Soft, maxLines = 1) else Price(price, 13)
        }
    }

internal fun posed(m: Mood) = when (m) {
    Mood.HAPPY, Mood.EXCITED -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 0.9f, armR = 0.9f)
    Mood.SAD -> PetPose(eyes = Eyes.SAD, mouth = Mouth.FROWN)
    Mood.SULKY -> PetPose(eyes = Eyes.SULK, mouth = Mouth.PUFF)
    Mood.SLEEPY -> PetPose(eyes = Eyes.CLOSED, mouth = Mouth.SMILE, squash = 0.1f)
    else -> PetPose()
}

private const val USAGE = "https://chatgpt.com/settings/usage"
private val REASONS get() = listOf(tr("불쾌해요"), tr("위험해요"), tr("사실과 달라요"), tr("기타"))

@Composable
private fun DiaryPanel(m: GameModel, pet: PetState) {
    if (pet.diary.isEmpty()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Keepsakes(m, pet)
            Spacer(Modifier.height(20.dp))
            Canvas(Modifier.size(130.dp)) { drawPet(pet, posed(Mood.SLEEPY), Offset(center.x, size.height * 0.9f), size.width / 230f) }
            Spacer(Modifier.height(12.dp))
            CuteText(tr("아직 쓴 일기가 없어요.\n밤에 재우면 오늘 일을 적어 둘 거예요."), 16, Tone.Soft, align = TextAlign.Center)
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "keepsakes") { Keepsakes(m, pet) }
        items(pet.diary.asReversed(), key = { it.day }) { page ->
            Column(Modifier.fillMaxWidth().background(Color(0xFFFFF6EA), RoundedCornerShape(22.dp)).border(2.dp, Tone.Edge, RoundedCornerShape(22.dp)).padding(14.dp)) {
                var flagged by remember(page.day) { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CuteText(Words.monthDay(page.day), 15, Tone.Berry, Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { flagged = !flagged }.semantics { contentDescription = tr("이 일기 신고하기") }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.FLAG, 18.dp, tint = if (flagged) Tone.Berry else Tone.Soft) }
                }
                if (flagged) {
                    CuteText(tr("어떤 점이 문제인가요? 이 일기 글과 고른 이유만 전달돼요."), 14, Tone.Soft)
                    Chips(REASONS) { m.report(page, it); flagged = false }
                }
                Spacer(Modifier.height(8.dp))
                Canvas(Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFDDF1FB))) {
                    val g = size.height * 0.74f
                    drawRect(Color(0xFFBFE6B9), Offset(0f, g))
                    drawCircle(Color(0xFFFFE28A), size.height * 0.15f, Offset(size.width * 0.87f, size.height * 0.24f))
                    drawPet(pet, posed(page.mood), Offset(center.x, size.height * 0.93f), size.height / 215f)
                }
                Spacer(Modifier.height(10.dp))
                CuteText(page.text, 16)
            }
        }
    }
}

/** The shelf above the diary: the film of the two of us and the letters to the future. */
@Composable
private fun Keepsakes(m: GameModel, pet: PetState) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((glyph, label, go) in listOf(Triple(Glyph.FILM, tr("우리 둘의 영화"), m::openFilm), Triple(Glyph.LETTER, tr("미래로 보내는 편지"), m::writeLetter))) {
            JellyButton(go, label, Modifier.weight(1f).heightIn(min = 92.dp), if (glyph == Glyph.FILM) Color(0xFFFFF0CF) else Color(0xFFFFEEE6), if (glyph == Glyph.FILM) Color(0xFFE5BE82) else Color(0xFFE9B7A4), padding = PaddingValues(8.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GlyphIcon(glyph, 38.dp)
                    Spacer(Modifier.height(4.dp))
                    CuteText(label, 15, align = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }
    if (pet.letters.isNotEmpty()) {
        // A letter goes away only on the second press; it cannot be brought back.
        var sure by remember { mutableStateOf<Long?>(null) }
        Column(Modifier.fillMaxWidth().background(Color(0xFFFFF4EA), RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
            val today = pet.today
            for (l in Letters.due(pet, today) + Letters.waiting(pet, today) + pet.letters.filter { it.read }.sortedByDescending { it.opens }) {
                val closed = !l.read && l.opens > today
                val name = Words.monthDay(l.day)
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).heightIn(min = 52.dp).then(if (closed) Modifier else Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClickLabel = tr("편지 읽기")) { m.openLetter(l) }), verticalAlignment = Alignment.CenterVertically) {
                        GlyphIcon(if (closed) Glyph.LOCK else Glyph.LETTER, 26.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            CuteText(tr("{0}에 쓴 편지", name), 15)
                            CuteText(if (closed) tr("{0}일 뒤에 열려요", Letters.left(l, today)) else if (l.read) tr("다시 읽기") else tr("오늘 열 수 있어요!"), 13, if (!closed && !l.read) Tone.Berry else Tone.Soft)
                        }
                    }
                    if (sure == l.at) JellyButton({ sure = null; m.dropLetter(l) }, tr("정말 지우기"), padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) { CuteText(tr("정말 지우기"), 13, Tone.Berry) }
                    else Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { sure = l.at }.semantics { contentDescription = tr("{0} 지우기", tr("{0}에 쓴 편지", name)) }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CLOSE, 18.dp, tint = Tone.Soft) }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(m: GameModel, pet: PetState) = Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val s = pet.settings
    LaunchedEffect(m.hasGpt) { m.loadGptModels() }
    Group(tr("{0}의 똑똑함", pet.name)) {
        CuteText(
            when (m.mind) {
                Mind.CHATGPT -> tr("ChatGPT 플랜으로 생각해요. 대화할 때, 일기를 쓸 때, 오래된 대화를 정리할 때 대화 내용과 기억이 OpenAI로 전송돼요.")
                Mind.CLAUDE -> tr("Claude로 생각해요. 대화할 때, 일기를 쓸 때, 오래된 대화를 정리할 때 대화 내용과 기억이 Anthropic으로 전송돼요.")
                null -> tr("지금은 인터넷 없이 정해진 말로 대화해요. 아래에서 하나를 연결하면 진짜로 생각하고 대답해요.")
            },
            14, Tone.Soft,
        )
        if (m.mind != null) {
            Spacer(Modifier.height(10.dp))
            Heard(m)
            Spacer(Modifier.height(8.dp))
            val label = if (m.checking) tr("말을 걸어 보는 중…") else tr("정말 답하는지 확인하기")
            JellyButton({ m.check() }, label, Modifier.fillMaxWidth(), enabled = !m.checking) { CuteText(label, 15, maxLines = 1) }
            Spacer(Modifier.height(6.dp))
            Toggle(tr("펫이 먼저 말을 걸 때도 AI 쓰기"), s.auto) { m.change(s.copy(auto = it)) }
            CuteText(tr("켜면 앱을 열 때와 혼잣말이 떨어졌을 때, 20분에 한 번까지 스스로 생각해요."), 13, Tone.Soft)
        }
        if (m.hasGpt && m.hasKey) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("ChatGPT", m.mind == Mind.CHATGPT, Modifier.weight(1f)) { m.change(s.copy(mind = Mind.CHATGPT)) }
                Choice("Claude", m.mind == Mind.CLAUDE, Modifier.weight(1f)) { m.change(s.copy(mind = Mind.CLAUDE)) }
            }
        }
    }
    Group(tr("ChatGPT 구독")) {
        if (m.hasGpt) {
            CuteText((m.gptEmail?.let { "$it\n" } ?: "") + tr("내 ChatGPT 플랜의 사용량에서 차감돼요."), 14, Tone.Soft)
            m.gptModels.forEachIndexed { i, g ->
                Spacer(Modifier.height(8.dp))
                Choice(g.name, s.gptModel == g.slug || (s.gptModel == null && i == 0), Modifier.fillMaxWidth()) { m.change(s.copy(gptModel = g.slug)) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JellyButton({ m.openPage(USAGE) }, tr("사용량 관리"), Modifier.weight(1f), padding = PaddingValues(8.dp)) { CuteText(tr("사용량 관리"), 15, maxLines = 1) }
                JellyButton({ m.unlinkGpt() }, tr("연결 끊기"), Modifier.weight(1f), padding = PaddingValues(8.dp)) { CuteText(tr("연결 끊기"), 15, Tone.Soft, maxLines = 1) }
            }
        } else {
            var asking by remember { mutableStateOf(false) }
            var auto by remember { mutableStateOf<Boolean?>(null) }
            if (m.linking || !asking) {
                CuteText(tr("Plus나 Pro를 쓰고 있다면 로그인만 하면 돼요. API 요금 대신 플랜 사용량에서 차감돼요. 몽글에 따로 내는 돈은 없어요."), 14, Tone.Soft)
                Spacer(Modifier.height(10.dp))
                val label = if (m.linking) tr("로그인 취소") else tr("ChatGPT로 계속하기")
                JellyButton({ if (m.linking) m.linkGpt() else asking = true }, label, Modifier.fillMaxWidth(), if (m.linking) Tone.Paper else Tone.Pink, if (m.linking) Tone.Edge else Tone.PinkDeep) { CuteText(label, 16, if (m.linking) Tone.Soft else Tone.Ink, maxLines = 1) }
            } else {
                CuteText(tr("대화, 펫이 기억하는 사실, 일기가 OpenAI로 전송되고 내 플랜 사용량이 줄어요. 몽글은 내 ChatGPT 대화 기록을 볼 수 없어요."), 14)
                CuteText(tr("펫에게 보여 준 사진과 그린 그림도 함께 전송돼요."), 14)
                Spacer(Modifier.height(10.dp))
                CuteText(tr("플랜을 언제 써도 될까요? 나중에 바꿀 수 있어요."), 14, Tone.Soft)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(tr("펫이 먼저\n말을 걸 때도"), auto == true, Modifier.weight(1f)) { auto = true }
                    Choice(tr("내가 말을\n걸 때만"), auto == false, Modifier.weight(1f)) { auto = false }
                }
                Spacer(Modifier.height(10.dp))
                val go = tr("만 14세 이상이고 동의해요")
                JellyButton({ auto?.let { m.linkGpt(it) } }, go, Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep, enabled = auto != null) { CuteText(go, 16, maxLines = 1) }
                m.gptEmail?.let { mail ->
                    Spacer(Modifier.height(10.dp))
                    CuteText(tr("전에 연결한 {0} 계정으로 이어져요. 다른 계정을 쓰거나 로그인이 되지 않으면 새로 연결해 주세요.", mail), 13, Tone.Soft)
                    Spacer(Modifier.height(6.dp))
                    JellyButton({ auto?.let { m.linkGpt(it, fresh = true) } }, tr("새로 연결하기"), Modifier.fillMaxWidth(), enabled = auto != null) { CuteText(tr("새로 연결하기"), 15, Tone.Soft, maxLines = 1) }
                }
            }
        }
    }
    Group("Claude") {
        if (m.hasKey) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((id, label) in listOf("claude-opus-5-6" to tr("깊은 대화\nOpus 5.6"), "claude-haiku-5-5" to tr("가볍고 저렴\nHaiku 5.5"))) {
                    Choice(label, s.model == id, Modifier.weight(1f)) { m.change(s.copy(model = id)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            JellyButton({ m.setKey(null) }, tr("키 지우기"), Modifier.fillMaxWidth()) { CuteText(tr("키 지우기"), 15, Tone.Soft, maxLines = 1) }
        } else {
            CuteText(tr("API 키를 넣어 주세요. 요금은 키 주인에게 청구돼요. Max, Ultra, Team 구독에는 매달 API 크레딧이 들어 있어서, 연결해 두면 그 크레딧부터 써요. 펫이 먼저 말을 걸 때도 쓰고, 이건 연결한 뒤에 끌 수 있어요."), 14, Tone.Soft)
            Spacer(Modifier.height(8.dp))
            CuteText(tr("저장하면 대화, 펫이 기억하는 사실, 일기, 펫에게 보여 준 사진과 그린 그림이 {0}에 전송되는 데 동의하게 돼요.", "Anthropic"), 14)
            Spacer(Modifier.height(10.dp))
            var key by remember { mutableStateOf("") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(key, { key = it }, "sk-ant-…", Modifier.weight(1f), secret = true, onDone = { m.setKey(key) })
                Spacer(Modifier.width(8.dp))
                JellyButton({ m.setKey(key) }, tr("키 저장"), color = Tone.Pink, edge = Tone.PinkDeep, enabled = key.isNotBlank()) { CuteText(tr("저장"), 15, maxLines = 1) }
            }
            Spacer(Modifier.height(8.dp))
            JellyButton({ m.openPage("https://support.claude.com/en/articles/17154008-monthly-api-credits-for-max-ultra-and-team-plans") }, tr("구독 크레딧 연결 방법"), Modifier.fillMaxWidth()) { CuteText(tr("구독 크레딧 연결 방법"), 15, maxLines = 1) }
        }
    }
    if (pet.plans.isNotEmpty()) Group(tr("기다리는 일")) {
        pet.plans.asReversed().forEach { p -> Memo("${Words.monthDay(p.day)} ${p.what}") { m.forget(p) } }
    }
    Group(tr("우리 이야기")) {
        CuteText(pet.story.ifEmpty { if (m.mind == null) tr("AI를 연결하면 오래된 대화를 이야기로 정리해서 계속 기억해요.") else tr("대화가 더 쌓이면 여기에 이야기로 정리해 두고 계속 기억해요.") }, if (pet.story.isEmpty()) 14 else 15, if (pet.story.isEmpty()) Tone.Soft else Tone.Ink)
        if (pet.chat.isNotEmpty() || pet.story.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            var really by remember { mutableStateOf(false) }
            val label = if (really) tr("정말 모두 잊기") else tr("지난 대화 모두 잊기")
            JellyButton({ if (really) m.forgetTalk(); really = !really }, label, Modifier.fillMaxWidth()) { CuteText(label, 15, if (really) Tone.Berry else Tone.Soft, maxLines = 1) }
        }
    }
    Group(tr("기억")) {
        if (pet.memories.isEmpty()) CuteText(tr("아직 기억하는 게 없어요. \"나는 딸기를 좋아해\"처럼 말해 보세요."), 14, Tone.Soft)
        pet.memories.asReversed().forEach { f -> Memo(f) { m.forget(f) } }
    }
    Group(tr("소리와 알림")) {
        Toggle(tr("소리"), s.sound) { m.change(s.copy(sound = it)) }
        Toggle(tr("배경 음악"), s.music) { m.change(s.copy(music = it)) }
        Toggle(tr("진동"), s.haptic) { m.change(s.copy(haptic = it)) }
        Toggle(tr("배고플 때, 여행에서 돌아올 때 알림"), s.notify) { m.change(s.copy(notify = it)) }
    }
    Group(if (YARD) tr("마실") else tr("홈 화면 마실")) {
        Toggle(tr("폰을 기울이면 그쪽으로 떨어지기"), s.tilt) { m.change(s.copy(tilt = it)) }
        if (YARD) CuteText(tr("마실 중에 앱을 나가면 잠금 화면과 다이내믹 아일랜드까지 따라가요."), 14, Tone.Soft)
    }
    Group(tr("언어")) {
        CuteText(tr("화면의 글과 펫이 하는 말이 모두 바뀌어요."), 14, Tone.Soft)
        Spacer(Modifier.height(8.dp))
        val now = m.picked
        (listOf<Lang?>(null) + Lang.entries).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { l -> Choice(l?.label ?: tr("폰 설정대로"), l == now, Modifier.weight(1f)) { if (l != now) m.pick(l) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    if (YARD) Group(tr("홈 화면 위젯")) { CuteText(tr("홈 화면의 빈 곳을 꾹 누르고 위젯 추가에서 몽글을 찾아 놓아 주세요."), 14, Tone.Soft) }
    if (m.canPin) Group(tr("홈 화면 위젯")) {
        CuteText(tr("앱을 열지 않아도 {0} 볼 수 있어요.", Korean.eul(pet.name)), 14, Tone.Soft)
        Spacer(Modifier.height(10.dp))
        JellyButton({ m.pinWidget() }, tr("홈 화면에 놓기"), Modifier.fillMaxWidth()) { CuteText(tr("홈 화면에 놓기"), 15, maxLines = 1) }
    }
    Group(tr("개인정보")) {
        CuteText(tr("펫, 대화, 기억은 이 기기에 저장돼요. AI를 연결했을 때만 대화와 기억이 그 회사로 전송돼요. 지난 대화와 일기의 깃발을 누르면 이상한 답변을 신고할 수 있어요."), 14, Tone.Soft)
        m.privacyPage?.let { url ->
            Spacer(Modifier.height(10.dp))
            JellyButton({ m.openPage(url) }, tr("개인정보처리방침"), Modifier.fillMaxWidth()) { CuteText(tr("개인정보처리방침"), 15, maxLines = 1) }
        }
        m.sourcePage?.let { url ->
            Spacer(Modifier.height(8.dp))
            JellyButton({ m.openPage(url) }, tr("소스와 라이선스 보기"), Modifier.fillMaxWidth()) { CuteText(tr("소스와 라이선스 보기"), 15, maxLines = 1) }
        }
    }
    Group(tr("펫 이사")) {
        CuteText(tr("펫과 대화, 기억을 파일에 담아 새 폰이나 새 앱에서 이어 키울 수 있어요. 대화가 들어 있으니 남에게 주지 마세요. AI 연결은 옮겨지지 않아요."), 14, Tone.Soft)
        Spacer(Modifier.height(10.dp))
        JellyButton({ m.savePet() }, tr("파일에 담기"), Modifier.fillMaxWidth()) { CuteText(tr("파일에 담기"), 15, maxLines = 1) }
    }
    var sure by remember { mutableStateOf(false) }
    if (!sure) JellyButton({ sure = true }, tr("새 알부터 다시 키우기"), Modifier.fillMaxWidth()) { CuteText(tr("새 알부터 다시 키우기"), 15, Tone.Soft, maxLines = 1) }
    else Group(tr("정말 {0} 헤어질까요?", Korean.gwa(pet.name))) {
        CuteText(tr("마을 친구, 추억, 코인, 꾸미기가 모두 사라지고 되돌릴 수 없어요."), 14, Tone.Soft)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JellyButton({ sure = false }, tr("계속 함께하기"), Modifier.weight(1f), Tone.Pink, Tone.PinkDeep, padding = PaddingValues(8.dp)) { CuteText(tr("계속 함께하기"), 15, maxLines = 1) }
            JellyButton({ m.startOver() }, tr("헤어지기"), Modifier.weight(1f), padding = PaddingValues(8.dp)) { CuteText(tr("헤어지기"), 15, Tone.Soft, maxLines = 1) }
        }
    }
}

@Composable
internal fun Group(title: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().background(Color(0xFFFFF4EA), RoundedCornerShape(22.dp)).padding(16.dp)) {
    CuteText(title, 17)
    Spacer(Modifier.height(8.dp))
    content()
}

@Composable
private fun Choice(label: String, on: Boolean, modifier: Modifier, pick: () -> Unit) = JellyButton(
    pick, label, modifier.semantics { selected = on }, if (on) Color(0xFFDDF4E2) else Tone.Paper, if (on) Color(0xFF8CCB9D) else Tone.Edge, padding = PaddingValues(6.dp),
) { CuteText(label, 14, align = TextAlign.Center) }

@Composable
private fun Toggle(label: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Switch) { set(!on) }.semantics { stateDescription = if (on) tr("켜짐") else tr("꺼짐") },
    verticalAlignment = Alignment.CenterVertically,
) {
    CuteText(label, 16, modifier = Modifier.weight(1f))
    Box(Modifier.width(54.dp).height(32.dp).background(if (on) Tone.Pink else Color(0xFFE5D3C8), CircleShape).padding(4.dp), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.size(24.dp).background(Color.White, CircleShape))
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, secret: Boolean = false, action: ImeAction = ImeAction.Done, align: TextAlign = TextAlign.Start, onDone: () -> Unit) {
    BasicTextField(
        value, onChange, modifier.semantics { contentDescription = hint }, singleLine = true,
        textStyle = TextStyle(fontFamily = if (secret) androidx.compose.ui.text.font.FontFamily.Default else LocalCuteFont.current, fontSize = 17.sp, color = Tone.Ink, textAlign = align),
        cursorBrush = SolidColor(Tone.PinkDeep),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text, imeAction = action),
        keyboardActions = KeyboardActions(onDone = { onDone() }, onSend = { onDone() }),
        decorationBox = { inner ->
            Box(Modifier.heightIn(min = 48.dp).background(Color.White, RoundedCornerShape(24.dp)).border(2.dp, Tone.Edge, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 11.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) CuteText(hint, 17, Tone.Soft.copy(alpha = 0.7f), Modifier.fillMaxWidth(), align)
                Box(Modifier.fillMaxWidth(), contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart) { inner() }
            }
        },
    )
}

/** 지울 수 있는 한 줄. */
@Composable
private fun Memo(text: String, forget: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    CuteText(text, 15, modifier = Modifier.weight(1f))
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = tr("이 기억 지우기"), onClick = forget).semantics { contentDescription = tr("{0} 지우기", text) }, contentAlignment = Alignment.Center) {
        GlyphIcon(Glyph.CLOSE, 18.dp, tint = Tone.Soft)
    }
}

/** 로그인 여부가 아니라, 마지막으로 불렀을 때 정말 답했는지를 보여 준다. */
@Composable
private fun Heard(m: GameModel) {
    val who = if (m.mind == Mind.CHATGPT) "ChatGPT" else "Claude"
    val c = m.contact?.takeIf { it.mind == m.mind }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(when (c?.ok) { true -> Color(0xFF6CC58A); false -> Color(0xFFE98A7B); null -> Color(0xFFD8C6BC) }, CircleShape))
        Spacer(Modifier.width(8.dp))
        CuteText(
            when (c?.ok) {
                true -> tr("{0}가 방금 {1}초 만에 답했어요.", who, oneDecimal(c.seconds)) + (c.model?.let { "\n" + tr("모델: {0}", it) } ?: "")
                false -> tr("{0}가 답하지 못했어요. {1}", who, c.why)
                null -> tr("로그인은 되어 있어요. 답하는지는 아직 확인하지 않았어요.")
            },
            14, if (c?.ok == false) Tone.Berry else Tone.Ink,
        )
    }
}

/** 대화 중에는 방과 펫이 그대로 보이고, 아래에 입력줄만 뜬다. */
@Composable
fun ChatBar(m: GameModel, pet: PetState, bottomPadding: Dp) {
    var text by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(false) }
    var flagged by remember { mutableStateOf<ChatLine?>(null) }
    var showing by remember { mutableStateOf(false) }
    val send = { if (text.isNotBlank() && !m.thinking) { m.send(text); text = "" } }
    Column(Modifier.fillMaxWidth().background(Tone.Paper, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = bottomPadding + 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                CuteText(tr("{0} 대화", Korean.gwa(pet.name)), 17, maxLines = 1)
                val who = when (m.mind) { Mind.CHATGPT -> tr("ChatGPT로 생각해요"); Mind.CLAUDE -> tr("Claude로 생각해요"); null -> tr("정해진 말로 답해요") }
                if (m.mind == Mind.CHATGPT) Row(verticalAlignment = Alignment.CenterVertically) {
                    CuteText(tr("ChatGPT 플랜 사용 중"), 13, Tone.Soft)
                    Box(Modifier.heightIn(min = 40.dp).clip(CircleShape).clickable(role = Role.Button) { m.openPage(USAGE) }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { CuteText(tr("사용량 관리"), 13, Tone.Berry) }
                }
                if (m.mind != Mind.CHATGPT || (pet.thought.isNotEmpty() && m.missed == null)) CuteText(if (pet.thought.isNotEmpty() && m.missed == null) tr("속마음: {0}", pet.thought) else who, 13, Tone.Soft, maxLines = 2)
            }
            if (pet.chat.isNotEmpty()) Box(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) { history = !history }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                CuteText(if (history) tr("접기") else tr("지난 대화"), 14, Tone.Soft)
            }
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { m.open(null) }.semantics { contentDescription = tr("대화 닫기") }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CLOSE, 22.dp, tint = Tone.Soft) }
        }
        if (history) {
            val list = rememberLazyListState()
            LaunchedEffect(pet.chat.size) { if (pet.chat.isNotEmpty()) list.scrollToItem(pet.chat.lastIndex) }
            LazyColumn(Modifier.heightIn(max = 210.dp).padding(vertical = 6.dp), list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(pet.chat) { line ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = if (line.fromPet) Alignment.CenterStart else Alignment.CenterEnd) {
                        Box(Modifier.widthIn(max = 270.dp).background(if (line.fromPet) Color(0xFFFFEBDD) else Color(0xFFDDF4E2), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Column {
                                CuteText(line.text, 15)
                                if (line.fromPet && line.ai == false && m.mind != null) CuteText(tr("정해진 말"), 11, Tone.Soft)
                            }
                        }
                        if (line.fromPet) Box(Modifier.align(Alignment.CenterEnd).size(48.dp).clip(CircleShape).clickable(role = Role.Button) { flagged = if (flagged == line) null else line }.semantics { contentDescription = tr("이 말 신고하기") }, contentAlignment = Alignment.Center) {
                            GlyphIcon(Glyph.FLAG, 18.dp, tint = if (flagged == line) Tone.Berry else Tone.Soft)
                        }
                    }
                }
            }
        }
        if (m.missed != null) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Color(0xFFFFEAE4), RoundedCornerShape(18.dp)).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            CuteText(tr("방금은 AI가 답하지 못해 정해진 말로 답했어요. {0}", m.contact?.why.orEmpty()), 14, Tone.Berry, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val tight = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                if (m.contact?.limit == true) JellyButton({ m.openPage(USAGE) }, tr("사용량 관리"), color = Tone.Pink, edge = Tone.PinkDeep, padding = tight) { CuteText(tr("사용량 관리"), 14, maxLines = 1) }
                JellyButton({ m.retry() }, tr("다시 묻기"), enabled = !m.thinking, padding = tight) { CuteText(tr("다시 묻기"), 14, maxLines = 1) }
            }
        }
        val bad = flagged
        if (history && bad != null) {
            CuteText(tr("어떤 점이 문제인가요? 이 말과 고른 이유만 전달돼요."), 14, Tone.Soft, Modifier.padding(start = 6.dp))
            Chips(REASONS) { m.report(bad, it); flagged = null }
        } else if (text.isEmpty() && !m.thinking) {
            Chips(if (pet.question != null) listOf(SKIP_QUESTION, tr("너는 어때?")) else listOf(tr("오늘 뭐 했어?"), tr("나 좀 힘들어"), tr("재밌는 얘기 해 줘"), tr("사랑해!"))) { m.send(it) }
        }
        Spacer(Modifier.height(4.dp))
        if (showing) Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).background(Tone.Cream, RoundedCornerShape(18.dp)).padding(12.dp)) {
            CuteText(if (m.mind != null) tr("사진은 {0}에게 한 번 보내고, 몽글에는 저장하지 않아요. 다른 사람이 나온 사진은 조심해 주세요.", if (m.mind == Mind.CLAUDE) "Claude" else "ChatGPT") else tr("사진은 이 폰에서 색깔만 봐요. AI를 연결하면 무엇이 찍혔는지도 알아봐요."), 13, Tone.Soft)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((camera, label) in listOf(true to tr("사진 찍기"), false to tr("사진 고르기"))) JellyButton({ showing = false; m.show(camera, text); text = "" }, label, Modifier.weight(1f), padding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { GlyphIcon(if (camera) Glyph.CAMERA else Glyph.PICTURE, 26.dp); Spacer(Modifier.width(6.dp)); CuteText(label, 15, maxLines = 1) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            JellyButton({ showing = !showing }, tr("사진 보여 주기"), Modifier.size(52.dp), radius = 26.dp, enabled = !m.thinking, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.CAMERA, 30.dp) }
            Spacer(Modifier.width(8.dp))
            Field(text, { text = it.take(300) }, tr("말을 걸어 보세요"), Modifier.weight(1f), action = ImeAction.Send, onDone = { send() })
            Spacer(Modifier.width(8.dp))
            JellyButton({ send() }, tr("보내기"), Modifier.size(52.dp), Tone.Pink, Tone.PinkDeep, 26.dp, enabled = text.isNotBlank() && !m.thinking, padding = PaddingValues(0.dp)) { GlyphIcon(Glyph.SEND, 26.dp) }
        }
    }
}

/** 눌러서 바로 보내는 짧은 말. */
@Composable
private fun Chips(all: List<String>, pick: (String) -> Unit) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    all.forEach { JellyButton({ pick(it) }, it, color = Tone.Cream, padding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { CuteText(it, 15, maxLines = 1) } }
}
