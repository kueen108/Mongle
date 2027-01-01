package com.kokomasoft.mongle.ai

import com.kokomasoft.mongle.core.Act
import com.kokomasoft.mongle.core.Bond
import com.kokomasoft.mongle.core.Deed
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.Nature
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Plan
import com.kokomasoft.mongle.core.SKIP_QUESTION
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.core.Tint
import com.kokomasoft.mongle.core.Trait
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.nowMillis
import kotlin.concurrent.Volatile
import kotlin.random.Random

/**
 * 인터넷도 키도 없이 도는 기본 두뇌. 규칙 기반이라 깊은 대화는 못 하지만
 * 이름과 좋아하는 것을 기억하고, 지금 몸 상태와 성격에 맞게 대답한다.
 */
class LocalBrain(private val random: Random = Random.Default) : PetBrain {

    private fun quirk(s: PetState) = when (s.species) {
        Species.CAT -> tr("냥")
        Species.BUNNY -> tr("깡총")
        Species.BEAR -> tr("곰곰")
        Species.DINO -> tr("크앙")
    }

    private fun you(s: PetState) = s.ownerName?.let { Korean.call(it) } ?: tr("있잖아")

    private val lately = ArrayDeque<String>()

    /** 요즘 한 말은 피해서 고른다. */
    private fun pick(vararg lines: String): String {
        val fresh = lines.filter { it !in lately }.ifEmpty { lines.toList() }
        return fresh[random.nextInt(fresh.size)].also { lately.addLast(it); if (lately.size > 24) lately.removeFirst() }
    }

