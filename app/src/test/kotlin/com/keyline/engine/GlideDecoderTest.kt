package com.keyline.engine

import org.junit.Assert.*
import org.junit.Test

class GlideDecoderTest {
    private fun bundledVietnamese() = LanguageModel(vietnamese = true).apply {
        val dir = listOf(java.io.File("src/main/assets/vi"), java.io.File("app/src/main/assets/vi")).first { it.exists() }
        java.io.File(dir, "words.txt").reader().use(::loadBase)
        java.io.File(dir, "bigrams.txt").reader().use(::loadBigrams)
        java.io.File(dir, "trigrams.txt").reader().use(::loadTrigrams)
    }

    @Test fun aCountingSequenceDisambiguatesTamAndPreservesOtherMeanings() {
        val model = bundledVietnamese()
        val glide = GlideDecoder(model)
        var context: String? = null
        val sequence = listOf("một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín", "mười")
        for (word in sequence) {
            val choices = glide.decode(path(word), centers, context)
            assertEquals("$context -> $choices", word, choices.firstOrNull()?.word)
            context = listOfNotNull(context?.substringAfterLast(' '), word).joinToString(" ")
        }
        assertEquals("tám", glide.decode(path("tam"), centers, "sáu bảy").first().word)
        assertTrue(glide.decode(path("tam"), centers, null).any { it.word == "tâm" })
    }

    private val centers = buildMap {
        for ((r, row) in listOf("qwertyuiop", "asdfghjkl", "zxcvbnm").withIndex()) {
            val indent = (10 - row.length) / 2f
            for ((i, c) in row.withIndex()) put(c, GlideDecoder.Point(i + indent + 0.5f, r.toFloat()))
        }
    }
    private val lm = LanguageModel(vietnamese = true).apply {
        loadBase("xin\t100\nchào\t100\nchảo\t50\nbạn\t100\nbàn\t50\nhello\t100\nhelp\t100\nworld\t100\n".reader())
        loadBigrams("xin\t100\tchào\t100\nchào\t100\tbạn\t100\n".reader())
    }
    private val decoder = GlideDecoder(lm)
    private fun path(word: String): List<GlideDecoder.Point> {
        val letters = LanguageModel.plain(word).filterIndexed { i, c -> i == 0 || c != LanguageModel.plain(word)[i - 1] }
        return letters.map { centers.getValue(it) }
    }

    @Test fun recognizesLetterPathsAndContextualVietnameseAccents() {
        assertEquals("xin", decoder.decode(path("xin"), centers, null).first().word)
        assertEquals("chào", decoder.decode(path("chao"), centers, "xin").first().word)
        assertEquals("bạn", decoder.decode(path("ban"), centers, "chào").first().word)
        assertEquals("hello", decoder.decode(path("hello"), centers, null).first().word)
        assertEquals("world", decoder.decode(path("world"), centers, null).first().word)
    }

    @Test fun denseEventsAndSmallCoordinateNoisePreserveTheWord() {
        val points = path("chao").zipWithNext().flatMap { (a, b) ->
            (0 until 12).map { i ->
                val t = i / 12f
                GlideDecoder.Point(a.x + (b.x - a.x) * t + 0.03f, a.y + (b.y - a.y) * t - 0.03f)
            }
        } + path("chao").last()
        assertEquals("chào", decoder.decode(points, centers, "xin").first().word)
    }

    @Test fun rejectedGesturesAndForgottenWordsInsertNothing() {
        assertTrue(decoder.decode(emptyList(), centers, null).isEmpty())
        assertTrue(decoder.decode(List(8) { centers.getValue('a') }, centers, null).isEmpty())
        assertTrue(decoder.decode(List(300) { centers.getValue('a') }, centers, null).isEmpty())
        assertTrue(decoder.decode(listOf(GlideDecoder.Point(Float.NaN, 0f), centers.getValue('x')), centers, null).isEmpty())
        lm.forget("chào")
        assertFalse(decoder.decode(path("chao"), centers, "xin").any { it.word == "chào" })
        assertTrue(decoder.decode(path("xin"), centers, null, 0).isEmpty())
    }

    @Test fun dictionaryLearningAndGeometryChangesInvalidateTheRightCaches() {
        lm.learn("xinban", null)
        assertTrue(decoder.decode(path("xinban"), centers, null).any { it.word == "xinban" })
        val shifted = centers.mapValues { (_, p) -> GlideDecoder.Point(p.x + 0.1f, p.y) }
        val trace = path("xin").map { GlideDecoder.Point(it.x + 0.1f, it.y) }
        assertEquals("xin", decoder.decode(trace, shifted, null).first().word)
    }
    @Test fun englishDictionaryProvidesWordsWithRepeatedLetters() {
        val english = LanguageModel().apply { loadBase("flutter\t100\nhello\t80\n".reader()) }
        val decoder = GlideDecoder(english)
        assertEquals("flutter", decoder.decode(path("flutter"), centers, null).first().word)
    }

    @Test fun confidentVietnameseMatchStaysAheadOfEnglishFallback() {
        val english = LanguageModel().apply { loadBase("chao\t1000\n".reader()) }
        val bilingual = GlideDecoder(lm, listOf(english))
        assertEquals("chào", bilingual.decode(path("chao"), centers, "xin").first().word)
    }

    @Test fun vietnameseRejectsRawPathStringsAndEnglishFallbacks() {
        val vietnamese = LanguageModel(vietnamese = true).apply { loadBase("xin\t100\nchào\t100\n".reader()) }
        val english = LanguageModel().apply { loadBase("flutter\t100\n".reader()) }
        val decoder = GlideDecoder(vietnamese, listOf(english))
        for (word in listOf("flutter", "cvghgfdasasdfgyuiop", "chao")) {
            val choices = decoder.decode(path(word), centers, null)
            assertTrue("$word: $choices", choices.all { vietnamese.knows(it.word) })
        }
    }
}
