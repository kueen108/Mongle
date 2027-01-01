package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.CARD_H
import com.kokomasoft.mongle.art.CARD_W
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawFormShadow
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawPlace
import com.kokomasoft.mongle.art.drawPostcard
import com.kokomasoft.mongle.art.drawSouvenir
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Form
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.Moment
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Place
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Souvenir
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.Trait
import com.kokomasoft.mongle.core.Trip
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr

private fun span(minutes: Int) = if (minutes < 60) tr("{0}분", minutes) else if (minutes % 60 == 0) tr("{0}시간", minutes / 60) else tr("{0}시간 {1}분", minutes / 60, minutes % 60)

@Composable
internal fun PlayPanel(m: GameModel, pet: PetState) = Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // 함께 만드는 놀이. 점수는 없다.
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((glyph, text, go) in listOf(Triple(Glyph.PICTURE, tr("사진 그려 줘"), m::openEasel), Triple(Glyph.SONG, tr("노래 가르치기"), m::openSong))) JellyButton(go, text, Modifier.weight(1f).height(92.dp), Color(0xFFF3EEFF), Color(0xFFD3C6F2), 24.dp, padding = PaddingValues(8.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { GlyphIcon(glyph, 40.dp); CuteText(text, 15, maxLines = 1) }
        }
    }
    Game.entries.forEach { g ->
        val best = PetEngine.best(pet, g)
        JellyButton({ m.startPlay(g) }, "${g.label}. ${g.blurb}", Modifier.fillMaxWidth().height(104.dp), Color(0xFFFFF4E8), Color(0xFFF0D3B8), 24.dp, padding = PaddingValues(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(76.dp).clip(RoundedCornerShape(18.dp))) {
                    drawSky(3f)
                    val foot = Offset(center.x, size.height * 0.96f)
                    when (g) {
                        Game.CATCH -> { drawPet(pet, PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, armL = 1f, armR = 1f), foot, size.width / 260f, false); drawFood(Food.STRAWBERRY, Offset(size.width * 0.3f, size.height * 0.2f), size.width * 0.3f); drawFood(Food.COOKIE, Offset(size.width * 0.74f, size.height * 0.28f), size.width * 0.26f) }
                        Game.JUMP -> {
                            for ((x, y) in listOf(0.5f to 0.82f, 0.18f to 0.30f, 0.85f to 0.16f)) for (d in -1..1) drawCircle(Color.White, size.width * (0.13f - 0.03f * d * d), Offset(size.width * x + d * size.width * 0.13f, size.height * y))
                            drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f), Offset(center.x, size.height * 0.74f), size.width / 280f, false)
                        }
                        Game.MATCH -> for ((x, s) in listOf(0.29f to Souvenir.DUCK, 0.71f to Souvenir.DUCK)) {
                            drawRoundRect(Color(0xFFE2C3B2), Offset(size.width * (x - 0.19f), size.height * 0.24f), androidx.compose.ui.geometry.Size(size.width * 0.38f, size.height * 0.52f), androidx.compose.ui.geometry.CornerRadius(size.width * 0.09f))
                            drawRoundRect(Color(0xFFFFFBF6), Offset(size.width * (x - 0.165f), size.height * 0.265f), androidx.compose.ui.geometry.Size(size.width * 0.33f, size.height * 0.45f), androidx.compose.ui.geometry.CornerRadius(size.width * 0.07f))
                            drawSouvenir(s, Offset(size.width * x, size.height * 0.49f), size.width * 0.29f)
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    CuteText(g.label, 18, maxLines = 1)
                    CuteText(g.blurb, 13, Tone.Soft)
                    if (best > 0) CuteText(tr("최고 {0}점", best), 13, Tone.Berry)
                }
            }
        }
    }
}

