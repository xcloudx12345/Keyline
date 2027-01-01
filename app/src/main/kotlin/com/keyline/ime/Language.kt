package com.keyline.ime

import com.keyline.engine.Layout

/** A language Keyline types in: where its words are, and what is its own. */
internal enum class Language(
    /** Its folder in the assets: words.txt, bigrams.txt and, for accents, ends.txt. */
    val assets: String,
    /** What the user has written in it, in the app's files. */
    val userFile: String,
    /** The full keyboard's letters, row by row. */
    val letterRows: List<String>,
    /**
     * Words that ask, with accents: after "¿", or before "?", these are what is
     * meant, not the same letters without them ("qué", not "que").
     */
    val questionWords: Set<String> = emptySet(),
    /** The mark above each of its own letters, on the strip and in its picker: the others have [KeySets.MARKS]. */
    val ownMarks: Map<Char, String> = emptyMap(),
    /** Marks that open a sentence, offered in the bar at the start of one. */
    val openingMarks: List<String> = emptyList(),
    /** Emoji are suggested for its words: their keywords are in English. */
    val emojiKeywords: Boolean = false,
) {
    ENGLISH("", "user_words.tsv", KeySets.LETTER_ROWS, emojiKeywords = true),
    SPANISH(
        "es/", "user_words_es.tsv", Layout.SPANISH.rows,
        questionWords = setOf(
            "qué", "cómo", "dónde", "adónde", "cuándo", "quién", "quiénes", "cuál", "cuáles",
            "cuánto", "cuánta", "cuántos", "cuántas",
        ),
        ownMarks = mapOf('ñ' to "¿"),
        openingMarks = listOf("¿", "¡"),
    ),
    VIETNAMESE("vi/", "user_words_vi.tsv", KeySets.LETTER_ROWS),
    ;

    /** Its letters, and where they are on the strip: a to z, and any of its own (ñ). */
    val layout: Layout = listOf(Layout.ENGLISH, Layout.SPANISH).firstOrNull { it.rows == letterRows } ?: Layout.of(letterRows)

    /** Accents offered when holding a key; Vietnamese includes every tone and vowel shape. */
    fun alternates(key: String?): List<String> =
        if (this == VIETNAMESE) VIETNAMESE_ALTERNATES[key] ?: KeySets.ALTERNATES[key].orEmpty()
        else KeySets.ALTERNATES[key].orEmpty()

    private companion object {
        val VIETNAMESE_ALTERNATES = mapOf(
            "a" to "à á ả ã ạ ă ằ ắ ẳ ẵ ặ â ầ ấ ẩ ẫ ậ",
            "e" to "è é ẻ ẽ ẹ ê ề ế ể ễ ệ",
            "i" to "ì í ỉ ĩ ị",
            "o" to "ò ó ỏ õ ọ ô ồ ố ổ ỗ ộ ơ ờ ớ ở ỡ ợ",
            "u" to "ù ú ủ ũ ụ ư ừ ứ ử ữ ự",
            "y" to "ỳ ý ỷ ỹ ỵ",
            "d" to "đ",
        ).mapValues { it.value.split(' ') }
    }

    /** The mark above each letter of the strip, left to right: [KeySets.MARKS] in order, and the own letters' own. */
    val marks: List<String> = marksFor(layout, ownMarks)

    /** How it is written in a backup: "[words]" for English, as before there were others. */
    val backupName: String? get() = if (this == ENGLISH) null else assets.removeSuffix("/")
}

/** The marks above [layout]'s letters, left to right: [KeySets.MARKS] in order, skipping letters in [own]. */
private fun marksFor(layout: Layout, own: Map<Char, String>): List<String> {
    var next = 0
    return (0 until layout.size).map { rank ->
        val letter = layout.char(layout.atRank(rank))
        own[letter] ?: KeySets.MARKS[next++]
    }
}
