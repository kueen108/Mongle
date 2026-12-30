package com.kokomasoft.mongle.core

import com.kokomasoft.mongle.port.zoneOffset

/** 달력의 하루. "2026-12-28"처럼 적는다. Android와 iOS가 같은 셈을 하도록 직접 만들었다. */
data class Day(val year: Int, val month: Int, val dom: Int) {
    /** 1970-01-01부터 센 날수. */
    val epoch: Long get() {
        val y = if (month <= 2) year - 1L else year.toLong()
        val era = y.floorDiv(400L)
        val yoe = y - era * 400
        val doy = (153 * ((month + 9) % 12) + 2) / 5 + dom - 1
        return era * 146_097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719_468
    }

    /** 월요일이 0. */
    val weekday: Int get() = (epoch + 3).mod(7L).toInt()

    /** [other]까지 며칠 남았는지. 지난 날이면 음수. */
    fun until(other: Day): Long = other.epoch - epoch

    fun plusDays(days: Long): Day = of(epoch + days)

    override fun toString() = "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${dom.toString().padStart(2, '0')}"

    companion object {
        private val SHAPE = Regex("""(\d{4})-(\d{2})-(\d{2})""")

        fun of(epoch: Long): Day {
            val z = epoch + 719_468
            val era = z.floorDiv(146_097L)
            val doe = z - era * 146_097
            val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
            return Day((yoe + era * 400 + if (m <= 2) 1 else 0).toInt(), m, (doy - (153 * mp + 2) / 5 + 1).toInt())
        }

        /** 없는 날(2월 30일)이나 다른 모양이면 null. */
        fun parse(text: String): Day? {
            val (y, m, d) = SHAPE.matchEntire(text)?.destructured ?: return null
            if (m.toInt() !in 1..12) return null
            return Day(y.toInt(), m.toInt(), d.toInt()).takeIf { of(it.epoch) == it }
        }
    }
}

/** 어떤 순간을 이 폰의 시간대로 읽은 것. */
class Moment(at: Long) {
    private val local = at + zoneOffset(at)
    val day = Day.of(local.floorDiv(86_400_000L))
    private val minutes = (local.mod(86_400_000L) / 60_000).toInt()
    val hour get() = minutes / 60
    val minute get() = minutes % 60
}
