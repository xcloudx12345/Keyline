import com.keyline.engine.Decoder
import com.keyline.engine.LanguageModel
import com.keyline.engine.Layout
import com.keyline.engine.TouchModel
import java.io.File
import java.util.Locale

/** Held-out news-domain measurement; never trains on these sentences. */
fun main() {
    val dir = File("app/src/main/assets/vi")
    fun model(trigrams: Boolean) = LanguageModel(vietnamese = true).apply {
        File(dir, "words.txt").reader().use(::loadBase)
        File(dir, "bigrams.txt").reader().use(::loadBigrams)
        if (trigrams) File(dir, "trigrams.txt").reader().use(::loadTrigrams)
    }
    val lm = model(true)
    val bigram = model(false)
    val decoder = Decoder(lm, TouchModel())
    val baseline = lm.predict(null, 3)
    var count = 0
    var covered = 0
    var top1 = 0
    var top3 = 0
    var bigramTop3 = 0
    var unigramTop3 = 0
    var restored = 0
    val timings = ArrayList<Long>()
    val token = Regex("[\\p{L}]+|[^\\p{L}\\s]+")
    outer@ for (line in File("build/vietnamese/held_out.txt").readLines()) {
        val previous = ArrayList<String>()
        for (match in token.findAll(line.lowercase(Locale.ROOT))) {
            val word = match.value
            if (!word.all { it.isLetter() } || LanguageModel.keyOf(word) == null) {
                previous.clear()
                continue
            }
            if (previous.isNotEmpty()) {
                val context = previous.takeLast(2).joinToString(" ")
                val start = System.nanoTime()
                val next = lm.predict(context, 3)
                timings += System.nanoTime() - start
                if (next.firstOrNull() == word) top1++
                if (word in next) top3++
                if (word in bigram.predict(previous.last(), 3)) bigramTop3++
                if (word in baseline) unigramTop3++
                if (lm.knows(word)) covered++
                val plain = LanguageModel.plain(word)
                val taps = plain.map { Decoder.Tap.key(it, Layout.ENGLISH)!! }
                if (taps.size <= Decoder.MAX_TAPS) {
                    val decoded = decoder.decode(taps, context, 8, 4)
                    val chosen = decoder.autocorrection(decoded)?.word ?: decoded.literal
                    if (chosen == word) restored++
                }
                count++
                if (count >= 2000) break@outer
            }
            previous += word
        }
    }
    check(count >= 100) { "Held-out corpus is missing or too small" }
    timings.sort()
    fun percent(n: Int) = String.format(Locale.ROOT, "%.3f", n * 100.0 / count)
    val p95 = String.format(Locale.ROOT, "%.3f", timings[(timings.size * 0.95).toInt()] / 1e6)
    val report = """
        {
          "examples": $count,
          "vocabulary": ${lm.known},
          "vocabulary_coverage_percent": ${percent(covered)},
          "unigram_next_top3_percent": ${percent(unigramTop3)},
          "bigram_next_top3_percent": ${percent(bigramTop3)},
          "trigram_next_top1_percent": ${percent(top1)},
          "trigram_next_top3_percent": ${percent(top3)},
          "accentless_full_keyboard_top1_percent": ${percent(restored)},
          "predict_p95_ms_on_ci_runner": $p95,
          "domain": "UD Vietnamese VTB development news text; first 2000 within-sentence syllables",
          "limits": "FrequencyWords pretrained subtitles may overlap. CI runner timing is not phone latency. No Gboard or Laban quality parity claimed."
        }
    """.trimIndent() + "\n"
    val output = File("build/reports/vietnamese/benchmark.json")
    output.parentFile?.mkdirs()
    output.writeText(report)
    println(report)
}
