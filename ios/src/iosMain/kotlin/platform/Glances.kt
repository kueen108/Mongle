package com.kokomasoft.mongle.platform

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.kokomasoft.mongle.art.DayPhase
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.Season
import com.kokomasoft.mongle.art.drawEgg
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.picture
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Moment
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.RoomTheme
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.nowMillis
import com.kokomasoft.mongle.ui.drawGlance
import com.kokomasoft.mongle.ui.glance
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 위젯과 다이내믹 아일랜드가 보여 줄 그림과 말을 미리 만들어 함께 쓰는 폴더에 둔다.
 * Swift 쪽(ios/Shared/Glance.swift)이 같은 이름으로 읽는다.
 */
object Glances {
    /** [at]부터 보여 줄 위젯 한 장. [wall]은 0xRRGGBB로 적은 벽지의 위아래 색. */
    @Serializable class Page(val at: Long, val line: String, val image: String, val wall: List<Int>)
    /** 마실 중에 보여 줄 것. 그림은 out_0(보통), out_1(쓰다듬을 때). */
    @Serializable class Out(val name: String, val lines: List<String>, val loves: List<String>, val pet: String, val home: String, val asleep: Boolean)
    @Serializable class Book(val pages: List<Page>, val out: Out?)

    private const val HOUR = 3_600_000L

    private fun wall(r: RoomTheme) = when (r) {
        RoomTheme.PEACH -> listOf(0xFFE9DD, 0xFFD2C4)
        RoomTheme.MINT -> listOf(0xE3F7EA, 0xBFE8CF)
        RoomTheme.LAVENDER -> listOf(0xEFE8FF, 0xD6C9F6)
        RoomTheme.OCEAN -> listOf(0xE0F5FF, 0xB7E1F7)
        RoomTheme.COCOA -> listOf(0xF6E3D0, 0xE0BD9C)
    }

    /** 앱을 나갈 때 부른다. 앞으로 하루 동안 달라질 모습을 미리 셈해 둔다. */
    fun write(p: PetState?, out: Boolean, now: Long = nowMillis()) {
        val dir = Files.shared ?: return
        val made = HashMap<Any, String>()
        val pages = ArrayList<Page>()
        fun page(at: Long, line: String, look: Any, wall: List<Int>, draw: DrawScope.() -> Unit) {
            val image = made.getOrPut(look) { "page_${made.size}.png".also { Files.write("$dir/$it", picture(480, 420, draw).png()) } }
            if (pages.lastOrNull()?.let { it.line == line && it.image == image } != true) pages += Page(at, line, image, wall)
        }
        if (p == null) page(now, tr("알이 기다리고 있어요"), "egg", wall(RoomTheme.PEACH)) { drawEgg(Species.CAT, Offset(240f, 396f), 2.6f) }
        else for (h in 0..24) {
            val at = now + h * HOUR
            if (made.size >= 8) break
            val t = PetEngine.settleForm(PetEngine.tick(p, at))
            val back = t.trip != null && at >= t.trip.backAt
            val shown = if (back) t.copy(trip = null) else t
            page(at, if (back) tr("다녀왔어! 엽서 볼래?") else glance(shown, out), if (out) "door" else listOf(shown.stage, shown.form, shown.mood, shown.sleeping, shown.trip?.place), wall(p.room)) { drawGlance(shown, out) }
        }
        val outside = if (out && p != null) {
            draw(dir, "out_0", p, PetPose(mouth = Mouth.OMEGA, blush = 0.8f))
            draw(dir, "out_1", p, PetPose(eyes = Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, blush = 1f))
            Out(p.name, listOf(tr("나 밖에 나왔어! 여기야!"), tr("바깥 공기 좋다!"), tr("여기 넓다!")), listOf(tr("좋아해!"), tr("히히, 여기야!"), tr("오늘도 힘내!"), tr("보고 싶었어!")), tr("쓰다듬어 주기"), tr("집으로 보내기"), p.sleeping)
        } else null
        Files.write("$dir/glance.json", Json.encodeToString(Book(pages, outside)).encodeToByteArray())
    }

    /** 온몸 그림(300x330)과, 다이내믹 아일랜드의 작은 자리에 넣을 얼굴 그림(96x96). */
    private fun draw(dir: String, name: String, p: PetState, pose: PetPose) {
        val pet = if (p.sleeping) p.copy(worn = mapOf(Slot.HAT to Accessory.NIGHTCAP)) else p
        val look = if (p.sleeping) PetPose(eyes = Eyes.CLOSED, mouth = Mouth.SMILE, squash = 0.08f) else pose
        val k = if (p.species == Species.BUNNY) 1.35f else 1.6f
        Files.write("$dir/$name.png", picture(300, 330) { drawPet(pet, look, Offset(146f, 312f), k) }.trimmed().png())
        Files.write("$dir/${name}_face.png", picture(96, 96) { drawPet(pet, look, Offset(47f, 93f), if (p.species == Species.BUNNY) 0.4f else 0.52f, shadow = false) }.png())
    }

    fun scene(now: Long): Pair<DayPhase, Season> = Moment(now).let { DayPhase.of(it.hour) to Season.of(it.day.month) }
}
