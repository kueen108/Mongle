@file:OptIn(ExperimentalForeignApi::class)

package com.kokomasoft.mongle.platform

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.kokomasoft.mongle.art.drawFramed
import com.kokomasoft.mongle.art.drawPortrait
import com.kokomasoft.mongle.art.drawPostcard
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.art.picture
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.data
import com.kokomasoft.mongle.port.toBytes
import com.kokomasoft.mongle.ui.Photo
import com.kokomasoft.mongle.ui.drawSky
import com.kokomasoft.mongle.ui.keepWords
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSBundle
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation

/** 언어마다 그 글자가 다 들어 있는 둥근 글꼴. 없는 글자는 시스템 글꼴로 그려진다. Android의 fontFile과 같아야 한다. */
fun cuteFont(lang: Lang): FontFamily {
    val name = when (lang) {
        Lang.KO -> "jua"
        Lang.JA -> "rounded_ja"
        Lang.ZH_CN -> "kuaile"
        Lang.ZH_TW -> "huninn"
        Lang.RU -> "nunito"
        Lang.TH -> "mali"
        else -> "baloo"
    }
    val bytes = NSBundle.mainBundle.pathForResource(name, "ttf", "font")?.let(Files::read) ?: return FontFamily.Default
    return FontFamily(Font(name, bytes))
}

fun ImageBitmap.png(): ByteArray = Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

/** 둘레의 빈 곳을 잘라 낸다. 아기든 어른이든, 모자를 썼든 자리를 꽉 채운다. */
fun ImageBitmap.trimmed(): ImageBitmap {
    val px = toPixelMap()
    fun column(x: Int) = (0 until height).any { px[x, it].alpha > 0.35f }
    fun row(y: Int) = (0 until width).any { px[it, y].alpha > 0.35f }
    val l = (0 until width).firstOrNull(::column) ?: return this
    val t = (0 until height).first(::row)
    val r = (0 until width).last(::column) + 1; val b = (0 until height).last(::row) + 1
    return picture(r - l, b - t) { drawImage(this@trimmed, Offset(-l.toFloat(), -t.toFloat())) }
}

/** 보호자가 보여 준 사진을 작게 줄여 다시 담는다. 찍은 곳과 때 같은 정보는 이때 모두 떨어져 나간다. */
object Snap {
    private const val SIDE = 768.0

    fun read(from: UIImage): Photo? {
        val (w, h) = from.size.useContents { width to height }
        if (w <= 0.0 || h <= 0.0) return null
        val k = minOf(1.0, SIDE / maxOf(w * from.scale, h * from.scale)) * from.scale
        val tw = maxOf(1.0, w * k); val th = maxOf(1.0, h * k)
        val small = UIGraphicsImageRenderer(CGSizeMake(tw, th), UIGraphicsImageRendererFormat().apply { scale = 1.0; opaque = true })
            .imageWithActions { from.drawInRect(CGRectMake(0.0, 0.0, tw, th)) }
        val jpeg = UIImageJPEGRepresentation(small, 0.82)?.toBytes() ?: return null
        return Photo(Image.makeFromEncoded(jpeg).toComposeImageBitmap(), jpeg)
    }

    fun jpeg(image: ImageBitmap): ByteArray? = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.JPEG, 82)?.bytes
}

/** 자랑하기 좋은 그림 한 장. 이름과 엽서 글 말고 다른 정보는 넣지 않는다. Android의 SharePicture와 같은 그림이다. */
fun sharePicture(pet: PetState, card: Postcard?, art: ImageBitmap? = null): ByteArray {
    val h = if (card != null) 1180 else 1350
    val frame = Path().apply { addRoundRect(RoundRect(90f, 90f, 990f, if (card != null) 690f else 990f, CornerRadius(36f))) }
    val pen = TextMeasurer(createFontFamilyResolver(), Density(1f), LayoutDirection.Ltr)
    val font = cuteFont(Words.lang)
    return picture(1080, h) {
        drawRect(Color(0xFFFCE3D3))
        drawRoundRect(Color(0xFFEBCBB8), Offset(50f, 58f), Size(980f, h - 160f), CornerRadius(60f))
        drawRoundRect(Color.White, Offset(50f, 50f), Size(980f, h - 160f), CornerRadius(60f))
        clipPath(frame) {
            if (card != null) inset(90f, 90f, 90f, h - 690f) { drawPostcard(card) }
            else if (art != null) drawFramed(art)
            else inset(90f, 90f, 90f, h - 990f) {
                drawSky(2f)
                for ((x, y, r) in listOf(Triple(0.12f, 0.20f, 34f), Triple(0.88f, 0.14f, 44f), Triple(0.80f, 0.46f, 26f), Triple(0.16f, 0.52f, 28f))) drawStar(Offset(size.width * x, size.height * y), r, Color(0xFFFFE27A))
                drawPortrait(pet, Offset(size.width * 0.48f, size.height * 0.93f), if (pet.species == Species.BUNNY) 3.2f else 3.9f)
            }
        }
        fun text(raw: String, size: Float, color: Color, y: Float, lines: Int, align: TextAlign = TextAlign.Start) =
            drawText(pen.measure(keepWords(raw), TextStyle(color, size.sp, fontFamily = font, textAlign = align, lineHeight = (size * 1.3f).sp), maxLines = lines, constraints = Constraints.fixedWidth(860)), topLeft = Offset(110f, y))
        val ink = Color(0xFF4A3230); val berry = Color(0xFFB8405C); val soft = Color(0xFF806159)
        if (card != null) {
            text(tr("{0}에서", card.place.label), 40f, berry, 730f, 1)
            text(card.text, 56f, ink, 795f, 2)
            text("- ${card.name}", 48f, soft, 945f, 1, TextAlign.End)
        } else {
            text(if (art != null) tr("{0}의 그림", pet.name) else pet.name, if (art != null) 68f else 88f, ink, 1015f, 1, TextAlign.Center)
            text(pet.form?.let { "${it.label} · ${it.blurb}" } ?: "${pet.species.label} · ${pet.stage.label}", 42f, soft, 1135f, 1, TextAlign.Center)
        }
        text(tr("몽글에서 키우는 중"), 34f, soft, h - 78f, 1, TextAlign.Center)
    }.png()
}

fun ByteArray.image(): UIImage? = UIImage.imageWithData(data())
