package com.kokomasoft.mongle.ai

import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.io.IOException
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.UUID

/** 기기에 암호화해 두는 ChatGPT 연결 정보. */
@Serializable
data class ChatGptLink(
    /** 이 기기를 가리키는 고정 값. 연결을 끊어도 그대로 둔다. */
    val hostId: String,
    /** 처음 로그인할 때 OpenAI가 이 앱에 발급하는 번호. 같은 계정으로 다시 로그인할 때 쓴다. */
    val clientId: String? = null,
    val subject: String? = null,
    val email: String? = null,
    val access: String? = null,
    val refresh: String? = null,
    val expiresAt: Long = 0,
    /** 다시 로그인할 때 계정을 고르는 단계를 건너뛰게 해 준다. 연결을 끊으면 지운다. */
    val idToken: String? = null,
    /** 로그인은 했지만 플랜 사용을 허용하지 않아 다시 물어봐야 한다. */
    val needsConsent: Boolean = false,
) {
    val connected get() = access != null && refresh != null
}

/**
 * ChatGPT 구독으로 로그인한다(Sign in with ChatGPT의 플랜 사용 기능).
 *
 * 브라우저에서 로그인하면 OpenAI가 127.0.0.1로 결과를 돌려주고, 여기서 잠깐 연 소켓이 그걸 받는다.
 * 비밀번호는 앱을 거치지 않는다. 규격: https://developers.openai.com/siwc/token-sharing-open-source/sign-in
 */
