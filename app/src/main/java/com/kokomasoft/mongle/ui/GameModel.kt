package com.kokomasoft.mongle.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.kokomasoft.mongle.ai.BrainException
import com.kokomasoft.mongle.ai.ChatGptAuth
import com.kokomasoft.mongle.ai.ChatGptBrain
import com.kokomasoft.mongle.ai.Christening
import com.kokomasoft.mongle.ai.ClaudeBrain
import com.kokomasoft.mongle.ai.GptModel
import com.kokomasoft.mongle.ai.LocalBrain
import com.kokomasoft.mongle.ai.PetReply
import com.kokomasoft.mongle.ai.Thinker
import com.kokomasoft.mongle.art.drawInk
import com.kokomasoft.mongle.art.picture
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Act
import com.kokomasoft.mongle.core.Bond
import com.kokomasoft.mongle.core.Buddy
import com.kokomasoft.mongle.core.ChatLine
import com.kokomasoft.mongle.core.Deed
import com.kokomasoft.mongle.core.DiaryPage
import com.kokomasoft.mongle.core.Dream
import com.kokomasoft.mongle.core.Dreams
import com.kokomasoft.mongle.core.Films
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Game
import com.kokomasoft.mongle.core.Ink
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.Letter
import com.kokomasoft.mongle.core.Letters
import com.kokomasoft.mongle.core.Lines
import com.kokomasoft.mongle.core.Mind
import com.kokomasoft.mongle.core.Moment
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.Nature
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetEngine.Refusal
import com.kokomasoft.mongle.core.PetEngine.say
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Place
import com.kokomasoft.mongle.core.Plan
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Quest
import com.kokomasoft.mongle.core.RoomTheme
import com.kokomasoft.mongle.core.SKIP_QUESTION
import com.kokomasoft.mongle.core.Settings
import com.kokomasoft.mongle.core.Shot
import com.kokomasoft.mongle.core.Sketchbook
import com.kokomasoft.mongle.core.Songs
import com.kokomasoft.mongle.core.Ear
import com.kokomasoft.mongle.core.Drawing
import com.kokomasoft.mongle.core.Painter
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.Tint
import com.kokomasoft.mongle.core.Wait
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.nowMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Panel { FOOD, PLAY, CHAT, CLOSET, DIARY, ALBUM, QUEST, TRAVEL, SETTINGS, ROAM }

enum class Sfx { POP, MUNCH, COIN, BUBBLE, CHIRP, SLEEP, GROW, NOPE, CATCH, OUCH, LIFE, SQUISH, DREAM, STRETCH, BOING, SCRATCH, HEART, TAP, SPLASH, BLOW, WHEEZE, TWINKLE, LAUNCH, BOOM }

/** 보호자가 보여 준 사진. 화면에 잠깐 띄우고 AI에게 한 번 보낼 뿐 어디에도 저장하지 않는다. */
class Photo(val image: ImageBitmap, val jpeg: ByteArray)

/** 마이크를 열려고 했더니. */
enum class Ears { OPEN, DENIED, BROKEN }

/** 노래를 배우고 부르는 차례. */
enum class Singing { READY, LISTEN, LEARN, SING, DONE }

/** What the letter desk is doing. */
enum class Desk { WRITE, SEAL, OPEN }

/** 저장, 비밀 키, 소리처럼 기기에 닿는 일은 이 인터페이스 너머에 둔다. */
interface Device {
    fun load(): PetState?
    fun save(state: PetState?)
    var apiKey: String?
    var chatGptLink: String?

    /** 브라우저로 연다. 열 수 없으면 false. */
    fun openPage(url: String): Boolean
    /** 브라우저에서 로그인하는 동안 앱이 잠들지 않게 한다. */
    fun signingIn(on: Boolean)
    /** 로그인이 끝나면 앱을 다시 앞으로 가져온다. */
    fun comeBack()
    fun play(sound: Sfx, state: PetState)
    fun setReminders(on: Boolean)
    /** 여행에서 돌아오는 시각에 한 번 알린다. null이면 취소. */
    fun tripAlarm(at: Long?)
    fun music(on: Boolean)
    /** 공유 창을 띄운다. 엽서가 없으면 지금 모습을 보낸다. */
    fun share(pet: PetState, card: Postcard?)
    /** AI 답변 신고. 운영자에게 닿았으면 true, 이 기기에만 남겼으면 false. */
    suspend fun report(text: String, reason: String): Boolean
    val canPin: Boolean
    fun pinWidget()
    /** 개인정보처리방침 주소. 아직 없으면 null. */
    val privacyPage: String?
    /** 공개한 소스 주소. 아직 없으면 null. */
    val sourcePage: String?
    /** 파일을 고르게 해서 펫을 적어 둔다. 그만두면 [done]을 부르지 않는다. */
    fun savePet(done: (Boolean) -> Unit)
    /** 적어 둔 파일에서 펫을 읽는다. 펫 파일이 아니면 null. */
    fun openPet(done: (PetState?) -> Unit)
    /** 다른 앱 위에 그릴 수 있는지. 홈 화면으로 나가려면 필요하다. */
    val canRoam: Boolean
    fun askRoam()
    /** [from]에서 홈 화면으로 내보낸다. 밖에 나타나는 순간 [out]을 부르고 앱은 뒤로 물러난다. */
    fun roam(pet: PetState, from: Spot, out: () -> Unit)
    /** 지금 밖에 있으면 그 상태. */
    fun roaming(): PetState?
    /** 밖에 있는 펫을 [to]로 불러들인다. 자리를 모르면 바로 돌아온다. */
    fun callIn(to: Spot?, back: (PetState) -> Unit)
    /** 그사이 스스로 집에 돌아왔으면 마지막 상태를 한 번 돌려준다. */
    fun cameHome(): PetState?
    /** 앱에서 따로 고른 언어. 폰 설정을 따르면 null. */
    val picked: Lang? get() = null
    fun pick(lang: Lang?) {}
    /** 폰의 기울기와 접힌 각도를 알려 준다. 기울기는 화면 기준 m/s², 각도는 접히는 폰에서만 온다. */
    fun motion(on: Boolean, gravity: (Float, Float) -> Unit, fold: (Float) -> Unit) {}
    /** 사진을 찍거나 고르게 한다. 그만두거나 읽지 못하면 null. */
    fun photo(camera: Boolean, done: (Photo?) -> Unit) = done(null)
    /** 펫이 그린 그림을 액자에 넣어 공유 창에 넘긴다. */
    fun shareDrawing(pet: PetState, art: ImageBitmap) {}
    /** AI에게 보낼 JPEG. */
    fun jpeg(image: ImageBitmap): ByteArray? = null
    /**
     * 마이크로 듣기 시작한다. 처음이면 허락을 구하고, 어떻게 됐는지 [ready]로 알린다. 들리는 대로 [heard]에 소리와 1초에 몇 조각인지를 준다.
     * 둘 다 화면 스레드에서 부른다. 소리는 어디에도 남기지 않는다.
     */
    fun listen(heard: (FloatArray, Int) -> Unit, ready: (Ears) -> Unit) = ready(Ears.BROKEN)
    fun hush() {}
    /** 펫의 노래를 튼다. 사용자가 직접 부탁한 노래([aloud])는 무음 스위치를 켜 둔 iPhone에서도 들린다. 틀지 못했으면 false. */
    fun perform(wav: ByteArray, aloud: Boolean): Boolean = false
    /** 노래가 어디까지 왔는지(밀리초). 틀고 있지 않으면 음수. */
    val songAt: Int get() = -1
    fun endSong() {}
    fun now(): Long = nowMillis()
}

/** 연결한 AI와 마지막으로 이야기해 본 결과. 로그인 여부가 아니라 실제로 답했는지를 말해 준다. */
data class Contact(val mind: Mind, val ok: Boolean, val model: String? = null, val seconds: Float = 0f, val why: String = "", val limit: Boolean = false)

