package com.kokomasoft.mongle.ai

import com.kokomasoft.mongle.core.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

data class GptModel(val slug: String, val name: String)

/**
 * 사용자의 ChatGPT 구독으로 생각하는 두뇌.
 *
 * 구독으로 보내는 요청은 받는 옵션이 적고(max_output_tokens 등은 거절) 구조화 출력 지원이 문서에 없어서,
 * JSON 모양은 말로 부탁하고 느슨하게 읽는다. 답이 흘러나오는 대로 첫 말풍선부터 보여 준다.
 * 제한: https://developers.openai.com/siwc/token-sharing-open-source/preview-limitations
 */
class ChatGptBrain(
    private val auth: ChatGptAuth,
    /** 고른 모델이 없으면 계정에서 쓸 수 있는 첫 모델을 쓴다. */
    private val model: String?,
    private val base: String = "https://api.openai.com/v1",
) : Thinker() {
    @Volatile
    override var modelName: String? = model
        private set


    suspend fun models(): List<GptModel> = authorized { token ->
        val c = open("$base/models", token)
        try {
            if (c.responseCode != 200) throw failure(c)
            val list = Json.parseToJsonElement(c.inputStream.bufferedReader().readText()).jsonObject["models"] as? JsonArray
            list.orEmpty().map { it.jsonObject }.filter { it.text("visibility") == "list" }
                .mapNotNull { m -> m.text("slug")?.let { GptModel(it, m.text("display_name") ?: it) } }
        } finally {
            c.disconnect()
        }
    }

    override suspend fun ask(system: String, talk: List<Turn>, shape: Shape, partial: (String) -> Unit): JsonObject {
        val slug = model ?: models().firstOrNull()?.slug ?: throw BrainException(tr("이 ChatGPT 계정에서 쓸 수 있는 모델이 없어요."))
        modelName = slug
        fun body(quick: Boolean) = buildJsonObject {
            put("model", slug)
            put("instructions", "$system\n\n# 답의 모양\n아래 모양의 JSON 객체 하나만, 적힌 순서대로 쓴다. 코드 블록이나 다른 글은 붙이지 않는다.\n${shape.words}")
            putJsonArray("input") { talk.forEach { add(message(it)) } }
            put("store", false)
            put("stream", true)
            // 짧은 대화에 오래 고민하면 살아 있는 느낌이 사라진다.
            if (quick) putJsonObject("reasoning") { put("effort", "low") }
        }.toString()

        // 말이 하나도 안 담겨 왔으면 한 번만 다시 묻는다.
        repeat(2) {
            val text = try {
                authorized { token -> stream(token, body(slug !in slow), partial) }
            } catch (e: Unsupported) {
                if (slug in slow) throw e.shown()
                slow += slug
                try { authorized { token -> stream(token, body(false), partial) } } catch (e: Unsupported) { throw e.shown() }
            }
            (PetPrompt.objectIn(text) ?: PetPrompt.salvage(text).takeIf { shape == Shape.REPLY })?.let { return it }
        }
        throw BrainException(PetPrompt.NO_WORDS)
    }

    private fun stream(token: String, body: String, partial: (String) -> Unit): String {
        val c = open("$base/responses", token)
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Accept", "text/event-stream")
            c.outputStream.use { it.write(body.toByteArray()) }
            if (c.responseCode != 200) throw failure(c)
            val said = StringBuilder()
            c.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val event = Json.parseToJsonElement(data).jsonObject
                    when (event.text("type")) {
                        "response.output_text.delta" -> { said.append(event.text("delta").orEmpty()); partial(said.toString()) }
                        "response.completed" -> return said.toString()
                        "response.failed" -> throw explain(event["response"] as? JsonObject, 200)
                        "error" -> throw explain(event, 200)
                        "response.incomplete" -> throw BrainException(tr("말을 하다가 멈췄어요. 다시 말을 걸어 주세요."))
                    }
                }
            }
            throw IOException("response.completed 없이 끝남")
        } finally {
            c.disconnect()
        }
    }

    /** 이 모델이 받지 않는 옵션을 보냈다. */
    private class Unsupported(val what: String) : Exception() {
        fun shown() = BrainException(tr("ChatGPT가 이 앱의 요청을 받지 않았어요. 설정에서 다른 모델을 골라 보세요. ({0})", what))
    }

    private class Unauthorized : Exception()

    /** 토큰을 거절당하면 새 토큰으로 한 번만 다시 해 본다. */
    private suspend fun <T> authorized(work: (String) -> T): T = withContext(Dispatchers.IO) {
        try {
            val first = auth.token()
            try {
                work(first)
            } catch (e: Unauthorized) {
                auth.reject(first)
                work(auth.token())
            }
        } catch (e: Unauthorized) {
            throw BrainException(tr("ChatGPT가 연결을 받아 주지 않아요. 설정에서 다시 연결해 주세요."), e)
        } catch (e: IOException) {
            throw BrainException(tr("인터넷 연결이 끊겼어요. 연결을 확인해 주세요."), e, passing = true)
        } catch (e: IllegalArgumentException) {
            throw BrainException(tr("ChatGPT 응답을 읽지 못했어요. 다시 말을 걸어 주세요."), e)
        }
    }

    private fun open(url: String, token: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 90_000
        instanceFollowRedirects = false
        setRequestProperty("Authorization", "Bearer $token")
    }

    private fun failure(c: HttpURLConnection): Exception {
        val text = c.errorStream?.bufferedReader()?.readText().orEmpty()
        return explain(runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull(), c.responseCode)
    }

    private fun explain(body: JsonObject?, status: Int): Exception {
        val error = (body?.get("error") as? JsonObject) ?: body
        val code = error?.text("code")
        return when {
            code == "subscription_sharing_usage_limit_exceeded" -> BrainException(tr("ChatGPT 사용 한도를 다 썼어요. 설정의 '사용량 관리'에서 확인해 주세요."), limit = true)
            code == "subscription_sharing_user_not_eligible" -> BrainException(tr("이 ChatGPT 계정은 플랜을 앱에서 쓸 수 없어요. Plus나 Pro가 필요해요."))
            code == "subscription_sharing_usage_unavailable" || code == "subscription_sharing_user_unavailable" -> BUSY
            code == "model_not_found" -> BrainException(tr("이 모델은 지금 쓸 수 없어요. 설정에서 다른 모델을 골라 주세요."))
            status == 401 -> Unauthorized()
            status == 400 -> Unsupported(listOfNotNull(code ?: tr("오류 400"), error?.text("param")).joinToString(", "))
            status == 403 -> BrainException(tr("이 계정이나 지역에서는 ChatGPT 플랜을 앱에서 쓸 수 없대요. ({0})", code ?: tr("오류 403")))
            status == 429 -> BrainException(tr("지금은 말을 너무 많이 했어요. 잠시 뒤에 다시 불러 주세요."))
            status >= 500 -> BUSY
            else -> BrainException(tr("ChatGPT 연결에 문제가 있어요. ({0})", code ?: tr("오류 {0}", status)))
        }
    }

    private companion object {
        val BUSY get() = BrainException(tr("ChatGPT 서버가 바빠요. 잠시 뒤에 다시 불러 주세요."), passing = true)

        fun message(t: Turn) = buildJsonObject {
            put("role", if (t.fromPet) "assistant" else "user")
            if (t.image == null) put("content", t.text)
            else putJsonArray("content") {
                add(buildJsonObject { put("type", "input_text"); put("text", t.text) })
                add(buildJsonObject { put("type", "input_image"); put("image_url", "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(t.image)) })
            }
        }

        /** 생각의 깊이를 고를 수 없는 모델. 앱이 켜져 있는 동안 기억한다. */
        val slow: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    }
}
