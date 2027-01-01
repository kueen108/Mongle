package com.kokomasoft.mongle.platform

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.art.drawFramed
import com.kokomasoft.mongle.art.drawPortrait
import com.kokomasoft.mongle.art.drawPostcard
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.art.picture
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.ui.drawSky
import com.kokomasoft.mongle.ui.keepWords
import java.io.File

/** 자랑하기 좋은 그림 한 장을 만들어 공유 창에 넘긴다. 이름과 엽서 글 말고 다른 정보는 넣지 않는다. */
object SharePicture {
    private const val W = 1080

    fun make(context: Context, pet: PetState, card: Postcard?, art: ImageBitmap? = null): Intent {
        val image = paint(context, pet, card, art)
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "mongle.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, null)
    }

    private fun paint(context: Context, pet: PetState, card: Postcard?, art: ImageBitmap?): Bitmap {
        val h = if (card != null) 1180 else 1350
        val frame = Path().apply { addRoundRect(RoundRect(90f, 90f, 990f, if (card != null) 690f else 990f, CornerRadius(36f))) }
        val base = picture(W, h) {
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
        }.asAndroidBitmap()
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val font = ResourcesCompat.getFont(context, fontFile(Words.lang))
        fun text(raw: String, size: Float, color: Int, y: Float, lines: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL) {
            val s = keepWords(raw)
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textSize = size; this.color = color }
            val l = StaticLayout.Builder.obtain(s, 0, s.length, p, 860).setAlignment(align).setLineSpacing(0f, 1.15f).setMaxLines(lines).build()
            c.save(); c.translate(110f, y); l.draw(c); c.restore()
        }
        val ink = 0xFF4A3230.toInt(); val berry = 0xFFB8405C.toInt(); val soft = 0xFF806159.toInt()
        if (card != null) {
            text(tr("{0}에서", card.place.label), 40f, berry, 730f, 1)
            text(card.text, 56f, ink, 795f, 2)
            text("- ${card.name}", 48f, soft, 945f, 1, Layout.Alignment.ALIGN_OPPOSITE)
        } else {
            text(if (art != null) tr("{0}의 그림", pet.name) else pet.name, if (art != null) 68f else 88f, ink, 1015f, 1, Layout.Alignment.ALIGN_CENTER)
            text(pet.form?.let { "${it.label} · ${it.blurb}" } ?: "${pet.species.label} · ${pet.stage.label}", 42f, soft, 1135f, 1, Layout.Alignment.ALIGN_CENTER)
        }
        text(tr("몽글에서 키우는 중"), 34f, soft, h - 78f, 1, Layout.Alignment.ALIGN_CENTER)
        return out
    }
}
