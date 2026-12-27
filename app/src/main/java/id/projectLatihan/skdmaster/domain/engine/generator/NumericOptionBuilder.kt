package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import kotlin.math.abs
import kotlin.random.Random

/**
 * Uniform-rank numeric option builder (fixes C3 median bias in TUGAS V4).
 *
 * Guarantees that across repeated seeds the correct answer occupies each sorted rank
 * 0 (smallest) .. 4 (largest) uniformly (~20% each) instead of clustering at rank 2 (median).
 */
object NumericOptionBuilder {

    fun buildLongOptions(
        answer: Long,
        step: Long,
        plausibleMistakes: List<Long>,
        rng: Random,
        unit: String = "",
        allowNegative: Boolean = answer < 0,
    ): List<ResolvedOption>? {
        val baseStep = abs(step).coerceAtLeast(1L)
        val belowPool = plausibleMistakes.filter { it < answer && (allowNegative || it > 0) }.distinct().shuffled(rng)
        val abovePool = plausibleMistakes.filter { it > answer && (allowNegative || it > 0) }.distinct().shuffled(rng)

        // Pick a desired sorted rank (0..4) for the answer uniformly!
        val desiredRank = rng.nextInt(5)
        val maxBelowPossible = if (allowNegative) 4 else ((answer - 1) / baseStep).coerceIn(0, 4).toInt().let { cap ->
            maxOf(cap, belowPool.size.coerceAtMost(4))
        }
        val belowTarget = desiredRank.coerceAtMost(maxBelowPossible)
        val aboveTarget = 4 - belowTarget

        val selectedBelow = linkedSetOf<Long>()
        // Occasionally include 1 plausible mistake below; fill rest with shifted arithmetic steps
        for (m in belowPool.take(2)) {
            if (selectedBelow.size < belowTarget) selectedBelow.add(m)
        }
        var k = 1L
        while (selectedBelow.size < belowTarget && k <= 30) {
            val cand = answer - k * baseStep
            if (cand != answer && (allowNegative || cand > 0)) selectedBelow.add(cand)
            k++
        }
        // Fallback step 1 if baseStep was too large near zero
        var f = 1L
        while (selectedBelow.size < belowTarget && f <= 30) {
            val cand = answer - f
            if (cand != answer && (allowNegative || cand > 0)) selectedBelow.add(cand)
            f++
        }

        val actualAboveTarget = 4 - selectedBelow.size
        val selectedAbove = linkedSetOf<Long>()
        for (m in abovePool.take(2)) {
            if (selectedAbove.size < actualAboveTarget) selectedAbove.add(m)
        }
        k = 1L
        while (selectedAbove.size < actualAboveTarget && k <= 30) {
            val cand = answer + k * baseStep
            if (cand != answer) selectedAbove.add(cand)
            k++
        }
        f = 1L
        while (selectedAbove.size < actualAboveTarget && f <= 30) {
            val cand = answer + f
            if (cand != answer) selectedAbove.add(cand)
            f++
        }

        val distractors = (selectedBelow + selectedAbove).toList()
        if (distractors.size < 4) return null

        fun fmt(v: Long): String = if (unit.isBlank()) "$v" else "$v $unit"
        return buildList {
            add(ResolvedOption("ans", fmt(answer), 5))
            distractors.take(4).forEachIndexed { i, v -> add(ResolvedOption("d${i + 1}", fmt(v), 0)) }
        }.shuffled(rng)
    }

