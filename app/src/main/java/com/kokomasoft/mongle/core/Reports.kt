package com.kokomasoft.mongle.core

import com.kokomasoft.mongle.port.NetException
import com.kokomasoft.mongle.port.http

/** AI 답변 신고를 개발자에게 보낸다. 받는 쪽은 `{"ok":true}`로 답해야 한다. 만드는 법은 docs/report-inbox.md. */
object Reports {
    private val OK = Regex("\"ok\"\\s*:\\s*true")

    fun send(url: String, note: String): Boolean = try {
        var got = http(url, mapOf("Content-Type" to "application/json; charset=utf-8"), note, readTimeout = 20_000)
        // Google Apps Script는 받은 뒤 답을 다른 주소에 두고 그리로 가라고 한다.
        val next = got.location
        if (got.status in 301..303 && next != null) got = http(resolve(url, next), readTimeout = 20_000)
        // 로그인 화면 같은 엉뚱한 200을 성공으로 여기지 않게 답까지 읽는다.
        got.status == 200 && OK.containsMatchIn(got.text)
    } catch (e: NetException) {
        false
    }

    /** "/echo"처럼 앞을 줄인 주소는 [from]과 같은 곳으로 읽는다. */
    private fun resolve(from: String, next: String): String {
        if ("://" in next) return next
        val host = from.substringBefore("://") + "://" + from.substringAfter("://").substringBefore("/")
        return if (next.startsWith("/")) host + next else from.substringBeforeLast("/") + "/" + next
    }
}
