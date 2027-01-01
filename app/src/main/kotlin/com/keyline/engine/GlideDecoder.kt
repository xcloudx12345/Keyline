package com.keyline.engine

import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max

/** Dictionary word gestures in full-keyboard key-width coordinates. No Android dependencies. */
class GlideDecoder(private val model: LanguageModel, private val fallbackModels: List<LanguageModel> = emptyList()) {
    data class Point(val x: Float, val y: Float)
    data class Candidate(val word: String, val score: Double)
    private data class Template(val letters: String, val samples: List<Point>, val length: Float)
    private var keys: Map<Char, Point> = emptyMap()
    private val templates = HashMap<String, Template>()

    /** Bounded input and resampling make event rate and finger speed irrelevant. */
    fun decode(trace: List<Point>, centers: Map<Char, Point>, previous: String?, limit: Int = 6): List<Candidate> {
        if (limit <= 0 || trace.size !in 2..MAX_POINTS || centers.size < 20 ||
            trace.any { !it.x.isFinite() || !it.y.isFinite() || it.x !in -2f..14f || it.y !in -2f..8f }) return emptyList()
        val length = length(trace)
        if (length < 0.65f) return emptyList()
        if (keys != centers) {
            keys = centers.toMap()
            templates.clear()
        }
        val samples = resample(trace)
        val best = ArrayList<Candidate>()
        fun addFrom(source: LanguageModel) {
            val context = source.context(previous)
            for (id in 0 until source.size) {
                if (source.isBlocked(id)) continue
                val word = source.word(id)
                val plain = LanguageModel.plain(word, source.layout).lowercase().replace("\'", "")
                if (plain.length !in 2..Decoder.MAX_TAPS || plain.any { it !in centers }) continue
                val letters = plain.filterIndexed { i, c -> i == 0 || c != plain[i - 1] }
                if (letters.length < 2) continue
                val first = centers.getValue(letters.first())
                val last = centers.getValue(letters.last())
                val endpoints = distance2(trace.first(), first) + distance2(trace.last(), last)
                if (endpoints > 3.2f) continue
                val template = templates.getOrPut(letters) {
                    val points = letters.map { centers.getValue(it) }
                    Template(letters, resample(points), length(points))
                }
                if (length > template.length * 2.4f + 2f || template.length > length * 2.4f + 2f) continue
                var shape = 0.0
                for (i in samples.indices) shape += distance2(samples[i], template.samples[i])
                shape /= samples.size
                val ratio = ln((length + 0.3) / (template.length + 0.3))
                val prior = context.seen[id] ?: (source.logPrior(id) + context.rest)
                val score = -shape * 3.0 - endpoints * 1.5 - ratio * ratio * 0.7 + prior * 0.10
                val at = best.indexOfFirst { it.score < score }.let { if (it < 0) best.size else it }
                if (at < limit) {
                    best.add(at, Candidate(word, score))
                    if (best.size > limit) best.removeAt(best.lastIndex)
                }
            }
        }
        addFrom(model)
        // A confident Vietnamese match stays ahead of English candidates. English is
        // considered only when the Vietnamese dictionary has no strong path match.
        if (!model.vietnamese && (best.firstOrNull()?.score ?: Double.NEGATIVE_INFINITY) < ENGLISH_FALLBACK_THRESHOLD) {
            fallbackModels.forEach(::addFrom)
        }
        // Keep a literal path as a fallback. This lets a Vietnamese keyboard accept an
        // English word that is absent from the Vietnamese dictionary, while dictionary
        // candidates still win when their score is better.
        val literal = pathLetters(trace, centers)
        if (!model.vietnamese && literal.length in 2..Decoder.MAX_TAPS) {
            val first = centers.getValue(literal.first())
            val last = centers.getValue(literal.last())
            val endpoints = distance2(trace.first(), first) + distance2(trace.last(), last)
            if (endpoints <= 3.2f) {
                val template = templates.getOrPut(literal) {
                    Template(literal, resample(literal.map { centers.getValue(it) }), length(literal.map { centers.getValue(it) }))
                }
                var shape = 0.0
                for (i in samples.indices) shape += distance2(samples[i], template.samples[i])
                shape /= samples.size
                val score = -shape * 3.0 - endpoints * 1.5 - LITERAL_PENALTY
                val at = best.indexOfFirst { it.score < score }.let { if (it < 0) best.size else it }
                if (at < limit) {
                    best.add(at, Candidate(literal, score))
                    if (best.size > limit) best.removeAt(best.lastIndex)
                }
            }
        }
        return best.takeIf { it.firstOrNull()?.score?.let { score -> score > -13.0 } == true }.orEmpty()
    }

    /** Reduce a gesture to the ordered keys it crossed, dropping repeated visits. */
    private fun pathLetters(trace: List<Point>, centers: Map<Char, Point>): String {
        val maxDistance = 0.9f
        val result = StringBuilder()
        for (point in trace) {
            val nearest = centers.minByOrNull { distance2(point, it.value) } ?: continue
            if (distance2(point, nearest.value) > maxDistance * maxDistance) continue
            if (result.lastOrNull() != nearest.key) result.append(nearest.key)
            if (result.length > Decoder.MAX_TAPS) break
        }
        return result.toString()
    }

    companion object {
        const val MAX_POINTS = 256
        private const val SAMPLES = 32
        private const val LITERAL_PENALTY = 0.8
        private const val ENGLISH_FALLBACK_THRESHOLD = -6.0
        private fun distance2(a: Point, b: Point): Float {
            val x = a.x - b.x
            val y = a.y - b.y
            return x * x + y * y
        }
        private fun length(points: List<Point>): Float = points.zipWithNext().sumOf { (a, b) ->
            hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())
        }.toFloat()

        /** Equal arc-length samples preserve absolute layout and bends, independent of timing. */
        private fun resample(points: List<Point>): List<Point> {
            val cumulative = FloatArray(points.size)
            for (i in 1 until points.size) cumulative[i] = cumulative[i - 1] +
                hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
            val total = cumulative.last()
            if (total <= 0f) return List(SAMPLES) { points.first() }
            var at = 1
            return List(SAMPLES) { i ->
                val distance = total * i / (SAMPLES - 1)
                while (at < points.lastIndex && cumulative[at] < distance) at++
                val span = max(0.00001f, cumulative[at] - cumulative[at - 1])
                val t = ((distance - cumulative[at - 1]) / span).coerceIn(0f, 1f)
                Point(points[at - 1].x + (points[at].x - points[at - 1].x) * t,
                    points[at - 1].y + (points[at].y - points[at - 1].y) * t)
            }
        }
    }
}
