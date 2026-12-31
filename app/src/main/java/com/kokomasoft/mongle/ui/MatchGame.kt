package com.kokomasoft.mongle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawFood
import com.kokomasoft.mongle.art.drawHeart
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.drawSouvenir
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Souvenir
import com.kokomasoft.mongle.core.tr
import kotlin.math.abs
import kotlin.math.cos
import kotlin.random.Random

/** 짝 맞추기의 규칙. 다 맞추면 카드가 늘어난 다음 판으로 넘어가고, 시간이 다 되면 끝난다. */
class MatchGame(private val random: Random = Random.Default) {
    class Card(val face: Int) {
        var up = true; var done = false
        /** 0 뒷면, 1 앞면. 뒤집히는 중간값을 그림이 쓴다. */
        var turn = 0f
    }

    var cards: List<Card> = emptyList(); private set
    var level = 0; private set
    var left = START; private set
    var score = 0; private set
    var combo = 0; private set
    var cheer = 0f; private set
    /** 판이 시작될 때 잠깐 모두 보여 준다. */
    var peek = 0f; private set
    val over get() = left <= 0f
    private val open = ArrayList<Card>()
    private var settle = 0f

    init { deal() }

    private fun deal() {
        level++
        val pairs = minOf(2 + level * 2, 10)
        cards = (0 until FACES).shuffled(random).take(pairs).flatMap { listOf(Card(it), Card(it)) }.shuffled(random)
        peek = 1.2f + pairs * 0.12f
        open.clear()
        combo = 0
    }

    fun tap(c: Card): Sfx? {
        if (over || peek > 0f || settle > 0f || c.up || c.done) return null
        c.up = true
        open += c
        if (open.size < 2) return Sfx.POP
        if (open[0].face != open[1].face) { settle = 0.65f; combo = 0; return Sfx.POP }
        open.forEach { it.done = true }
        open.clear()
        combo++
        score += 4 + minOf(combo, 6)
        left = minOf(START, left + 1.5f)
        cheer = 0.9f
        return Sfx.CATCH
    }

    fun step(dt: Float): Sfx? {
        if (over) return null
        cheer = maxOf(0f, cheer - dt)
        for (c in cards) c.turn += ((if (c.up) 1f else 0f) - c.turn) * minOf(1f, dt * 13f)
        if (peek > 0f) {
            peek -= dt
            if (peek <= 0f) cards.forEach { it.up = false }
            return null
        }
        if (settle > 0f) {
            settle -= dt
            if (settle <= 0f) { open.forEach { it.up = false }; open.clear() }
        }
        left -= dt
        if (left <= 0f) return Sfx.NOPE
        if (cards.all { it.done } && cheer < 0.3f) {
            score += 10 + level * 5
            left = minOf(START, left + 12f)
            deal()
            return Sfx.GROW
        }
        return null
    }

    companion object {
        const val START = 45f
        val FACES = Food.entries.size + Souvenir.entries.size
    }
}

private fun faceLabel(i: Int) = Food.entries.getOrNull(i)?.label ?: Souvenir.entries[i - Food.entries.size].label
private fun DrawScope.drawFace(i: Int, c: Offset, px: Float) = Food.entries.getOrNull(i)?.let { drawFood(it, c, px) } ?: drawSouvenir(Souvenir.entries[i - Food.entries.size], c, px)

@Composable
fun MatchScreen(m: GameModel, pet: PetState, insets: PaddingValues, game: MatchGame = remember { MatchGame() }, running: Boolean = true) = GameShell(
    m, pet, Game.MATCH, insets, running,
    how = tr("카드 자리를 잘 봐 두었다가\n같은 그림 두 장을 찾아요.\n연달아 맞히면 점수가 커져요."),
    score = { game.score }, over = { game.over },
    status = { if (game.peek > 0f) tr("{0}번째 판, 잘 봐 두세요!", game.level) else if (game.combo >= 2) tr("{0}번 연속! {1}초", game.combo, game.left.toInt()) else tr("{0}번째 판 · {1}초", game.level, game.left.toInt()) },
    gauge = { game.left / MatchGame.START }, step = game::step, aim = null,
    content = { started, frame ->
        if (started) Column(
            Modifier.align(Alignment.TopCenter).padding(top = insets.calculateTopPadding() + 84.dp, start = 20.dp, end = 20.dp + LocalAside.current).widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            frame()
            game.cards.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { c -> CardView(c, frame, Modifier.weight(1f)) { game.tap(c)?.let(m::gameSound) } }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    },
) { time ->
    drawSky(time)
    val u = size.width / 400f
    val pose = when {
        game.over -> PetPose(eyes = Eyes.SPARKLE, mouth = Mouth.OPEN)
        game.cheer > 0f -> PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, lift = abs(kotlin.math.sin(time * 10f)) * 14f, blush = 1f)
        else -> PetPose(eyes = Eyes.OPEN, mouth = Mouth.OMEGA, lookY = -1f, tilt = kotlin.math.sin(time * 1.6f) * 4f, blush = 0.8f)
    }
    drawPet(pet, pose, Offset(center.x, size.height * 0.955f), 0.9f * u)
}

@Composable
private fun CardView(c: MatchGame.Card, frame: () -> Long, modifier: Modifier, tap: () -> Unit) = Canvas(
    modifier.fillMaxWidth().aspectRatio(0.86f)
        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = tap)
        .semantics { contentDescription = if (c.up || c.done) faceLabel(c.face) else tr("뒤집힌 카드") },
) {
    frame()
    val face = c.turn > 0.5f
    val r = CornerRadius(size.width * 0.2f)
    scale(maxOf(0.04f, abs(cos(c.turn * kotlin.math.PI.toFloat()))), 1f) {
        drawRoundRect(if (face) (if (c.done) Color(0xFF9CD3AA) else Color(0xFFE2C3B2)) else Color(0xFFE77B8E), size = size, cornerRadius = r)
        val e = size.width * 0.045f
        drawRoundRect(if (face) (if (c.done) Color(0xFFE4F7E8) else Color(0xFFFFFBF6)) else Color(0xFFFFB3C0), Offset(e, e), Size(size.width - e * 2, size.height - e * 3.2f), CornerRadius(size.width * 0.165f))
        if (face) drawFace(c.face, Offset(center.x, center.y - e), size.width * 0.66f)
        else drawHeart(Offset(center.x, center.y - e), size.width * 0.17f, Color.White.copy(alpha = 0.85f))
    }
}