@Composable
internal fun QuestPanel(m: GameModel, pet: PetState) = Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    pet.quests.forEach { q ->
        val n = pet.questCount[q] ?: 0
        val done = q in pet.questClaimed
        val ready = PetEngine.ready(pet, q)
        Row(Modifier.fillMaxWidth().background(if (done) Color(0xFFEAF6EC) else Color(0xFFFFF4EA), RoundedCornerShape(22.dp)).padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                CuteText(q.label, 16)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Bar(n / q.goal.toFloat(), if (n >= q.goal) Color(0xFF8CCB9D) else Color(0xFFFFB877), Modifier.weight(1f).height(9.dp))
                    Spacer(Modifier.width(8.dp))
                    CuteText("$n/${q.goal}", 13, Tone.Soft)
                }
            }
            Spacer(Modifier.width(12.dp))
            if (done) Box(Modifier.size(84.dp, 48.dp), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CHECK, 30.dp, tint = Color(0xFF4F9A63)) }
            else JellyButton({ m.claim(q) }, tr("보상 {0}코인 받기", PetEngine.QUEST_COINS), Modifier.width(84.dp), if (ready) Tone.Pink else Tone.Paper, if (ready) Tone.PinkDeep else Tone.Edge, enabled = ready, padding = PaddingValues(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { GlyphIcon(Glyph.COIN, 20.dp); Spacer(Modifier.width(4.dp)); CuteText("${PetEngine.QUEST_COINS}", 16) }
            }
        }
    }
    val full = PetEngine.STAMPS_PER_GIFT
    // 일곱 번째를 찍은 날은 꽉 찬 도장판을 보여 준다.
    val filled = if (pet.stamps > 0 && pet.stamps % full == 0 && pet.stampDay == pet.today) full else pet.stamps % full
    Group(tr("도장판")) {
        Row(Modifier.fillMaxWidth().semantics { contentDescription = tr("도장 {0}개", filled) }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until full) Box(
                Modifier.weight(1f).aspectRatio(1f).background(if (i < filled) Color(0xFFFFE3E7) else Tone.Paper, RoundedCornerShape(12.dp)).border(2.dp, if (i < filled) Tone.Pink else Tone.Edge, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { if (i < filled) GlyphIcon(Glyph.HEART, 24.dp) else if (i == full - 1) GlyphIcon(Glyph.CLOSET, 24.dp) else CuteText("${i + 1}", 13, Tone.Soft) }
        }
        Spacer(Modifier.height(8.dp))
        CuteText(tr("셋을 다 하면 도장 하나, 일곱 개면 옷 선물이에요. 며칠 쉬어도 도장은 사라지지 않아요."), 13, Tone.Soft)
    }
}