    override suspend fun reply(state: PetState, heard: String, now: Long, first: (PetReply) -> Unit): PetReply {
        val t = heard.trim()
        val q = quirk(state)
        val long = if (Words.lang.wide) 1 else 2

        // 보호자가 정말 힘들다고 말하면 놀이 말투를 내려놓는다.
        if (inCrisis(t)) {
            return PetReply(
                tr("그런 마음이 들 만큼 많이 힘들었구나. 말해 줘서 고마워. 나는 여기 있을게. ") +
                    tr("그런데 나 혼자서는 부족하니까, 지금 109에 전화해서 사람이랑 꼭 이야기해 줘. 24시간 받아 준대."),
                Mood.SAD,
            )
        }

        caught("name", NAME, t)?.let { raw ->
            val name = raw.trim()
            if (name.length in 1..8 * long && name.lowercase() !in NOT_NAMES) {
                return PetReply(tr("{0}! 외웠어. 이제 {1}, 하고 부를게 {2}!", name, Korean.call(name), q), Mood.HAPPY, Act.HOP, tr("보호자의 이름은 {0}", name), name)
            }
        }
        caught("like", LIKE, t)?.trim()?.let { thing ->
            if (thing.length in 1..14 * long && thing !in SELF) {
                return PetReply(
                    pick(tr("{0} 좋아하는구나! 꼭 기억해 둘게 {1}.", Korean.eul(thing), q), tr("오, {0}! 나도 좋아해 볼래 {1}!", thing, q)),
                    Mood.CURIOUS, Act.NOD, tr("보호자는 {0} 좋아한다", Korean.eul(thing)),
                )
            }
        }
        caught("dislike", DISLIKE, t)?.trim()?.let { thing ->
            if (thing.length in 1..14 * long && thing !in SELF) {
                return PetReply(tr("{0} 싫구나. 내가 멀리 쫓아 줄게 {1}!", Korean.eun(thing), q), Mood.CALM, Act.NOD, tr("보호자는 {0} 싫어한다", Korean.eul(thing)))
            }
        }

        val ahead = if (Words.korean) PLAN.find(t)?.let { m -> m.groupValues[2].trim() to when (m.groupValues[1]) { "내일" -> 1L; "모레" -> 2L; else -> 3L } }
        else caught("tomorrow", PLAN, t)?.let { it.trim() to 1L }
        ahead?.let { (what, left) ->
            if (what.length in 2..14 * long && what !in NOT_PLANS) {
                val plan = Plan(what, Bond.date(now).plusDays(left).toString())
                val hard = hears(what, "hard", "면접", "시험", "발표", "수술", "병원", "출근")
                return PetReply(
                    if (hard) pick(tr("{0}… 내가 더 떨린다 {1}.", what, q), tr("{0}! 주머니에 나 넣어 가.", what)) else pick(tr("{0}! 좋겠다 {1}.", what, q), tr("오, {0}? 갔다 와서 얘기해 줘야 해!", what)),
                    if (hard) Mood.CURIOUS else Mood.EXCITED, Act.NOD, plan = plan, thought = tr("{0} 어떻게 될지 궁금하다", Korean.i(what)),
                )
            }
        }
        if (if (Words.korean) ROAM.containsMatchIn(t) else hears(t, "roam")) return PetReply(pick(tr("나갈래! 따라와!"), tr("바깥이다! 준비 끝!")), Mood.EXCITED, Act.HOP, deed = Deed.GO_OUT)

        if (state.question != null && !asks(t)) {
            if (t == SKIP_QUESTION) return PetReply(tr("응! 그럼 무슨 얘기 할까 {0}?", q), Mood.CURIOUS, Act.NOD)
            return PetReply(pick(tr("그렇구나! 잘 기억해 둘게 {0}.", q), tr("오, 그건 몰랐어. 알려 줘서 고마워 {0}!", q), tr("헤헤, 너를 한 뼘 더 알게 됐다.")), Mood.HAPPY, Act.NOD)
        }

        return when {
            hears(t, "whoami", "내 이름", "나 누구", "내가 누구") -> state.ownerName
                ?.let { PetReply(tr("{0}! 내가 제일 좋아하는 이름이야 {1}.", it, q), Mood.HAPPY, Act.HOP) }
                ?: PetReply(tr("아직 몰라… \"내 이름은 ○○야\" 하고 알려 줄래?"), Mood.CURIOUS)
            hears(t, "memory", "기억") -> state.memories.lastOrNull()
                ?.let { PetReply(tr("그럼! {0}", memoryLine(state)), Mood.HAPPY, Act.NOD) }
                ?: PetReply(tr("아직 텅 비었어. 뭐 좋아하는지 알려 줘 {0}!", q), Mood.CURIOUS)
            hears(t, "love", "사랑", "좋아해", "귀여", "예쁘", "이쁘", "최고") ->
                PetReply(pick(tr("으헤헤… 볼이 뜨거워졌어 {0}.", q), tr("나도! 나도 엄청 좋아해!"), tr("한 번만 더 말해 줘. 못 들은 척할래 {0}.", q)), Mood.SHY, Act.WIGGLE)
            hears(t, "hate", "미워", "싫어", "바보", "못생") ->
                PetReply(pick(tr("흥. 삐졌어. 쓰다듬어 줄 때까지 안 볼 거야."), tr("너무해… 나 지금 볼 빵빵해졌거든?")), Mood.SULKY)
            hears(t, "tired", *TIRED) ->
                PetReply(pick(tr("이리 와. 내 배에 얼굴 파묻어도 돼."), tr("오늘 많이 애썼구나. 내가 옆에 딱 붙어 있을게."), tr("그럴 땐 나를 천천히 쓰다듬어 봐. 나도 좋고 너도 좋아 {0}.", q)), Mood.SAD, Act.NOD, thought = tr("{0}의 힘든 얼굴이 자꾸 생각난다", state.ownerName ?: tr("너")))
            hears(t, "hello", "안녕", "하이", "ㅎㅇ", "왔어", "다녀왔") ->
                PetReply(pick(tr("{0}, 왔다! 기다렸어 {1}!", you(state), q), tr("어서 와! 발소리만 듣고 알았어."), tr("안녕 안녕! 오늘은 뭐 하고 놀까 {0}?", q)), Mood.EXCITED, Act.WAVE)
            hears(t, "night", "잘자", "잘 자", "졸려", "굿나잇") ->
                PetReply(pick(tr("응… 꿈에서도 만나자 {0}.", q), tr("하암. 불 끄고 이불 덮을래.")), Mood.SLEEPY, deed = Deed.SLEEP)
            hears(t, "hungry", "배고", "밥", "먹", "간식") ->
                if (state.fullness < 45f) PetReply(tr("배에서 꼬르륵 소리 났어. 들렸지? {0}", q), Mood.SAD, Act.WIGGLE)
                else PetReply(pick(tr("지금은 배가 통통해. 만져 볼래?"), tr("사실 간식 배는 따로 있어 {0}.", q)), Mood.HAPPY, Act.WIGGLE)
            hears(t, "play", "놀자", "놀아", "심심", "게임") -> PetReply(pick(tr("놀자 놀자! 간식 받기 내가 이길 거야 {0}!", q), tr("숨바꼭질하자! 꼭꼭 숨을 거야 {0}!", q), tr("좋아! 몸 풀어 놨어!")), Mood.EXCITED, Act.HOP, deed = Deed.PLAY)
            hears(t, "did", "뭐 했", "뭐했") -> state.events.lastOrNull()
                ?.let { PetReply(done(it) + " " + pick(tr("너는 뭐 했어?"), tr("일기에 꼭 쓸 거야 {0}.", q), tr("그리고 네 생각도 조금.")), Mood.HAPPY, Act.WIGGLE) }
                ?: PetReply(pick(tr("너 기다리면서 발가락 셌어. 자꾸 숫자가 달라져."), tr("아직 아무것도 안 했어. 지금부터 할 거야 {0}!", q)), Mood.CALM, Act.WIGGLE)
            hears(t, "doing", "뭐해", "뭐 해", "뭐하") -> PetReply(pick(tr("창밖 구름 세고 있었어. 세 개까지 셌는데 너 와서 까먹었어."), tr("그냥 데굴데굴하고 있었어 {0}.", q), tr("너 생각?")), Mood.CALM, Act.WIGGLE)
            hears(t, "thanks", "고마", "땡큐") -> PetReply(tr("헤헤, 별거 아니야. 그래도 쓰다듬어 주면 받을게 {0}.", q), Mood.SHY, Act.WIGGLE)
            hears(t, "sorry", "미안") -> PetReply(tr("괜찮아. 나는 금방 까먹어. 이리 와 {0}!", q), Mood.HAPPY, Act.NOD)
            hears(t, "story", "얘기", "이야기", "재밌는") -> PetReply(pick(
                tr("어제 내 꼬리를 쫓았는데 꼬리가 이겼어."),
                tr("달팽이가 그러는데 집이 있으면 이사를 안 가도 된대 {0}.", q),
                tr("거울 속에 나랑 똑같은 애가 살아. 인사하면 동시에 인사해."),
                tr("구름은 하늘이 하품한 거래. 내가 지어냈어 {0}.", q),
            ), Mood.HAPPY, Act.WIGGLE)
            hears(t, "trip", "여행") -> state.postcards.lastOrNull()
                ?.let { PetReply(tr("{0} 또 가고 싶다! {1}", it.place.label, it.text), Mood.HAPPY, Act.HOP) }
                ?: PetReply(tr("여행? 도시락 싸 주면 어디든 갈 수 있어 {0}!", q), Mood.EXCITED, Act.HOP)
            hears(t, "age", "몇 살", "나이") -> PetReply(tr("태어난 지 얼마 안 됐지만 마음은 의젓해 {0}.", q), Mood.CALM, Act.NOD)
            asks(t) || hears(t, "ask", "왜", "뭐야", "어때") ->
                PetReply(pick(tr("음… 어려운 질문이다. 배 깔고 생각해 볼게."), tr("나는 잘 모르겠어. 너는 어떻게 생각해?"), tr("그건 비밀이야 {0}.", q)), Mood.CURIOUS)
            else -> PetReply(pick(tr("응응, 그래서?"), tr("헉. 더 얘기해 줘 {0}.", q), tr("오… 그건 처음 들어."), tr("나 지금 귀 쫑긋했어 {0}.", q), tr("흐음. 나라면 일단 간식부터 먹었을걸."), tr("그 얘기 좋다. 조금만 더 해 줘.")), Mood.CURIOUS, Act.NOD)
        }
    }

