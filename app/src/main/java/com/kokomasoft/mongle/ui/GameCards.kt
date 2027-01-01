package com.kokomasoft.mongle.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawGlyph
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawSouvenir
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Souvenir

/** The small square picture of a game in the play panel. */
internal fun DrawScope.drawGameCard(g: Game, pet: PetState) {
    val w = size.width; val h = size.height
    drawSky(3f)
    val foot = Offset(center.x, h * 0.96f)
    when (g) {
        Game.CATCH -> {
            drawPet(pet, PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, armL = 1f, armR = 1f), foot, w / 260f, false)
            drawFood(Food.STRAWBERRY, Offset(w * 0.3f, h * 0.2f), w * 0.3f); drawFood(Food.COOKIE, Offset(w * 0.74f, h * 0.28f), w * 0.26f)
        }
        Game.JUMP -> {
            for ((x, y) in listOf(0.5f to 0.82f, 0.18f to 0.30f, 0.85f to 0.16f)) for (d in -1..1) drawCircle(Color.White, w * (0.13f - 0.03f * d * d), Offset(w * x + d * w * 0.13f, h * y))
            drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f), Offset(center.x, h * 0.74f), w / 280f, false)
        }
        Game.MATCH -> for (x in listOf(0.29f, 0.71f)) {
            drawRoundRect(Color(0xFFE2C3B2), Offset(w * (x - 0.19f), h * 0.24f), Size(w * 0.38f, h * 0.52f), CornerRadius(w * 0.09f))
            drawRoundRect(Color(0xFFFFFBF6), Offset(w * (x - 0.165f), h * 0.265f), Size(w * 0.33f, h * 0.45f), CornerRadius(w * 0.07f))
            drawSouvenir(Souvenir.DUCK, Offset(w * x, h * 0.49f), w * 0.29f)
        }
        Game.SEEK -> {
            drawPet(pet, PetPose(eyes = Eyes.OPEN, lookX = 0.8f, armL = 0.4f, armR = 0.4f), Offset(center.x, h * 0.84f), w / 290f, false)
            withTransform({ translate(center.x, h * 0.97f); scale(w / 130f, w / 165f, Offset.Zero) }) { drawCover(SeekGame.Cover.BUSH) }
        }
        Game.BEAT -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF4A4C90), Color(0xFFE9A4B8))))
            drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 0.5f, tilt = -6f), foot, w / 265f, false)
            drawGlyph(Glyph.SONG, Offset(w * 0.19f, h * 0.24f), w * 0.34f, Color.White); drawGlyph(Glyph.SONG, Offset(w * 0.84f, h * 0.2f), w * 0.26f, Color.White)
        }
        Game.CHAM -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFFD3DC), Color(0xFFFFF1DC))))
            drawPet(pet, PetPose(eyes = Eyes.OPEN, mouth = Mouth.SMALL_O, lookX = 2.4f, tilt = 10f, earSwing = 1f), Offset(w * 0.44f, h * 0.93f), w / 250f, false)
            glove(Offset(w * 0.76f, h * 0.24f), w / 165f, 90f)
        }
        Game.TOWER -> {
            for ((i, c) in listOf(Color(0xFF93CDF5), Color(0xFFFFC978), Color(0xFFFF9FB4)).withIndex()) drawJelly(Offset(w * (0.5f + listOf(0f, 0.05f, -0.02f)[i]), h * (0.97f - i * 0.15f)), w * 0.56f, h * 0.15f, c)
            drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f), Offset(center.x, h * 0.54f), w / 340f, false)
        }
    }
}
