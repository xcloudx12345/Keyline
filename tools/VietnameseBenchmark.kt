import com.keyline.engine.Decoder
import com.keyline.engine.LanguageModel
import com.keyline.engine.Layout
import com.keyline.engine.TouchModel
import java.io.File
import java.util.Locale

private data class ViCorpusMetric(
    val examples: Int, val vocabulary: Int, val covered: Int, val unigram: Int,
    val bigram: Int, val top1: Int, val top3: Int, val restored: Int, val p95: Double, val domain: String,
) {
    fun percent(n: Int) = n * 100.0 / examples
    fun json(): String {
        fun p(n: Int) = String.format(Locale.ROOT, "%.3f", percent(n))
        return """
            {
              "examples": $examples,
              "vocabulary": $vocabulary,
              "vocabulary_coverage_percent": ${p(covered)},
              "unigram_next_top3_percent": ${p(unigram)},
              "bigram_next_top3_percent": ${p(bigram)},
              "trigram_next_top1_percent": ${p(top1)},
              "trigram_next_top3_percent": ${p(top3)},
              "accentless_full_keyboard_top1_percent": ${p(restored)},
              "predict_p95_ms_on_ci_runner": ${String.format(Locale.ROOT, "%.6f", p95)},
              "domain": "$domain"
            }
        """.trimIndent()
    }
}

private fun measureVietnamese(dir: File, heldOut: File, domain: String): ViCorpusMetric {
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
    outer@ for (line in heldOut.readLines()) {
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
    return ViCorpusMetric(count, lm.known, covered, unigramTop3, bigramTop3, top1, top3, restored,
        timings[(timings.size * 0.95).toInt()] / 1e6, domain)
}

/** Compare recipes using identical evaluation sentences, vocabulary and process. */
fun main() {
    val output = File("build/reports/vietnamese").apply { mkdirs() }
    val published = measureVietnamese(File("app/src/main/assets/vi"), File("build/vietnamese/held_out.txt"),
        "UD Vietnamese VTB development news text; first 2000 within-sentence syllables")
    File(output, "benchmark.json").writeText(published.json().dropLast(1) + """,
      "limits": "FrequencyWords pretrained subtitles may overlap. CI runner timing is not phone latency. No Gboard or Laban quality parity claimed."
    }
    """.trimIndent())
    println(published.json())
    val experiments = File("build/vietnamese/experiments")
    if (!experiments.isDirectory) return
    val metrics = linkedMapOf<String, Map<String, ViCorpusMetric>>()
    // Warm the same decoder paths before timing any recipe.
    measureVietnamese(File(experiments, "baseline"), File("build/vietnamese/held_out_chat.txt"), "warmup")
    for (variant in listOf("baseline", "w2", "w4", "w8", "w4a32")) {
        metrics[variant] = listOf("news", "chat").associateWith { domain ->
            measureVietnamese(File(experiments, variant), File("build/vietnamese/held_out_$domain.txt"), domain)
        }
    }
    val base = metrics.getValue("baseline")
    val variants = metrics.entries.joinToString(",\n") { (name, domains) ->
        val chat = domains.getValue("chat")
        val quality = chat.percent(chat.top3) - base.getValue("chat").let { it.percent(it.top3) } >= 3.0 &&
            domains.all { (d, m) -> m.percent(m.restored) >= base.getValue(d).let { it.percent(it.restored) } }
        val timing = domains.all { (d, m) -> m.p95 <= base.getValue(d).p95 * 1.2 }
        val bytes = File(experiments, name).listFiles()!!.sumOf { it.length() }
        val size = bytes <= 2_400_000L // reserve provenance/license space under the 2.5MB cap
        val result = domains.entries.joinToString(",\n") { (d, m) -> "\"$d\": ${m.json()}" }
        "\"$name\": {$result, \"model_bytes\": $bytes, \"quality_gate\": $quality, \"latency_gate\": $timing, \"size_gate\": $size, \"eligible\": ${quality && timing && size && name != "baseline"}}"
    }
    val report = """
        {
          "variants": {$variants},
          "limits": "Tatoeba evaluation is translated conversational text, not real phone chat. Vocabulary remains pretrained and can overlap evaluation. No parity or device latency claim. Recipes are compared in the same process; the app bundles the selected w4a32 recipe."
        }
    """.trimIndent() + "\n"
    File(output, "corpus-matrix.json").writeText(report)
    println(report)
}