    /** 사진을 알아보지는 못하지만, 가장 많은 빛깔은 느낀다. */
    fun see(s: PetState, tint: Tint): PetReply {
        val q = quirk(s)
        return PetReply(
            when (tint) {
                Tint.DARK -> tr("깜깜하다! 여기 별 숨어 있지 {0}?", q)
                Tint.PALE -> tr("하얗고 폭신해 보여. 구름이야?")
                Tint.RED -> tr("우와, 딸기색이다! 먹어도 돼 {0}?", q)
                Tint.YELLOW -> tr("노릇노릇해! 햇볕 냄새가 날 것 같아.")
                Tint.GREEN -> tr("초록초록하다! 저기서 데굴데굴 구르고 싶어 {0}.", q)
                Tint.BLUE -> tr("파랗다! 하늘이야, 바다야?")
            },
            if (tint == Tint.DARK) Mood.CURIOUS else Mood.EXCITED, if (tint == Tint.DARK) Act.NOD else Act.HOP,
        )
    }

    /** 움직임에 어울리는 이름. 이미 있는 이름은 피한다. */
    fun christen(s: PetState, n: Nature): Christening {
        val names = when (n) {
            Nature.BOUNCY -> listOf(tr("통통이"), tr("폴짝이"))
            Nature.ROLLY -> listOf(tr("데굴이"), tr("동글이"))
            Nature.SWAYING -> listOf(tr("살랑이"), tr("하늘이"))
            Nature.WIGGLY -> listOf(tr("꼬물이"), tr("말랑이"))
            Nature.ZIPPY -> listOf(tr("쌩쌩이"), tr("번쩍이"))
        }
        val used = s.buddies.map { it.name }.toSet()
        return Christening(names.shuffled(random).let { all -> all.firstOrNull { it !in used } ?: all.first() })
    }

