package com.keyline.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class VietnameseInputTest {
    private fun check(mode: VietnameseMode, cases: Map<String, String>) {
        for ((keys, want) in cases) assertEquals(keys, want, VietnameseInput.compose(keys, mode))
    }

    @Test fun telexVowelsTonesAndCoda() = check(VietnameseMode.TELEX, mapOf(
        "tieengs" to "tiếng", "Vieetj" to "Việt", "ddang" to "đang",
        "ddawng" to "đăng", "duwowngf" to "dường", "nguowif" to "người",
        "hoaf" to "hòa", "hoangf" to "hoàng", "thuyr" to "thủy",
        "quas" to "quá", "gias" to "giá", "ginf" to "gìn",
        "toans" to "toán", "banj" to "bạn", "banr" to "bản", "banx" to "bãn",
        "as" to "á", "af" to "à", "ar" to "ả", "ax" to "ã", "aj" to "ạ",
        "TIENGS" to "TIÉNG", "TIEENGS" to "TIẾNG",
    ))

    @Test fun vniVowelsTonesAndDStroke() = check(VietnameseMode.VNI, mapOf(
        "tie6ng1" to "tiếng", "Vie6t5" to "Việt", "d9ang" to "đang",
        "d9a8ng" to "đăng", "duo7ng2" to "dường", "nguo7i2" to "người",
        "a1" to "á", "a2" to "à", "a3" to "ả", "a4" to "ã", "a5" to "ạ",
        "a6" to "â", "e6" to "ê", "o6" to "ô", "o7" to "ơ", "u7" to "ư",
        "a8" to "ă", "hoa2" to "hòa", "hoang2" to "hoàng", "thuy3" to "thủy",
        "qua1" to "quá", "gia1" to "giá", "TIE6NG1" to "TIẾNG",
    ))

    @Test fun tonesMoveWhenTheCodaOrVowelShapeArrives() = check(VietnameseMode.TELEX, mapOf(
        "hoafn" to "hoàn", "tieseng" to "tiếng", "qusa" to "quá",
        "uoisw" to "ưới", "uows" to "ướ",
    ))

    @Test fun escapingAndRemovingModifiersIsDeterministic() {
        check(VietnameseMode.TELEX, mapOf("ass" to "as", "aaa" to "aa", "ddd" to "dd", "asf" to "à", "aasz" to "a"))
        check(VietnameseMode.VNI, mapOf("a11" to "a1", "a660" to "a6", "a610" to "a", "123" to "123", "abc9" to "abc9"))
    }

    @Test fun deletingAKeyReplaysExactlyThePreviousState() {
        val raw = "tieengs"
        assertEquals("tiếng", VietnameseInput.compose(raw, VietnameseMode.TELEX))
        assertEquals("tiêng", VietnameseInput.compose(raw.dropLast(1), VietnameseMode.TELEX))
        assertEquals("tiên", VietnameseInput.compose(raw.dropLast(2), VietnameseMode.TELEX))
        assertEquals("hello123", VietnameseInput.compose("hello123", VietnameseMode.PREDICT))
    }
    @Test fun literalDigitsRemainLiteralWhenNoToneOrShapePrecedesThem() {
        assertEquals("120", VietnameseInput.compose("120", VietnameseMode.VNI))
        assertEquals("abc9", VietnameseInput.compose("abc9", VietnameseMode.VNI))
        assertEquals("a6", VietnameseInput.compose("a6", VietnameseMode.VNI))
        assertEquals("a1", VietnameseInput.compose("a1", VietnameseMode.VNI))
    }
}
