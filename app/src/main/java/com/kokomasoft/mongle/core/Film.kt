package com.kokomasoft.mongle.core

/** The kinds of scene the pet can show. Each one is made only from something that really happened. */
enum class Reel(val seconds: Float) { TITLE(5f), EGG(9f), HELLO(9f), FOOD(6.5f), BUDDY(7.5f), TRIP(8f), DRAWING(8f), GROW(8f), HUG(7.5f), SONG(7.5f), MEMORY(9f), TODAY(15f) }

/** One scene. [lines] are what the pet says over it, one after another. */
class Shot(
    val reel: Reel,
    val lines: List<String>,
    /** When the scene starts, in seconds from the beginning of the film. */
    val from: Float,
    /** Words shown inside the picture: the owner's first words, or things they told the pet. */
    val words: List<String> = emptyList(),
    val buddies: List<Buddy> = emptyList(),
    val cards: List<Postcard> = emptyList(),
    val drawing: Drawing? = null,
) {
    val until get() = from + reel.seconds
}

/** The film of the two of us. Built from the records on this device; no AI is involved. */
object Films {
    /** Days worth looking back on. After a year it is once a year. */
    private val MARKS = listOf(3, 7, 30, 100, 200, 365)
    /** How many days the ticket stays on screen after such a day. */
    private const val STAYS = 3

    /** The blank line left in place of the first words once the owner asked the pet to forget. */
    val FORGOTTEN = ChatLine(false, "", 0)

    /** [gentle] says whether a line may be shown again; words from a very hard day are left out. */
    fun of(p: PetState, now: Long, gentle: (String) -> Boolean = { true }): List<Shot> {
        val out = ArrayList<Shot>()
        var at = 0f
        fun add(reel: Reel, vararg lines: String, words: List<String> = emptyList(), buddies: List<Buddy> = emptyList(), cards: List<Postcard> = emptyList(), drawing: Drawing? = null) {
            out += Shot(reel, lines.toList(), at, words, buddies, cards, drawing)
            at += reel.seconds
        }
        add(Reel.TITLE, words = listOf(tr("우리 둘의 영화"), tr("만난 지 {0}일", p.ageDays(now))))
        add(Reel.EGG, tr("깜깜한 알 속에서, 나는 누가 기다리는지 궁금했어."), tr("눈을 떴더니, 네가 있었어."))
        val first = p.hello?.takeIf { it.text.isNotBlank() && gentle(it.text) }
        val said = first ?: p.chat.firstOrNull { !it.fromPet && it.text.isNotBlank() && gentle(it.text) }
        if (said != null) add(Reel.HELLO, if (first != null) tr("네가 나한테 처음 해 준 말.") else tr("예전에 네가 나한테 해 준 말."), tr("나 아직도 기억해."), words = listOf(brief(said.text, 60)))
        if (p.favoriteFound) add(Reel.FOOD, tr("네가 준 {0}. 세상에 이런 맛이 다 있구나 했어.", p.favorite.label))
        if (p.buddies.isNotEmpty()) p.buddies.takeLast(3).let { b -> add(Reel.BUDDY, tr("종이에서 친구도 나왔어. {0}!", b.joinToString(", ") { it.name }), tr("네가 그려 줘서 태어난 거야."), buddies = b) }
        val cards = p.postcards.filter { it.name == p.name }
        if (cards.isNotEmpty()) add(Reel.TRIP, tr("멀리 {0}에도 다녀왔어.", cards.first().place.label), tr("예쁜 걸 보면 네 생각부터 났어."), cards = (listOf(cards.first()) + cards.last()).distinct())
        p.drawings.lastOrNull()?.let { add(Reel.DRAWING, tr("네가 보여 준 걸 그려 봤어."), tr("조금 삐뚤빼뚤해도, 내 보물이야."), drawing = it) }
        if (p.stage > Stage.BABY) add(Reel.GROW, tr("나 이만큼 자랐어."), tr("네가 매일 조금씩 키워 준 거야."))
        if (p.hugs > 0) add(Reel.HUG, tr("네가 나를 안아 준 횟수, {0}번.", p.hugs), tr("다 세고 있었어."))
        if (p.song != null) add(Reel.SONG, tr("지금 나오는 이 노래, 알아듣겠어?"), tr("네가 나한테 흥얼거려 준 노래야."))
        if (p.memories.isNotEmpty()) add(Reel.MEMORY, tr("네가 알려 준 것들은 별이 됐어. 벌써 {0}개야.", p.memories.size), tr("잊어버리지 않게 하늘에 걸어 뒀어."), words = loved(p.memories).filter(gentle))
        add(Reel.TODAY, tr("그리고 오늘, 네가 여기 있어."), tr("다음 장면은 아직 비어 있어."), tr("우리, 같이 만들자."), words = listOfNotNull(p.name, p.ownerName))
        return out
    }

    fun long(shots: List<Shot>) = shots.last().until

    /** The first words the owner ever said. Null when the beginning of the talk is already gone, so the pet never claims a wrong line. */
    fun firstWords(chat: List<ChatLine>): ChatLine? = if (chat.size >= Bond.KEEP) null else chat.firstOrNull { !it.fromPet && it.text.isNotBlank() && it.text != SKIP_QUESTION }

    /** Pets raised before this version get their first words looked up once. */
    fun recall(p: PetState): PetState = if (p.hello != null) p else firstWords(p.chat)?.let { p.copy(hello = it) } ?: p

    /** Whether the pet should offer the film now: a memorable day came and the film was not watched since. It goes away by itself. */
    fun due(p: PetState, now: Long): Boolean {
        val age = p.ageDays(now)
        // A pet that grew up before films existed has something to show right away.
        if (p.filmDay == 0 && age >= MARKS[0]) return true
        val mark = if (age >= 365) age / 365 * 365 else MARKS.lastOrNull { it <= age } ?: return false
        return age - mark < STAYS && p.filmDay < mark
    }

    fun watched(p: PetState, now: Long): PetState = p.copy(filmDay = maxOf(p.filmDay, p.ageDays(now)))

    fun brief(text: String, most: Int) = text.trim().replace('\n', ' ').let { if (it.length <= most) it else it.take(most - 1).trimEnd() + "…" }

    /** Only things the owner said they love are spelled out. Worries stay unnamed stars. */
    private fun loved(all: List<String>): List<String> = all.filter { m -> val t = m.lowercase(); m.length <= 40 && LOVE.any { it in t } && HATE.none { it in t } }.takeLast(4)

    private val LOVE = listOf("좋아", "사랑", "like", "love", "enjoy", "favorite", "favourite", "好き", "喜欢", "喜歡", "aime", "adore", "gusta", "encanta", "gosta", "adora", "mag ", "liebt", "piace", "suka", "thích", "yêu", "ชอบ", "รัก", "पसंद", "प्यार", "любит", "нравится", "sever", "sevdiği", "seviyor")
    private val HATE = listOf("안 좋아", "싫", "않", "못", "죽", "아프", "헤어", "not ", "n't", "hate", "dislike", "嫌", "不", "pas ", " no ", "não", "nicht", "non ", "tidak", "không", "ไม่", "नहीं", "не ", "değil", "miyor", "mez", "물어본 것")
}
