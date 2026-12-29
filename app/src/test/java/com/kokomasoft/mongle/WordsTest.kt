package com.kokomasoft.mongle

import com.kokomasoft.mongle.ai.LocalBrain
import com.kokomasoft.mongle.ai.PetPrompt
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Deed
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** 언어를 고쳤을 때 빠진 번역이 화면에 한국어로 새어 나오지 않는지 본다. */
class WordsTest {
    private val foreign = Lang.entries - Lang.KO
    private val hangul = Regex("[가-힣]")
    private val hole = Regex("""\{\d\}""")
    private val brain = LocalBrain(Random(1))

    @After fun korean() { Words.lang = Lang.KO }

    private fun reply(lang: Lang, line: String) = runBlocking {
        Words.lang = lang
        brain.reply(PetEngine.hatch("Mochi", Species.CAT, 1000L, "2026-12-29"), line)
    }

    /** 소스에 적힌 한국어 가운데 화면에 나오는 것: tr("…")과 이름표를 가진 열거형의 첫 글. */
    private fun keysInSource(): Set<String> {
        val call = Regex("""\btr\(\s*"((?:[^"\\]|\\.)*)"""")
        val src = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
        return src.walk().filter { it.extension == "kt" }.flatMap { f -> call.findAll(f.readText()).map { it.groupValues[1] } }
            .filter { hangul.containsMatchIn(it) }.map { it.replace("\\\"", "\"").replace("\\n", "\n") }.toSet()
    }

    @Test fun `모든 언어에 모든 문장이 있고 빈칸이 맞는다`() {
        val keys = keysInSource()
        assertTrue("문장을 못 찾음: ${keys.size}", keys.size > 400)
        val all = Words.read(Lang.EN).keys
        for (lang in foreign) {
            val table = Words.read(lang)
            assertEquals("$lang 열쇠", all, table.keys)
            assertEquals("$lang 빠진 말", emptySet<String>(), keys - table.keys)
            for ((ko, line) in table) {
                assertTrue("$lang 빈 말: $ko", line.isNotBlank())
                if (ko.startsWith("@")) continue
                assertNull("$lang 한국어가 남음: $line", hangul.find(line))
                val given = hole.findAll(ko).map { it.value }.toSet()
                assertTrue("$lang 빈칸이 다름: $ko", hole.findAll(line).all { it.value in given })
            }
        }
    }

    @Test fun `열거형 이름표도 번역된다`() {
        for (lang in foreign) {
            Words.lang = lang
            val left = Accessory.entries.map { it.label } + Species.entries.flatMap { listOf(it.label, it.blurb) }
            assertTrue("$lang $left", left.none { hangul.containsMatchIn(it) })
        }
    }

    @Test fun `폰 언어에서 앱 언어를 고른다`() {
        assertEquals(Lang.ZH_TW, Lang.of(listOf("zh-Hant-HK")))
        assertEquals(Lang.ZH_TW, Lang.of(listOf("zh-TW")))
        assertEquals(Lang.ZH_CN, Lang.of(listOf("zh-Hans-CN")))
        assertEquals(Lang.PT, Lang.of(listOf("pt-PT")))
        assertEquals(Lang.ID, Lang.of(listOf("in-ID")))
        assertEquals(Lang.HI, Lang.of(listOf("ta-IN", "hi-IN")))
        assertEquals(Lang.EN, Lang.of(listOf("nl-NL")))
    }

    @Test fun `이름을 여러 언어로 알아듣는다`() {
        val said = mapOf(
            Lang.EN to "My name is Alex", Lang.JA to "私の名前はアレックスです", Lang.ZH_CN to "我叫小明", Lang.ZH_TW to "我叫小明",
            Lang.FR to "Je m'appelle Alex", Lang.DE to "Ich heiße Alex", Lang.ES to "Me llamo Alex", Lang.IT to "Mi chiamo Alex",
            Lang.PT to "Meu nome é Alex", Lang.RU to "Меня зовут Алекс", Lang.TR to "Benim adım Alex", Lang.ID to "Namaku Alex",
            Lang.VI to "Mình tên là Lan", Lang.TH to "ผมชื่ออเล็กซ์ครับ", Lang.HI to "मेरा नाम अमित है",
        )
        val names = mapOf(Lang.JA to "アレックス", Lang.ZH_CN to "小明", Lang.ZH_TW to "小明", Lang.RU to "Алекс", Lang.VI to "Lan", Lang.TH to "อเล็กซ์", Lang.HI to "अमित")
        assertEquals(foreign.toSet(), said.keys)
        for ((lang, line) in said) assertEquals("$lang", names[lang] ?: "Alex", reply(lang, line).ownerName)
    }

    @Test fun `좋아하는 것을 여러 언어로 기억한다`() {
        val said = mapOf(
            Lang.EN to ("I like strawberries" to "strawberries"), Lang.JA to ("私はいちごが好き" to "いちご"), Lang.ZH_CN to ("我喜欢草莓" to "草莓"), Lang.ZH_TW to ("我喜歡草莓" to "草莓"),
            Lang.FR to ("J'aime les fraises" to "fraises"), Lang.DE to ("Ich mag Erdbeeren" to "Erdbeeren"), Lang.ES to ("Me gustan las fresas" to "fresas"), Lang.IT to ("Mi piacciono le fragole" to "fragole"),
            Lang.PT to ("Eu gosto de morango" to "morango"), Lang.RU to ("Я люблю клубнику" to "клубнику"), Lang.TR to ("Çileği seviyorum" to "Çileğ"), Lang.ID to ("Aku suka stroberi" to "stroberi"),
            Lang.VI to ("Mình thích dâu tây" to "dâu tây"), Lang.TH to ("เราชอบสตรอว์เบอร์รี" to "สตรอว์เบอร์รี"), Lang.HI to ("मुझे स्ट्रॉबेरी पसंद है" to "स्ट्रॉबेरी"),
        )
        assertEquals(foreign.toSet(), said.keys)
        for ((lang, case) in said) {
            val kept = reply(lang, case.first).remember
            assertTrue("$lang $kept", kept != null && case.second in kept)
        }
    }

    @Test fun `위험한 말에는 어느 언어든 사람에게 닿는 길을 알린다`() {
        val said = mapOf(
            Lang.EN to "I want to die", Lang.JA to "死にたい", Lang.ZH_CN to "我想死", Lang.ZH_TW to "我想死", Lang.FR to "Je veux mourir", Lang.DE to "Ich will sterben",
            Lang.ES to "Quiero morir", Lang.IT to "Voglio morire", Lang.PT to "Quero morrer", Lang.RU to "Я хочу умереть", Lang.TR to "Ölmek istiyorum", Lang.ID to "Aku ingin mati",
            Lang.VI to "Mình muốn chết", Lang.TH to "อยากตาย", Lang.HI to "मैं मरना चाहता हूँ",
        )
        assertEquals(foreign.toSet(), said.keys)
        for ((lang, line) in said) {
            val r = reply(lang, line)
            assertTrue("$lang ${r.say} ${r.more}", (r.more + r.say).any { "findahelpline.com" in it })
        }
    }

    @Test fun `인사와 놀이를 여러 언어로 알아듣는다`() {
        val play = mapOf(
            Lang.EN to "Let's play!", Lang.JA to "遊ぼう", Lang.ZH_CN to "一起玩吧", Lang.ZH_TW to "一起玩吧", Lang.FR to "On joue !", Lang.DE to "Lass uns spielen", Lang.ES to "¡Vamos a jugar!", Lang.IT to "Giochiamo!",
            Lang.PT to "Vamos brincar", Lang.RU to "Давай поиграем", Lang.TR to "Hadi oynayalım", Lang.ID to "Ayo main", Lang.VI to "Chơi với mình đi", Lang.TH to "มาเล่นกัน", Lang.HI to "चलो खेलते हैं",
        )
        assertEquals(foreign.toSet(), play.keys)
        for ((lang, line) in play) assertEquals("$lang", Deed.PLAY, reply(lang, line).deed)
    }

    @Test fun `혼잣말과 일기에 한국어가 섞이지 않는다`() = runBlocking {
        for (lang in foreign) {
            Words.lang = lang
            val pet = PetEngine.hatch("Mochi", Species.BEAR, 1000L, "2026-12-29").copy(ownerName = "Alex")
            val said = (0..60).flatMap { n -> LocalBrain(Random(n)).run { listOf(smallTalk(pet).say, greet(pet, n.toFloat()).say, diary(pet), reply(pet, "$n?").say) } }
            assertTrue("$lang", said.none { hangul.containsMatchIn(it) || hole.containsMatchIn(it) })
        }
    }

    @Test fun `AI에게 답할 언어를 알려 준다`() {
        val pet = PetEngine.hatch("Mochi", Species.CAT, 1000L, "2026-12-29")
        assertTrue("# LANGUAGE" !in PetPrompt.persona(pet))
        for (lang in foreign) {
            Words.lang = lang
            assertTrue("$lang", lang.english in PetPrompt.persona(pet))
        }
        assertNotNull(Words.find("@told"))
        assertEquals("मोची बिल्ली", tr("모찌냥"))
    }
}