class ChatGptAuth(
    private val load: () -> String?,
    private val save: (String) -> Unit,
    private val issuer: String = "https://auth.openai.com",
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()

    private fun link(): ChatGptLink = load()?.let { runCatching { json.decodeFromString<ChatGptLink>(it) }.getOrNull() }
        ?: ChatGptLink("urn:uuid:${UUID.randomUUID()}").also(::store)

    private fun store(link: ChatGptLink) = save(json.encodeToString(link))

    val connected: Boolean get() = load() != null && link().connected
    val email: String? get() = if (load() == null) null else link().email

    /** [openBrowser]로 로그인 화면을 띄우고 돌아올 때까지 기다린다. 취소하면 소켓도 닫힌다. [fresh]면 전에 쓰던 계정을 잊고 처음부터 연결한다. */
    suspend fun signIn(fresh: Boolean = false, openBrowser: suspend (String) -> Unit, returned: suspend () -> Unit) = withContext(Dispatchers.IO) {
        lock.withLock {
            val old = link().let { if (fresh) ChatGptLink(it.hostId) else it }
            val config = discover()
            val state = random()
            val nonce = random()
            val verifier = random()
            ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { server ->
                val redirect = "http://127.0.0.1:${server.localPort}$CALLBACK"
                val query = buildMap {
                    put("client_id", old.clientId ?: "dynamic_agent_client")
                    if (old.clientId == null) put("agent_name_hint", "Mongle")
                    put("ext_agent_host_id", old.hostId)
                    old.email?.let { put("login_hint", it) }
                    old.idToken?.let { put("id_token_hint", it) }
                    if (old.needsConsent) put("prompt", "consent")
                    put("response_type", "code")
                    put("redirect_uri", redirect)
                    put("scope", SCOPES)
                    put("resource", RESOURCE)
                    put("state", state)
                    put("nonce", nonce)
                    put("code_challenge_method", "S256")
                    put("code_challenge", b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray())))
                }
                openBrowser("${config.authorize}?${form(query)}")
                val back = waitForCallback(server, state)
                returned()

                if (back["error"] != null) throw BrainException(tr("ChatGPT 연결을 취소했어요."))
                val code = back["code"]
                val clientId = back["client_id"] ?: old.clientId
                if (code == null || clientId == null || (old.clientId != null && clientId != old.clientId)) {
                    throw BrainException(tr("ChatGPT 연결을 마치지 못했어요. 다시 시도해 주세요."))
                }
                // 코드 교환이 실패해도 같은 앱이 두 번 등록되지 않게 먼저 적어 둔다.
                store(old.copy(clientId = clientId))

                val token = post(
                    config.token,
                    mapOf("grant_type" to "authorization_code", "client_id" to clientId, "code" to code, "code_verifier" to verifier, "redirect_uri" to redirect, "resource" to RESOURCE),
                )
                val who = verify(token.text("id_token"), config, clientId, nonce)
                val subject = who.text("sub")
                if (old.subject != null && old.subject != subject) throw BrainException(tr("전에 연결한 계정과 달라요. 계정을 바꾸려면 '새로 연결하기'를 눌러 주세요."))
                val known = old.copy(clientId = clientId, subject = subject, email = who.text("email"))
                if ("chatgpt.tokens.use.direct" !in token.text("scope").orEmpty().split(" ")) {
                    store(known.copy(access = null, refresh = null, needsConsent = true))
                    throw BrainException(tr("로그인은 됐지만 플랜 사용이 허용되지 않았어요. 다시 눌러 허용해 주세요."))
                }
                store(known.with(token))
            }
        }
    }

    /** 바로 쓸 수 있는 토큰. 만료가 가까우면 새로 받는다. */
    suspend fun token(): String = withContext(Dispatchers.IO) {
        lock.withLock {
            val old = link()
            val refresh = old.refresh ?: throw BrainException(EXPIRED)
            if (old.access != null && old.expiresAt - now() > 60_000) return@withLock old.access
            val config = discover()
            val token = try {
                post(config.token, mapOf("grant_type" to "refresh_token", "client_id" to old.clientId!!, "refresh_token" to refresh, "resource" to RESOURCE))
            } catch (e: TokenRejected) {
                if (e.code !in DEAD_GRANT) throw e.shown()
                store(old.copy(access = null, refresh = null, expiresAt = 0))
                throw BrainException(EXPIRED)
            }
            old.with(token).also(::store).access!!
        }
    }

    /** 서버가 [token]을 거절했을 때. 다음 [token] 호출에서 새로 받게 한다. */
    suspend fun reject(token: String) = lock.withLock {
        val l = link()
        if (l.access == token) store(l.copy(expiresAt = 0))
    }

    /** 기기에서 지우고 OpenAI 쪽 연결도 끊는다. 서버까지 끊겼으면 true. */
    suspend fun signOut(): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val old = link()
            val refresh = old.refresh ?: return@withLock true
            try {
                revoke(old.clientId!!, refresh)
            } finally {
                // 앱 번호와 계정은 남겨, 다시 로그인할 때 같은 앱이 두 번 등록되지 않게 한다.
                store(ChatGptLink(old.hostId, old.clientId, old.subject, old.email))
            }
        }
    }

    /** 인터넷이 끊겼거나 서버가 아프면 잠깐씩 쉬며 세 번까지 해 본다. */
    private suspend fun revoke(clientId: String, refresh: String): Boolean {
        for (wait in longArrayOf(400, 1_200, 0)) {
            try {
                val url = discover().revoke ?: return false
                val c = open(url, mapOf("token" to refresh, "token_type_hint" to "refresh_token", "client_id" to clientId))
                val code = try { c.responseCode } finally { c.disconnect() }
                if (code == 200) return true
                if (code < 500) return false
            } catch (e: IOException) {
                // 다시 해 본다.
            } catch (e: BrainException) {
                // 다시 해 본다.
            }
            delay(wait)
        }
        return false
    }

    private fun ChatGptLink.with(token: JsonObject): ChatGptLink {
        val life = (token["expires_in"] as? JsonPrimitive)?.longOrNull
        val access = token.text("access_token")
        val next = token.text("refresh_token")
        if (life == null || access == null || next == null) throw BrainException(tr("ChatGPT 응답을 읽지 못했어요. 다시 연결해 주세요."))
        return copy(access = access, refresh = next, expiresAt = now() + life * 1000, idToken = token.text("id_token") ?: idToken, needsConsent = false)
    }

    // --- 브라우저가 돌아오는 곳

    private suspend fun waitForCallback(server: ServerSocket, state: String): Map<String, String> {
        server.soTimeout = 500
        val deadline = System.nanoTime() + 10 * 60 * 1_000_000_000L
        while (System.nanoTime() < deadline) {
            currentCoroutineContext().ensureActive()
            val socket = try { server.accept() } catch (e: SocketTimeoutException) { continue }
            // 로그인과 상관없는 접속이나 state가 다른 접속은 무시하고 계속 기다린다.
            val query = try { socket.use { answer(it, state) } } catch (e: IOException) { null }
            if (query != null) return query
        }
        throw BrainException(tr("로그인을 너무 오래 기다렸어요. 다시 시도해 주세요."))
    }

    private fun answer(socket: java.net.Socket, state: String): Map<String, String>? {
        socket.soTimeout = 5_000
        val reader = socket.getInputStream().bufferedReader()
        val first = reader.readLine() ?: return null
        while (!reader.readLine().isNullOrEmpty()) Unit
        val (method, target) = first.split(" ").let { it[0] to it.getOrElse(1) { "" } }
        val query = target.substringAfter("?", "").split("&").filter { "=" in it }
            .associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        val ours = method == "GET" && target.substringBefore("?") == CALLBACK &&
            MessageDigest.isEqual(query["state"].orEmpty().toByteArray(), state.toByteArray())
        val page = if (ours) DONE_PAGE else "Not found"
        val body = page.toByteArray()
        socket.getOutputStream().run {
            write(
                ("HTTP/1.1 ${if (ours) "200 OK" else "404 Not Found"}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\n" +
                    "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n").toByteArray(),
            )
            write(body)
            flush()
        }
        return query.takeIf { ours }
    }

    // --- OpenAI 인증 서버

    private class Config(val authorize: String, val token: String, val keys: String, val revoke: String?)

    private var config: Config? = null

    private fun discover(): Config = config ?: get("$issuer/.well-known/openid-configuration").let { d ->
        fun url(key: String) = d.text(key)?.takeIf { it.startsWith("$issuer/") }
        val bad = { throw BrainException(tr("ChatGPT 로그인 서버를 확인하지 못했어요.")) }
        if (d.text("issuer") != issuer) bad()
        Config(url("authorization_endpoint") ?: bad(), url("token_endpoint") ?: bad(), url("jwks_uri") ?: bad(), url("revocation_endpoint"))
    }.also { config = it }

    /** 로그인한 사람의 신분증(ID 토큰)이 OpenAI가 이 앱과 이 시도에 발급한 것인지 확인한다. */
    private fun verify(idToken: String?, config: Config, clientId: String, nonce: String): JsonObject {
        val parts = idToken?.split(".")?.takeIf { it.size == 3 } ?: throw BrainException(BAD_ID)
        try {
            val head = json.parseToJsonElement(unb64(parts[0]).decodeToString()).jsonObject
            val body = json.parseToJsonElement(unb64(parts[1]).decodeToString()).jsonObject
            val key = (get(config.keys)["keys"] as? JsonArray).orEmpty().map { it.jsonObject }
                .firstOrNull { it.text("kid") == head.text("kid") && it.text("kty") == "RSA" } ?: throw BrainException(BAD_ID)
            fun number(name: String) = BigInteger(1, unb64(key.text(name).orEmpty()))
            val signed = Signature.getInstance("SHA256withRSA").run {
                initVerify(KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(number("n"), number("e"))))
                update("${parts[0]}.${parts[1]}".toByteArray())
                verify(unb64(parts[2]))
            }
            val audience = when (val a = body["aud"]) {
                is JsonArray -> a.map { (it as? JsonPrimitive)?.contentOrNull }
                is JsonPrimitive -> listOf(a.contentOrNull)
                else -> emptyList()
            }
            val expires = (body["exp"] as? JsonPrimitive)?.longOrNull ?: 0
            val ok = signed && head.text("alg") == "RS256" && body.text("iss") == issuer && clientId in audience &&
                (audience.size == 1 || body.text("azp") == clientId) && body.text("nonce") == nonce &&
                expires * 1000 > now() - 5_000 && !body.text("sub").isNullOrEmpty()
            if (!ok) throw BrainException(BAD_ID)
            return body
        } catch (e: GeneralSecurityException) {
            throw BrainException(BAD_ID, e)
        } catch (e: IllegalArgumentException) {
            throw BrainException(BAD_ID, e)
        }
    }

    private class TokenRejected(val code: String?, val status: Int) : Exception() {
        fun shown() = BrainException(if (status >= 500 || status == 429) tr("ChatGPT 서버가 바빠요. 잠시 뒤에 다시 시도해 주세요.") else tr("ChatGPT 연결에 문제가 있어요. ({0})", code ?: status))
    }

    private fun open(url: String, fields: Map<String, String>?): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 30_000
        instanceFollowRedirects = false
        setRequestProperty("Accept", "application/json")
        if (fields != null) {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            outputStream.use { it.write(form(fields).toByteArray()) }
        }
    }

    private fun fetch(url: String, fields: Map<String, String>?): JsonObject = try {
        val c = open(url, fields)
        try {
            val code = c.responseCode
            val text = (if (code == 200) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
            val body = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            if (code != 200) throw TokenRejected(body?.text("error") ?: (body?.get("error") as? JsonObject)?.text("code"), code)
            body ?: throw BrainException(tr("ChatGPT 응답을 읽지 못했어요. 다시 시도해 주세요."))
        } finally {
            c.disconnect()
        }
    } catch (e: IOException) {
        throw BrainException(tr("인터넷 연결을 확인해 주세요."), e)
    }

    private fun get(url: String) = try { fetch(url, null) } catch (e: TokenRejected) { throw e.shown() }

    /** 갱신할 때만 거절 이유를 구분해야 하므로, 로그인 중의 거절은 바로 보여 줄 오류로 바꾼다. */
    private fun post(url: String, fields: Map<String, String>): JsonObject = try {
        fetch(url, fields)
    } catch (e: TokenRejected) {
        throw if (fields["grant_type"] == "refresh_token") e else e.shown()
    }

    private fun random() = b64(ByteArray(32).also(SecureRandom()::nextBytes))

    private companion object {
        const val RESOURCE = "https://api.openai.com/v1"
        const val SCOPES = "openid profile email offline_access resource.invoke chatgpt.tokens.use.direct"
        const val CALLBACK = "/auth/callback"
        val EXPIRED get() = tr("ChatGPT 연결이 끝났어요. 설정에서 다시 연결해 주세요.")
        val BAD_ID get() = tr("ChatGPT 계정을 확인하지 못했어요. 다시 연결해 주세요.")
        val DEAD_GRANT = setOf("invalid_grant", "invalid_refresh_token", "token_expired", "refresh_token_expired", "refresh_token_invalidated", "refresh_token_reused")
        val DONE_PAGE get() = "<!doctype html><html lang=${Words.lang.tag}><meta charset=utf-8><meta name=viewport content='width=device-width'><title>${tr("몽글")}</title>" +
            "<body style='font:18px sans-serif;text-align:center;padding:30vh 24px;background:#fff0e3;color:#5b3a35'>${tr("몽글로 돌아가면 연결이 마무리돼요.")}<br>${tr("이 창은 닫아도 괜찮아요.")}" +
            "<script>history.replaceState(null,'','/done')</script>"

        fun b64(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        fun unb64(text: String): ByteArray = Base64.getUrlDecoder().decode(text)
        fun form(fields: Map<String, String>) = fields.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
    }
}