    private fun memoryLine(s: PetState): String {
        val fact = s.memories[random.nextInt(s.memories.size)]
        val answer = ANSWER.find(fact)?.groupValues?.get(1).orEmpty()
        return if (answer.isEmpty()) told(fact) else tr("전에 나한테 \"{0}\"라고 했지!", answer)
    }

    private fun told(fact: String) = if (!Words.korean) tr("@told", fact) else fact
        .replace("보호자의 이름은", "네 이름은")
        .replace("보호자는", "너는")
        .replace("좋아한다", "좋아하지")
        .replace("싫어한다", "싫어하지") + "!"

    /** "딸기를 먹었다"를 자랑하는 말로. 다른 언어의 일은 처음부터 말하듯이 적혀 있다. */
    private fun done(event: String) = if (Words.korean) event.removeSuffix("다") + "어!" else event + if (Words.lang.wide) "！" else "!"

    private fun asks(t: String) = t.endsWith("?") || t.endsWith("？")

    /** 말 속에 그런 뜻의 낱말이 있는지. [korean]은 한국어로 말할 때 찾는 낱말이고, 다른 언어는 말 모음의 @[key]에 있다. */
    private fun hears(t: String, key: String, vararg korean: String) = if (Words.korean) korean.any { it in t } else ear(key)?.containsMatchIn(t) == true

    private fun caught(key: String, korean: Regex, t: String) = (if (Words.korean) korean else ear(key))?.find(t)?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.trim(' ', '.', '!', '。', '！', '~', '।')