@Composable
internal fun TravelPanel(m: GameModel, pet: PetState) {
    if (pet.trip != null) { Hint(pet, tr("지금 여행 중이에요.\n돌아오면 엽서를 보여 줄 거예요.")); return }
    if (pet.stage == Stage.BABY) { Hint(pet, tr("아직 아기라 멀리 못 가요.\n어린이가 되면 여행을 보낼 수 있어요.")); return }
    var place by remember { mutableStateOf<Place?>(null) }
    var lunch by remember { mutableStateOf(Food.ONIGIRI) }
    val to = place
    if (to == null) {
        CuteText(tr("혼자 다녀와서 엽서와 기념품을 가져와요. 여행 중에는 배고프지도 더러워지지도 않아요."), 14, Tone.Soft)
        Spacer(Modifier.height(10.dp))
        Grid(Place.entries, 2) { p, mod ->
            val open = PetEngine.unlocked(pet, p)
            JellyButton({ place = p }, if (open) "${p.label}, ${span(p.minutes)}" else tr("{0}, 엽서 {1}장을 모으면 열려요", p.label, p.need), mod.height(158.dp), Color(0xFFFFF7F0), radius = 22.dp, enabled = open, padding = PaddingValues(8.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(15.dp))) { drawPlace(p); drawPlace(p, front = true); if (!open) drawRect(Color(0x99FFF7F0)) }
                        if (!open) GlyphIcon(Glyph.LOCK, 34.dp)
                    }
                    Spacer(Modifier.height(4.dp))
                    CuteText(p.label, 16, maxLines = 1)
                    CuteText(if (open) span(p.minutes) else tr("엽서 {0}/{1}장", pet.postcards.size, p.need), 13, Tone.Soft, maxLines = 1)
                }
            }
        }
        return
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Canvas(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp))) { drawPlace(to); drawPlace(to, front = true) }
        Spacer(Modifier.height(10.dp))
        CuteText("${to.label} · ${span(to.minutes)}", 19, maxLines = 1)
        CuteText(tr("{0}. 다녀오면 코인 {1}개도 가져와요.", to.blurb, to.coins), 14, Tone.Soft)
        Spacer(Modifier.height(12.dp))
        CuteText(tr("도시락을 골라 주세요"), 16)
        if (pet.favoriteFound) CuteText(tr("좋아하는 음식을 싸 주면 귀한 기념품을 찾기도 해요."), 13, Tone.Soft)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Food.entries.forEach { f ->
                val on = lunch == f
                JellyButton({ lunch = f }, tr("{0}, {1}코인", f.label, f.price), Modifier.size(82.dp, 96.dp).semantics { selected = on }, if (on) Color(0xFFFFE3E7) else Color(0xFFFFF4E8), if (on) Tone.Pink else Color(0xFFF0D3B8), 20.dp, enabled = pet.coins >= f.price, padding = PaddingValues(2.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.size(42.dp)) { drawFood(f, center, size.minDimension) }
                        CuteText(f.label, 12, maxLines = 1)
                        Price(f.price, 12)
                    }
                    if (pet.favoriteFound && f == pet.favorite) GlyphIcon(Glyph.HEART, 18.dp, Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 2.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JellyButton({ place = null }, tr("다른 곳 고르기"), Modifier.weight(1f), padding = PaddingValues(8.dp)) { CuteText(tr("다른 곳"), 16, Tone.Soft, maxLines = 1) }
            JellyButton({ m.depart(to, lunch) }, tr("여행 보내기"), Modifier.weight(2f), Tone.Pink, Tone.PinkDeep, enabled = pet.coins >= lunch.price, padding = PaddingValues(8.dp)) { CuteText(tr("잘 다녀와!"), 18, maxLines = 1) }
        }
    }
}

@Composable
private fun Hint(pet: PetState, text: String) = Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Canvas(Modifier.size(140.dp)) { drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 0.9f), Offset(center.x, size.height * 0.92f), size.width / 230f) }
    Spacer(Modifier.height(10.dp))
    CuteText(text, 16, Tone.Soft, align = TextAlign.Center)
}

/** 여행을 떠난 동안 빈 방에 걸리는 안내. */
@Composable
internal fun AwayCard(m: GameModel, pet: PetState, trip: Trip, modifier: Modifier) = Column(modifier.fillMaxWidth().card(28.dp).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(CARD_W / CARD_H).clip(RoundedCornerShape(18.dp))) {
        drawPlace(trip.place)
        drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 0.9f, tilt = -4f, blush = 0.9f), Offset(size.width * 0.5f, size.height * 0.86f), size.width / 620f)
        drawPlace(trip.place, front = true)
    }
    Spacer(Modifier.height(10.dp))
    val left = ((trip.backAt - m.clock) / 60_000L).toInt().coerceAtLeast(0) + 1
    CuteText(tr("{0} {1} 여행 중", Korean.eun(pet.name), trip.place.label), 18, align = TextAlign.Center)
    CuteText(tr("약 {0} 뒤에 돌아와요", span(left)), 14, Tone.Soft)
    Spacer(Modifier.height(8.dp))
    Bar((m.clock - trip.leftAt) / (trip.backAt - trip.leftAt).toFloat(), Tone.Pink, Modifier.fillMaxWidth().height(10.dp))
    Spacer(Modifier.height(10.dp))
    var sure by remember { mutableStateOf(false) }
    if (!sure) JellyButton({ sure = true }, tr("지금 불러오기"), padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) { CuteText(tr("지금 불러오기"), 14, Tone.Soft, maxLines = 1) }
    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        JellyButton({ sure = false }, tr("기다리기"), Modifier.weight(1f), Tone.Pink, Tone.PinkDeep, padding = PaddingValues(6.dp)) { CuteText(tr("기다리기"), 15, maxLines = 1) }
        JellyButton({ m.recall() }, tr("엽서 없이 불러오기"), Modifier.weight(1.4f), padding = PaddingValues(6.dp)) { CuteText(tr("엽서 없이 불러오기"), 15, Tone.Soft, maxLines = 1) }
    }
}

