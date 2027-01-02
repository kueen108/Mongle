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
import com.kokomasoft.mongle.art.drawStar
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
        Game.SPARK -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF141746), Color(0xFF4A3F86), Color(0xFFA06C97))))
            val heart = SparkGame.points(SparkGame.Shape.HEART, pet.species, kotlin.random.Random(1), 46)
            for ((i, p) in heart.withIndex()) for (k in listOf(1f, 0.62f)) drawCircle(sparkColor(SparkGame.ANY, i * 0.045f + k), w * 0.019f * k, Offset(w * 0.5f + p.x * w * 0.37f * k, h * 0.35f + p.y * w * 0.33f * k))
            drawPet(pet, PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, lookY = -1f, armL = 1f, armR = 1f), foot, w / 330f, false)
        }
        Game.MERGE -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFFDCE6), Color(0xFFFFF4E2))))
            for ((k, x, y) in listOf(Triple(7, 0.30f, 0.70f), Triple(4, 0.74f, 0.77f), Triple(5, 0.66f, 0.36f), Triple(1, 0.28f, 0.27f))) drawMochi(k, Offset(w * x, h * y), w * listOf(0.13f, 0.2f, 0.27f)[if (k == 7) 2 else if (k == 1) 0 else 1], (x - 0.5f) * 30f, pet, happy = k != 4)
        }
        Game.SLED -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF6D6BC4), Color(0xFFF59AAE), Color(0xFFFFD9A0))))
            for (i in 0 until 7) { val c = listOf(Color(0xFFFF8C9E), Color(0xFFFFB472), Color(0xFFFFE07A), Color(0xFFA4E59A), Color(0xFF86D3F7), Color(0xFF9FA8F5), Color(0xFFD3A4F2))[i]; drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * (0.56f + i * 0.012f), h * 0.36f); lineTo(w * (0.572f + i * 0.012f), h * 0.36f); lineTo(w * (0.0f + (i + 1) * 0.1429f), h); lineTo(w * i * 0.1429f, h); close() }, c) }
            drawStar(Offset(w * 0.2f, h * 0.24f), w * 0.1f, Color(0xFFFFF0A0)); drawStar(Offset(w * 0.85f, h * 0.2f), w * 0.07f, Color.White)
            drawPet(pet, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, tilt = -7f), Offset(center.x, h * 0.90f), w / 300f, false)
        }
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