    /** 앱을 열었을 때, 혼자 있을 때 먼저 건네는 말. */
    fun greet(s: PetState, awayHours: Float, now: Long = nowMillis()): PetReply {
        val q = quirk(s)
        return when {
            s.sleeping -> PetReply(tr("음냐… 조금만 더…"), Mood.SLEEPY)
            s.fullness < 20f -> PetReply(tr("배고파서 배가 납작해졌어… 맘마 {0}…", q), Mood.SAD)
            s.clean < 20f -> PetReply(tr("나 좀 꼬질꼬질하지? 씻겨 줘 {0}.", q), Mood.SAD)
            s.energy < 18f -> PetReply(tr("하암… 눈이 자꾸 감겨."), Mood.SLEEPY)
            Bond.overdue(s, Bond.date(now)) != null -> Bond.overdue(s, Bond.date(now))!!.let { PetReply(tr("{0}! {1}, 어떻게 됐어? 계속 궁금했어.", you(s), it.what), Mood.CURIOUS, Act.HOP) }
            awayHours > 3f && s.chat.lastOrNull { !it.fromPet }?.text?.let { line -> hears(line, "tired", *TIRED) } == true ->
                PetReply(pick(tr("저번에 힘들다고 했잖아. 오늘은 좀 어때?"), tr("있잖아, 나 그날 네 얼굴이 계속 생각났어.")), Mood.CURIOUS, Act.NOD)
            awayHours > 20f -> PetReply(tr("{0}, 보고 싶었잖아! 어디 갔었어?", you(s)), Mood.EXCITED, Act.HOP)
            awayHours > 3f -> PetReply(pick(tr("왔다! 문 쪽만 보고 있었어 {0}.", q), tr("{0}! 나 얌전히 기다렸어.", you(s))), Mood.HAPPY, Act.WAVE)
            else -> smallTalk(s)
        }
    }

    fun smallTalk(s: PetState): PetReply {
        val q = quirk(s)
        if (s.stage == Stage.BABY) {
            return PetReply(pick(tr("뿌!"), tr("우응? {0}!", q), tr("안아 줘!"), tr("맘마… 놀자… 둘 다!"), tr("이거 뭐야? 저거 뭐야?")), Mood.CURIOUS, Act.WIGGLE)
        }
        if (s.memories.isNotEmpty() && random.nextInt(4) == 0) {
            return PetReply(tr("있지, 나 기억나. {0}", memoryLine(s)), Mood.HAPPY, Act.NOD)
        }
        return when (s.trait) {
            Trait.CUDDLY -> PetReply(pick(tr("옆에 붙어 있으면 따뜻해 {0}.", q), tr("머리 말고 턱도 쓰다듬어 줘."), tr("가지 마. 조금만 더 있자.")), Mood.SHY, Act.WIGGLE)
            Trait.PLAYFUL -> PetReply(pick(tr("저기까지 누가 먼저 뛰나 시합!"), tr("나 방금 엄청 높이 뛰었는데 봤어?"), tr("가만히 있으면 엉덩이가 근질근질해 {0}!", q)), Mood.EXCITED, Act.HOP)
            Trait.FOODIE -> PetReply(pick(tr("구름이 꼭 솜사탕 같지 않아? 한 입만…"), tr("꿈에서 케이크 산에 올라갔어 {0}.", q), tr("냉장고 소리가 나를 불러.")), Mood.HAPPY, Act.WIGGLE)
            Trait.CHATTY -> PetReply(pick(tr("오늘 제일 웃긴 일이 뭐였어?"), tr("별은 낮에 어디서 자는 걸까 {0}?", q), tr("나한테 비밀 하나만 말해 줘. 나 입 무거워.")), Mood.CURIOUS, Act.NOD)
            null -> PetReply(pick(tr("히히, 너랑 있으니까 좋다 {0}.", q), tr("오늘 날씨 냄새 맡았어? 폭신해."), tr("발바닥 말랑한 거 만져 볼래?")), Mood.CALM, Act.WIGGLE)
        }
    }

