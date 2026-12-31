@file:OptIn(ExperimentalForeignApi::class, ExperimentalEncodingApi::class)

package com.kokomasoft.mongle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.ComposeUIViewController
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.drawPet
import com.kokomasoft.mongle.art.picture
import com.kokomasoft.mongle.core.Day
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.platform.Files
import com.kokomasoft.mongle.platform.png
import com.kokomasoft.mongle.port.Loopback
import com.kokomasoft.mongle.port.NetException
import com.kokomasoft.mongle.port.formatDay
import com.kokomasoft.mongle.port.http
import com.kokomasoft.mongle.port.oneDecimal
import com.kokomasoft.mongle.port.randomBytes
import com.kokomasoft.mongle.port.sha256
import com.kokomasoft.mongle.port.verifyRs256
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import platform.posix.getenv
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** iPhone에서만 다르게 짠 것들이 Android와 같은 답을 내는지 본다. */
class PhoneTest {
    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test fun `서명을 확인한다`() {
        // openssl로 만든 짝. 비밀 열쇠는 버렸다.
        val n = hex("C97593D6A6480C890B73A3EF6507FAEA3701342F2075265ED3A04163E4F77776A44C7B9837E80A54CDE8129A334D03DA67242FA9E28FC01F362C85DCD2527457DA094F7F603AC0FB79F076506BB4D711B874F1DC25E0B1D241EDBF9DB5275AB5ECC78106CE511A926D40A57168AE9EC1F7F1C6B7D8BC0CDF593807BCB03DB4FEA69937B42ED18B6A70BBDF3CD07EC41582498FB0C494B6E89C91BD3A802FBD8A060C680B863D49746A10BC208C3CEE3CAFB0FF0810620054E3AA5C134D17BE830B4B0BB26746617939F366DFB046DA17D9031D78CCF594A1961F223F742761740E47E3E7332AFF85E388AE1ED4350D782FCBABE4D7C85B848C18C2BCACF974CD")
        val e = hex("010001")
        val sign = Base64.decode("RM1DFlLmxPP4e/4UDgWVAyhp3Kf41opKQrGBFue5NGo4ZqJKeMTjmBEq9jGeDmVpf0sJhDu8NVYr+h7EICrGq2pnXGMtmlNHTIsKqvZIt2q190NK5fks1VGESOLhfZt21Ykh3Tf4KYfkI+floKPdPjzal8P5yaEalR442aZRfJsS46SrJqPzr5SJ26ydfLbev1NWqVL961YDI1YmYchfwEfAR8V8cMRFmAHLQjwq9zJo25Y060obgCiqQ15OqLhp3QleN2KmcMjU+IH9JL9Rp/9BymX9SiwOVr0EjUfjte0Rob8sbzSpQxLnSyPtTn3/97scHOJ02fA/j70aMaSbNA==")
        assertTrue(verifyRs256(n, e, "header.payload".encodeToByteArray(), sign))
        assertFalse(verifyRs256(n, e, "header.payloae".encodeToByteArray(), sign))
        assertFalse(verifyRs256(n, e, "header.payload".encodeToByteArray(), sign.copyOf().also { it[9] = (it[9] + 1).toByte() }))
        assertFalse(verifyRs256(byteArrayOf(1), e, "header.payload".encodeToByteArray(), sign))
        assertContentEquals(hex("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), sha256("abc".encodeToByteArray()))
        assertFalse(randomBytes(32).contentEquals(randomBytes(32)))
    }

    private fun answer(status: String, body: String, more: String = "") = "HTTP/1.1 $status\r\nContent-Type: text/event-stream; charset=utf-8\r\n${more}Content-Length: ${body.encodeToByteArray().size}\r\nConnection: close\r\n\r\n$body".encodeToByteArray()

    @Test fun `기기 안의 주소로 답을 받고 보낸다`() = runBlocking {
        Loopback().use { door ->
            val asked = ArrayList<String>()
            fun serve(out: ByteArray) = async(Dispatchers.IO) { val n = asked.size; repeat(20) { if (asked.size == n) door.once { asked += it; out } } }
            val at = "http://127.0.0.1:${door.port}"

            var job = serve(answer("200 OK", "안녕"))
            http("$at/a?b=1").let { assertEquals(200, it.status); assertEquals("안녕", it.text) }
            job.await()
            assertEquals("GET /a?b=1 HTTP/1.1", asked.last())

            // 다른 곳으로 가라는 답은 따라가지 않고 그대로 알려 준다.
            job = serve(answer("302 Found", "", "Location: https://example.com/x\r\n"))
            http(at, body = "{}").let { assertEquals(302, it.status); assertEquals("https://example.com/x", it.location) }
            job.await()
            assertTrue(asked.last().startsWith("POST / "))

            job = serve(answer("400 Bad Request", "{\"error\":1}"))
            http(at, body = "x").let { assertEquals(400, it.status); assertEquals("{\"error\":1}", it.text) }
            job.await()

            val lines = ArrayList<String>()
            job = serve(answer("200 OK", "data: 하나\n\ndata: 둘\n\ndata: 셋\n\n"))
            http(at, body = "x") { lines += it; "둘" !in it }
            job.await()
            assertEquals(listOf("data: 하나", "data: 둘"), lines.filter { it.isNotEmpty() })
        }
    }

    @Test fun `이어지지 않으면 알린다`() {
        val port = Loopback().use { it.port }
        assertFailsWith<NetException> { http("http://127.0.0.1:$port/") }
    }

    @Test fun `날짜와 숫자를 언어에 맞게 적는다`() {
        val day = Day.parse("2026-12-05")!!
        assertEquals("12월 5일", formatDay(day, Lang.KO.date, "ko"))
        assertEquals("12月5日", formatDay(day, Lang.JA.date, "ja"))
        assertTrue("5" in formatDay(day, Lang.TH.date, "th"))
        for (l in Lang.entries) assertTrue(formatDay(day, l.date, l.tag).length in 3..14, l.tag)
        assertEquals("3.1", oneDecimal(3.14f).replace(',', '.'))
    }

    /** 앱 아이콘을 다시 뽑을 때만 쓴다: ICON=<파일> */
    @Test fun icon() {
        val to = getenv("ICON")?.toKString() ?: return
        ComposeUIViewController {} // 그림 그리는 엔진을 깨운다.
        Files.write(to, picture(1024, 1024) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFFC2C9), Color(0xFFFFDFC8))))
            drawPet(Species.CAT, Stage.BABY, PetPose(mouth = Mouth.OMEGA, blush = 0.8f), Offset(452f, 776f), 5.3f, shadow = false)
        }.png())
    }
}
