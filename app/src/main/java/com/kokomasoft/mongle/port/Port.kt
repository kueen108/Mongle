package com.kokomasoft.mongle.port

import com.kokomasoft.mongle.core.Day
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

/*
 * core, ai, art, ui가 기기에 부탁하는 일. iOS 쪽 짝은 ios/src/iosMain/kotlin/port/Port.kt에 같은 이름으로 있다.
 * 한쪽을 고치면 다른 쪽도 고친다.
 */

/** 마실을 나가는 곳. Android의 펫은 홈 화면을 돌아다니고, 다른 앱 위에 그릴 수 없는 iOS의 펫은 앱 안의 마당에서 논다. */
const val YARD = false

val Io: CoroutineDispatcher = Dispatchers.IO

fun nowMillis(): Long = System.currentTimeMillis()

/** 그 순간에 이 폰의 시간대가 UTC보다 몇 밀리초 앞서는지. */
fun zoneOffset(at: Long): Long = TimeZone.getDefault().getOffset(at).toLong()

fun formatDay(day: Day, pattern: String, tag: String): String =
    DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(tag)).format(LocalDate.of(day.year, day.month, day.dom))

/** 소수점 아래 한 자리. */
fun oneDecimal(v: Float): String = "%.1f".format(v)

/** 번역 파일의 내용. 없으면 null. */
fun langFile(tag: String): String? = Day::class.java.getResourceAsStream("/lang/$tag.tsv")?.use { it.readBytes().decodeToString() }

/** 연결이 안 되거나 도중에 끊겼다. */
typealias NetException = java.io.IOException

class Answer(val status: Int, val text: String, val location: String?)

/**
 * 한 번 묻고 답을 다 받을 때까지 이 스레드를 붙잡는다. [body]가 있으면 POST. 다른 주소로 가라는 답은 따라가지 않고 그대로 돌려준다.
 * [line]이 있으면 200일 때 줄이 오는 대로 넘기고, false를 돌려받으면 그만 읽는다.
 */
fun http(url: String, headers: Map<String, String> = emptyMap(), body: String? = null, readTimeout: Int = 30_000, line: ((String) -> Boolean)? = null): Answer {
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000
        c.readTimeout = readTimeout
        c.instanceFollowRedirects = false
        headers.forEach(c::setRequestProperty)
        if (body != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.outputStream.use { it.write(body.encodeToByteArray()) }
        }
        val status = c.responseCode
        val from = if (status < 400) c.inputStream else c.errorStream
        if (line != null && status == 200) {
            from.bufferedReader().useLines { all -> for (l in all) if (!line(l)) break }
            return Answer(status, "", null)
        }
        return Answer(status, from?.bufferedReader()?.readText().orEmpty(), c.getHeaderField("Location"))
    } finally {
        c.disconnect()
    }
}

fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

fun randomBytes(size: Int): ByteArray = ByteArray(size).also(SecureRandom()::nextBytes)

/** RS256 서명이 맞는지. [n]과 [e]는 공개 키의 두 수(큰 자리부터). 키가 이상해도 false. */
fun verifyRs256(n: ByteArray, e: ByteArray, signed: ByteArray, signature: ByteArray): Boolean = try {
    Signature.getInstance("SHA256withRSA").run {
        initVerify(KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(BigInteger(1, n), BigInteger(1, e))))
        update(signed)
        verify(signature)
    }
} catch (x: java.security.GeneralSecurityException) {
    false
}

/** 이 폰 안에서만 닿는 문(127.0.0.1). 브라우저 로그인이 끝나면 여기로 돌아온다. */
class Loopback : AutoCloseable {
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).apply { soTimeout = 500 }
    val port: Int get() = server.localPort

    /** 0.5초까지 기다렸다가 온 손님이 있으면 요청 첫 줄을 [answer]에 넘기고 그 답을 돌려준다. */
    fun once(answer: (String) -> ByteArray) {
        val socket = try { server.accept() } catch (e: SocketTimeoutException) { return }
        try {
            socket.use {
                it.soTimeout = 5_000
                val reader = it.getInputStream().bufferedReader()
                val first = reader.readLine() ?: return
                while (!reader.readLine().isNullOrEmpty()) Unit
                it.getOutputStream().run { write(answer(first)); flush() }
            }
        } catch (e: java.io.IOException) {
            // 말하다 끊긴 손님은 잊는다.
        }
    }

    override fun close() = server.close()
}