@Composable
internal fun AlbumPanel(m: GameModel, pet: PetState) {
    var tab by remember { mutableStateOf(0) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(tr("모습"), tr("엽서"), tr("기념품"), tr("마을")).forEachIndexed { i, label ->
            JellyButton({ tab = i }, label, Modifier.weight(1f).semantics { selected = tab == i }, if (tab == i) Tone.Pink else Tone.Cream, if (tab == i) Tone.PinkDeep else Tone.Edge, padding = PaddingValues(4.dp)) { CuteText(label, 15, if (tab == i) Tone.Ink else Tone.Soft, maxLines = 1) }
        }
    }
    Spacer(Modifier.height(10.dp))
    when (tab) { 0 -> Forms(pet); 1 -> Cards(m, pet); 2 -> Souvenirs(pet); else -> Village(m, pet) }
}

/** 어떻게 돌보면 [f]로 자라는지. */
private fun way(f: Form) = Korean.eul(f.species.label).let { kind ->
    when (f.trait) {
        Trait.CUDDLY -> tr("{0} 많이 쓰다듬어 주며 키우면 만날 수 있어요.", kind)
        Trait.PLAYFUL -> tr("{0} 데리고 많이 놀아 주며 키우면 만날 수 있어요.", kind)
        Trait.FOODIE -> tr("{0} 맛있는 걸 많이 주며 키우면 만날 수 있어요.", kind)
        Trait.CHATTY -> tr("{0} 이야기를 많이 나눠 주며 키우면 만날 수 있어요.", kind)
    }
}