    override suspend fun diary(state: PetState): String {
        val e = state.events.distinct()
        val q = quirk(state)
        val who = state.ownerName ?: tr("우리 집 사람")
        val body = when {
            e.isEmpty() -> tr("오늘은 조용했다. 창밖만 오래 봤다.")
            Words.korean -> "오늘은 " + e.takeLast(3).joinToString(" 그리고 ") { it.removeSuffix("다") + "다." }
            else -> e.takeLast(3).joinToString(" ") { it + Words.lang.stop }
        }
        val feel = when (state.mood) {
            Mood.HAPPY, Mood.EXCITED -> tr("{0} 웃어서 나도 꼬리가 저절로 움직였다.", Korean.i(who))
            Mood.SAD -> tr("조금 쓸쓸했지만 내일은 더 좋을 거다.")
            Mood.SULKY -> tr("사실 조금 삐졌다. 비밀이다.")
            Mood.SLEEPY -> tr("쓰다가 졸려서 글씨가 삐뚤빼뚤하다.")
            else -> tr("내일은 {0}, 하고 먼저 불러 봐야지.", Korean.call(who))
        }
        return "$body $feel ${pick(tr("끝 {0}.", q), tr("내일도 놀아야지."), tr("아, 그리고 배가 또 고프다."))}"
    }

    companion object {
        /** 이런 말은 놀이로 받지 않고, 기억으로 남기지도 않는다. */
        fun inCrisis(text: String) = CRISIS.any { it in text.replace(" ", "") } || CRISIS_EN.containsMatchIn(text) || ear("crisis")?.containsMatchIn(text) == true

        /** 고칠 때마다 새 표로 갈아 끼워서 여러 스레드가 함께 읽어도 된다. */
        @Volatile private var ears = emptyMap<Pair<Lang, String>, Regex>()

        /** 띄어쓰기를 하는 언어는 낱말 첫머리에서만 찾는다. "this" 속의 "hi"에 인사하지 않도록. */
        private fun ear(key: String): Regex? = Words.find("@$key")?.let {
            val name = Words.lang to key
            ears[name] ?: Regex(if (Words.lang.dense) it else "(?<![\\p{L}\\p{M}])(?:$it)", RegexOption.IGNORE_CASE).also { made -> ears = ears + (name to made) }
        }

        private val CRISIS_EN = Regex("""\b(?:kill(?:ing)? myself|suicid|want to die|end my life|hurt(?:ing)? myself|self[- ]harm)""", RegexOption.IGNORE_CASE)
        private val ANSWER = Regex(""" / [^:：]+[:：] ?(.*)$""")
        private val TIRED = arrayOf("슬퍼", "힘들", "우울", "지쳤", "피곤", "속상", "외로")
        private val PLAN = Regex("""(내일|모레|글피)\s*(?:나\s*|아침에?\s*|저녁에?\s*|오전에?\s*|오후에?\s*)?([가-힣A-Za-z0-9 ]{2,14}?)(?:이|가|을|를)?\s*(?:있어|있다|있거든|있는데|봐|보러 가|하러 가|가기로 했어)[.!~]*$""")
        private val NOT_PLANS = setOf("시간", "약속 없어", "할 일", "무슨 일")
        private val ROAM = Regex("""나가\s*(?:서\s*)?(?:놀자|자|볼래|볼까)|(?:산책|마실)\s*(?:을\s*)?(?:가자|하자|갈래|갈까)""")
        private val CRISIS = listOf("죽고싶", "죽을래", "자살", "살기싫", "사라지고싶", "자해")
        private val NAME = Regex("""(?:내|제|나의)\s*이름은?\s*([가-힣A-Za-z]{1,8}?)(?:이야|야|이에요|예요|입니다|라고|이라고|[.!~]|$)""")
        private val LIKE = Regex("""(?:나는|난|나|저는|전)\s+(.{1,14}?)(?:을|를|이|가)?\s*(?:제일\s*|정말\s*|진짜\s*|너무\s*|참\s*)?좋아(?:해|함|한다|합니다|해요)""")
        private val DISLIKE = Regex("""(?:나는|난|나|저는|전)\s+(.{1,14}?)(?:을|를|이|가)?\s*(?:제일\s*|정말\s*|진짜\s*|너무\s*|참\s*)?싫어(?:해|함|한다|합니다|해요)?""")
        private val SELF = setOf("너", "널", "네", "니", "너무", "정말", "진짜", "당신")
        private val NOT_NAMES = setOf("뭐", "무엇", "뭘까", "뭐게", "알아", "기억해", "몰라")
    }
}
