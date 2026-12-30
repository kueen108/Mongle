package com.kokomasoft.mongle.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.kokomasoft.mongle.ui.Photo
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** 보호자가 보여 준 사진을 작게 줄여 다시 담는다. 찍은 곳과 때 같은 정보는 이때 모두 떨어져 나간다. */
object Snap {
    /** AI가 알아보기에 넉넉하고 보내기에 가벼운 긴 변의 길이. */
    private const val SIDE = 768

    private fun file(context: Context) = File(File(context.cacheDir, "share").apply { mkdirs() }, "snap.jpg")

    /** 카메라 앱이 사진을 써넣을 자리. */
    fun place(context: Context): Uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file(context).apply { delete(); createNewFile() })

    fun clear(context: Context) { file(context).delete() }

    fun jpeg(image: ImageBitmap): ByteArray = jpeg(image.asAndroidBitmap())

    private fun jpeg(b: Bitmap) = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()

    fun read(context: Context, uri: Uri): Photo? = try {
        (if (Build.VERSION.SDK_INT >= 28) decode(context, uri) else decodeOld(context, uri))?.let { Photo(it.asImageBitmap(), jpeg(it)) }
    } catch (e: IOException) {
        lost(e)
    } catch (e: SecurityException) {
        lost(e)
    } catch (e: IllegalArgumentException) {
        lost(e)
    }

    private fun lost(e: Exception): Photo? { Log.w("Snap", "사진을 읽지 못함", e); return null }

    @androidx.annotation.RequiresApi(28)
    private fun decode(context: Context, uri: Uri): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
        val k = SIDE.toFloat() / maxOf(info.size.width, info.size.height)
        if (k < 1f) d.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
        // 화면에 그리면서 빛깔도 읽어야 한다.
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

    private fun decodeOld(context: Context, uri: Uri): Bitmap? {
        val open = { context.contentResolver.openInputStream(uri) }
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, size) }
        val o = BitmapFactory.Options().apply { inSampleSize = 1; while (maxOf(size.outWidth, size.outHeight) / (inSampleSize * 2) >= SIDE) inSampleSize *= 2 }
        val b = open()?.use { BitmapFactory.decodeStream(it, null, o) } ?: return null
        val turn = when (open()?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val k = minOf(1f, SIDE.toFloat() / maxOf(b.width, b.height))
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postScale(k, k); postRotate(turn) }, true)
    }
}