@Composable
private fun Forms(pet: PetState) = Column(Modifier.verticalScroll(rememberScrollState())) {
    var picked by remember { mutableStateOf<Form?>(null) }
    val f = picked
    CuteText(
        when {
            f != null && f in pet.album -> "${f.label}: ${f.blurb}."
            f != null -> way(f)
            pet.form != null -> tr("16가지 중 {0}가지를 만났어요. 새 알을 데려와 다르게 돌보면 다른 모습으로 자라요.", pet.album.size)
            else -> tr("{0} 지금 '{1}' 쪽으로 자라는 중이에요. 돌봐 주는 방식에 따라 어른 모습이 달라져요.", Korean.eun(pet.name), pet.nextForm.trait.label)
        }, 14, Tone.Soft, Modifier.heightIn(min = 42.dp),
    )
    Spacer(Modifier.height(8.dp))
    Form.entries.chunked(4).forEach { row ->
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { form ->
                val met = form in pet.album
                JellyButton({ picked = form }, if (met) form.label else tr("아직 못 만난 모습"), Modifier.weight(1f).height(104.dp), if (picked == form) Color(0xFFFFE3E7) else Color(0xFFFFF7F0), if (picked == form) Tone.Pink else Tone.Edge, 18.dp, padding = PaddingValues(2.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.fillMaxWidth().height(66.dp)) {
                            val o = Offset(center.x - if (form.species == Species.CAT || form.species == Species.DINO) size.width * 0.08f else 0f, size.height * 0.93f)
                            val u = size.height / if (form.species == Species.BUNNY) 215f else 172f
                            if (met) drawPet(form.species, Stage.ADULT, PetPose(blush = 0.8f), o, u, form = form) else drawFormShadow(form, o, u)
                        }
                        CuteText(if (met) form.label else "?", 12, if (met) Tone.Ink else Tone.Soft, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Cards(m: GameModel, pet: PetState) {
    if (pet.postcards.isEmpty()) { Hint(pet, tr("아직 받은 엽서가 없어요.\n여행을 보내면 엽서를 써 올 거예요.")); return }
    Grid(pet.postcards.asReversed(), 2) { p, mod ->
        JellyButton({ m.view(p) }, tr("{0} 엽서", p.place.label), mod, Color.White, radius = 14.dp, padding = PaddingValues(7.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(CARD_W / CARD_H).clip(RoundedCornerShape(9.dp))) { drawPostcard(p) }
                CuteText("${p.place.label} · ${dateOf(p.at)}", 13, Tone.Soft, Modifier.padding(top = 4.dp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun Souvenirs(pet: PetState) = Column(Modifier.verticalScroll(rememberScrollState())) {
    var picked by remember { mutableStateOf<Souvenir?>(null) }
    val s = picked
    CuteText(
        when {
            s == null -> tr("여행지마다 두 가지씩, 모두 12가지가 있어요. 지금 {0}가지를 모았어요.", pet.souvenirs.size)
            s in pet.souvenirs -> "${s.label}: ${s.note}."
            else -> tr("{0}에서 찾을 수 있어요.", s.place.label)
        }, 14, Tone.Soft, Modifier.heightIn(min = 42.dp),
    )
    Spacer(Modifier.height(8.dp))
    Souvenir.entries.chunked(4).forEach { row ->
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { v ->
                val have = v in pet.souvenirs
                JellyButton({ picked = v }, if (have) v.label else tr("아직 못 찾은 기념품"), Modifier.weight(1f).height(96.dp), if (picked == v) Color(0xFFFFE3E7) else Color(0xFFFFF7F0), if (picked == v) Tone.Pink else Tone.Edge, 18.dp, padding = PaddingValues(2.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) { if (have) Canvas(Modifier.fillMaxSize()) { drawSouvenir(v, center, size.minDimension) } else GlyphIcon(Glyph.LOCK, 28.dp) }
                        CuteText(if (have) v.label else "?", 12, if (have) Tone.Ink else Tone.Soft, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Village(m: GameModel, pet: PetState) = Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (pet.stage == Stage.ADULT) {
        CuteText(tr("{0} 다 자랐어요. 새 알을 데려오면 {1} 마을로 이사하고, 언제든 다시 부를 수 있어요. 코인과 물건은 그대로 이어져요.", Korean.eun(pet.name), Korean.eun(pet.name)), 14, Tone.Soft)
        JellyButton({ m.startHatching() }, tr("새 알 데려오기"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep, enabled = pet.trip == null) { CuteText(tr("새 알 데려오기"), 17, maxLines = 1) }
    } else CuteText(if (pet.friends.isEmpty()) tr("다 자란 친구들이 사는 마을이에요. {0} 어른이 되면 새 알을 데려올 수 있어요.", Korean.i(pet.name)) else tr("마을 친구는 날마다 번갈아 놀러 와요."), 14, Tone.Soft)
    pet.friends.forEachIndexed { i, f ->
        Row(Modifier.fillMaxWidth().background(Color(0xFFFFF4EA), RoundedCornerShape(22.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(72.dp)) { drawPet(f.species, f.stage, PetPose(blush = 0.8f), Offset(center.x, size.height * 0.92f), size.height / if (f.species == Species.BUNNY) 205f else 172f, f.worn[Slot.HAT], f.worn[Slot.NECK], f.worn[Slot.FACE], form = f.form) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                CuteText(f.name, 17, maxLines = 1)
                CuteText(f.form?.label ?: "${f.species.label} · ${f.stage.label}", 13, Tone.Soft, maxLines = 1)
            }
            JellyButton({ m.swap(i) }, tr("{0} 집으로 부르기", Korean.eul(f.name)), enabled = pet.trip == null, padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { CuteText(tr("부르기"), 15, maxLines = 1) }
        }
    }
}

private fun dateOf(at: Long) = Words.monthDay(Moment(at).day)

/** 엽서 한 장을 크게 펼쳐 본다. */
@Composable
fun PostcardScreen(card: Postcard, onClose: () -> Unit, onShare: () -> Unit, insets: PaddingValues) = Box(
    Modifier.fillMaxSize().background(Color(0xFFFCE3D3)).clickable(remember { MutableInteractionSource() }, null, onClickLabel = tr("닫기"), role = Role.Button, onClick = onClose)
        .padding(top = insets.calculateTopPadding() + 16.dp, bottom = insets.calculateBottomPadding() + 16.dp, start = 18.dp, end = 18.dp),
    contentAlignment = Alignment.Center,
) {
    Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        CuteText(tr("{0}의 엽서", card.name), 26)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).border(2.dp, Color(0xFFEBCBB8), RoundedCornerShape(18.dp)).padding(12.dp)) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(CARD_W / CARD_H).clip(RoundedCornerShape(12.dp)).semantics { contentDescription = tr("{0}에 간 {1}의 그림", card.place.label, card.name) }) { drawPostcard(card) }
            Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                CuteText(tr("{0}에서 · {1}", card.place.label, dateOf(card.at)), 14, Tone.Berry)
                Spacer(Modifier.height(6.dp))
                CuteText(card.text, 18)
                CuteText("- ${card.name}", 16, Tone.Soft, Modifier.fillMaxWidth(), TextAlign.End)
            }
        }
        card.souvenir?.let { s ->
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().card(22.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(58.dp)) { drawSouvenir(s, center, size.minDimension) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    CuteText(tr("기념품: {0}", s.label), 17)
                    CuteText("${s.note}.", 14, Tone.Soft)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            JellyButton(onShare, tr("공유하기"), Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { GlyphIcon(Glyph.SHARE, 22.dp); Spacer(Modifier.width(6.dp)); CuteText(tr("공유하기"), 17, maxLines = 1) } }
            JellyButton(onClose, tr("간직하기"), Modifier.weight(1f), Tone.Pink, Tone.PinkDeep) { CuteText(tr("간직하기"), 17, maxLines = 1) }
        }
    }
}

/** 홈 화면으로 나가려면 권한이 필요하다고 알려 주는 창. */
@Composable
internal fun RoamPanel(m: GameModel, pet: PetState) = Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Canvas(Modifier.fillMaxWidth().height(178.dp).clip(RoundedCornerShape(24.dp))) {
        drawSky(3f)
        val u = size.height / 178f
        val floor = size.height - 14f * u
        for (i in 0 until 4) drawRoundRect(Color.White.copy(alpha = 0.75f), Offset(size.width * (0.14f + 0.24f * i) - 20f * u, 22f * u), androidx.compose.ui.geometry.Size(40f * u, 40f * u), androidx.compose.ui.geometry.CornerRadius(12f * u))
        drawHomeDoor(Offset(size.width * 0.26f, floor), 1.05f * u, 1f)
        drawPet(pet, PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, armL = 1f, armR = 1f), Offset(size.width * 0.62f, floor), 0.62f * u)
    }
    CuteText(tr("{0} 앱 밖으로 나가 홈 화면을 돌아다녀요. 잡아서 던지고, 꾹 눌러 크레용으로 그림을 그려 보세요. 그림이 진짜가 돼요!", Korean.i(pet.name)), 15)
    CuteText(tr("처음 한 번 '다른 앱 위에 표시' 권한이 필요해요. 펫을 화면에 그리는 데만 쓰고, 다른 앱의 내용은 읽지 않아요."), 14, Tone.Soft)
    JellyButton({ m.askRoam() }, tr("허락하러 가기"), Modifier.fillMaxWidth(), Tone.Pink, Tone.PinkDeep) { CuteText(tr("허락하러 가기"), 17, maxLines = 1) }
}
