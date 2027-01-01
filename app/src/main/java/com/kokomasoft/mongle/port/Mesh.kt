package com.kokomasoft.mongle.port

import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas

private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

/**
 * 그림을 고무판처럼 늘여 그린다. 그림을 가로 [cols]칸, 세로 [rows]칸으로 나누고 [verts]에 모서리마다 옮겨 갈 x, y를 적는다.
 * 하드웨어 가속 화면에서 drawVertices는 API 29부터라서 그보다 먼저부터 되는 drawBitmapMesh를 쓴다.
 */
fun DrawScope.drawMesh(image: ImageBitmap, cols: Int, rows: Int, verts: FloatArray) =
    drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(image.asAndroidBitmap(), cols, rows, verts, 0, null, 0, smooth) }
