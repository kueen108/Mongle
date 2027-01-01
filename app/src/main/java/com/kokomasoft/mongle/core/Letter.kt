package com.kokomasoft.mongle.core

import kotlinx.serialization.Serializable

/** How long the pet keeps a letter. */
enum class Wait(private val ko: String, val days: Int) {
    WEEK("일주일 뒤", 7), MONTH("한 달 뒤", 30), HUNDRED("100일 뒤", 100), YEAR("1년 뒤", 365);

    val label get() = tr(ko)
}

/** A letter to the owner's future self. The pet remembers how it looked and what happened on the day it was written. */
@Serializable
data class Letter(
    val at: Long,
    /** The day it was written and the day it may be opened, as "2026-12-28". */
    val day: String,
    val opens: String,
    val text: String,
    val name: String,
    val species: Species,
    val stage: Stage,
    val form: Form? = null,
    val worn: Map<Slot, Accessory> = emptyMap(),
    /** How many days the two had known each other. */
    val age: Int = 1,
    val events: List<String> = emptyList(),
    val read: Boolean = false,
)

object Letters {
    const val MOST = 1_000
    const val KEEP = 60

    /** Same day next month or next year where the calendar has it, so that a letter written on a birthday comes back on the birthday. */
    fun opens(day: Day, wait: Wait): Day = when (wait) {
        Wait.MONTH -> sameDay(if (day.month == 12) day.year + 1 else day.year, day.month % 12 + 1, day.dom)
        Wait.YEAR -> sameDay(day.year + 1, day.month, day.dom)
        else -> day.plusDays(wait.days.toLong())
    }

    private fun sameDay(y: Int, m: Int, d: Int): Day { for (k in d downTo 1) Day.parse(Day(y, m, k).toString())?.let { return it }; return Day(y, m, 1) }

    fun full(p: PetState) = p.letters.size >= KEEP

    /** The pet swallows the letter to keep it safe. */
    fun keep(p: PetState, text: String, wait: Wait, now: Long): PetState {
        val said = text.trim().take(MOST)
        if (said.isEmpty() || full(p)) return p
        val today = Moment(now).day
        val l = Letter(now, today.toString(), opens(today, wait).toString(), said, p.name, p.species, p.stage, p.form, p.worn, p.ageDays(now), p.events.takeLast(3))
        return PetEngine.run { p.copy(letters = p.letters + l).log(tr("보호자의 편지를 배 속에 꼭 넣어 두었다")) }
    }

    /** Letters whose day has come, oldest first. */
    fun due(p: PetState, today: String): List<Letter> = p.letters.filter { !it.read && it.opens <= today }.sortedBy { it.opens }

    fun waiting(p: PetState, today: String): List<Letter> = p.letters.filter { !it.read && it.opens > today }.sortedBy { it.opens }

    fun left(l: Letter, today: String): Long { val a = Day.parse(today) ?: return 0; val b = Day.parse(l.opens) ?: return 0; return a.until(b) }

    fun open(p: PetState, l: Letter): PetState = p.copy(letters = p.letters.map { if (it.at == l.at) it.copy(read = true) else it })

    fun drop(p: PetState, l: Letter): PetState = p.copy(letters = p.letters.filter { it.at != l.at })

    /** 9 in the morning of the day it opens, as the phone's clock reads. */
    fun hour(l: Letter): Long? = Day.parse(l.opens)?.let { d ->
        val utc = d.epoch * PetState.DAY + 9 * 3_600_000L
        utc - com.kokomasoft.mongle.port.zoneOffset(utc)
    }
}
