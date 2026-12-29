package com.kokomasoft.mongle

import com.kokomasoft.mongle.core.Reports
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class ReportsTest {
    private val got = CopyOnWriteArrayList<String>()
    private var answer = """{"ok":true}"""
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    private val url = "http://127.0.0.1:${server.localPort}/exec"

    init {
        // Apps Script처럼 받은 뒤 다른 주소로 보낸다.
        thread(isDaemon = true) {
            while (!server.isClosed) try {
                server.accept().use { s ->
                    val input = DataInputStream(s.getInputStream().buffered())
                    @Suppress("DEPRECATION")
                    val lines = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }.toList()
                    val size = lines.firstOrNull { it.startsWith("Content-Length", true) }?.substringAfter(":")?.trim()?.toInt() ?: 0
                    got += lines[0].substringBefore(" HTTP") + " " + ByteArray(size).also(input::readFully).decodeToString()
                    val body = answer.toByteArray()
                    val head = if (" /exec" in lines[0]) "302 Found\r\nLocation: /echo\r\nContent-Length: 0" else "200 OK\r\nContent-Length: ${body.size}"
                    s.getOutputStream().run { write("HTTP/1.1 $head\r\nConnection: close\r\n\r\n".toByteArray()); if (" /echo" in lines[0]) write(body); flush() }
                }
            } catch (e: SocketException) { if (server.isClosed) break }
        }
    }

    @After fun stop() = server.close()

    @Test fun `받은 뒤 다른 주소로 보내도 성공으로 안다`() {
        assertTrue(Reports.send(url, """{"text":"안녕"}"""))
        assertEquals(listOf("""POST /exec {"text":"안녕"}""", "GET /echo "), got)
    }

    @Test fun `로그인 화면이 돌아오면 실패로 안다`() {
        answer = "<html>Sign in</html>"
        assertFalse(Reports.send(url, "{}"))
    }

    @Test fun `받는 곳이 없으면 실패로 안다`() = assertFalse(Reports.send("http://127.0.0.1:1/exec", "{}"))
}
