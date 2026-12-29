package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ln

/** 펫이 말하면서 스스로 하기로 한 행동. */
enum class Deed(val meaning: String) {
    NONE("없음"),
    SLEEP("이불 덮고 잔다"),
    GO_OUT("휴대폰 홈 화면으로 놀러 나간다"),
    PLAY("같이 할 놀이를 고른다"),
    SNACK("간식 상자를 연다"),
    DRESS("옷장을 연다"),
}

/** 보호자가 말해 준, 날짜가 있는 일. 그날이 지나면 펫이 먼저 어땠는지 물어본다. */
@Serializable
data class Plan(val what: String, val day: String, val asked: Boolean = false)

/** 연결한 AI가 요즘 이야기에 맞춰 미리 떠올려 둔 말. 톡 건드리면 기다리지 않고 바로 나온다. */
@Serializable
data class Lines(
    val inside: List<String> = emptyList(),
    /** 다른 사람이 볼 수 있는 홈 화면에서 하는 말. 보호자 이야기는 들어 있지 않다. */
    val outside: List<String> = emptyList(),
    val fed: List<String> = emptyList(),
    val played: List<String> = emptyList(),
    val at: Long = 0,
)

/**
 * 대화를 잊지 않는 방법.
 *
 * 최근 대화는 그대로 들고 있고, 오래된 대화는 "우리 이야기"로 접어 둔다. 접은 뒤에도 원문은 남아 있어서
 * 비슷한 이야기가 나오면 그때 나눈 말을 다시 꺼내 온다.
 */
object Bond {
    const val KEEP = 600
    /** 접지 않은 대화가 이만큼 쌓이면 접는다. */
    const val FOLD_AT = 56
    private const val RECENT = 28
    private const val FOLD_MOST = 160

    /** AI에게 그대로 보여 줄 최근 대화. 아직 접지 않은 말은 빠뜨리지 않는다. */
    fun recent(s: PetState): List<ChatLine> {
        val loose = s.chat.count { it.at > s.storyAt }
        return s.chat.takeLast(loose.coerceIn(RECENT, FOLD_AT + 24))
    }

    /** 이제 이야기로 접을 대화. 아직 접을 때가 아니면 비어 있다. */
    fun toFold(s: PetState): List<ChatLine> {
        val loose = s.chat.filter { it.at > s.storyAt }
        if (loose.size < FOLD_AT) return emptyList()
        return loose.dropLast(RECENT).take(FOLD_MOST)
    }

    fun folded(s: PetState, story: String, lines: List<ChatLine>): PetState =
        if (story.isBlank() || lines.isEmpty()) s else s.copy(story = story.trim().take(2_000), storyAt = maxOf(s.storyAt, lines.last().at))

    /** [heard]와 닮은 옛 대화. 지금 보여 주는 최근 대화는 뺀다. */
    fun remindedOf(s: PetState, heard: String, most: Int = 6): List<ChatLine> {
        val old = s.chat.dropLast(recent(s).size)
        val key = pieces(heard)
        if (old.isEmpty() || key.isEmpty()) return emptyList()
        val each = old.map { pieces(it.text) }
        val weight = key.associateWith { k -> each.count { k in it }.let { n -> if (n == 0) 0.0 else ln(1.0 + old.size.toDouble() / n) } }
        val best = each.indices.map { i -> i to key.sumOf { if (it in each[i]) weight.getValue(it) else 0.0 } }
            .filter { it.second >= 2.0 }.sortedByDescending { it.second }.take(most / 2)
        // 말 한마디만으로는 무슨 이야기였는지 모르니 바로 다음 말도 함께 꺼낸다.
        return best.flatMap { listOf(it.first, it.first + 1) }.filter { it < old.size }.distinct().sorted().take(most).map { old[it] }
    }

    private val COMMON = setOf("나는", "내가", "너는", "네가", "오늘", "있어", "했어", "그래", "진짜", "정말", "너무", "근데", "그런", "뭐해", "좋아", "하는", "는데", "어제", "내일", "이제", "지금", "해서", "에서", "거야", "이야", "없어", "같아", "하고")

    /** 조사와 어미가 달라도 닮은 말을 찾도록 두 글자씩 자른다. 띄어쓰기를 하는 글자는 낱말의 앞머리로 견준다. */
    private fun pieces(text: String): Set<String> =
        text.lowercase().split(APART).flatMap { w -> if (DENSE.containsMatchIn(w)) w.windowed(2) else if (w.length < 4) listOf() else listOf(w.take(6)) }.filterNot { it in COMMON }.toSet()

    private val APART = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val DENSE = Regex("[가-힣ぁ-ヿ\u4e00-\u9fff\u0e00-\u0e7f]")

    // --- 앞으로 있을 일

    fun promise(s: PetState, plan: Plan): PetState {
        val what = plan.what.trim().take(40)
        if (what.isEmpty() || day(plan.day) == null) return s
        return s.copy(plans = (s.plans.filterNot { it.what == what } + plan.copy(what = what)).takeLast(20))
    }

    /** 지났는데 아직 어땠는지 못 들은 일. 너무 오래된 일은 새삼 묻지 않는다. */
    fun overdue(s: PetState, today: LocalDate): Plan? =
        s.plans.lastOrNull { !it.asked && day(it.day)?.let { d -> ChronoUnit.DAYS.between(d, today) in 1..7 } == true }

    fun asked(s: PetState, plan: Plan): PetState = s.copy(plans = s.plans.map { if (it == plan) it.copy(asked = true) else it })

    fun day(text: String): LocalDate? = runCatching { LocalDate.parse(text.trim()) }.getOrNull()

    fun date(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()

    /** "어제 밤"처럼 사람이 떠올리는 방식으로 쓴 시각. */
    fun spoken(at: Long, now: Long): String {
        val t = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
        val day = when (val n = ChronoUnit.DAYS.between(t.toLocalDate(), date(now))) {
            0L -> "오늘"
            1L -> "어제"
            2L -> "그저께"
            in 3L..6L -> "${n}일 전"
            else -> "${t.monthValue}월 ${t.dayOfMonth}일"
        }
        return "$day ${partOfDay(t.hour)}"
    }

    fun partOfDay(hour: Int) = when (hour) {
        in 0..4 -> "새벽"
        in 5..10 -> "아침"
        in 11..13 -> "점심때"
        in 14..17 -> "오후"
        in 18..20 -> "저녁"
        else -> "밤"
    }
}
