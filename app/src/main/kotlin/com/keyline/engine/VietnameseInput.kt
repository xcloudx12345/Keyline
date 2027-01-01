package com.keyline.engine

import java.text.Normalizer

/** Explicit full-keyboard composition, independent of prediction and Android. */
enum class VietnameseMode { PREDICT, TELEX, VNI }

object VietnameseInput {
    private val toneMarks = charArrayOf('\u0000', '\u0301', '\u0300', '\u0309', '\u0303', '\u0323')
    private val vowels = "aăâeêioôơuưy"

    private fun lower(c: Char) = c.lowercaseChar()
    private fun noTone(c: Char): Char {
        val bare = Normalizer.normalize(c.toString(), Normalizer.Form.NFD).filter { it !in toneMarks }
        return Normalizer.normalize(bare, Normalizer.Form.NFC).single()
    }
    private fun base(c: Char) = LanguageModel.plain(c.toString()).single().lowercaseChar()
    private fun tone(c: Char): Int = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
        .firstNotNullOfOrNull { mark -> toneMarks.indexOf(mark).takeIf { it > 0 } } ?: 0
    private fun toned(c: Char, t: Int): Char = if (t == 0) noTone(c) else
        Normalizer.normalize(noTone(c).toString() + toneMarks[t], Normalizer.Form.NFC).single()
    private fun replace(chars: MutableList<Char>, at: Int, c: Char) {
        val original = chars[at]
        chars[at] = toned(if (original.isUpperCase()) c.uppercaseChar() else c, tone(original))
    }

    /** Traditional open-syllable spelling (hòa/thủy); ê and ơ take priority. */
    private fun vowelAt(chars: List<Char>): Int {
        var at = chars.indices.filter { lower(noTone(chars[it])) in vowels }
        if (at.size > 1 && at.first() > 0) {
            val first = at.first()
            if ((lower(chars[first - 1]) == 'q' && base(chars[first]) == 'u') ||
                (lower(chars[first - 1]) == 'g' && base(chars[first]) == 'i')) at = at.drop(1)
        }
        if (at.isEmpty()) return -1
        at.lastOrNull { lower(noTone(chars[it])) in "êơ" }?.let { return it }
        return when {
            at.size == 1 -> at[0]
            at.size >= 3 -> at[1]
            at.last() < chars.lastIndex -> at.last() // closed syllable: hoàng
            else -> at.first() // open syllable: hòa
        }
    }

    private fun settleTone(chars: MutableList<Char>, wanted: Int? = null) {
        val t = wanted ?: chars.firstNotNullOfOrNull { c -> tone(c).takeIf { it > 0 } } ?: 0
        for (i in chars.indices) chars[i] = noTone(chars[i])
        val at = vowelAt(chars)
        if (at >= 0 && t > 0) chars[at] = toned(chars[at], t)
    }

    /** Replaying the raw keys makes deleting a modifier restore the preceding state. */
    fun compose(raw: String, mode: VietnameseMode): String {
        if (mode == VietnameseMode.PREDICT) return raw
        val out = ArrayList<Char>()
        var lastCommand: Char? = null
        for (key in Normalizer.normalize(raw, Normalizer.Form.NFC)) {
            val k = lower(key)
            var used = false
            val commandTone = if (mode == VietnameseMode.TELEX) "sfrxj".indexOf(k) + 1
                else if (k in '1'..'5') k - '0' else 0
            if (commandTone > 0 && vowelAt(out) >= 0) {
                if (lastCommand == k && out.any { tone(it) == commandTone }) {
                    settleTone(out, 0)
                    out += key // doubled command escapes: ass -> as
                } else settleTone(out, commandTone)
                used = true
            } else if ((mode == VietnameseMode.TELEX && k == 'z' || mode == VietnameseMode.VNI && k == '0') &&
                out.any { noTone(it) != it || lower(it) !in 'a'..'z' }) {
                for (i in out.indices) {
                    val plain = base(out[i])
                    out[i] = if (out[i].isUpperCase()) plain.uppercaseChar() else plain
                }
                used = true
            } else if ((mode == VietnameseMode.TELEX && k == 'd' || mode == VietnameseMode.VNI && k == '9')) {
                val at = out.indexOfLast { base(it) == 'd' }
                if (at >= 0) {
                    val shaped = lower(out[at]) == 'đ'
                    replace(out, at, if (shaped) 'd' else 'đ')
                    if (shaped) out += key
                    used = true
                }
            } else {
                val shape = when {
                    mode == VietnameseMode.TELEX && k in "aeo" -> k
                    mode == VietnameseMode.VNI && k == '6' -> '^'
                    mode == VietnameseMode.TELEX && k == 'w' -> 'w'
                    mode == VietnameseMode.VNI && k == '7' -> '+'
                    mode == VietnameseMode.VNI && k == '8' -> '('
                    else -> '\u0000'
                }
                val eligible = when (shape) {
                    'a', 'e', 'o' -> shape.toString()
                    '^' -> "aeo"
                    'w' -> "auo"
                    '+' -> "uo"
                    '(' -> "a"
                    else -> ""
                }
                val at = out.indexOfLast { base(it) in eligible }
                // Telex aa/ee/oo applies to the adjacent vowel; tones may intervene.
                val adjacent = shape !in "aeo" || at == out.lastIndex || (lastCommand != null && lastCommand in "sfrxj")
                if (at >= 0 && adjacent) {
                    val old = lower(noTone(out[at]))
                    val target = when (shape) {
                        'a', 'e', 'o', '^' -> when (base(old)) { 'a' -> 'â'; 'e' -> 'ê'; else -> 'ô' }
                        '(' -> 'ă'
                        else -> when (base(old)) { 'a' -> 'ă'; 'u' -> 'ư'; else -> 'ơ' }
                    }
                    val escaped = old == target
                    replace(out, at, if (escaped) base(old) else target)
                    // uow / uo7 -> ươ, including after a tone key (uows).
                    if (!escaped && target == 'ơ' && at > 0 && base(out[at - 1]) == 'u') replace(out, at - 1, 'ư')
                    if (escaped) out += key
                    used = true
                }
            }
            if (!used) out += key
            settleTone(out)
            lastCommand = if (used) k else null
        }
        return out.joinToString("")
    }
}
