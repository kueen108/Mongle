package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Bond
import com.kokomasoft.mongle.core.ChatLine
import com.kokomasoft.mongle.core.Day
import com.kokomasoft.mongle.core.Films
import com.kokomasoft.mongle.core.Letters
import com.kokomasoft.mongle.core.Moment
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetEngine.say
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Reel
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Wait
import com.kokomasoft.mongle.ui.Synth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The film, the hug and the letters. */
class KeepsakeTest {
    private val now = 1_798_000_000_000L
    private val day = PetState.DAY
    private val today = Moment(now).day.toString()
    private fun pet() = PetState(name = "몽글", species = Species.entries.first(), bornAt = now, lastTick = now, today = today)

    @Test fun firstWordsSurviveTrimming() {
        var p = pet().say(true, "안녕!", now).say(false, "반가워 몽글아", now)
        assertEquals("반가워 몽글아", p.hello?.text)
        repeat(Bond.KEEP + 5) { p = p.say(false, "말 $it", now) }
        assertEquals("반가워 몽글아", p.hello?.text)
    }

    @Test fun trimmedTalkNeverClaimsFirstWords() {
        val p = pet().copy(chat = List(Bond.KEEP) { ChatLine(false, "말 $it", now) })
        assertNull(Films.recall(p).hello)
        assertNotNull(Films.recall(p.copy(chat = p.chat.take(3))).hello)
    }

    @Test fun forgottenTalkStaysForgotten() {
        val p = pet().copy(hello = Films.FORGOTTEN).say(false, "새로 한 말", now)
        assertEquals("", p.hello?.text)
    }

    @Test fun filmShowsOnlyWhatHappened() {
        assertEquals(listOf(Reel.TITLE, Reel.EGG, Reel.TODAY), Films.of(pet(), now).map { it.reel })
        val p = pet().copy(memories = listOf("보호자는 딸기를 좋아해", "보호자는 회사가 싫어", "보호자는 요즘 힘들어"), hugs = 2).say(false, "안녕", now)
        val shots = Films.of(p, now)
        assertEquals(listOf(Reel.TITLE, Reel.EGG, Reel.HELLO, Reel.HUG, Reel.MEMORY, Reel.TODAY), shots.map { it.reel })
        assertEquals(listOf("보호자는 딸기를 좋아해"), shots.first { it.reel == Reel.MEMORY }.words)
        for ((a, b) in shots.zipWithNext()) assertEquals(a.until, b.from, 0.001f)
        // A hard day's words are not put on the screen.
        assertTrue(Films.of(p, now) { false }.none { it.reel == Reel.HELLO })
    }

    @Test fun ticketComesOnMarkedDaysAndLeaves() {
        assertFalse(Films.due(pet(), now))
        val p = pet()
        assertTrue(Films.due(p, now + 6 * day))
        val seen = Films.watched(p, now + 3 * day)
        assertFalse(Films.due(seen, now + 4 * day))
        assertTrue(Films.due(seen, now + 7 * day))
        assertFalse(Films.due(seen, now + 15 * day))
        assertTrue(Films.due(seen, now + 365 * day))
        assertTrue(Films.due(seen, now + 730 * day))
    }

    @Test fun lettersOpenOnTheSameDate() {
        assertEquals("2027-02-28", Letters.opens(Day.parse("2027-01-31")!!, Wait.MONTH).toString())
        assertEquals("2028-01-31", Letters.opens(Day.parse("2027-12-31")!!, Wait.MONTH).toString())
        assertEquals("2029-02-28", Letters.opens(Day.parse("2028-02-29")!!, Wait.YEAR).toString())
        assertEquals("2027-01-08", Letters.opens(Day.parse("2027-01-01")!!, Wait.WEEK).toString())
    }

    @Test fun letterIsKeptThenReturned() {
        val p = Letters.keep(pet(), "  잘 지내지?  ", Wait.WEEK, now)
        val l = p.letters.single()
        assertEquals("잘 지내지?", l.text)
        assertEquals(7L, Letters.left(l, today))
        assertTrue(Letters.due(p, today).isEmpty())
        assertEquals(listOf(l), Letters.due(p, l.opens))
        assertTrue(Letters.due(Letters.open(p, l), l.opens).isEmpty())
        assertTrue(Letters.drop(p, l).letters.isEmpty())
        assertEquals(9, Moment(Letters.hour(l)!!).hour)
        assertEquals(l.opens, Moment(Letters.hour(l)!!).day.toString())
        assertTrue(Letters.keep(pet(), "   ", Wait.WEEK, now).letters.isEmpty())
    }

    @Test fun hugCountsAndPutsToSleep() {
        val a = PetEngine.hugged(pet(), today)
        val b = PetEngine.hugged(a, today)
        assertEquals(2, b.hugs)
        assertTrue(a.bond - pet().bond > b.bond - a.bond)
        assertTrue(PetEngine.dozed(b.copy(energy = 100f)).sleeping)
    }

    @Test fun filmMusicLastsAsLongAsTheFilm() {
        for (s in listOf(29f, 75f)) {
            val show = Synth.film(null, 1f, s)
            assertTrue(show.wav.size > s * 22_050 * 2)
            assertTrue(show.sung.all { it.at >= 0 && it.at + it.long <= (s + 1f) * 1000 })
        }
    }
}
