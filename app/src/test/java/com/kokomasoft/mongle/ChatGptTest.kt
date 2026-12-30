package com.kokomasoft.mongle

import com.kokomasoft.mongle.ai.BrainException
import com.kokomasoft.mongle.ai.ChatGptAuth
import com.kokomasoft.mongle.ai.ChatGptBrain
import com.kokomasoft.mongle.ai.PetReply
import com.kokomasoft.mongle.core.ChatLine
import com.kokomasoft.mongle.core.Deed
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.Plan
import com.kokomasoft.mongle.core.Species
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.DataInputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** OpenAI 대신 로컬 서버를 세워 로그인, 토큰 갱신, 대화 요청을 확인한다. */
class ChatGptTest {
    private class Hit(val path: String, val headers: Map<String, String>, val body: String) {
        val form get() = parse(body)
    }

    private val hits = CopyOnWriteArrayList<Hit>()
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    private val issuer = "http://127.0.0.1:${server.localPort}"
    private val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private var signer = keys
    private var clock = System.currentTimeMillis()

    private var nonce = ""
    private var scope = "openid offline_access resource.invoke chatgpt.tokens.use.direct"
    private var subject = "user-1"
    private var refresh: () -> Pair<Int, String> = { 200 to tokens(2) }
    private var respond: (Hit) -> Pair<Int, String> = { 200 to sse(GOOD) }

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) try {
                server.accept().use { s ->
                    val input = DataInputStream(s.getInputStream().buffered())
                    @Suppress("DEPRECATION")
                    val lines = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }.toList()
                    if (lines.isEmpty()) return@use
                    val h = lines.drop(1).associate { it.substringBefore(":").lowercase() to it.substringAfter(":").trim() }
                    val hit = Hit(lines[0].split(" ")[1], h, ByteArray(h["content-length"]?.toInt() ?: 0).also(input::readFully).decodeToString())
                    hits += hit
                    val (code, body) = route(hit)
                    val b = body.toByteArray()
                    s.getOutputStream().run { write("HTTP/1.1 $code X\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(b); flush() }
                }
            } catch (e: SocketException) { if (server.isClosed) break }
        }
    }

    @After fun stop() = server.close()

    private fun route(h: Hit): Pair<Int, String> = when (h.path) {
        "/.well-known/openid-configuration" -> 200 to """{"issuer":"$issuer","authorization_endpoint":"$issuer/authorize","token_endpoint":"$issuer/token","jwks_uri":"$issuer/keys","revocation_endpoint":"$issuer/revoke"}"""
        "/keys" -> (keys.public as RSAPublicKey).let { 200 to """{"keys":[{"kty":"RSA","kid":"k","n":"${b64(it.modulus.toByteArray())}","e":"${b64(it.publicExponent.toByteArray())}"}]}""" }
        "/token" -> if (h.form["grant_type"] == "refresh_token") refresh() else 200 to tokens(1)
        "/revoke" -> 200 to ""
        "/v1/models" -> 200 to """{"models":[{"slug":"hidden","visibility":"hide","display_name":"X"},{"slug":"gpt-a","visibility":"list","display_name":"GPT A"}]}"""
        "/v1/responses" -> respond(h)
        else -> 404 to ""
    }

    private fun tokens(n: Int) = """{"access_token":"access-$n","refresh_token":"refresh-$n","token_type":"Bearer","expires_in":3600,"scope":"$scope","id_token":"${idToken()}"}"""

    private fun idToken(): String {
        val head = b64("""{"alg":"RS256","kid":"k"}""".toByteArray())
        val body = b64("""{"iss":"$issuer","aud":"oaiapp_1","sub":"$subject","email":"me@example.com","nonce":"$nonce","exp":${clock / 1000 + 600}}""".toByteArray())
        val sign = Signature.getInstance("SHA256withRSA").run { initSign(signer.private); update("$head.$body".toByteArray()); sign() }
        return "$head.$body.${b64(sign)}"
    }

    private var saved: String? = null
    private fun auth() = ChatGptAuth({ saved }, { saved = it }, issuer) { clock }
    private fun link() = Json.parseToJsonElement(saved!!).jsonObject
    private var asked = emptyMap<String, String>()

    /** 사용자가 브라우저에서 로그인한 것처럼 돌아오는 주소를 연다. */
    private fun browser(extra: String = "code=c1&client_id=oaiapp_1"): suspend (String) -> Unit = { url ->
        asked = parse(url.substringAfter("?"))
        nonce = asked.getValue("nonce")
        val back = asked.getValue("redirect_uri")
        thread {
            assertEquals(404, visit("$back?state=wrong&code=evil&client_id=evil"))
            assertEquals(200, visit("$back?state=${URLEncoder.encode(asked["state"], "UTF-8")}&$extra"))
        }
    }

    private fun visit(url: String) = (URL(url).openConnection() as HttpURLConnection).run { responseCode.also { disconnect() } }
    private suspend fun signIn(a: ChatGptAuth = auth(), extra: String = "code=c1&client_id=oaiapp_1") = a.also { it.signIn(openBrowser = browser(extra)) {} }

    private fun fails(expected: String, work: suspend () -> Unit) = runBlocking {
        try { work() } catch (e: BrainException) { assertTrue(e.userMessage, expected in e.userMessage); return@runBlocking }
        fail("오류가 나야 한다")
    }

    @Test fun `로그인하면 연결되고 규격대로 요청한다`() = runBlocking {
        val a = signIn()
        assertTrue(a.connected)
        assertEquals("me@example.com", a.email)
        assertEquals("dynamic_agent_client", asked["client_id"])
        assertTrue(asked.getValue("ext_agent_host_id").startsWith("urn:uuid:"))
        assertTrue(asked.getValue("redirect_uri").matches(Regex("http://127\\.0\\.0\\.1:\\d+/auth/callback")))
        val sent = hits.single { it.path == "/token" }.form
        assertEquals("c1", sent["code"])
        assertEquals("oaiapp_1", sent["client_id"])
        assertEquals(asked["redirect_uri"], sent["redirect_uri"])
        assertEquals(asked["code_challenge"], b64(MessageDigest.getInstance("SHA-256").digest(sent.getValue("code_verifier").toByteArray())))
        assertEquals("access-1", a.token())
    }

    @Test fun `브라우저에서 거절하면 연결되지 않는다`() {
        fails("취소") { signIn(extra = "error=access_denied") }
        assertFalse(auth().connected)
    }

    @Test fun `플랜 사용을 허용하지 않으면 다음에 다시 묻는다`() {
        scope = "openid"
        fails("플랜") { signIn() }
        assertFalse(auth().connected)
        scope = "openid chatgpt.tokens.use.direct"
        runBlocking { signIn(extra = "code=c2") }
        assertEquals("consent", asked["prompt"])
        assertEquals("oaiapp_1", asked["client_id"])
        assertTrue(auth().connected)
    }

    @Test fun `서명이 다른 신분증은 믿지 않는다`() {
        signer = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        fails("확인하지 못했어요") { signIn() }
        assertFalse(auth().connected)
    }

    @Test fun `로그인을 취소하면 소켓도 닫힌다`() = runBlocking {
        var back = ""
        val opened = kotlinx.coroutines.CompletableDeferred<Unit>()
        val job = async(Dispatchers.IO, CoroutineStart.DEFAULT) { auth().signIn(openBrowser = { back = parse(it.substringAfter("?")).getValue("redirect_uri"); opened.complete(Unit) }) {} }
        opened.await()
        job.cancelAndJoin()
        try { visit(back); fail("닫혀 있어야 한다") } catch (e: ConnectException) { }
    }

    @Test fun `만료되면 갱신하고 새 갱신 토큰을 저장한다`() = runBlocking {
        val a = signIn()
        clock += 3_600_000
        assertEquals("access-2", a.token())
        assertEquals("refresh-1", hits.last { it.path == "/token" }.form["refresh_token"])
        assertEquals("refresh-2", link()["refresh"]!!.jsonPrimitive.content)
    }

    @Test fun `서버가 잠깐 아프면 연결을 지우지 않고 완전히 거절되면 지운다`() {
        val a = runBlocking { signIn() }
        clock += 3_600_000
        refresh = { 503 to "" }
        fails("바빠요") { a.token() }
        assertTrue(a.connected)
        refresh = { 400 to """{"error":"invalid_grant"}""" }
        fails("다시 연결") { a.token() }
        assertFalse(a.connected)
    }

    @Test fun `연결을 끊으면 서버에도 알리고 기기 값만 남긴다`() = runBlocking {
        val a = signIn()
        val host = link()["hostId"]
        assertTrue(a.signOut())
        assertEquals("refresh-1", hits.last { it.path == "/revoke" }.form["token"])
        assertFalse(a.connected)
        assertEquals(host, link()["hostId"])
        signIn(a)
        // 같은 계정으로 돌아오면 전에 받은 앱 번호를 다시 쓴다.
        assertEquals("oaiapp_1", asked["client_id"])
        assertFalse("id_token_hint" in asked)
    }

    @Test fun `만료된 뒤 다시 로그인하면 전에 받은 신분증을 내민다`() = runBlocking {
        val a = signIn()
        val id = link()["idToken"]!!.jsonPrimitive.content
        clock += 3_600_000
        refresh = { 400 to """{"error":"invalid_grant"}""" }
        try { a.token(); fail() } catch (e: BrainException) { }
        signIn(a)
        assertEquals(id, asked["id_token_hint"])
        assertFalse("agent_name_hint" in asked)
    }

    @Test fun `새로 연결하면 전에 쓰던 계정을 잊는다`() = runBlocking {
        val a = signIn()
        a.signOut()
        subject = "user-2"
        a.signIn(fresh = true, openBrowser = browser()) {}
        assertEquals("dynamic_agent_client", asked["client_id"])
        assertFalse("login_hint" in asked)
        assertTrue(a.connected)
    }

    // --- 대화

    private val pet = PetEngine.hatch("몽이", Species.CAT, 0, "2026-12-28")
        .copy(chat = listOf(ChatLine(true, "뿌!", 0), ChatLine(false, "안녕", 1), ChatLine(true, "안녕!", 2)))

    private suspend fun brain(model: String? = null) = ChatGptBrain(signIn(), model, "$issuer/v1")

    @Test fun `ChatGPT 응답이 말과 표정이 된다`() = runBlocking {
        val r = brain().reply(pet, "나 떡볶이 먹었어")
        assertEquals("맛있겠다냥", r.say)
        assertEquals(Mood.EXCITED, r.mood)
        val hit = hits.last()
        val body = Json.parseToJsonElement(hit.body).jsonObject
        assertEquals("Bearer access-1", hit.headers["authorization"])
        assertEquals("gpt-a", body["model"]!!.jsonPrimitive.content)
        assertEquals("false", body["store"].toString())
        assertEquals("true", body["stream"].toString())
        assertEquals(setOf("model", "instructions", "input", "store", "stream", "reasoning"), body.keys)
        assertEquals(listOf("user", "assistant", "user", "assistant", "user"), body["input"]!!.jsonArray.map { it.jsonObject["role"]!!.jsonPrimitive.content })
    }

    @Test fun `사진은 JPEG 주소로 보낸다`() = runBlocking {
        brain().see(pet, "이것 봐!", byteArrayOf(1, 2, 3), 10)
        val parts = Json.parseToJsonElement(hits.last().body).jsonObject["input"]!!.jsonArray.last().jsonObject["content"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("input_text", "input_image"), parts.map { it["type"]!!.jsonPrimitive.content })
        assertEquals("data:image/jpeg;base64,AQID", parts[1]["image_url"]!!.jsonPrimitive.content)
    }

    @Test fun `토큰을 거절당하면 새 토큰으로 다시 한다`() = runBlocking {
        respond = { if (it.headers["authorization"] == "Bearer access-1") 401 to "{}" else 200 to sse(GOOD) }
        assertEquals("맛있겠다냥", brain("gpt-b").reply(pet, "안녕").say)
        assertNotEquals("access-1", link()["access"]!!.jsonPrimitive.content)
    }

    private fun talkFails(expected: String, reply: Pair<Int, String>) {
        respond = { reply }
        fails(expected) { brain("gpt-a").reply(pet, "안녕") }
    }

    @Test fun `한도 초과`() = talkFails("한도", 429 to """{"error":{"code":"subscription_sharing_usage_limit_exceeded"}}""")
    @Test fun `답하는 중에 한도 초과`() = talkFails("한도", 200 to "data: {\"type\":\"response.failed\",\"response\":{\"error\":{\"code\":\"subscription_sharing_usage_limit_exceeded\"}}}\n\n")
    @Test fun `중간에 끊긴 응답`() = talkFails("인터넷", 200 to sse(GOOD).substringBefore("data: {\"type\":\"response.completed\""))
    @Test fun `아무 말도 없는 응답`() = talkFails("다시 말을", 200 to sse("{}"))

    @Test fun `JSON을 잊고 말만 해도 그 말을 쓴다`() = runBlocking {
        respond = { 200 to sse("안녕, 기다렸어!") }
        assertEquals("안녕, 기다렸어!", brain("gpt-a").reply(pet, "안녕").say)
    }

    @Test fun `완성된 말풍선부터 차례로 나온다`() = runBlocking {
        respond = { 200 to sse("""{"mood":"SHY","act":"NOD","say":["그 \"딸기\" 말이지?","나 아직 기억해","셋째","넷째"],"deed":"GO_OUT","thought":"딸기 먹고 싶다","remember":null,"forget":null,"plan":{"what":"면접","day":"2026-12-30"},"owner_name":null}""") }
        val early = mutableListOf<PetReply>()
        val r = brain("gpt-a").reply(pet, "딸기 기억나?") { early += it }
        assertEquals(listOf("그 \"딸기\" 말이지?", "나 아직 기억해", "셋째"), early.map { it.say })
        assertEquals(early.map { it.say }, r.says)
        assertEquals(Mood.SHY, early.first().mood)
        assertEquals(Deed.GO_OUT, r.deed)
        assertEquals(Plan("면접", "2026-12-30"), r.plan)
    }

    @Test fun `생각 깊이를 못 고르는 모델이면 빼고 다시 묻는다`() = runBlocking {
        respond = { if ("\"reasoning\"" in it.body) 400 to """{"error":{"code":"unsupported_parameter","param":"reasoning.effort"}}""" else 200 to sse(GOOD) }
        val b = brain("gpt-old")
        assertEquals("맛있겠다냥", b.reply(pet, "안녕").say)
        val before = hits.size
        b.reply(pet, "안녕")
        assertEquals("다음부터는 한 번에 묻는다", before + 1, hits.size)
    }

    @Test fun `서버가 잠깐 바쁘면 한 번 더 묻는다`() = runBlocking {
        var n = 0
        respond = { if (n++ == 0) 503 to "{}" else 200 to sse(GOOD) }
        assertEquals("맛있겠다냥", brain("gpt-a").reply(pet, "안녕").say)
    }

    private companion object {
        const val GOOD = "```json\n{\"say\":\"맛있겠다냥\",\"mood\":\"EXCITED\",\"act\":\"HOP\",\"remember\":null,\"owner_name\":null}\n```"

        fun b64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
        fun parse(form: String) = form.split("&").associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        fun sse(text: String) = text.chunked(9).joinToString("") { "event: x\ndata: {\"type\":\"response.output_text.delta\",\"delta\":${Json.encodeToString(kotlinx.serialization.serializer<String>(), it)}}\n\n" } +
            "data: {\"type\":\"response.completed\",\"response\":{}}\n\n"
    }
}
