package com.kokomasoft.mongle.core

import com.kokomasoft.mongle.port.formatDay
import com.kokomasoft.mongle.port.langFile
import kotlin.concurrent.Volatile


/**
 * 앱이 말하는 언어. 한국어가 원문이고, 나머지는 resources/lang/[tag].tsv에 "원문<탭>번역"으로 들어 있다.
 * [stop]은 문장 끝 부호, [date]는 월과 일을 적는 순서, [english]는 AI에게 알려 줄 때 쓰는 이름이다.
 */
enum class Lang(val tag: String, val label: String, val english: String, val date: String, val stop: String = ".") {
    KO("ko", "한국어", "Korean", "M월 d일"),
    EN("en", "English", "English", "MMM d"),
    JA("ja", "日本語", "Japanese", "M月d日", "。"),
    ZH_CN("zh-CN", "简体中文", "Simplified Chinese", "M月d日", "。"),
    ZH_TW("zh-TW", "繁體中文", "Traditional Chinese (Taiwan)", "M月d日", "。"),
    FR("fr", "Français", "French", "d MMM"),
    DE("de", "Deutsch", "German", "d. MMM"),
    ES("es", "Español", "Spanish", "d MMM"),
    IT("it", "Italiano", "Italian", "d MMM"),
    PT("pt-BR", "Português (Brasil)", "Brazilian Portuguese", "d MMM"),
    RU("ru", "Русский", "Russian", "d MMM"),
    TR("tr", "Türkçe", "Turkish", "d MMM"),
    ID("id", "Bahasa Indonesia", "Indonesian", "d MMM"),
    VI("vi", "Tiếng Việt", "Vietnamese", "d/M"),
    TH("th", "ไทย", "Thai", "d MMM", ""),
    HI("hi", "हिन्दी", "Hindi", "d MMM", "।"),
    ;

    /** 띄어쓰기로 낱말을 나누지 않는 언어. */
    val dense get() = this == JA || this == ZH_CN || this == ZH_TW || this == TH

    /** 한 글자가 넓은 언어. 이름 길이처럼 글자 수로 재는 곳에서 쓴다. */
    val wide get() = this == KO || this == JA || this == ZH_CN || this == ZH_TW

    companion object {
        /** 폰에서 고른 언어를 순서대로 보고 처음 맞는 것. 하나도 없으면 영어다. */
        fun of(tags: List<String>): Lang = tags.firstNotNullOfOrNull(::one) ?: EN

        private fun one(tag: String): Lang? {
            val parts = tag.replace('_', '-').split('-')
            val language = parts[0].lowercase()
            val script = parts.drop(1).firstOrNull { it.length == 4 && it.all(Char::isLetter) }
            return when (language) {
                "zh" -> if (script.equals("Hant", true) || script == null && parts.drop(1).any { it.uppercase() in setOf("TW", "HK", "MO") }) ZH_TW else ZH_CN
                "in" -> ID
                else -> entries.firstOrNull { it.tag.substringBefore('-') == language }
            }
        }
    }
}

object Words {
    @Volatile private var table: Map<String, String> = emptyMap()

    @Volatile var lang: Lang = Lang.KO
        set(value) {
            if (value == field) return
            table = read(value)
            field = value
        }

    val korean get() = lang == Lang.KO

    /** 원문에 없는 열쇠(@로 시작)는 한국어에도 값이 없으므로 null. */
    fun find(key: String): String? = table[key]

    fun read(lang: Lang): Map<String, String> {
        if (lang == Lang.KO) return emptyMap()
        return langFile(lang.tag).orEmpty().lineSequence().filter { '\t' in it }
            .associate { it.substringBefore('\t').replace("\\n", "\n") to it.substringAfter('\t').replace("\\n", "\n") }
    }

    /** "2026-12-28"처럼 적어 둔 날. 읽을 수 없으면 그대로 보여 준다. */
    fun monthDay(day: String): String = Day.parse(day)?.let(::monthDay) ?: day

    fun monthDay(day: Day): String = formatDay(day, lang.date, lang.tag)
}

private val HOLE = Regex("""\{(\d)\}""")

/** 화면에 보이는 말은 모두 이 함수를 지난다. [ko]가 원문이자 열쇠이고, {0} {1} 자리에 [args]가 차례로 들어간다. */
fun tr(ko: String, vararg args: Any?): String {
    val line = Words.find(ko) ?: ko
    return if (args.isEmpty()) line else HOLE.replace(line) { args.getOrNull(it.groupValues[1].toInt())?.toString().orEmpty() }
}
