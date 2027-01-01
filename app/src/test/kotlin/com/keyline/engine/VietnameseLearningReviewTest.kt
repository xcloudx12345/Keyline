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

    @Test fun explicitlyAddedNamesSurviveRestartAndRemainRemovable() {
        val lm = model()
        lm.learn("Zorblax", "xin")
        val saved = StringWriter().also(lm::writeUserData).toString()
        val restored = model().apply { readUserData(saved.reader()) }
        assertTrue(restored.knows("Zorblax"))
        assertTrue(restored.forget("Zorblax"))
        assertFalse(restored.knows("Zorblax"))
    }
}
