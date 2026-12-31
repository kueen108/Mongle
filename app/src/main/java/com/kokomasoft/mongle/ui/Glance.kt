package com.kokomasoft.mongle.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import com.kokomasoft.mongle.art.drawPlace
import com.kokomasoft.mongle.art.drawPortrait
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.tr

/** 위젯에서 건네는 한마디. [out]은 마실을 나가 있을 때. */
fun glance(p: PetState, out: Boolean): String = when {
    out -> tr("나 밖에 나왔어! 여기야!")
    p.trip != null -> tr("{0} 여행 중", p.trip.place.label)
    p.sleeping -> tr("쿨쿨… 음냐…")
    p.fullness < 25f -> tr("배에서 꼬르륵…")
    p.clean < 22f -> tr("씻고 싶어!")
    p.joy < 28f -> tr("나랑 놀자!")
    p.energy < 18f -> tr("하암, 졸려…")
    else -> listOf(tr("보고 싶었어!"), tr("히히, 여기야!"), tr("오늘도 힘내!"), tr("나 여기 있어"))[(p.today.hashCode() + p.events.size).mod(4)]
}

/** 위젯에 놓는 480x420 그림. */
fun DrawScope.drawGlance(p: PetState, out: Boolean) {
    if (out) { drawHomeDoor(Offset(240f, 392f), 3.2f, 1f); return }
    val trip = p.trip
    if (trip == null) { drawPortrait(p, Offset(228f, 396f), if (p.species == Species.BUNNY) 1.75f else 2.05f); return }
    clipPath(Path().apply { addRoundRect(RoundRect(20f, 60f, 460f, 400f, CornerRadius(56f))) }) {
        drawPlace(trip.place)
        drawPortrait(p, Offset(240f, 366f), 1.0f)
        drawPlace(trip.place, front = true)
        drawStar(Offset(420f, 84f), 26f, Color(0xFFFFCB52))
    }
}
