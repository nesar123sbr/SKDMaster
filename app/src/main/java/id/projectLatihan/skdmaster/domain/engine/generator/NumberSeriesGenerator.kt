package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.verify.NumberSeriesVerifier
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlin.random.Random

class NumberSeriesGenerator(
    private val randomProvider: RandomProvider,
) : QuestionGenerator {
    override val name: String = "numeric.series"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        repeat(80) {
            val built = when (diff) {
                1 -> when (rng.nextInt(6)) {
                    0 -> buildArithmetic(rng, diff)
                    1 -> buildGeometric(rng)
                    2 -> buildAlternatingAdd(rng, diff)
                    3 -> NumericExtraBuilders.buildSeriesExtra(0, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    4 -> NumericExtraBuilders.buildSeriesExtra(3, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    else -> NumericExtraBuilders.buildSeriesExtra(7, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                }
                2 -> when (rng.nextInt(8)) {
                    0 -> buildArithmetic(rng, diff)
                    1 -> buildSecondOrder(rng, diff)
                    2 -> buildAlternatingAdd(rng, diff)
                    3 -> buildAlternatingMulSub(rng)
                    4 -> NumericExtraBuilders.buildSeriesExtra(0, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    5 -> NumericExtraBuilders.buildSeriesExtra(2, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    6 -> NumericExtraBuilders.buildSeriesExtra(4, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    else -> NumericExtraBuilders.buildSeriesExtra(5, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                }
                else -> when (rng.nextInt(8)) {
                    0 -> buildSecondOrder(rng, diff)
                    1 -> buildAlternatingMulSub(rng)
                    2 -> buildInterleaved(rng)
                    3 -> buildFibonacciLike(rng)
                    4 -> NumericExtraBuilders.buildSeriesExtra(1, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    5 -> NumericExtraBuilders.buildSeriesExtra(2, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    6 -> NumericExtraBuilders.buildSeriesExtra(5, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                    else -> NumericExtraBuilders.buildSeriesExtra(6, rng).let { BuiltSeries(it.terms, it.nextVal, it.stepHint, it.explanation) }
                }
            }
            val options = buildOptions(built.nextVal, built.stepHint, rng) ?: return@repeat
            if (!NumberSeriesVerifier.verify(built.terms, options)) return@repeat

            val displayTerms = built.terms.joinToString(", ")
            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.DERET_ANGKA,
                difficulty = diff,
                stem = "Lanjutkan deret angka berikut: $displayTerms, ...",
                options = options,
                explanation = "${built.explanation} Cara cepat: tulis selisih antarsuku dulu; bila tidak tetap, cek pola rasio, loncatan dua suku, atau kuadrat/kubik.",
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class BuiltSeries(
        val terms: List<Long>,
        val nextVal: Long,
        val stepHint: Long,
        val explanation: String,
    )

    private fun buildArithmetic(rng: Random, diff: Int): BuiltSeries {
        val start = rng.nextInt(4, 60).toLong()
        val steps = if (diff == 1) listOf(-6L, -4L, -3L, 3L, 4L, 5L, 6L, 7L, 8L) else listOf(-13L, -11L, -9L, -7L, 9L, 11L, 13L, 14L, 17L)
        val step = steps[rng.nextInt(steps.size)]
        val actualStart = if (step < 0) start + (-step * 7) else start
        val terms = List(6) { i -> actualStart + step * i }
        val next = actualStart + step * 6
        val sign = if (step > 0) "+$step" else "$step"
        return BuiltSeries(terms, next, kotlin.math.abs(step), "Setiap suku berubah tetap sebesar $sign, sehingga suku berikutnya ${terms.last()} $sign = $next.")
    }

    private fun buildSecondOrder(rng: Random, diff: Int): BuiltSeries {
        val start = rng.nextInt(2, 35).toLong()
        val d0 = rng.nextInt(2, if (diff == 3) 12 else 7).toLong()
        val dd = rng.nextInt(if (diff == 3) 2 else 1, if (diff == 3) 8 else 5).toLong()
        val terms = mutableListOf(start)
        var curDiff = d0
        repeat(5) {
            terms.add(terms.last() + curDiff)
            curDiff += dd
        }
        val next = terms.last() + curDiff
        return BuiltSeries(
            terms = terms,
            nextVal = next,
            stepHint = dd.coerceAtLeast(2L),
            explanation = "Selisih antarsuku naik sebesar +$dd setiap langkah (selisih terakhir +${curDiff - dd}), sehingga berikutnya +$curDiff menghasilkan ${terms.last()} + $curDiff = $next.",
        )
    }

    private fun buildGeometric(rng: Random): BuiltSeries {
        val start = rng.nextInt(2, 11).toLong()
        val ratio = listOf(2L, 3L)[rng.nextInt(2)]
        val count = if (ratio == 2L) 6 else 5
        val terms = mutableListOf(start)
        repeat(count - 1) { terms.add(terms.last() * ratio) }
        val next = terms.last() * ratio
        return BuiltSeries(terms, next, terms.last() / 2L, "Setiap suku dikalikan $ratio dari suku sebelumnya, sehingga ${terms.last()} × $ratio = $next.")
    }

    private fun buildAlternatingAdd(rng: Random, diff: Int): BuiltSeries {
        val start = rng.nextInt(10, 60).toLong()
        val a = rng.nextInt(4, if (diff == 1) 11 else 18).toLong()
        val b = -rng.nextInt(2, if (diff == 1) 6 else 11).toLong()
        val terms = mutableListOf(start)
        repeat(5) { idx -> terms.add(terms.last() + if (idx % 2 == 0) a else b) }
        val next = terms.last() + b
        return BuiltSeries(terms, next, 2L, "Pola bergantian +$a lalu $b. Setelah +$a pada suku terakhir, langkah berikutnya adalah ${terms.last()} $b = $next.")
    }

    private fun buildAlternatingMulSub(rng: Random): BuiltSeries {
        val start = rng.nextInt(3, 15).toLong()
        val sub = rng.nextInt(1, 7).toLong()
        val terms = mutableListOf(start)
        repeat(5) { idx -> terms.add(if (idx % 2 == 0) terms.last() * 2L else terms.last() - sub) }
        val next = terms.last() - sub
        return BuiltSeries(terms, next, sub.coerceAtLeast(2L), "Pola bergantian ×2 lalu -$sub. Suku berikutnya adalah ${terms.last()} - $sub = $next.")
    }

    private fun buildInterleaved(rng: Random): BuiltSeries {
        val a0 = rng.nextInt(3, 30).toLong()
        val b0 = rng.nextInt(25, 70).toLong()
        val da = rng.nextInt(3, 12).toLong()
        val db = -rng.nextInt(2, 9).toLong()
        val terms = listOf(a0, b0, a0 + da, b0 + db, a0 + 2 * da, b0 + 2 * db)
        val next = a0 + 3 * da
        return BuiltSeries(terms, next, da, "Deret terdiri dari dua pola selang-seling: suku ganjil (+$da) dan suku genap ($db). Suku ke-7 mengikuti pola ganjil: ${terms[4]} + $da = $next.")
    }

    private fun buildFibonacciLike(rng: Random): BuiltSeries {
        val a = rng.nextInt(2, 14).toLong()
        val b = rng.nextInt(a.toInt() + 1, 20).toLong()
        val terms = mutableListOf(a, b)
        repeat(4) { terms.add(terms[terms.lastIndex] + terms[terms.lastIndex - 1]) }
        val next = terms[terms.lastIndex] + terms[terms.lastIndex - 1]
        return BuiltSeries(
            terms = terms,
            nextVal = next,
            stepHint = terms[terms.lastIndex - 2].coerceAtLeast(3L),
            explanation = "Setiap suku merupakan jumlah dua suku sebelumnya: ${terms[terms.lastIndex - 1]} + ${terms.last()} = $next.",
        )
    }

    private fun buildOptions(answer: Long, stepHint: Long, rng: Random): List<ResolvedOption>? {
        val s = stepHint.coerceIn(1L, 14L)
        val plausible = listOf(answer - s, answer + s, answer - 2 * s, answer + 2 * s, answer - 1L, answer + 1L)
        return NumericOptionBuilder.buildLongOptions(
            answer = answer,
            step = s,
            plausibleMistakes = plausible,
            rng = rng,
            allowNegative = answer < 0,
        )
    }
}
