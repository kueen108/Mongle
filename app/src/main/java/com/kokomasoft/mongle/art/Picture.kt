package com.kokomasoft.mongle.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Slot

/** 화면 밖에서 그림을 그린다. 위젯과 공유 이미지에 쓴다. */
fun picture(w: Int, h: Int, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(w, h)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat()), draw)
    return image
}

/** 지금 기분이 드러나는 멈춘 모습. */
fun DrawScope.drawPortrait(pet: PetState, center: Offset, unit: Float) {
    val pose = when (pet.mood) {
        com.kokomasoft.mongle.core.Mood.SLEEPY -> PetPose(eyes = Eyes.CLOSED, mouth = Mouth.SMILE, squash = 0.08f)
        com.kokomasoft.mongle.core.Mood.SAD -> PetPose(eyes = Eyes.SAD, mouth = Mouth.FROWN)
        com.kokomasoft.mongle.core.Mood.SULKY -> PetPose(eyes = Eyes.SULK, mouth = Mouth.PUFF)
        com.kokomasoft.mongle.core.Mood.HAPPY, com.kokomasoft.mongle.core.Mood.EXCITED -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 0.9f, blush = 0.9f)
        else -> PetPose(mouth = Mouth.OMEGA, blush = 0.8f)
    }
    drawPet(if (pet.sleeping) pet.copy(worn = mapOf(Slot.HAT to Accessory.NIGHTCAP)) else pet, pose, center, unit)
}