class GameModel(
    private val device: Device,
    private val scope: CoroutineScope,
    /** 시험할 때 진짜 서비스 대신 끼우는 두뇌. */
    private val stand: Thinker? = null,
) {
    var pet by mutableStateOf<PetState?>(null); private set
    var loaded by mutableStateOf(false); private set
    var panel by mutableStateOf<Panel?>(null); private set
    var bubble by mutableStateOf<String?>(null); private set
    var thinking by mutableStateOf(false); private set
    /** 연결한 AI가 먼저 건넬 말을 떠올리는 중. */
    var stirring by mutableStateOf(false); private set
    /** 아직 AI를 불러 본 적이 없으면 null. */
    var contact by mutableStateOf<Contact?>(null); private set
    var checking by mutableStateOf(false); private set
    var foam by mutableStateOf<Float?>(null); private set
    var playing by mutableStateOf<Game?>(null); private set
    /** Counts the games started, so that playing again always starts afresh. */
    var turn by mutableStateOf(0); private set
    /** 크게 펼쳐 보는 엽서. */
    var postcard by mutableStateOf<Postcard?>(null); private set
    /** 키우던 펫을 마을로 보내고 새 알을 고르는 중. */
    var hatching by mutableStateOf(false); private set
    var clock by mutableStateOf(0L); private set
    var notice by mutableStateOf<String?>(null); private set
    var grewTo by mutableStateOf<Stage?>(null); private set
    var hasKey by mutableStateOf(false); private set
    var gptEmail by mutableStateOf<String?>(null); private set
    var hasGpt by mutableStateOf(false); private set
    var linking by mutableStateOf(false); private set
    var gptModels by mutableStateOf<List<GptModel>>(emptyList()); private set
    var hour by mutableStateOf(12); private set
    var month by mutableStateOf(6); private set
    /** 펫이 홈 화면에 나가 있어 방이 비어 있다. */
    var outside by mutableStateOf(false); private set
    /** 앱이 열려서 밖에 있는 펫을 불러들일 차례다. 방이 자리를 잡으면 [arrive]를 부른다. */
    var awaiting by mutableStateOf(false); private set
    /** 방 안에서 펫이 서 있는 화면 위치. */
    var spot by mutableStateOf<Spot?>(null)
    private var wantOut = false
    val canPin get() = device.canPin
    val privacyPage get() = device.privacyPage
    val sourcePage get() = device.sourcePage
    /** ChatGPT 플랜을 쓰기 시작했다는 첫 안내. */
    var welcome by mutableStateOf(false); private set

    val anim = PetAnimator()
    /** 그림에서 살아난 친구들이 노는 방과, 기울기에 따라 밀리는 방의 겹. */
    val playroom = Playroom()
    val depth = Depth()
    var sketching by mutableStateOf(false); private set
    /** 그리는 중인 그림. 화면이 다시 만들어져도 남는다. */
    val draft = androidx.compose.runtime.mutableStateListOf<com.kokomasoft.mongle.core.Ink>()
    /** 막 살아난 친구에게 지어 줄 이름. 떠올리는 중이면 null. */
    var christening by mutableStateOf<Christening?>(null); private set
    /** 들어와 있는 꿈. */
    var dreaming by mutableStateOf<Dream?>(null); private set
    /** 펫에게 보여 주고 있는 사진. */
    var photo by mutableStateOf<Photo?>(null); private set
    private val local = LocalBrain()
    private val gpt = ChatGptAuth({ device.chatGptLink }, { device.chatGptLink = it })
    private var linkJob: Job? = null
    private var bubbleJob: Job? = null
    private var noticeJob: Job? = null
    private var ticker: Job? = null

    /** 지금 대화를 맡은 AI. null이면 기본 대화. */
    val mind: Mind? get() = when {
        hasGpt && (pet?.settings?.mind == Mind.CHATGPT || !hasKey) -> Mind.CHATGPT
        hasKey -> Mind.CLAUDE
        else -> null
    }

    /** 연결한 AI. 없으면 null이고, 그때는 [local]이 답한다. */
    private fun thinker(p: PetState): Thinker? = if (stand != null && mind != null) stand else when (mind) {
        Mind.CHATGPT -> ChatGptBrain(gpt, p.settings.gptModel ?: gptModels.firstOrNull()?.slug)
        Mind.CLAUDE -> device.apiKey?.let { ClaudeBrain(it, p.settings.model) }
        null -> null
    }

    /** AI에게 부탁하고, 정말 답했는지 [contact]에 남긴다. */
    private suspend fun <T> consult(brain: Thinker, work: suspend (Thinker) -> T): T {
        val who = mind ?: Mind.CLAUDE
        val start = device.now()
        return try {
            work(brain).also { contact = Contact(who, true, brain.modelName, (device.now() - start) / 1000f) }
        } catch (e: BrainException) {
            readLink()
            contact = Contact(who, false, brain.modelName, why = e.userMessage, limit = e.limit)
            throw e
        }
    }

    private fun readLink() {
        hasGpt = gpt.connected
        gptEmail = gpt.email
    }

    private fun day(at: Long) = Moment(at).day.toString()

    /** 화면이 보일 때마다 부른다. */
    fun resume() {
        val first = !loaded
        if (first) {
            pet = device.load()
            hasKey = !device.apiKey.isNullOrBlank()
            readLink()
            loaded = true
        }
        device.roaming()?.let {
            if (pet == null) pet = it
            outside = true
            awaiting = true
            scope.launch { delay(2_500); arrive() }
            return
        }
        device.cameHome()?.let { settle(it) }
        outside = false
        if (wantOut) { wantOut = false; if (device.canRoam) scope.launch { delay(700); goOut() } }
        pet?.let { if (it.tongue != Words.lang.tag) update(it.copy(tongue = Words.lang.tag, lines = Lines(), aside = "", thought = "")) }
        val before = pet
        catchUp()
        startTicking()
        device.motion(true, depth::gravity, depth::fold)
        val now = pet
        if (before != null && now != null) {
            val away = (now.lastTick - before.lastTick) / 3_600_000f
            if (now.trip == null && postcard == null && (first || away > 0.5f)) greet(now, away)
            device.music(now.settings.music)
        }
    }

    private var stirJob: Job? = null

    /** 연결한 AI가 지난 이야기를 떠올려 먼저 말을 건다. 너무 오래 걸리면 기본 인사부터 하고, 준비한 혼잣말은 받아 둔다. */
    private fun greet(p: PetState, away: Float) {
        val t = device.now()
        val brain = thinker(p)?.takeIf { p.settings.auto && !p.sleeping && t - p.lines.at > STIR_EVERY }
        if (brain == null) { speakFirst(local.greet(p, away, t)); return }
        stirring = true
        stirJob?.cancel()
        stirJob = scope.launch {
            var greeted = false
            fun plain() { if (!greeted) { greeted = true; stirring = false; if (free()) speakFirst(local.greet(p, away, t)) } }
            val patience = launch { delay(9_000); plain() }
            try {
                val w = consult(brain) { it.wake(p, away, t) }
                pet?.takeIf { !outside && it.name == p.name }?.let { update(it.copy(lines = w.lines)) }
                if (!greeted) { greeted = true; stirring = false; if (free()) speakFirst(w.hello, ai = true) }
            } catch (e: BrainException) {
                plain()
            } finally {
                patience.cancel()
                stirring = false
            }
            fold()
        }
    }

    /** 떠올린 말이 다 떨어지면 조용히 새로 떠올린다. */
    private fun restock() {
        val p = pet ?: return
        val t = device.now()
        if (!p.settings.auto) return
        val brain = thinker(p) ?: return
        if (stirJob?.isActive == true || t - p.lines.at < STIR_EVERY || contact?.ok == false) return
        stirJob = scope.launch {
            try {
                val w = consult(brain) { it.wake(p, 0f, t) }
                pet?.takeIf { !outside && it.name == p.name }?.let { update(it.copy(lines = w.lines)) }
            } catch (e: BrainException) {
                // 혼잣말은 기본 두뇌가 대신한다. 이유는 대화창에 보인다.
            }
        }
    }

    private fun free() = !thinking && !outside && panel != Panel.CHAT && !sketching && pet?.sleeping == false && pet?.trip == null && postcard == null && playing == null && foam == null && singing == null && !drawingOpen && anim.eating == null && film == null && desk == null && !anim.hugging

    /** 먼저 건 말도 대화로 남겨야 보호자의 대꾸를 알아듣는다. */
    private fun speakFirst(r: PetReply, ai: Boolean = false) {
        val p = pet ?: return
        val t = device.now()
        var n = r.says.fold(p) { s, line -> s.say(true, line, t, ai) }
        Bond.overdue(n, Bond.date(t))?.let { n = Bond.asked(n, it) }
        update(n.copy(thought = r.thought ?: n.thought))
        speak(r)
    }

    private var foldJob: Job? = null

    /** 오래된 대화를 "우리 이야기"로 접는다. 실패해도 원문이 남아 있어 다음에 다시 접는다. */
    private fun fold() {
        val p = pet ?: return
        val lines = Bond.toFold(p)
        val brain = thinker(p) ?: return
        if (lines.isEmpty() || foldJob?.isActive == true || outside) return
        foldJob = scope.launch {
            val story = try { brain.fold(p, lines, device.now()) } catch (e: BrainException) { return@launch }
            // 접는 사이에 이야기를 지웠거나 다른 펫으로 바뀌었으면 버린다.
            pet?.takeIf { !outside && it.name == p.name && it.story == p.story && it.storyAt == p.storyAt }?.let { update(Bond.folded(it, story, lines)) }
        }
    }

    private fun startTicking() {
        ticker?.cancel()
        ticker = scope.launch { while (isActive) { delay(20_000); catchUp() } }
    }

    /** 밖에서 지낸 상태를 이어받는다. 밖에서 자랐으면 여기서 축하한다. */
    private fun settle(p: PetState) {
        update(p)
        if (grewTo != null) panel = null
    }

    /** 홈 화면으로 내보낸다. */
    fun goOut() {
        val p = pet ?: return
        if (outside) return
        PetEngine.canRoam(p)?.let { refuse(it); return }
        if (!device.canRoam) { sfx(Sfx.POP); panel = Panel.ROAM; return }
        val from = spot ?: return
        hushCroon()
        panel = null
        bubbleJob?.cancel()
        bubble = null
        anim.talking = false
        ticker?.cancel()
        device.save(p)
        device.roam(p, from) { outside = true }
    }

    /** 권한 화면으로 보낸다. 허락하고 돌아오면 바로 나간다. */
    fun askRoam() { wantOut = true; panel = null; device.askRoam() }

    fun arrive() {
        if (!awaiting) return
        awaiting = false
        device.callIn(spot) { p ->
            outside = false
            settle(p)
            anim.bump(2.6f)
            device.music(p.settings.music)
            startTicking()
            if (grewTo == null) speak(PetReply(listOf(tr("다녀왔습니다!"), tr("역시 집이 최고야!"), tr("나 밖에서 재밌었어!")).random(), Mood.EXCITED, Act.HOP))
        }
    }


    fun pause() {
        ticker?.cancel()
        if (singing != null) closeSong()
        if (film != null) closeFilm()
        // A song cannot wait halfway, so the drumming ends here.
        if (playing == Game.BEAT) { playing = null; endTune() }
        hushCroon()
        device.music(false)
        device.motion(false, depth::gravity, depth::fold)
        depth.rest()
        awaiting = false
        // 밖에 있는 동안에는 밖의 상태가 진짜다. 앱이 든 옛 상태로 덮어쓰지 않는다.
        if (!outside) pet?.let(device::save)
    }

    private fun catchUp() {
        if (outside) return
        val t = device.now()
        clock = t
        Moment(t).let { hour = it.hour; month = it.day.month }
        val p = pet ?: return
        var next = Films.recall(PetEngine.settleForm(PetEngine.tick(p, t)))
        PetEngine.arrive(next, t)?.let {
            next = it
            panel = null
            postcard = it.postcards.last()
            sfx(Sfx.GROW)
        }
        val today = day(t)
        if (next.today != today) {
            // 일기를 못 쓰고 날이 바뀌면 기본 두뇌가 어제 일기를 채운다.
            val old = next
            if (old.events.isNotEmpty() && old.diary.none { it.day == old.today }) {
                scope.launch { addPage(old.today, local.diary(old), old.mood) }
            }
            next = PetEngine.newDay(next, today).copy(events = emptyList())
        } else if (next.quests.isEmpty()) next = PetEngine.newDay(next, today)
        update(next)
    }

    private fun update(p: PetState) {
        val before = pet
        pet = p
        anim.mood = p.mood
        anim.sleeping = p.sleeping
        anim.dirt = ((45f - p.clean) / 40f).coerceIn(0f, 1f)
        if (before != null && before.stage != p.stage) {
            grewTo = p.stage
            sfx(Sfx.GROW)
            anim.celebrate()
        }
        playroom.settle(p.buddies)
        if (before != p) device.save(p)
    }

    private fun sfx(s: Sfx) { pet?.let { device.play(s, it) } }

    private fun speak(r: PetReply, voice: Boolean = true) {
        bubble = r.say
        anim.feel(r.mood, 5f)
        anim.act(r.act)
        if (voice) sfx(Sfx.CHIRP)
        bubbleJob?.cancel()
        bubbleJob = scope.launch {
            for ((i, line) in r.says.withIndex()) {
                if (i > 0) { delay(260); if (voice) sfx(Sfx.CHIRP) }
                hold(line, r.mood, last = i == r.more.size)
            }
            bubble = null
        }
    }

    /** 말풍선 하나를 읽을 만큼 띄워 둔다. */
    private suspend fun hold(line: String, mood: Mood, last: Boolean) {
        bubble = line
        anim.talking = mood != Mood.SLEEPY && mood != Mood.SAD && mood != Mood.SULKY
        delay((400L + line.length * 45L).coerceAtMost(3_000L))
        anim.talking = false
        delay(if (last) 2_600L + line.length * 70L else 500L + line.length * 45L)
    }

    private fun tell(text: String) {
        notice = text
        noticeJob?.cancel()
        noticeJob = scope.launch { delay(3_200); notice = null }
    }

    private fun refuse(why: Refusal) {
        val line = when (why) {
            Refusal.FULL -> tr("배가 빵빵해. 더는 못 먹어…")
            Refusal.ASLEEP -> tr("음냐… 자는 중이야…")
            Refusal.TIRED -> tr("힘이 하나도 없어. 먼저 재워 줘…")
            Refusal.CLEAN -> tr("벌써 뽀득뽀득한걸?")
            Refusal.RESTED -> tr("눈이 말똥말똥해! 안 졸려!")
            Refusal.AWAY -> { tell(tr("지금은 여행 중이에요.")); return }
            Refusal.YOUNG -> tr("아직 멀리 가기엔 다리가 짧아!")
            Refusal.POOR -> { sfx(Sfx.NOPE); tell(tr("코인이 모자라요. 놀이로 모아 볼까요?")); return }
        }
        sfx(Sfx.NOPE)
        speak(PetReply(line, if (why == Refusal.ASLEEP) Mood.SLEEPY else Mood.SULKY), voice = false)
        if (why != Refusal.ASLEEP) anim.refuse()
    }

    fun hatch(name: String, species: Species) {
        val t = device.now()
        val old = pet
        if (old == null) {
            update(PetEngine.hatch(name, species, t, day(t)))
            device.music(true)
        } else {
            hatching = false
            replace(PetEngine.adopt(old, name, species, t) ?: return)
        }
        anim.celebrate()
        speak(PetReply(tr("뿌…? 안녕!"), Mood.EXCITED, Act.HOP))
    }

    fun open(p: Panel?) {
        if (p != panel) sfx(Sfx.POP)
        if (p == Panel.CHAT || p == Panel.FOOD || p == Panel.PLAY) {
            if (pet?.trip != null) return refuse(Refusal.AWAY)
            if (pet?.sleeping == true) return refuse(Refusal.ASLEEP)
        }
        panel = p
        photo = null
        // 방금 펫이 먼저 말을 걸었으면 그 이야기부터 한다.
        val waiting = pet?.chat?.lastOrNull()?.let { it.fromPet && device.now() - it.at < 10 * 60_000L } == true
        if (p == Panel.CHAT && !waiting) pet?.let { PetEngine.ask(it, device.now()) }?.let {
            update(it)
            speak(PetReply(it.question!!, Mood.CURIOUS, Act.NOD))
        }
    }

    /** 뒤로 가기. 처리했으면 true. */
    fun back(): Boolean = when {
        welcome -> { closeWelcome(); true }
        // 살아나는 중에 나가면 그 친구가 사라진다. 이름을 지을 때까지 기다린다.
        sketching -> { if (!bringing) closeSketch(); true }
        singing != null -> { closeSong(); true }
        drawingOpen -> { closeEasel(); true }
        film != null -> { closeFilm(); true }
        desk != null -> { closeDesk(); true }
        dreaming != null -> { closeDream(); true }
        postcard != null -> { closePostcard(); true }
        hatching -> { hatching = false; true }
        grewTo != null -> { grewTo = null; true }
        playing != null -> { playing = null; endTune(); true }
        foam != null -> { foam = null; anim.bathing = false; true }
        panel != null -> { panel = null; photo = null; true }
        else -> false
    }

    fun feed(f: Food) {
        val p = pet ?: return
        if (anim.eating != null) return
        when (val r = PetEngine.feed(p, f)) {
            is PetEngine.Result.No -> refuse(r.why)
            is PetEngine.Result.Ok -> {
                panel = null
                bubble = null
                anim.eat(f)
                sfx(Sfx.MUNCH)
                scope.launch {
                    delay(2_500)
                    if (r.favorite && !p.favoriteFound) speak(PetReply(tr("이거야! 내가 세상에서 제일 좋아하는 맛!"), Mood.EXCITED, Act.HOP))
                    else speak(PetReply(ready { it.fed to it.copy(fed = it.fed.drop(1)) } ?: listOf(tr("냠! 맛있다!"), tr("한 입만 더…"), tr("볼이 행복해."), tr("꿀꺽. 고마워!")).random(), if (r.favorite) Mood.EXCITED else Mood.HAPPY))
                }
                update(r.state)
            }
        }
    }

    fun bath() {
        val p = pet ?: return
        when (val r = PetEngine.bathe(p)) {
            is PetEngine.Result.No -> refuse(r.why)
            is PetEngine.Result.Ok -> {
                panel = null
                foam = 0f
                anim.bathing = true
                sfx(Sfx.BUBBLE)
                speak(PetReply(tr("문질문질 해 줘!"), Mood.HAPPY), voice = false)
            }
        }
    }

    // ---- 스케치북 ----

    private var bringing = false
    private var naming: Job? = null

    fun openSketch() {
        if (Sketchbook.full(pet ?: return)) tell(tr("스케치북이 꽉 찼어요. 한 친구를 지우면 새로 그릴 수 있어요."))
        sfx(Sfx.POP)
        panel = null
        bringing = false
        sketching = true
    }

    fun closeSketch() { sketching = false; draft.clear(); bringing = false; naming?.cancel(); christening = null }

    /** 그림을 이름 짓는 데 AI에게 보여 주는지. 펫이 먼저 AI를 써도 된다고 했을 때만이다. */
    val showsDrawing get() = mind != null && pet?.settings?.auto == true

    /** 막 살아난 그림에 어울리는 이름을 떠올린다. 연결한 AI는 그림을 직접 본다. */
    fun christen(ink: List<Ink>, nature: Nature) {
        val p = pet ?: return
        bringing = true
        christening = null
        naming?.cancel()
        naming = scope.launch {
            val brain = thinker(p)?.takeIf { showsDrawing }
            val jpeg = brain?.let { device.jpeg(picture(512, 550) { drawRect(Color.White); drawInk(ink, 0.512f) }) }
            christening = try {
                if (brain == null || jpeg == null) local.christen(p, nature) else withTimeoutOrNull(12_000) { consult(brain) { it.christen(p, jpeg) } } ?: local.christen(p, nature)
            } catch (e: BrainException) {
                local.christen(p, nature)
            }
        }
    }

    /** 살아난 친구를 집에 데려온다. */
    fun adopt(name: String, ink: List<Ink>, nature: Nature) {
        val p = pet ?: return
        val what = christening?.what
        closeSketch()
        if (Sketchbook.full(p)) return
        val b = Buddy(name, ink, nature, device.now(), what = what)
        update(PetEngine.run { Sketchbook.add(p, b).log(tr("보호자의 그림에서 {0} 태어났다", Korean.i(name))) })
        scope.launch {
            delay(1_100)
            anim.bump(1.5f)
            if (pet?.sleeping != false || pet?.trip != null) return@launch
            speak(PetReply(listOf(tr("{0}? 우리 이제 친구야!", name), tr("종이에서 나왔어! 나도 종이에서 왔나?"), tr("{0}! 내 머리 위에 앉아 볼래?", name)).random(), Mood.EXCITED, Act.HOP))
        }
    }

    fun call(b: Buddy, out: Boolean) { pet?.let { p -> sfx(Sfx.POP); update(Sketchbook.call(p, b, out)) } }

    fun erase(b: Buddy) { pet?.let { p -> sfx(Sfx.POP); update(p.copy(buddies = p.buddies.filter { it.bornAt != b.bornAt })) } }

    fun touchBuddy() = sfx(Sfx.POP)

    // ---- 접히고 기울어지는 방 ----

    private var squeezedAt = 0L

    /** 접거나 오므려서 펫이 끼였다가 풀려난다. */
    fun squeezed(on: Boolean) {
        val p = pet ?: return
        if (p.sleeping || p.trip != null || outside || foam != null || sketching || dreaming != null || singing != null || drawingOpen || film != null || desk != null) return
        if (on) {
            squeezedAt = device.now()
            sfx(Sfx.SQUISH)
            if (!thinking) speak(PetReply(listOf(tr("낑겨어어…!"), tr("으브브브! 볼이 접혔어!"), tr("좁아! 근데 좀 아늑해!")).random(), Mood.EXCITED), voice = false)
        } else {
            anim.bump(-4f)
            anim.burst(Spark.STAR, 6, 0f, -80f)
            sfx(Sfx.POP)
            playroom.cheer()
            if (!thinking) speak(PetReply(if (device.now() - squeezedAt > 4_000) tr("휴우, 책갈피가 되는 줄 알았어.") else listOf(tr("푸하! 살았다!"), tr("한 번 더 해 줘!")).random(), Mood.HAPPY), voice = false)
        }
    }

    // ---- 노래 ----

    var singing by mutableStateOf<Singing?>(null); private set
    /** 마이크를 쓸 수 없어서 안내할 말. */
    var micTrouble by mutableStateOf<String?>(null); private set
    /** 지금 듣고 있는 귀. 화면이 음높이를 그릴 때 읽는다. */
    var ear: Ear? = null; private set
    private var songJob: Job? = null
    private var pokes = 0

    fun openSong() {
        val p = pet ?: return
        PetEngine.canSing(p)?.let { refuse(it); return }
        hushCroon()
        sfx(Sfx.POP)
        panel = null
        micTrouble = null
        bubbleJob?.cancel(); bubble = null; anim.talking = false
        singing = Singing.READY
        device.music(false)
    }

    fun closeSong() {
        stopShow()
        singing = null
        ear = null
        pet?.let { device.music(it.settings.music) }
    }

    private fun stopShow() {
        songJob?.cancel()
        device.hush()
        device.endSong()
        anim.hearing = null
        anim.sing(null)
        anim.lights = false
    }

    /** 보호자의 콧노래를 듣는다. */
    fun listenSong() {
        stopShow()
        micTrouble = null
        ear = null
        singing = Singing.READY
        device.listen({ sound, rate -> hear(sound, rate) }) { how ->
            when {
                singing != Singing.READY -> device.hush()
                how == Ears.OPEN -> { singing = Singing.LISTEN; anim.hearing = -1f }
                else -> { micTrouble = if (how == Ears.DENIED) tr("마이크를 허락해 주면 들을 수 있어요. 폰 설정에서 몽글의 마이크를 켜 주세요.") else tr("지금은 마이크를 쓸 수 없어요. 잠시 뒤에 다시 해 주세요."); sfx(Sfx.NOPE) }
            }
        }
    }

    private fun hear(sound: FloatArray, rate: Int) {
        if (singing != Singing.LISTEN) return
        val e = ear ?: Ear(rate).also { ear = it }
        e.feed(sound)
        val now = e.heard.takeLast(5).mapNotNull { it.note }
        anim.hearing = if (now.size < 3) -1f else ((now.average().toFloat() - 45f) / 32f).coerceIn(0f, 1f)
        val all = e.heard.size * Ear.HOP
        // 부르고 나서 조용해지면 다 부른 것이다.
        if (e.voiced > 1.5f && e.quiet > 1.7f || all > 22f || e.voiced < 0.3f && all > 9f) heardAll()
    }

    /** 다 불렀다. 들은 소리를 악보로 옮기고 펫이 부를 노래를 만든다. */
    fun heardAll() {
        if (singing != Singing.LISTEN) return
        val p = pet ?: return
        val e = ear
        device.hush()
        anim.hearing = null
        val song = e?.let { Songs.write(it.heard, day(device.now())) }
        ear = null
        if (song == null) {
            singing = Singing.READY
            sfx(Sfx.NOPE)
            micTrouble = tr("잘 못 들었어요. 폰 가까이에서 \"나나나\" 하고 또렷하게 불러 주세요.")
            return
        }
        update(PetEngine.learned(p, song))
        sing()
    }

    /** 배운 노래를 친구들과 함께 부른다. */
    fun sing() {
        val p = pet ?: return
        val song = p.song ?: return
        stopShow()
        micTrouble = null
        singing = Singing.LEARN
        songJob = scope.launch {
            val show = withContext(Dispatchers.Default) { Synth.perform(song, p.voice(), p.buddies.filter { it.out }.map { it.nature }) }
            // 생각에 잠겼다가 부르기 시작한다.
            delay(500)
            anim.lights = true
            delay(700)
            if (!device.perform(show.wav, true)) { stopShow(); singing = Singing.READY; micTrouble = tr("지금은 노래를 틀 수 없어요."); return@launch }
            singing = Singing.SING
            anim.sing(show)
            follow()
            anim.sing(null)
            anim.celebrate()
            playroom.cheer()
            singing = Singing.DONE
            delay(1_600)
            anim.lights = false
        }
    }

    private suspend fun follow() {
        while (true) { val at = device.songAt; if (at < 0) break; anim.hearAt(at); delay(50) }
    }

    private var croonJob: Job? = null

    private fun croon(): Boolean {
        val p = pet ?: return false
        val song = p.song ?: return false
        if (!p.settings.sound || croonJob?.isActive == true) return croonJob?.isActive == true
        croonJob = scope.launch {
            val show = withContext(Dispatchers.Default) { Synth.croon(song, p.voice()) }
            if (!free() || !device.perform(show.wav, false)) return@launch
            anim.sing(show)
            try { follow() } finally { anim.sing(null) }
            if (free() && bubble == null) speak(PetReply(listOf(tr("이 노래, 네가 가르쳐 줬지!"), tr("자꾸 생각나는 노래야.")).random(), Mood.HAPPY))
        }
        return true
    }

    private fun hushCroon() { if (croonJob?.isActive == true) { croonJob?.cancel(); device.endSong(); anim.sing(null) } }

    // ---- 펫이 그린 그림 ----

    var drawingOpen by mutableStateOf(false); private set
    /** 이젤에 놓인 그림. 아직 한 장도 없으면 null. */
    var easel by mutableStateOf<Drawing?>(null); private set
    /** 지금 그리는 중인지. 벽에 걸린 그림을 볼 때는 false. */
    var painting by mutableStateOf(false); private set
    /** 사진을 들여다보며 무엇부터 그릴지 생각하는 중. */
    var sketchingPhoto by mutableStateOf(false); private set
    private var paintJob: Job? = null

    /** 벽의 액자를 눌렀다. */
    fun openEasel() {
        val p = pet ?: return
        PetEngine.canSing(p)?.let { refuse(it); return }
        hushCroon()
        sfx(Sfx.POP)
        panel = null
        bubbleJob?.cancel(); bubble = null; anim.talking = false
        easel = p.drawings.lastOrNull()
        painting = false
        drawingOpen = true
    }

    fun closeEasel() {
        paintJob?.cancel()
        // 그리다 말고 나가도 그림은 마저 그려서 걸어 둔다.
        if (painting) painted()
        drawingOpen = false; sketchingPhoto = false; easel = null
    }

    fun paint(camera: Boolean) {
        if (sketchingPhoto || painting) return
        device.photo(camera) { shown ->
            if (shown == null || !drawingOpen) return@photo
            easel = null
            sketchingPhoto = true
            paintJob = scope.launch {
                val d = withContext(Dispatchers.Default) {
                    val im = shown.image
                    val px = IntArray(im.width * im.height)
                    im.readPixels(px)
                    Painter.paint(px, im.width, im.height, day(device.now()))
                }
                delay(900)
                painting = true
                easel = d
                sketchingPhoto = false
            }
        }
    }

    /** 마지막 획까지 그었다. */
    fun painted() {
        val p = pet ?: return
        val d = easel ?: return
        if (!painting) return
        painting = false
        update(PetEngine.drew(p, d))
        sfx(Sfx.GROW)
    }

    fun nextDrawing() {
        val all = pet?.drawings.orEmpty()
        if (all.isEmpty()) return
        val i = all.indexOf(easel)
        painting = false
        easel = all[if (i <= 0) all.lastIndex else i - 1]
        sfx(Sfx.POP)
    }

    fun takeDown() {
        val p = pet ?: return
        val d = easel ?: return
        val left = p.drawings - d
        update(p.copy(drawings = left))
        easel = left.lastOrNull()
        sfx(Sfx.POP)
        tell(tr("그림을 떼었어요."))
    }

    fun shareDrawing(image: ImageBitmap) { pet?.let { device.shareDrawing(it, image) } }

    // ---- The film of the two of us ----

    /** The film being shown. */
    var film by mutableStateOf<List<Shot>?>(null); private set
    /** Its music. Null while it is being made, and in a silent film. */
    var score by mutableStateOf<Synth.Show?>(null); private set
    /** The reel is turning. */
    var rolling by mutableStateOf(false); private set
    private var filmJob: Job? = null
    /** Where the music is, in milliseconds. Negative when there is none. */
    val filmAt get() = if (film != null && score != null) device.songAt else -1

    /** The pet has a film to offer today. */
    val ticket get() = pet?.let { !it.sleeping && it.trip == null && Films.due(it, clock) } == true

    fun openFilm() {
        val p = pet ?: return
        PetEngine.canSing(p)?.let { refuse(it); return }
        hushCroon()
        sfx(Sfx.POP)
        panel = null
        bubbleJob?.cancel(); bubble = null; anim.talking = false
        device.music(false)
        film = Films.of(p, device.now()) { !LocalBrain.inCrisis(it) }
        roll()
    }

    /** From the first picture. */
    fun roll() {
        val p = pet ?: return
        val shots = film ?: return
        filmJob?.cancel()
        device.endSong()
        rolling = false; score = null
        filmJob = scope.launch {
            if (!p.settings.sound) { delay(1_200); rolling = true; return@launch }
            val made = launch { delay(1_200) }
            val show = withContext(Dispatchers.Default) { Synth.film(p.song, p.voice(), Films.long(shots)) }
            made.join()
            if (device.perform(show.wav, true)) score = show
            rolling = true
        }
    }

    /** Watched to the last picture. */
    fun filmOver() {
        val p = pet ?: return
        update(Films.watched(p, device.now()))
    }

    fun closeFilm() {
        val p = pet
        filmJob?.cancel()
        device.endSong()
        film = null; score = null; rolling = false
        if (p == null) return
        device.music(p.settings.music)
        // Once opened, the ticket is used even if the owner left early.
        val seen = p.filmDay == p.ageDays(device.now())
        update(Films.watched(p, device.now()))
        if (seen && free()) speak(PetReply(listOf(tr("또 보고 싶으면 일기장을 열어 봐. 영화는 거기 넣어 둘게."), tr("다음 영화에는 오늘도 나오겠다!")).random(), Mood.HAPPY, Act.WIGGLE))
    }

    // ---- Held in the hand ----

    /** The owner is holding the pet. Everything else on the screen steps back. */
    var hugging by mutableStateOf(false); private set
    private var hugStep = 0

    /** Called at each heartbeat with how long the pet has been held, and with null when it is let go. */
    fun hugged(seconds: Float?) {
        val p = pet ?: return
        if (seconds == null) {
            if (!hugging) return
            hugging = false
            if (hugStep == DOZED) { hugStep = 0; tell(tr("{0} 손안에서 잠들었어요.", Korean.i(p.name))); return }
            val long = hugStep >= 2
            hugStep = 0
            if (!p.sleeping && long && !thinking) speak(PetReply(listOf(tr("조금만 더 안아 주지…"), tr("충전 끝! 이제 뭐든 할 수 있어."), tr("아직도 따뜻해.")).random(), Mood.SHY))
            return
        }
        if (!hugging) { hugging = true; hugStep = 0; panel = if (panel == Panel.CHAT) panel else null; hushCroon() }
        sfx(Sfx.HEART)
        val quiet = thinking || stirring
        if (p.sleeping) { if (hugStep == 0) { hugStep = 1; update(PetEngine.hugged(p, p.today)) }; return }
        when {
            hugStep == 0 && seconds > 1.6f -> { hugStep = 1; update(PetEngine.hugged(p, p.today)); if (!quiet) speak(PetReply(tr("…따뜻해."), Mood.SHY), voice = false) }
            hugStep == 1 && seconds > 8f -> { hugStep = 2; if (!quiet) speak(PetReply(tr("들려? 내 심장이 콩닥콩닥해."), Mood.SHY), voice = false) }
            hugStep == 2 && seconds > 15.5f -> { hugStep = 3; if (!quiet) speak(PetReply(tr("네 손… 졸려…"), Mood.SLEEPY), voice = false) }
            hugStep == 3 && seconds > HUG_SLEEP -> {
                hugStep = DOZED
                panel = null
                bubbleJob?.cancel(); bubble = null; anim.talking = false
                update(PetEngine.dozed(p))
                sfx(Sfx.SLEEP)
                writeDiary()
                dream()
            }
        }
    }

    // ---- Letters to the future ----

    var desk by mutableStateOf<Desk?>(null); private set
    /** The letter being written. Survives the screen being rebuilt. */
    var draftLetter by mutableStateOf("")
    /** The letter just handed over, or the one being read. */
    var letter by mutableStateOf<Letter?>(null); private set

    /** A letter whose day has come. */
    val arrived get() = pet?.let { p -> if (p.sleeping || p.trip != null) null else Letters.due(p, p.today).firstOrNull() }

    fun writeLetter() {
        val p = pet ?: return
        PetEngine.canSing(p)?.let { refuse(it); return }
        if (Letters.full(p)) { tell(tr("배가 편지로 꽉 찼어요. 읽은 편지를 지우면 더 맡길 수 있어요.")); return }
        hushCroon()
        sfx(Sfx.POP)
        panel = null
        bubbleJob?.cancel(); bubble = null; anim.talking = false
        letter = null
        desk = Desk.WRITE
    }

    fun sealLetter(wait: Wait) {
        val p = pet ?: return
        if (desk != Desk.WRITE || draftLetter.isBlank()) return
        val n = Letters.keep(p, draftLetter, wait, device.now())
        if (n === p) return
        update(n)
        letter = n.letters.last()
        draftLetter = ""
        desk = Desk.SEAL
    }

    fun openLetter(l: Letter) {
        val p = pet ?: return
        hushCroon()
        sfx(Sfx.DREAM)
        panel = null
        bubbleJob?.cancel(); bubble = null; anim.talking = false
        letter = l
        desk = Desk.OPEN
        if (!l.read) update(Letters.open(p, l))
    }

    /** Takes a letter away for good, read or not. */
    fun dropLetter(l: Letter) {
        val p = pet ?: return
        sfx(Sfx.POP)
        update(Letters.drop(p, l))
        if (letter?.at == l.at) { desk = null; letter = null }
        tell(tr("편지를 지웠어요."))
    }

    fun closeDesk() {
        val was = desk; val l = letter
        desk = null; letter = null
        if (l == null || !free()) return
        if (was == Desk.SEAL) {
            // Words that heavy should not simply be put away for a year.
            if (LocalBrain.inCrisis(l.text)) scope.launch { pet?.let { p -> speakFirst(local.reply(p, l.text, device.now())) } }
            else speak(PetReply(tr("걱정 마. 그날까지 꼭 갖고 있을게."), Mood.HAPPY, Act.NOD))
        } else if (was == Desk.OPEN) speak(PetReply(listOf(tr("그때의 너도, 지금의 너도 좋아."), tr("나 잘 갖고 있었지?")).random(), Mood.HAPPY, Act.WIGGLE))
    }

    // ---- 늘어나는 볼 ----

    private var notch = 0

    /** 볼을 잡아당기는 동안 [reach]만큼 늘어났다. 놓으면 null. */
    fun pulled(reach: Float?, most: Float) {
        val p = pet ?: return
        val quiet = thinking || stirring || panel != null || singing != null || drawingOpen || hugging
        if (reach != null) {
            val n = (reach * 4f).toInt()
            if (n > notch) {
                sfx(Sfx.STRETCH)
                if (notch == 0 && !quiet) speak(PetReply(listOf(tr("으에에에…"), tr("느러난다아아…"), tr("내 보오올…!")).random(), Mood.EXCITED), voice = false)
            }
            notch = maxOf(notch, n)
            return
        }
        notch = 0
        if (most < 0.22f) return
        sfx(Sfx.BOING)
        anim.bump(1.5f + most * 2.5f)
        anim.burst(Spark.STAR, 3 + (most * 5).toInt(), anim.x, -70f)
        if (most > 0.6f) playroom.cheer()
        stroke()
        if (!quiet && !p.sleeping) speak(PetReply(if (most > 0.7f) listOf(tr("뽀잉! 나 지금 하늘까지 늘어났어?"), tr("헤헤, 나 사실 떡인가 봐.")).random() else listOf(tr("뽀잉!"), tr("말랑말랑하지?"), tr("반대쪽도 해 줘!")).random(), Mood.HAPPY), voice = false)
    }

    // ---- 꿈 ----

    /** 잠들면 그날의 꿈을 짓는다. 먼저 말 거는 데 AI를 써도 된다고 했으면 그 펫다운 말로 다시 쓴다. */
    private fun dream() {
        val p = pet ?: return
        if (Dreams.tonight(p) != null) return
        val draft = Dreams.of(p)
        update(Dreams.keep(p, draft))
        val brain = thinker(p)?.takeIf { p.settings.auto } ?: return
        scope.launch {
            val told = try { consult(brain) { it.dream(p, draft, device.now()) } } catch (e: BrainException) { return@launch }
            // 벌써 꿈속에 들어갔으면 이야기를 도중에 바꾸지 않는다.
            pet?.takeIf { it.name == p.name && it.sleeping && dreaming == null && Dreams.tonight(it) == draft }?.let { update(Dreams.keep(it, told)) }
        }
    }

    fun openDream() {
        val p = pet ?: return
        if (!p.sleeping) return
        val d = Dreams.tonight(p) ?: Dreams.of(p).also { update(Dreams.keep(p, it)) }
        sfx(Sfx.DREAM)
        bubble = null
        panel = null
        dreaming = d
    }

    /** 조각을 모두 모았다. */
    fun dreamt() {
        val p = pet ?: return
        val d = dreaming ?: return
        val n = Dreams.finish(p, d)
        if (n === p) return
        update(n)
        sfx(Sfx.COIN)
        tell(tr("꿈 조각이 코인 {0}개로 바뀌었어요.", Dreams.GIFT))
    }

    fun closeDream() { dreaming = null }

    // ---- 사진 ----

    /** 사진을 찍거나 골라 펫에게 보여 준다. [text]는 함께 건네는 말. */
    fun show(camera: Boolean, text: String = "") {
        if (thinking) return
        device.photo(camera) { p ->
            when {
                p == null -> Unit
                thinking || pet?.sleeping != false || pet?.trip != null || outside -> Unit
                else -> { panel = Panel.CHAT; sfx(Sfx.POP); send(text.ifBlank { tr("이것 봐!") }, p) }
            }
        }
    }

    fun hidePhoto() { photo = null }

    private var lastBubble = 0L

    fun scrub(distance: Float) {
        val f = foam ?: return
        val next = f + distance / 2_600f
        val t = device.now()
        if (t - lastBubble > 220) { lastBubble = t; sfx(Sfx.BUBBLE) }
        if (next < 1f) { foam = next; return }
        foam = null
        anim.bathing = false
        anim.petting = false
        val p = pet ?: return
        (PetEngine.bathe(p) as? PetEngine.Result.Ok)?.let { update(it.state) }
        anim.celebrate()
        speak(PetReply(tr("뽀송뽀송! 냄새 맡아 봐!"), Mood.EXCITED))
    }

    fun toggleSleep() {
        hushCroon()
        val p = pet ?: return
        panel = null
        if (p.sleeping) {
            val groggy = p.energy < 60f
            update(PetEngine.wake(p))
            val together = Dreams.tonight(p)?.whole == true
            speak(if (groggy) PetReply(tr("으응… 더 자고 싶은데…"), Mood.SULKY) else if (together) PetReply(tr("나 네가 나오는 꿈 꿨어! 진짜야!"), Mood.EXCITED, Act.HOP) else PetReply(tr("잘 잤다! 좋은 꿈 꿨어!"), Mood.HAPPY, Act.HOP))
            return
        }
        when (val r = PetEngine.sleep(p)) {
            is PetEngine.Result.No -> refuse(r.why)
            is PetEngine.Result.Ok -> {
                update(r.state)
                sfx(Sfx.SLEEP)
                speak(PetReply(tr("잘 자… 내 꿈 꿔…"), Mood.SLEEPY), voice = false)
                writeDiary()
                dream()
            }
        }
    }

    private fun writeDiary() {
        val p = pet ?: return
        if (p.events.isEmpty()) return
        scope.launch {
            val text = try { thinker(p)?.let { b -> consult(b) { it.diary(p) } } ?: local.diary(p) } catch (e: BrainException) { local.diary(p) }
            addPage(p.today, text, if (p.joy > 60f) Mood.HAPPY else p.copy(sleeping = false).mood)
        }
    }

    private fun addPage(day: String, text: String, mood: Mood) {
        val p = pet ?: return
        update(p.copy(diary = (p.diary.filter { it.day != day } + DiaryPage(day, text, mood)).sortedBy { it.day }.takeLast(60)))
    }

    /** 다른 펫으로 바뀔 때는 자랐다는 축하 화면이 뜨지 않게 한다. */
    private fun replace(p: PetState) {
        panel = null
        bubble = null
        pet = p
        update(p.copy(lastTick = device.now()))
    }

    fun startHatching() { panel = null; hatching = true }

    fun swap(index: Int) {
        val p = pet ?: return
        replace(PetEngine.swap(p, index, device.now()) ?: return refuse(Refusal.AWAY))
        anim.celebrate()
        speak(PetReply(tr("다녀왔습니다! 집 냄새다!"), Mood.EXCITED, Act.WAVE))
    }

    fun greetVisitor() {
        val p = pet ?: return
        val v = p.visitor ?: return
        val first = p.visitDay != p.today
        update(PetEngine.greetVisitor(p))
        sfx(if (first) Sfx.COIN else Sfx.POP)
        anim.burst(Spark.HEART, 5, -110f, -60f)
        tell(if (first) tr("{0} 놀러 왔어요. 선물로 코인 6개를 줬어요!", Korean.i(v.name)) else tr("{0} 신나게 놀고 있어요.", Korean.i(v.name)))
    }

    fun claim(q: Quest) {
        val p = pet ?: return
        val c = PetEngine.claim(p, q) ?: return
        update(c.state)
        val gift = c.gift
        sfx(if (gift != null || c.bonus > 0) Sfx.GROW else Sfx.COIN)
        when {
            gift != null -> { panel = null; anim.celebrate(); tell(tr("도장 7개! {0} 선물받았어요. 옷장에서 입혀 보세요.", Korean.eul(gift.label))) }
            c.bonus > 0 -> tell(tr("도장 7개! 코인 {0}개를 받았어요.", c.bonus))
            c.stamped -> tell(tr("오늘 할 일을 다 했어요. 도장을 하나 찍었어요!"))
        }
    }

    fun depart(place: Place, lunch: Food) {
        val p = pet ?: return
        when (val r = PetEngine.depart(p, place, lunch, device.now())) {
            is PetEngine.Result.No -> refuse(r.why)
            is PetEngine.Result.Ok -> {
                panel = null
                bubble = null
                sfx(Sfx.GROW)
                update(r.state)
                if (r.state.settings.notify) device.tripAlarm(r.state.trip!!.backAt)
                tell(tr("다녀오겠습니다! 엽서 쓸게!"))
            }
        }
    }

    fun recall() {
        val p = pet ?: return
        update(PetEngine.recall(p))
        device.tripAlarm(null)
        speak(PetReply(tr("벌써 불렀어? 그래도 보고 싶었어!"), Mood.HAPPY, Act.WAVE))
    }

    fun view(card: Postcard) { sfx(Sfx.POP); postcard = card }

    fun closePostcard() {
        val justBack = panel == null
        postcard = null
        if (justBack) speak(PetReply(tr("다녀왔어! 네 생각 많이 했어!"), Mood.EXCITED, Act.WAVE))
    }

    fun share(card: Postcard? = null) { pet?.let { device.share(it, card) } }

    fun pinWidget() = device.pinWidget()

    /** 신고한 말은 바로 지난 대화에서 숨긴다. */
    fun report(line: ChatLine, reason: String) {
        val p = pet ?: return
        update(p.copy(chat = p.chat - line))
        if (bubble == line.text) bubble = null
        report(line.text, reason, tr("이 말은 지난 대화에서 지웠어요."))
    }

    fun report(page: DiaryPage, reason: String) {
        val p = pet ?: return
        update(p.copy(diary = p.diary - page))
        report(page.text, reason, tr("이 일기는 지웠어요."))
    }

    private fun report(text: String, reason: String, done: String) = scope.launch {
        tell(if (device.report(text, reason)) tr("신고했어요. {0}", done) else tr("{0} 신고 내용은 이 기기에 저장했어요.", done))
    }

    fun startPlay(game: Game) {
        val p = pet ?: return
        PetEngine.canPlay(p)?.let { refuse(it); return }
        panel = null
        bubble = null
        hushCroon()
        sfx(Sfx.POP)
        turn++
        playing = game
        if (game == Game.BEAT) tuneUp(p)
    }

    // ---- The song to drum along ----

    /** Null while it is being made. */
    var tune by mutableStateOf<Synth.Show?>(null); private set
    /** The song has started, or the phone is silent and the notes fall without it. */
    var tuneReady by mutableStateOf(false); private set
    private var tuneJob: Job? = null
    val tuneAt get() = if (tune != null) device.songAt else -1

    private fun tuneUp(p: PetState) {
        tuneJob?.cancel()
        device.endSong()
        device.music(false)
        tune = null; tuneReady = false
        tuneJob = scope.launch { tune = withContext(Dispatchers.Default) { Synth.perform(p.song ?: Synth.LULLABY, p.voice(), p.buddies.filter { it.out }.map { it.nature }) } }
    }

    fun playTune() {
        val show = tune ?: return
        if (tuneReady) return
        if (pet?.settings?.sound == true) device.perform(show.wav, true)
        tuneReady = true
    }

    private fun endTune() {
        if (tuneJob == null) return
        tuneJob?.cancel(); tuneJob = null
        device.endSong()
        tune = null; tuneReady = false
        pet?.let { device.music(it.settings.music) }
    }

    fun gameSound(s: Sfx) = sfx(s)

    /** 놀이를 끝까지 했을 때만 불린다. */
    fun endPlay(game: Game, score: Int, again: Boolean = false) {
        playing = null
        endTune()
        val p = pet ?: return
        val wished = PetEngine.wishGift(p, game) > 0
        val best = PetEngine.best(p, game)
        val record = score > best && best > 0
        update(PetEngine.played(p, game, score))
        // 자랐으면 축하가 먼저다.
        if (again && grewTo == null) {
            sfx(Sfx.COIN)
            startPlay(game)
            return
        }
        sfx(Sfx.COIN)
        anim.celebrate()
        speak(PetReply(if (record) tr("신기록! 우리 최고다!") else if (wished) tr("이거 진짜 하고 싶었어! 고마워!") else ready { it.played to it.copy(played = it.played.drop(1)) } ?: listOf(tr("재밌었어! 한 판 더?"), tr("헥헥… 배고파졌다!"), tr("다음엔 더 잘할 거야!")).random(), Mood.EXCITED))
    }

    fun stroke() {
        val p = pet ?: return
        val n = PetEngine.stroke(p, device.now())
        if (n !== p) update(n)
    }

    fun poke() {
        val p = pet ?: return
        anim.poke()
        sfx(Sfx.POP)
        if (!p.sleeping && !thinking && bubble == null && panel == null && foam == null && singing == null && !stirring) {
            // 배운 노래가 문득 떠오르면 콧노래를 흥얼거린다.
            if (p.song != null && p.mood != Mood.SAD && p.mood != Mood.SULKY && p.mood != Mood.SLEEPY && ++pokes % 4 == 0 && croon()) return
            // 배고프거나 지쳤을 때는 준비한 말보다 몸이 먼저다.
            val urgent = p.mood == Mood.SAD || p.mood == Mood.SLEEPY || p.mood == Mood.SULKY
            val r = if (urgent) local.greet(p, 0f) else ready { it.inside to it.copy(inside = it.inside.drop(1)) }?.let { PetReply(it, Mood.CURIOUS, listOf(Act.WIGGLE, Act.NOD, Act.HOP).random()) } ?: longing(p) ?: local.smallTalk(p)
            pet?.let { update(it.copy(aside = r.say)) }
            speak(r)
            if (pet?.lines?.inside?.isEmpty() == true) restock()
        }
    }

    /** Now and then the pet says which game it longs for today. */
    private fun longing(p: PetState): PetReply? {
        val g = PetEngine.wish(p)
        if (PetEngine.wishGift(p, g) == 0 || PetEngine.canPlay(p) != null || kotlin.random.Random.nextInt(3) != 0) return null
        return PetReply(tr("오늘은 {0} 하고 싶어!", g.label), Mood.EXCITED, Act.HOP)
    }

    /** 미리 떠올려 둔 말을 하나 꺼낸다. 하루가 지난 말은 쓰지 않는다. */
    private fun ready(take: (Lines) -> Pair<List<String>, Lines>): String? {
        val p = pet ?: return null
        if (mind == null || device.now() - p.lines.at > PetState.DAY) return null
        val (all, rest) = take(p.lines)
        return all.firstOrNull()?.also { update(p.copy(lines = rest)) }
    }

    fun poop() {
        val p = pet ?: return
        sfx(Sfx.POP)
        anim.burst(Spark.STAR, 4, 0f, -40f)
        update(PetEngine.cleanPoop(p))
    }

    private var showing: Job? = null
    private var turns = 0

    /** 답하지 못했던 마지막 말. 다시 물어볼 수 있다. */
    var missed by mutableStateOf<String?>(null); private set

    fun retry() {
        val said = missed ?: return
        val p = pet ?: return
        if (thinking) return
        // 정해진 말로 때운 답과 그 앞의 내 말을 걷어 내고 다시 묻는다.
        val at = p.chat.indexOfLast { !it.fromPet && it.text == said }
        if (at >= 0) update(p.copy(chat = p.chat.take(at)))
        send(said, photo)
    }

    fun send(text: String, shown: Photo? = null) {
        val said = text.trim().take(300)
        val before = pet ?: return
        if (said.isEmpty() || thinking) return
        update(before.say(false, said, device.now()))
        photo = shown
        thinking = true
        missed = null
        stirJob?.takeIf { stirring }?.cancel()
        showing?.cancel()
        val turn = ++turns
        bubbleJob?.cancel()
        bubble = null
        anim.feel(Mood.CURIOUS, 60f)
        scope.launch {
            // 답이 다 오기 전에 완성된 말풍선부터 하나씩 띄운다.
            val early = Channel<PetReply>(Channel.UNLIMITED)
            var seen = 0
            val show = launch {
                for (r in early) {
                    if (seen++ > 0) delay(260)
                    anim.feel(r.mood, 6f)
                    if (seen == 1) anim.act(r.act)
                    sfx(Sfx.CHIRP)
                    hold(r.say, r.mood, last = false)
                }
            }
            showing = show
            try {
                val brain = thinker(before)
                var ai = brain != null
                val reply = try {
                    when {
                        brain == null -> plain(before, said, shown)
                        shown != null -> consult(brain) { it.see(before, said, shown.jpeg, device.now()) { r -> early.trySend(r) } }
                        else -> consult(brain) { it.reply(before, said, device.now()) { r -> early.trySend(r) } }
                    }
                } catch (e: BrainException) {
                    ai = false
                    missed = said
                    plain(before, said, shown)
                }
                early.close()
                var p = pet ?: return@launch
                val t = device.now()
                p = PetEngine.chatted(p)
                if (shown != null) p = PetEngine.run { p.log(tr("보호자가 보여 준 사진을 봤다")) }
                for (line in reply.says) p = p.say(true, line, t, ai)
                val asked = before.question
                if (asked != null && shown == null && !said.endsWith("?") && !LocalBrain.inCrisis(said)) {
                    p = PetEngine.answered(p)
                    if (reply.remember == null && said != SKIP_QUESTION) p = PetEngine.remember(p, tr("물어본 것: {0} / 보호자의 답: {1}", asked.take(30), said.take(30)))
                }
                reply.forget?.let { p = PetEngine.forget(p, it) }
                reply.remember?.let { p = PetEngine.remember(p, it) }
                reply.ownerName?.let { p = p.copy(ownerName = it) }
                reply.plan?.let { p = Bond.promise(p, it) }
                p = p.copy(thought = reply.thought ?: if (ai) "" else p.thought, aside = "")
                update(p)
                thinking = false
                if (seen == 0 || !ai) { show.cancel(); speak(reply) } else {
                    show.join()
                    // 읽는 사이에 새 말을 걸었으면 그쪽에 자리를 내준다.
                    if (turn != turns) return@launch
                    // 먼저 띄운 말 뒤에 덧붙은 말이 있으면 마저 한다.
                    val rest = reply.says.drop(seen)
                    if (rest.isNotEmpty()) speak(reply.copy(say = rest.first(), more = rest.drop(1), act = Act.NONE))
                    else bubbleJob = scope.launch { delay(1_800L + reply.says.last().length * 40L); bubble = null }
                }
                if (reply.deed != Deed.NONE) act(reply, if (seen == 0 || !ai) 1_400L + reply.says.last().length * 60L else 200L)
                fold()
            } finally {
                early.close()
                thinking = false
            }
        }
    }

    /** 정해진 말로 하는 답. 사진은 빛깔만 보고 말한다. */
    private suspend fun plain(p: PetState, said: String, shown: Photo?) =
        if (shown == null || LocalBrain.inCrisis(said)) local.reply(p, said, device.now()) else local.see(p, tint(shown.image))

    private fun tint(image: ImageBitmap): Tint {
        val m = image.toPixelMap()
        var r = 0f; var g = 0f; var b = 0f
        for (i in 0 until 400) { val c = m[(m.width - 1) * (i % 20) / 19, (m.height - 1) * (i / 20) / 19]; r += c.red; g += c.green; b += c.blue }
        return Tint.of(r / 400, g / 400, b / 400)
    }

    /** 말한 대로 몸을 움직인다. 말을 읽을 시간을 준 뒤, 그사이 보호자가 다른 일을 시작했으면 하지 않는다. */
    private fun act(r: PetReply, wait: Long) = scope.launch {
        delay(wait)
        val p = pet ?: return@launch
        if (thinking || outside || panel != Panel.CHAT) return@launch
        when (r.deed) {
            Deed.NONE -> Unit
            Deed.SLEEP -> if (PetEngine.sleep(p) is PetEngine.Result.Ok) toggleSleep()
            Deed.GO_OUT -> goOut()
            Deed.PLAY -> open(Panel.PLAY)
            Deed.SNACK -> open(Panel.FOOD)
            Deed.DRESS -> open(Panel.CLOSET)
        }
    }

    /** 연결한 AI가 지금 정말 답하는지 직접 말을 걸어 확인한다. */
    fun check() {
        val p = pet ?: return
        val brain = thinker(p) ?: return
        if (checking) return
        checking = true
        scope.launch {
            try { consult(brain) { it.reply(p, tr("안녕? 내 말 들려?"), device.now()) } } catch (e: BrainException) { /* 이유는 contact에 남는다 */ } finally { checking = false }
        }
    }

    /** 나눈 대화와 접어 둔 이야기를 모두 지운다. 따로 적어 둔 기억은 하나씩 지운다. */
    fun forgetTalk() {
        val p = pet ?: return
        foldJob?.cancel()
        missed = null
        update(p.copy(chat = emptyList(), hello = Films.FORGOTTEN, story = "", storyAt = 0, thought = "", aside = "", question = null, lines = Lines()))
        tell(tr("지난 대화를 모두 잊었어요."))
    }

    fun forget(plan: Plan) { pet?.let { update(it.copy(plans = it.plans - plan)) } }

    fun wear(a: Accessory) {
        val p = pet ?: return
        if (a in p.owned) { sfx(Sfx.POP); anim.poke(); update(PetEngine.toggle(p, a)); return }
        val n = PetEngine.buy(p, a) ?: return refuse(Refusal.POOR)
        sfx(Sfx.COIN)
        update(n)
        anim.celebrate()
        speak(PetReply(tr("{0}! 나 어때? 잘 어울려?", a.label), Mood.EXCITED), voice = false)
    }

    fun decorate(r: RoomTheme) {
        val p = pet ?: return
        val bought = r !in p.rooms
        val n = PetEngine.pickRoom(p, r) ?: return refuse(Refusal.POOR)
        sfx(if (bought) Sfx.COIN else Sfx.POP)
        update(n)
    }

    fun change(s: Settings) {
        val p = pet ?: return
        if (s.notify != p.settings.notify) {
            device.setReminders(s.notify)
            device.tripAlarm(p.trip?.backAt?.takeIf { s.notify })
        }
        if (s.music != p.settings.music) device.music(s.music)
        if (s.mind != p.settings.mind || s.model != p.settings.model || s.gptModel != p.settings.gptModel) contact = null
        update(p.copy(settings = s))
        sfx(Sfx.POP)
    }

    fun setKey(key: String?) {
        val k = key?.trim()?.takeIf { it.isNotEmpty() }
        device.apiKey = k
        hasKey = k != null
        if (k != null) choose(Mind.CLAUDE)
        // ChatGPT를 함께 쓰면 그때 고른 답을 바꾸지 않는다.
        if (k != null && !hasGpt) pet?.let { update(it.copy(settings = it.settings.copy(auto = true))) }
        contact = null
        if (k != null) check()
        tell(if (k != null) tr("Claude가 답하는지 확인할게요.") else if (hasGpt) tr("키를 지웠어요. 이제 ChatGPT로 대화해요.") else tr("키를 지웠어요. 기본 대화로 돌아가요."))
    }

    private fun choose(mind: Mind) { pet?.let { update(it.copy(settings = it.settings.copy(mind = mind))) } }

    /** 브라우저에서 ChatGPT에 로그인한다. 로그인 중에 다시 부르면 취소한다. [auto]는 펫이 먼저 말을 걸 때도 플랜을 써도 된다는 동의. */
    fun linkGpt(auto: Boolean = false, fresh: Boolean = false) {
        if (linking) { linkJob?.cancel(); return }
        linking = true
        val screen = scope.coroutineContext.minusKey(Job)
        linkJob = scope.launch {
            try {
                device.signingIn(true)
                gpt.signIn(
                    fresh,
                    openBrowser = { url -> if (!withContext(screen) { device.openPage(url) }) throw BrainException(tr("로그인할 브라우저를 열 수 없어요.")) },
                    returned = { withContext(screen) { device.comeBack() } },
                )
                readLink()
                choose(Mind.CHATGPT)
                pet?.let { update(it.copy(settings = it.settings.copy(auto = auto))) }
                welcome = pet?.settings?.gptSeen == false
                tell(tr("로그인했어요. ChatGPT가 답하는지 확인할게요."))
                check()
            } catch (e: BrainException) {
                readLink()
                tell(e.userMessage)
            } finally {
                device.signingIn(false)
                linking = false
            }
        }
    }

    fun closeWelcome() {
        welcome = false
        pet?.let { update(it.copy(settings = it.settings.copy(gptSeen = true))) }
    }

    fun unlinkGpt() {
        scope.launch {
            val everywhere = gpt.signOut()
            readLink()
            gptModels = emptyList()
            contact = null
            pet?.let { update(it.copy(settings = it.settings.copy(gptModel = null))) }
            tell(if (everywhere) tr("ChatGPT 연결을 끊었어요.") else tr("앱에서는 지웠어요. ChatGPT 설정에서도 연결을 끊어 주세요."))
        }
    }

    fun loadGptModels() {
        if (!hasGpt || gptModels.isNotEmpty()) return
        scope.launch {
            try { gptModels = ChatGptBrain(gpt, null).models() } catch (e: BrainException) { readLink(); tell(e.userMessage) }
        }
    }

    val picked get() = device.picked
    fun pick(lang: Lang?) = device.pick(lang)

    fun openPage(url: String) { if (!device.openPage(url)) tell(tr("브라우저를 열 수 없어요.")) }

    fun forget(memory: String) {
        val p = pet ?: return
        val isName = memory == tr("보호자의 이름은 {0}", p.ownerName) || p.ownerName != null && !Words.korean && p.ownerName in memory
        update(p.copy(memories = p.memories - memory, ownerName = if (isName) null else p.ownerName))
    }

    fun closeGrowth() {
        val s = grewTo ?: return
        grewTo = null
        speak(PetReply(tr("나 {0} 됐어! 키 재 줘!", Korean.i(pet?.form?.label ?: s.label)), Mood.EXCITED, Act.HOP))
    }

    fun savePet() = device.savePet { ok -> tell(if (ok) tr("펫을 파일에 담았어요. 새 앱의 첫 화면에서 불러오세요.") else tr("파일에 담지 못했어요. 다른 곳을 골라 주세요.")) }

    /** 다른 앱이나 폰에서 담아 온 펫을 이어서 키운다. */
    fun openPet() = device.openPet { p ->
        if (pet != null) return@openPet
        if (p == null || p.name.isBlank()) { tell(tr("몽글에서 담은 펫 파일이 아니에요.")); return@openPet }
        val t = device.now()
        // 알림 권한과 AI 연결은 이 기기에서 새로 정한다.
        update(p.copy(lastTick = minOf(p.lastTick, t), settings = p.settings.copy(notify = false, auto = false, gptSeen = false, gptModel = null)))
        resume()
        tell(tr("{0} 이사 왔어요!", Korean.i(p.name)))
    }

    /** 지금 펫과 작별하고 알부터 다시 시작한다. */
    fun startOver() {
        panel = null
        bubbleJob?.cancel()
        bubble = null
        device.setReminders(false)
        device.tripAlarm(null)
        device.music(false)
        pet = null
        device.save(null)
    }

    private companion object {
        /** AI가 먼저 말을 떠올리는 간격. 앱을 자주 여닫아도 사용량을 아낀다. */
        const val STIR_EVERY = 20 * 60_000L
        /** The pet fell asleep during this hug. */
        const val DOZED = 9
    }
}
