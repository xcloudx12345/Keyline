package com.keyline.engine

import java.io.StringWriter
import org.junit.Assert.*
import org.junit.Test

class VietnameseLearningReviewTest {
    private fun model() = LanguageModel(vietnamese = true).apply { loadBase("xin\t100\nchào\t100\n".reader()) }

    @Test fun oldUnknownWordsArePreservedForReviewButDoNotPoisonPredictions() {
        val lm = model().apply { readUserData("u\tthqí\t1\nu\tvsò\t1\nu\txin\t2\nb\txin\tthqí\t1\n".reader()) }
        assertFalse(lm.knows("thqí"))
        assertFalse(lm.knows("vsò"))
        assertTrue(lm.knows("xin"))
        assertFalse("thqí" in lm.predict("xin", 20))
        val saved = StringWriter().also(lm::writeUserData).toString()
        assertTrue("old data retained", "thqí" in saved && "vsò" in saved)
        val restored = model().apply { readUserData(saved.reader()) }
        assertFalse(restored.knows("thqí"))
    }

    @Test fun approvingOneLegacyWordKeepsOtherEntriesInReviewAfterRestore() {
        val lm = model().apply { readUserData("u\tthqí\t1\nu\tZorblax\t3\nb\txin\tZorblax\t3\n".reader()) }
        assertEquals(2, lm.reviewWords().size)
        assertTrue(lm.addWord("Zorblax"))
        val restored = model().apply { readUserData(StringWriter().also(lm::writeUserData).toString().reader()) }
        assertEquals(listOf("thqí"), restored.reviewWords().map { it.first })
        assertTrue(restored.knows("Zorblax"))
        assertTrue("Zorblax" in restored.predict("xin", 10))
        assertEquals("Zorblax", restored.word(restored.find("zorblax")))
        restored.forget("thqí")
        val saved = StringWriter().also(restored::writeUserData).toString()
        assertFalse("u	thqí	" in saved)
        assertTrue(restored.reviewWords().isEmpty())
    }

    @Test fun quarantinedCountsAndContextsDoNotChangeActiveProbabilities() {
        val clean = model()
        val migrated = model().apply { readUserData("u\tthqí\t1000\nb\txin\tthqí\t1000\nb\tthqí\tchào\t1000\n".reader()) }
        for (word in listOf("xin", "chào")) {
            assertEquals(clean.logPrior(clean.find(word)), migrated.logPrior(migrated.find(word)), 0f)
        }
        assertEquals(clean.context("xin").seen, migrated.context("xin").seen)
        assertTrue(migrated.context("thqí").seen.isEmpty())
        assertFalse(migrated.learn("thqí", "xin", allowNew = false))
        assertEquals(1000, migrated.reviewWords().single().second)
    }

    @Test fun automaticLearningStillCountsKnownAndApprovedWordsAndCanUndo() {
        val lm = model()
        assertTrue(lm.learn("chào", "xin", allowNew = false))
        assertEquals(1, lm.followerTotal(lm.find("xin")))
        lm.unlearn("chào", "xin")
        assertEquals(0, lm.followerTotal(lm.find("xin")))
        assertTrue(lm.addWord("Zorblax"))
        assertTrue(lm.learn("zorblax", "xin", allowNew = false))
        lm.unlearn("zorblax", "xin")
        assertEquals(1, lm.addedWords().single().second)
        repeat(3) { assertFalse(lm.learn("vsò", "xin", allowNew = false)) }
        assertFalse(lm.knows("vsò"))
    }

    @Test fun explicitAdditionRejectsMalformedWordsWithoutChangingVocabulary() {
        val lm = model()
        for (bad in listOf("", "two words", "name5", "/path", "a\tb", "a".repeat(49))) assertFalse(bad, lm.addWord(bad))
        assertEquals(2, lm.size)
        assertTrue(lm.addWord(java.text.Normalizer.normalize("Huyền", java.text.Normalizer.Form.NFD)))
        assertTrue(lm.knows("Huyền"))
    }

    @Test fun explicitlyAddedNamesSurviveRestartAndRemainRemovable() {
        val lm = model()
        lm.learn("Zorblax", "xin")
        val saved = StringWriter().also(lm::writeUserData).toString()
        val restored = model().apply { readUserData(saved.reader()) }
        assertTrue(restored.knows("Zorblax"))
        assertTrue(restored.forget("Zorblax"))
        assertFalse(restored.knows("Zorblax"))
    }

    @Test fun phrasesRequireObservedSupportAndNeverContainForgottenWords() {
        val lm = model().apply {
            loadBase("bạn\t100\nnhé\t100\n".reader())
            loadBigrams("xin\t100\tchào\t100\nchào\t100\tbạn\t100\n".reader())
        }
        assertFalse("chào bạn" in lm.predictWithPhrases("xin", 8))
        lm.loadTrigrams("xin\tchào\t7\tbạn\t7\n".reader())
        assertFalse("chào bạn" in lm.predictWithPhrases("xin", 8))
        lm.loadTrigrams("xin\tchào\t100\tbạn\t59\n".reader())
        assertFalse("chào bạn" in lm.predictWithPhrases("xin", 8))
        lm.loadTrigrams("xin\tchào\t100\tbạn\t100\n".reader())
        assertEquals(lm.predict("xin", 2), lm.predictWithPhrases("xin", 8).take(2))
        assertEquals("chào bạn", lm.predictWithPhrases("xin", 8)[2])
        assertFalse(lm.predictWithPhrases("xin", 2).any { ' ' in it })
        lm.forget("bạn")
        assertFalse(lm.predictWithPhrases("xin", 8).any { "bạn" in it })
    }
}
