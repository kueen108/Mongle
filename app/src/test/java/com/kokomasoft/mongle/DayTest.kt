package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Day
import com.kokomasoft.mongle.core.Moment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 직접 만든 달력이 java.time과 같은 답을 내는지 본다. */
class DayTest {
    @Test fun `모든 날이 java 달력과 같다`() {
        for (n in -40_000L..80_000L) {
            val d = Day.of(n); val j = LocalDate.ofEpochDay(n)
            assertEquals(j.toString(), d.toString())
            assertEquals(n, d.epoch)
            assertEquals(j.dayOfWeek.value - 1, d.weekday)
        }
    }

    @Test fun `없는 날과 다른 모양은 읽지 않는다`() {
        assertEquals(Day(2028, 2, 29), Day.parse("2028-02-29"))
        for (bad in listOf("2026-02-29", "2026-13-01", "2026-00-10", "2026-1-5", "나중에", "")) assertNull(bad, Day.parse(bad))
    }

    @Test fun `순간을 폰의 시간대로 읽는다`() {
        for (i in 0..5_000L) {
            val at = -5_000_000_000L + i * 987_654_321L
            val j = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()); val m = Moment(at)
            assertEquals(j.toLocalDate().toString() + j.hour + ":" + j.minute, m.day.toString() + m.hour + ":" + m.minute)
        }
    }
}
