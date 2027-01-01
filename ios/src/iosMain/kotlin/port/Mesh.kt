package com.kokomasoft.mongle.port

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.VertexMode
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

/** 그림을 고무판처럼 늘여 그린다. Android의 같은 이름과 같은 일을 한다. */
fun DrawScope.drawMesh(image: ImageBitmap, cols: Int, rows: Int, verts: FloatArray) {
    val to = ArrayList<Offset>((cols + 1) * (rows + 1)); val from = ArrayList<Offset>(to.size)
    for (j in 0..rows) for (i in 0..cols) {
        val n = (j * (cols + 1) + i) * 2
        to += Offset(verts[n], verts[n + 1])
        from += Offset(image.width * i / cols.toFloat(), image.height * j / rows.toFloat())
    }
    val order = ArrayList<Int>(cols * rows * 6)
    for (j in 0 until rows) for (i in 0 until cols) { val a = j * (cols + 1) + i; val b = a + cols + 1; order += listOf(a, a + 1, b, a + 1, b + 1, b) }
    val paint = Paint().apply { shader = ImageShader(image); isAntiAlias = true; filterQuality = FilterQuality.Medium }
    drawIntoCanvas { it.drawVertices(Vertices(VertexMode.Triangles, to, from, List(to.size) { Color.White }, order), BlendMode.Modulate, paint) }
}
