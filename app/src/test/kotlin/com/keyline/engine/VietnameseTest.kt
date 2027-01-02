package com.keyline.engine

import java.io.File
import java.io.StringWriter
import java.text.Normalizer
import kotlin.math.exp
import org.junit.Assert.*
import org.junit.Test

class VietnameseTest {
    private fun fixture() = LanguageModel(vietnamese = true).apply {
        loadBase("ban\t30\nbạn\t80\nbàn\t20\nchào\t100\nxin\t90\nơn\t40\ncảm\t40\n".reader())
        loadBigrams("chào\t100\tbạn\t100\nxin\t100\tchào\t100\ncảm\t100\tơn\t100\n".reader())
        loadTrigrams("xin\tchào\t100\tbạn\t100\n".reader())
    }

    private fun keys(word: String) = word.map { Decoder.Tap.key(it, Layout.ENGLISH)!! }

    @Test fun allVietnameseLettersHavePlainKeys() {
        assertEquals("Dang hoc tieng Viet", LanguageModel.plain("Đang học tiếng Việt"))
        val vowels = "aàáảãạăằắẳẵặâầấẩẫậeèéẻẽẹêềếểễệiìíỉĩịoòóỏõọôồốổỗộơờớởỡợuùúủũụưừứửữựyỳýỷỹỵđ"
        assertTrue(vowels.all { LanguageModel.letterOf(it) in 0..25 })
    }

    @Test fun decomposedUnicodeIsTheSameWordAndLearnsOnce() {
        val lm = fixture()
        val decomposed = Normalizer.normalize("bạn", Normalizer.Form.NFD)
        assertEquals(lm.find("bạn"), lm.find(decomposed))
        assertEquals("ban", LanguageModel.plain(decomposed))
        assertArrayEquals(LanguageModel.keyOf("bạn"), LanguageModel.keyOf(decomposed))
        val size = lm.size
        lm.learn(decomposed, "xin chào")
        assertEquals(size, lm.size)
        assertTrue(StringWriter().also(lm::writeUserData).toString().contains("b\tchào\tbạn\t1"))
    }

    @Test fun restoresTonesEvenWhenPlainFormIsAWord() {
        val decoder = Decoder(fixture(), TouchModel())
        val result = decoder.decode(keys("ban"), "chào", 8, 4)
        assertEquals("bạn", decoder.autocorrection(result)?.word)
    }

    @Test fun explicitToneIsKeptAtItsPosition() {
        val decoder = Decoder(fixture(), TouchModel())
        val result = decoder.decode(keys("bàn"), "chào", 8, 4)
        assertTrue(result.words.none { it.word == "bạn" })
        assertNull(decoder.autocorrection(result))
        assertEquals("bàn", result.literal)
    }

    @Test fun completionStartsAfterOneKey() {
        val decoder = Decoder(fixture(), TouchModel())
        assertTrue(decoder.decode(keys("c"), "xin", 8, 4).completions.any { it.word == "chào" })
    }

    @Test fun trigramBackoffIsNormalizedAndOverridesTheBigram() {
        val lm = fixture().apply {
            loadTrigrams("cảm\tchào\t100\tơn\t100\n".reader())
        }
        assertEquals("bạn", lm.predict("xin chào", 1).single())
        assertEquals("ơn", lm.predict("cảm chào", 1).single())
        for (prev in listOf("xin chào", "cảm chào", "chào", "unknown")) {
            val c = lm.context(prev)
            val sum = (0 until lm.size).sumOf { exp(c.seen[it] ?: (lm.logPrior(it) + c.rest)) }
            // Unigram intentionally reserves some probability for future learned words.
            assertTrue("$prev: $sum", sum in 0.84..1.0001)
        }
    }