    fun buildRationalOptions(
        answer: Rational,
        format: String,
        step: Rational,
        plausibleMistakes: List<Rational>,
        rng: Random,
        unit: String = "",
        allowNegative: Boolean = answer.isNegative,
    ): List<ResolvedOption>? {
        val ansCore = ValueFormatter.format(EvalValue.Num(answer), format) ?: return null
        val ansText = if (unit.isBlank()) ansCore else "$ansCore $unit"
        val posStep = if (step.isPositive) step else Rational.ONE

        val desiredRank = rng.nextInt(5)
        val belowMistakes = plausibleMistakes.filter { it < answer && (allowNegative || !it.isNegative) }.distinct().shuffled(rng)
        val aboveMistakes = plausibleMistakes.filter { it > answer && (allowNegative || !it.isNegative) }.distinct().shuffled(rng)

        val belowTexts = linkedSetOf<String>()
        for (m in belowMistakes.take(2)) {
            if (belowTexts.size >= desiredRank) break
            val t = ValueFormatter.format(EvalValue.Num(m), format)?.let { if (unit.isBlank()) it else "$it $unit" } ?: continue
            if (t != ansText) belowTexts.add(t)
        }
        var k = 1
        while (belowTexts.size < desiredRank && k <= 24) {
            val cand = answer - posStep * Rational.of(k)
            if (allowNegative || !cand.isNegative) {
                val t = ValueFormatter.format(EvalValue.Num(cand), format)?.let { if (unit.isBlank()) it else "$it $unit" }
                if (t != null && t != ansText) belowTexts.add(t)
            }
            k++
        }

        val aboveTarget = 4 - belowTexts.size
        val aboveTexts = linkedSetOf<String>()
        for (m in aboveMistakes.take(2)) {
            if (aboveTexts.size >= aboveTarget) break
            val t = ValueFormatter.format(EvalValue.Num(m), format)?.let { if (unit.isBlank()) it else "$it $unit" } ?: continue
            if (t != ansText && t !in belowTexts) aboveTexts.add(t)
        }
        k = 1
        while (aboveTexts.size < aboveTarget && k <= 24) {
            val cand = answer + posStep * Rational.of(k)
            val t = ValueFormatter.format(EvalValue.Num(cand), format)?.let { if (unit.isBlank()) it else "$it $unit" }
            if (t != null && t != ansText && t !in belowTexts) aboveTexts.add(t)
            k++
        }

        val allDist = (belowTexts + aboveTexts).toList()
        if (allDist.size < 4) return null
        return buildList {
            add(ResolvedOption("ans", ansText, 5))
            allDist.take(4).forEachIndexed { i, t -> add(ResolvedOption("d${i + 1}", t, 0)) }
        }.shuffled(rng)
    }

    fun buildClockOptions(
        answerMin: Int,
        stepMin: Int,
        plausibleMistakes: List<Int>,
        rng: Random,
    ): List<ResolvedOption>? {
        val ansFmt = ValueFormatter.format(EvalValue.Num(Rational.of(answerMin)), "clock") ?: return null
        val desiredRank = rng.nextInt(5)
        val belowPool = plausibleMistakes.filter { it in 0 until answerMin }.distinct().shuffled(rng)
        val abovePool = plausibleMistakes.filter { it in (answerMin + 1) until 1440 }.distinct().shuffled(rng)

        val below = linkedSetOf<String>()
        for (m in belowPool.take(2)) {
            if (below.size >= desiredRank) break
            ValueFormatter.format(EvalValue.Num(Rational.of(m)), "clock")?.let { if (it != ansFmt) below.add(it) }
        }
        var k = 1
        while (below.size < desiredRank && k <= 16) {
            val cand = answerMin - k * stepMin
            if (cand in 0 until answerMin) {
                ValueFormatter.format(EvalValue.Num(Rational.of(cand)), "clock")?.let { if (it != ansFmt) below.add(it) }
            }
            k++
        }

        val aboveTarget = 4 - below.size
        val above = linkedSetOf<String>()
        for (m in abovePool.take(2)) {
            if (above.size >= aboveTarget) break
            ValueFormatter.format(EvalValue.Num(Rational.of(m)), "clock")?.let { if (it != ansFmt && it !in below) above.add(it) }
        }
        k = 1
        while (above.size < aboveTarget && k <= 16) {
            val cand = answerMin + k * stepMin
            if (cand in (answerMin + 1) until 1440) {
                ValueFormatter.format(EvalValue.Num(Rational.of(cand)), "clock")?.let { if (it != ansFmt && it !in below) above.add(it) }
            }
            k++
        }

        val allDist = (below + above).toList()
        if (allDist.size < 4) return null
        return buildList {
            add(ResolvedOption("ans", ansFmt, 5))
            allDist.take(4).forEachIndexed { i, t -> add(ResolvedOption("d${i + 1}", t, 0)) }
        }.shuffled(rng)
    }
}
