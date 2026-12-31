package com.kokomasoft.mongle.ai

import com.kokomasoft.mongle.core.Act
import com.kokomasoft.mongle.core.ChatLine
import com.kokomasoft.mongle.core.Deed
import com.kokomasoft.mongle.core.Dream
import com.kokomasoft.mongle.core.Lines
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Plan
import com.kokomasoft.mongle.port.nowMillis
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

/** 펫의 한 번의 반응. 말뿐 아니라 표정과 몸짓, 새로 기억할 사실까지 함께 정한다. */
data class PetReply(
    val say: String,
    val mood: Mood,
    val act: Act = Act.NONE,
    val remember: String? = null,
    /** 보호자의 이름을 새로 알게 됐을 때만. */
    val ownerName: String? = null,
    /** 이어서 띄울 말풍선. */
    val more: List<String> = emptyList(),
    val deed: Deed = Deed.NONE,
    val plan: Plan? = null,
    /** 이제 사실이 아닌 기억. */
    val forget: String? = null,
    val thought: String? = null,
) {
    val says get() = listOf(say) + more
}

/** 앱을 열었을 때 건네는 말과, 그 뒤로 쓸 혼잣말. */
class Waking(val hello: PetReply, val lines: Lines)

/** 그림을 보고 떠올린 이름. [what]은 무엇을 그린 것으로 보였는지. */
data class Christening(val name: String, val what: String? = null)

/** 화면에 그대로 보여 줄 수 있는 오류. [passing]이면 잠시 뒤에 나아질 수 있다. */
class BrainException(val userMessage: String, cause: Throwable? = null, val passing: Boolean = false, val limit: Boolean = false) : Exception(userMessage, cause)

interface PetBrain {
    /**
     * [state]의 chat에는 아직 [heard]가 들어 있지 않다.
     * [first]는 답이 다 오기 전에 먼저 완성된 말풍선을 차례로 받는다. 부르지 않을 수도 있다.
     */
    suspend fun reply(state: PetState, heard: String, now: Long = nowMillis(), first: (PetReply) -> Unit = {}): PetReply
    suspend fun diary(state: PetState): String
}

/** 연결한 AI로 생각하는 두뇌. 무엇을 묻고 답을 어떻게 읽을지는 여기서 정하고, 서비스마다 [ask]만 다르다. */
abstract class Thinker : PetBrain {
    /** 답해 준 모델. 아직 모르면 null. */
    abstract val modelName: String?

    /** [partial]은 지금까지 온 글 전체를 받는다. */
    protected abstract suspend fun ask(system: String, talk: List<Turn>, shape: Shape, partial: (String) -> Unit = {}): JsonObject

    override suspend fun reply(state: PetState, heard: String, now: Long, first: (PetReply) -> Unit) = answer(state, heard, null, now, first)

    /** 보호자가 보여 준 사진 [jpeg]를 보고 답한다. */
    suspend fun see(state: PetState, heard: String, jpeg: ByteArray, now: Long, first: (PetReply) -> Unit = {}) = answer(state, heard, jpeg, now, first)

    /** 보호자의 그림에서 살아난 친구에게 이름을 지어 준다. */
    suspend fun christen(state: PetState, jpeg: ByteArray): Christening =
        PetPrompt.toName(ask(PetPrompt.persona(state), listOf(Turn(false, PetPrompt.nameAsk(state), jpeg)), Shape.NAME))

    /** [draft]의 장면은 그대로 두고 말만 이 펫답게 다시 쓴다. */
    suspend fun dream(state: PetState, draft: Dream, now: Long): Dream =
        PetPrompt.toDream(ask(PetPrompt.persona(state), listOf(Turn(false, PetPrompt.dreamAsk(state, draft, now))), Shape.DREAM), draft)

    private suspend fun answer(state: PetState, heard: String, jpeg: ByteArray?, now: Long, first: (PetReply) -> Unit): PetReply {
        var shown = 0
        val json = steady({ shown == 0 }) {
            ask(PetPrompt.persona(state), PetPrompt.history(state, now) + Turn(false, if (jpeg == null) PetPrompt.heard(state, heard, now) else PetPrompt.shown(state, heard, now), jpeg), Shape.REPLY) { text ->
                val says = PetPrompt.saysIn(text)
                while (shown < minOf(says.size, PetPrompt.MOST_SAYS)) first(PetPrompt.early(text, says[shown++]))
            }
        }
        return PetPrompt.toReply(json).let { if (LocalBrain.inCrisis(heard)) PetPrompt.withHelp(it) else it }
    }

    override suspend fun diary(state: PetState): String =
        PetPrompt.toDiary(steady { ask(PetPrompt.persona(state), listOf(Turn(false, PetPrompt.diaryAsk(state))), Shape.DIARY) })

    /** [away]시간 만에 앱을 열었다. */
    suspend fun wake(state: PetState, away: Float, now: Long): Waking =
        PetPrompt.toWaking(ask(PetPrompt.persona(state), PetPrompt.history(state, now) + Turn(false, PetPrompt.wakeAsk(state, away, now)), Shape.WAKE), now)

    /** 오래된 대화 [lines]를 지금까지의 이야기에 접어 넣는다. */
    suspend fun fold(state: PetState, lines: List<ChatLine>, now: Long): String =
        ask(PetPrompt.folder, listOf(Turn(false, PetPrompt.foldAsk(state, lines, now))), Shape.STORY).text("text").orEmpty()

    /** 서버가 잠깐 바쁘거나 연결이 끊겼으면 한 번 더 해 본다. 오래 기다린 뒤라면 그만둔다. */
    private suspend fun <T> steady(again: () -> Boolean = { true }, work: suspend () -> T): T {
        val start = TimeSource.Monotonic.markNow()
        return try {
            work()
        } catch (e: BrainException) {
            if (!e.passing || !again() || start.elapsedNow() > 15.seconds) throw e
            delay(1_200)
            work()
        }
    }
}

/** 주고받은 말 하나. */
class Turn(val fromPet: Boolean, val text: String, /** 함께 보여 주는 JPEG. */ val image: ByteArray? = null)
