package com.kokomasoft.mongle.ai

import com.kokomasoft.mongle.core.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * Claude로 생각하는 두뇌. 말과 함께 표정, 몸짓, 기억할 사실을 정해진 JSON으로 받는다.
 *
 * 공식 Java SDK는 jar가 58MB라 앱에 넣기에 너무 커서, 쓰는 엔드포인트 하나만 직접 호출한다.
 */
class ClaudeBrain(
    private val apiKey: String,
    private val model: String,
    private val endpoint: String = "https://api.anthropic.com/v1/messages",
) : Thinker() {

    override val modelName get() = model

    override suspend fun ask(system: String, talk: List<Turn>, shape: Shape, partial: (String) -> Unit): JsonObject {
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", 8000)
            put("system", system)
            putJsonArray("messages") { talk.forEach { add(message(it)) } }
            putJsonObject("output_config") {
                put("effort", "low")
                putJsonObject("format") {
                    put("type", "json_schema")
                    put("schema", shape.schema)
                }
            }
            if (supportsFallback) put("fallbacks", "default")
        }.toString()

        // 스키마를 못 맞춘 응답은 버리고 한 번만 다시 묻는다.
        repeat(2) {
            val response = post(body)
            when (response.text("stop_reason")) {
                "end_turn" -> {
                    val text = response["content"]?.jsonArray.orEmpty()
                        .map { it.jsonObject }
                        .lastOrNull { it.text("type") == "text" }
                        ?.text("text")
                    val parsed = text?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
                    if (parsed != null) return parsed
                }
                "refusal" -> throw BrainException(tr("그 이야기는 대답하기 어렵대요. 다른 이야기를 해 볼까요?"))
            }
        }
        throw BrainException(PetPrompt.NO_WORDS)
    }

    /** Haiku 계열은 서버 쪽 대체 모델 기능이 없다. */
    private val supportsFallback get() = !model.startsWith("claude-haiku")

    private suspend fun post(body: String): JsonObject = withContext(Dispatchers.IO) {
        try {
            val c = URL(endpoint).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 10_000
                c.readTimeout = 60_000
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setRequestProperty("x-api-key", apiKey)
                c.setRequestProperty("anthropic-version", "2026-10-21")
                if (supportsFallback) c.setRequestProperty("anthropic-beta", "server-side-fallback-2026-07-01")
                c.outputStream.use { it.write(body.toByteArray()) }
                when (val code = c.responseCode) {
                    200 -> Json.parseToJsonElement(c.inputStream.bufferedReader().readText()).jsonObject
                    401, 403 -> throw BrainException(tr("API 키가 맞지 않아요. 설정에서 확인해 주세요."))
                    429 -> throw BrainException(tr("지금은 말을 너무 많이 했어요. 잠시 뒤에 다시 불러 주세요."))
                    in 500..599 -> throw BrainException(tr("Claude 서버가 바빠요. 잠시 뒤에 다시 불러 주세요."), passing = true)
                    else -> throw BrainException(tr("Claude 연결에 문제가 있어요. (오류 {0})", code))
                }
            } finally {
                c.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: BrainException) {
            throw e
        } catch (e: IOException) {
            throw BrainException(tr("인터넷 연결이 끊겼어요. 연결을 확인해 주세요."), e, passing = true)
        } catch (e: IllegalArgumentException) {
            // 깨진 JSON이나 헤더에 넣을 수 없는 키
            throw BrainException(tr("Claude 응답을 읽지 못했어요. API 키를 다시 확인해 주세요."), e)
        }
    }

    private companion object {
        fun message(t: Turn) = buildJsonObject {
            put("role", if (t.fromPet) "assistant" else "user")
            if (t.image == null) put("content", t.text)
            else putJsonArray("content") {
                add(buildJsonObject {
                    put("type", "image")
                    putJsonObject("source") { put("type", "base64"); put("media_type", "image/jpeg"); put("data", Base64.getEncoder().encodeToString(t.image)) }
                })
                add(buildJsonObject { put("type", "text"); put("text", t.text) })
            }
        }
    }
}
