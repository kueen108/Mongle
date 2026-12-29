package com.kokomasoft.mongle.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kokomasoft.mongle.art.Glyph
import com.kokomasoft.mongle.art.InkBrown
import com.kokomasoft.mongle.art.drawGlyph

/** 둥근 한글 글꼴. 글꼴 파일은 앱 쪽에서 넣어 준다. */
val LocalCuteFont = compositionLocalOf<FontFamily> { FontFamily.Default }

object Tone {
    val Ink = InkBrown
    val Soft = Color(0xFF806159)
    val Paper = Color(0xFFFFFBF6)
    val Edge = Color(0xFFEBD3C5)
    val Pink = Color(0xFFFF9FAE)
    val PinkDeep = Color(0xFFE77B8E)
    /** 글자에 쓰는 분홍. 종이색 위에서 4.5:1이 넘는다. */
    val Berry = Color(0xFFB8405C)
    val Cream = Color(0xFFFFF0E3)
}

/** 한글은 기본으로 글자 사이 아무 데서나 줄이 바뀐다. 낱말 안에 줄바꿈 금지 문자를 넣어 띄어쓰기에서만 바뀌게 한다. */
private val INSIDE_WORD = Regex("(?<=[가-힣])(?=[가-힣.,!?…~'\")])")

fun keepWords(text: String) = text.replace(INSIDE_WORD, "\u2060")

/** 한 줄 글이 자리보다 길면 자르지 않고 글자째 줄인다. 말마다 길이가 달라서 버튼과 이름표에 필요하다. */
private fun Modifier.fitWidth() = layout { measurable, room ->
    val line = measurable.measure(room.copy(maxWidth = Constraints.Infinity))
    val k = if (line.width > room.maxWidth) room.maxWidth / line.width.toFloat() else 1f
    layout((line.width * k).toInt().coerceIn(room.minWidth, room.maxWidth), line.height) {
        line.placeWithLayer(0, 0) {
            scaleX = k
            scaleY = k
            transformOrigin = TransformOrigin(0f, 0.6f)
        }
    }
}

@Composable
fun CuteText(text: String, size: Int = 16, color: Color = Tone.Ink, modifier: Modifier = Modifier, align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE) {
    Text(
        remember(text) { keepWords(text) }, if (maxLines == 1) modifier.fitWidth() else modifier, color = color, textAlign = align, maxLines = maxLines,
        style = TextStyle(fontFamily = LocalCuteFont.current, fontSize = size.sp, lineHeight = (size * 1.42f).sp),
    )
}

/** 아래쪽 두께가 보이는 젤리 버튼. 누르면 눌린다. */
@Composable
fun JellyButton(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = Tone.Paper,
    edge: Color = Tone.Edge,
    radius: Dp = 22.dp,
    enabled: Boolean = true,
    padding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    // 비활성 버튼은 투명하게 하지 않고 종이색으로 바래게 한다. 뒤 배경이 비치면 지저분하다.
    val fill = if (enabled) color else lerp(color, Tone.Paper, 0.6f)
    val rim = if (enabled) edge else lerp(edge, Tone.Paper, 0.5f)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val p by animateFloatAsState(if (pressed) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    Box(
        modifier
            .defaultMinSize(48.dp, 48.dp)
            .graphicsLayer { scaleX = 1f - 0.04f * p; scaleY = 1f - 0.04f * p }
            .drawBehind {
                val d = 4.dp.toPx()
                val r = CornerRadius(radius.toPx())
                val off = d * p.coerceIn(0f, 1f)
                drawRoundRect(rim, Offset(0f, 0f), Size(size.width, size.height), r)
                drawRoundRect(fill, Offset(2.dp.toPx(), 2.dp.toPx() + off * 0.6f), Size(size.width - 4.dp.toPx(), size.height - 2.dp.toPx() - d), CornerRadius(r.x - 2.dp.toPx()))
            }
            .clip(RoundedCornerShape(radius))
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(padding)
            .padding(bottom = 3.dp),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.6f }, Alignment.Center, content = content) }
}

@Composable
fun GlyphIcon(g: Glyph, size: Dp, modifier: Modifier = Modifier, tint: Color = Tone.Ink) {
    Canvas(modifier.size(size)) { drawGlyph(g, center, this.size.minDimension, tint) }
}

fun Modifier.card(radius: Dp = 24.dp, color: Color = Tone.Paper) = this
    .background(color, RoundedCornerShape(radius))
    .border(2.dp, Tone.Edge, RoundedCornerShape(radius))