    @Test fun learnedPairsBackUpRestoreAndUndoWithTwoSyllableContext() {
        val lm = fixture()
        repeat(20) { lm.learn("bàn", "xin chào") }
        assertEquals("bàn", lm.predict("chào", 1).single())
        val saved = StringWriter().also(lm::writeUserData).toString()
        val restored = fixture().apply { readUserData(saved.reader()) }
        assertEquals(lm.predict("xin chào", 3), restored.predict("xin chào", 3))
        repeat(20) { restored.unlearn("bàn", "xin chào") }
        assertEquals("bạn", restored.predict("xin chào", 1).single())
    }

    @Test fun forgottenWordsNeverReappearThroughBackoffOrTrigrams() {
        val lm = fixture()
        lm.forget("bạn")
        assertFalse("bạn" in lm.predict("xin chào", 20))
        assertFalse("bạn" in lm.predict("unknown", 20))
        assertTrue(lm.predict("chào", 0).isEmpty())
        assertTrue(lm.predict("chào", -1).isEmpty())
    }

    @Test fun equalPriorsKeepDictionaryOrderAndLearningStillChangesTheTopChoices() {
        val lm = LanguageModel(vietnamese = true).apply {
            loadBase("xin\t100\nchào\t100\nbạn\t100\nơn\t100\ncảm\t100\n".reader())
        }
        assertEquals(listOf("xin", "chào", "bạn"), lm.predict(null, 3))
        assertEquals(listOf("xin", "chào", "bạn", "ơn", "cảm"), lm.predict(null, Int.MAX_VALUE))
        repeat(50) { lm.learn("cảm", null) }
        assertEquals(listOf("cảm", "xin", "chào"), lm.predict(null, 3))
        lm.forget("cảm")
        lm.forget("chào")
        assertEquals(listOf("xin", "bạn", "ơn"), lm.predict(null, 3))
        lm.clearUserData()
        assertEquals(listOf("xin", "chào", "bạn"), lm.predict(null, 3))
    }

    @Test fun unaccentedTextBeforeTheCursorStillProvidesContext() {
        val lm = LanguageModel(vietnamese = true).apply {
            loadBase("tôi\t100\năn\t100\n".reader())
            loadBigrams("tôi\t100\tăn\t100\n".reader())
        }
        assertEquals("ăn", lm.predict("toi", 1).single())
    }

    @Test fun englishKeepsAValidPlainWord() {
        val lm = LanguageModel().apply { loadBase("ban\t10\nbàn\t100\n".reader()) }
        val decoder = Decoder(lm, TouchModel())
        assertNull(decoder.autocorrection(decoder.decode(keys("ban"), null, 8, 4)))
    }

    @Test fun bundledDataPredictsEverydayVietnamese() {
        val dir = listOf(File("src/main/assets/vi"), File("app/src/main/assets/vi")).first { it.exists() }
        val lm = LanguageModel(vietnamese = true).apply {
            File(dir, "words.txt").reader().use(::loadBase)
            File(dir, "bigrams.txt").reader().use(::loadBigrams)
            File(dir, "trigrams.txt").reader().use(::loadTrigrams)
        }
        assertTrue(lm.known > 5000)
        for ((prev, next) in listOf("xin" to "chào", "cảm" to "ơn", "tiếng" to "việt", "xin chào" to "bạn")) {
            assertTrue("$prev -> "+lm.predict(prev, 3), next in lm.predict(prev, 3))
        }
    }

    @Test fun aPhraseFromTheThirdWordDoesNotHideThatWord() {
        val lm = LanguageModel(vietnamese = true).apply {
            loadBase("xin\t100\nlỗi\t100\nhãy\t100\nchào\t100\nbạn\t100\n".reader())
            loadBigrams("xin\t270\tlỗi\t100\thãy\t90\tchào\t80\n".reader())
            loadTrigrams("xin\tchào\t1000\tbạn\t1000\n".reader())
        }
        val choices = lm.predictWithPhrases("xin", 8)
        assertEquals(listOf("lỗi", "hãy", "chào"), choices.take(3))
        assertTrue(choices.toString(), choices.indexOf("chào bạn") >= 3)
    }
}
