package com.kokomasoft.mongle.core

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** AI 답변 신고를 개발자에게 보낸다. 받는 쪽은 `{"ok":true}`로 답해야 한다. 만드는 법은 docs/report-inbox.md. */
object Reports {
    private val OK = Regex("\"ok\"\\s*:\\s*true")

    fun send(url: String, note: String): Boolean = try {
        var c = open(url)
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.outputStream.use { it.write(note.encodeToByteArray()) }
        // Google Apps Script는 받은 뒤 답을 다른 주소에 두고 그리로 가라고 한다.
        val next = c.getHeaderField("Location")
        if (c.responseCode in 301..303 && next != null) { c.disconnect(); c = open(URL(URL(url), next).toString()) }
        // 로그인 화면 같은 엉뚱한 200을 성공으로 여기지 않게 답까지 읽는다.
        try { c.responseCode == 200 && OK.containsMatchIn(c.inputStream.bufferedReader().readText()) } finally { c.disconnect() }
    } catch (e: IOException) {
        false
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        instanceFollowRedirects = false
    }
}
