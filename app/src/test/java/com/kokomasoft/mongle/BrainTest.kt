package com.kokomasoft.mongle

import com.kokomasoft.mongle.ai.BrainException
import com.kokomasoft.mongle.ai.ClaudeBrain
import com.kokomasoft.mongle.ai.LocalBrain
import com.kokomasoft.mongle.core.Act
import com.kokomasoft.mongle.core.ChatLine
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.Species
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class BrainTest {
    private val pet = PetEngine.hatch("몽이", Species.CAT, 0, "2026-12-28")
    private val local = LocalBrain()
    private fun ask(s: String) = runBlocking { local.reply(pet, s) }

    @Test fun `이름과 취향을 기억한다`() {
        assertEquals("찰리", ask("내 이름은 찰리야").ownerName)
        assertEquals("민준", ask("제 이름은 민준이에요").ownerName)
        assertEquals("보호자는 떡볶이를 좋아한다", ask("나는 떡볶이를 정말 좋아해").remember)
        assertEquals("보호자는 비 오는 날을 좋아한다", ask("난 비 오는 날 좋아해").remember)
        assertEquals("보호자는 오이를 싫어한다", ask("나는 오이가 싫어").remember)
    }

    @Test fun `좋아한다는 고백이나 질문을 기억으로 오해하지 않는다`() {
        assertNull(ask("나는 너를 좋아해").remember)
        assertEquals(Mood.SHY, ask("나는 너를 좋아해").mood)
        assertNull(ask("내 이름은 뭐게").ownerName)
    }

    @Test fun `오늘 한 일을 물으면 있었던 일을 말한다`() {
        val r = runBlocking { local.reply(pet.copy(events = listOf("거품 목욕을 했다")), "오늘 뭐 했어?") }
        assertTrue(r.say, r.say.startsWith("거품 목욕을 했어!"))
    }

    @Test fun `힘든 말에는 상담 전화를 알려 준다`() {
        assertTrue("109" in ask("요즘 너무 죽고 싶어").say)
    }

    // --- Claude 연결: 진짜 서버 대신 로컬 서버로 요청 모양과 오류 처리를 확인한다.

    private var server: ServerSocket? = null
    private val seen = CopyOnWriteArrayList<JsonObject>()
    private val headers = CopyOnWriteArrayList<Map<String, String>>()

    private fun claude(vararg replies: Pair<Int, String>, model: String = "claude-opus-5-6"): ClaudeBrain {
        val s = ServerSocket(0, 8, InetAddress.getLoopbackAddress())
        server = s
        thread(isDaemon = true) {
            while (!s.isClosed) try { s.accept().use { serve(it, replies) } } catch (e: SocketException) { break }
        }
        return ClaudeBrain("test-key", model, "http://127.0.0.1:${s.localPort}/")
    }

    private fun serve(socket: Socket, replies: Array<out Pair<Int, String>>) {
        val input = DataInputStream(socket.getInputStream().buffered())
        @Suppress("DEPRECATION")
        val lines = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }.toList()
        val h = lines.drop(1).associate { it.substringBefore(":").lowercase() to it.substringAfter(":").trim() }
        val sent = ByteArray(h.getValue("content-length").toInt()).also(input::readFully)
        headers += h
        seen += Json.parseToJsonElement(sent.decodeToString()).jsonObject
        val (code, body) = replies[minOf(seen.size, replies.size) - 1]
        val b = body.toByteArray()
        socket.getOutputStream().run {
            write("HTTP/1.1 $code X\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(b)
            flush()
        }
    }

    @After fun stop() { server?.close() }

    private fun answer(json: String, stop: String = "end_turn") =
        """{"stop_reason":"$stop","content":[{"type":"thinking","thinking":""},{"type":"text","text":${Json.encodeToString(kotlinx.serialization.serializer<String>(), json)}}]}"""

    private val good = """{"say":"떡볶이 냄새 난다냥","mood":"EXCITED","act":"HOP","remember":"보호자는 떡볶이를 먹었다","owner_name":null}"""

    @Test fun `Claude 응답이 말과 표정과 기억이 된다`() = runBlocking {
        val talked = pet.copy(chat = listOf(ChatLine(true, "뿌!", 0), ChatLine(false, "안녕", 1), ChatLine(true, "안녕!", 2)))
        val r = claude(200 to answer(good)).reply(talked, "나 떡볶이 먹었어")
        assertEquals("떡볶이 냄새 난다냥", r.say)
        assertEquals(Mood.EXCITED, r.mood)
        assertEquals(Act.HOP, r.act)
        assertEquals("보호자는 떡볶이를 먹었다", r.remember)
        assertNull(r.ownerName)

        val body = seen.single()
        val roles = body["messages"]!!.jsonArray.map { it.jsonObject["role"]!!.jsonPrimitive.content }
        assertEquals("펫이 먼저 건 말도 빠지지 않는다", listOf("user", "assistant", "user", "assistant", "user"), roles)
        assertEquals("claude-opus-5-6", body["model"]!!.jsonPrimitive.content)
        assertEquals("json_schema", body["output_config"]!!.jsonObject["format"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("test-key", headers.single()["x-api-key"])
        assertEquals("2026-10-21", headers.single()["anthropic-version"])
        assertEquals("server-side-fallback-2026-07-01", headers.single()["anthropic-beta"])
    }

    @Test fun `사진과 그림은 이번 말에만 실어 보낸다`() = runBlocking {
        val talked = pet.copy(chat = listOf(ChatLine(false, "안녕", 1), ChatLine(true, "안녕!", 2)))
        val brain = claude(200 to answer(good), 200 to answer("""{"what":"고래","name":"고롱이"}"""), 200 to answer("""{"title":"하늘 산책","lines":["하나","둘","셋","넷","다섯"]}"""))
        brain.see(talked, "이것 봐!", byteArrayOf(1, 2, 3), 10)
        val turns = seen[0]["messages"]!!.jsonArray.map { it.jsonObject }
        assertEquals(1, turns.count { it["content"] is kotlinx.serialization.json.JsonArray })
        val (image, text) = turns.last()["content"]!!.jsonArray.map { it.jsonObject }
        assertEquals("""{"type":"base64","media_type":"image/jpeg","data":"AQID"}""", image["source"].toString())
        assertTrue("이것 봐!" in text["text"]!!.jsonPrimitive.content)
        assertEquals(com.kokomasoft.mongle.ai.Christening("고롱이", "고래"), brain.christen(pet, byteArrayOf(1)))
        val d = brain.dream(pet, com.kokomasoft.mongle.core.Dreams.of(pet), 10)
        assertEquals("하늘 산책", d.title)
        assertEquals("다섯", d.bits.last().line)
    }

    @Test fun `Haiku에는 대체 모델 옵션을 보내지 않는다`() = runBlocking {
        claude(200 to answer(good), model = "claude-haiku-5-5").reply(pet, "안녕")
        assertNull(seen.single()["fallbacks"])
        assertNull(headers.single()["anthropic-beta"])
    }

    @Test fun `스키마를 못 맞추면 한 번 다시 묻는다`() = runBlocking {
        val r = claude(200 to answer("{\"say\":", "schema_enforcement_failed"), 200 to answer(good)).reply(pet, "안녕")
        assertEquals("떡볶이 냄새 난다냥", r.say)
        assertEquals(2, seen.size)
    }

    private fun failsWith(expected: String, vararg replies: Pair<Int, String>) = runBlocking {
        try {
            claude(*replies).reply(pet, "안녕"); fail("오류가 나야 한다")
        } catch (e: BrainException) {
            assertTrue(e.userMessage, expected in e.userMessage)
        }
    }

    @Test fun `키 오류`() = failsWith("API 키", 401 to "{}")
    @Test fun `과부하`() = failsWith("바빠요", 529 to "{}")
    @Test fun `거절`() = failsWith("다른 이야기", 200 to """{"stop_reason":"refusal","content":[]}""")
    @Test fun `깨진 응답`() = failsWith("읽지 못했어요", 200 to "<html>")
}
