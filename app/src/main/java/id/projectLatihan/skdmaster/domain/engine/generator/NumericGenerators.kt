package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.expr.AlgebraFormatter
import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.ExprEvaluator
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.engine.verify.ArithmeticVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.NumberSeriesVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.QuantCompareVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.QuantDomain
import id.projectLatihan.skdmaster.domain.engine.verify.QuantRelation
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlin.random.Random

class ArithmeticGenerator(
    private val randomProvider: RandomProvider,
) : QuestionGenerator {
    override val name: String = "numeric.arithmetic"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        repeat(60) {
            val built = when (diff) {
                1 -> when (rng.nextInt(6)) {
                    0 -> buildFractionSum(rng, diff)
                    1 -> buildPercentSum(rng, diff)
                    2 -> buildMixedOps(rng, diff)
                    3 -> NumericExtraBuilders.buildArithExtra(1, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    4 -> NumericExtraBuilders.buildArithExtra(2, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    else -> NumericExtraBuilders.buildArithExtra(5, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                }
                2 -> when (rng.nextInt(8)) {
                    0 -> buildFractionSum(rng, diff)
                    1 -> buildPercentSum(rng, diff)
                    2 -> buildDistributive(rng, diff)
                    3 -> buildMixedOps(rng, diff)
                    4 -> NumericExtraBuilders.buildArithExtra(0, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    5 -> NumericExtraBuilders.buildArithExtra(2, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    6 -> NumericExtraBuilders.buildArithExtra(3, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    else -> NumericExtraBuilders.buildArithExtra(4, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                }
                else -> when (rng.nextInt(8)) {
                    0 -> buildThreeTermFraction(rng)
                    1 -> buildPercentSum(rng, diff)
                    2 -> buildDistributive(rng, diff)
                    3 -> buildMixedOps(rng, diff)
                    4 -> NumericExtraBuilders.buildArithExtra(0, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    5 -> NumericExtraBuilders.buildArithExtra(1, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    6 -> NumericExtraBuilders.buildArithExtra(3, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                    else -> NumericExtraBuilders.buildArithExtra(4, rng, diff)?.let { BuiltArith(it.visibleExpr, it.displayExpr, it.answer, it.format, it.distractors, it.explanation) }
                }
            } ?: return@repeat

            val options = buildUniqueNumericOptions(built.answer, built.format, built.distractors, rng) ?: return@repeat
            if (!ArithmeticVerifier.verify(built.visibleExpr, options)) return@repeat

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.BERHITUNG,
                difficulty = diff,
                stem = "Hasil dari ${built.displayExpr} adalah...",
                options = options,
                explanation = "${built.explanation} Cara cepat: dahulukan tanda kurung/pangkat, lalu perkalian/pembagian, dan cek digit akhir untuk menyaring opsi.",
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class BuiltArith(
        val visibleExpr: String,
        val displayExpr: String,
        val answer: Rational,
        val format: String,
        val distractors: List<Rational>,
        val explanation: String,
    )

    private fun buildFractionSum(rng: Random, diff: Int): BuiltArith {
        val dens = if (diff == 1) listOf(2, 4, 5, 8, 10) else listOf(4, 5, 6, 8, 10, 12, 15)
        val d1 = dens[rng.nextInt(dens.size)]
        val d2 = dens[rng.nextInt(dens.size)]
        val n1 = rng.nextInt(1, d1)
        val n2 = rng.nextInt(1, d2)
        val isAdd = rng.nextBoolean()
        val r1 = Rational.of(n1, d1)
        val r2 = Rational.of(n2, d2)
        val (aNum, aDen, bNum, bDen) = if (!isAdd && r1 < r2) {
            listOf(n2, d2, n1, d1)
        } else {
            listOf(n1, d1, n2, d2)
        }
        val op = if (isAdd) "+" else "-"
        val expr = "$aNum/$aDen $op $bNum/$bDen"
        val ans = if (isAdd) Rational.of(aNum, aDen) + Rational.of(bNum, bDen)
        else Rational.of(aNum, aDen) - Rational.of(bNum, bDen)
        val dList = listOf(
            Rational.of(aNum + bNum, aDen + bDen),
            ans + Rational.of(1, aDen),
            ans - Rational.of(1, bDen),
            ans + Rational.of(1, 2),
            ans + Rational.of(1, 4),
        ).filter { !it.isNegative }
        return BuiltArith(
            visibleExpr = expr,
            displayExpr = expr,
            answer = ans,
            format = "fraction",
            distractors = dList,
            explanation = "Samakan penyebut lalu hitung $expr = ${ValueFormatter.format(EvalValue.Num(ans), "fraction")}.",
        )
    }

    private fun buildThreeTermFraction(rng: Random): BuiltArith {
        val dens = listOf(4, 6, 8, 10, 12)
        val d1 = dens[rng.nextInt(dens.size)]
        val d2 = dens[rng.nextInt(dens.size)]
        val d3 = dens[rng.nextInt(dens.size)]
        val n1 = rng.nextInt(1, d1)
        val n2 = rng.nextInt(1, d2)
        val n3 = rng.nextInt(1, d3)
        val r1 = Rational.of(n1, d1)
        val r2 = Rational.of(n2, d2)
        val r3 = Rational.of(n3, d3)
        val sum12 = r1 + r2
        val (expr, ans) = if (sum12 >= r3) {
            "$n1/$d1 + $n2/$d2 - $n3/$d3" to (sum12 - r3)
        } else {
            "$n1/$d1 + $n2/$d2 + $n3/$d3" to (sum12 + r3)
        }
        val dList = listOf(
            ans + Rational.of(1, d1),
            ans + Rational.of(1, d2),
            ans - Rational.of(1, d3),
            ans + Rational.of(1, 4),
            ans + Rational.of(1, 6),
        ).filter { !it.isNegative }
        return BuiltArith(
            visibleExpr = expr,
            displayExpr = expr,
            answer = ans,
            format = "fraction",
            distractors = dList,
            explanation = "Samakan penyebut tiga pecahan lalu hitung berurutan: $expr = ${ValueFormatter.format(EvalValue.Num(ans), "fraction")}.",
        )
    }

    private fun buildPercentSum(rng: Random, diff: Int): BuiltArith {
        val pcts = when (diff) {
            1 -> listOf(10, 20, 25, 50)
            2 -> listOf(10, 15, 20, 25, 30, 40, 50)
            else -> listOf(15, 25, 35, 45, 55, 65, 75)
        }
        val p1 = pcts[rng.nextInt(pcts.size)]
        val p2 = pcts[rng.nextInt(pcts.size)]
        val scale = if (diff == 1) 20 else 40
        val maxMult = when (diff) {
            1 -> 9
            2 -> 14
            else -> 22
        }
        val b1 = rng.nextInt(2, maxMult) * scale
        val b2 = rng.nextInt(2, maxMult) * 20
        val subtract = diff == 3 && (p1 * b1 > p2 * b2) && rng.nextBoolean()
        val part1 = Rational.of(p1 * b1, 100)
        val part2 = Rational.of(p2 * b2, 100)
        val ans = if (subtract) part1 - part2 else part1 + part2
        val op = if (subtract) "-" else "+"
        val expr = "($p1/100)*$b1 $op ($p2/100)*$b2"
        val disp = "$p1% × $b1 $op $p2% × $b2"
        val dList = listOf(
            ans + Rational.of(5),
            ans - Rational.of(5),
            ans + Rational.of(10),
            ans - Rational.of(10),
            ans + Rational.of(15),
        )
        return BuiltArith(
            visibleExpr = expr,
            displayExpr = disp,
            answer = ans,
            format = "int",
            distractors = dList,
            explanation = "$p1% × $b1 = $part1 dan $p2% × $b2 = $part2, sehingga $part1 $op $part2 = $ans.",
        )
    }

    private fun buildDistributive(rng: Random, diff: Int): BuiltArith {
        val k = if (diff <= 2) rng.nextInt(11, 29) else rng.nextInt(24, 67)
        val b = if (diff <= 2) rng.nextInt(8, 25) else rng.nextInt(18, 55)
        val diffs = if (diff <= 2) listOf(5, 10, 12, 15, 20) else listOf(13, 17, 19, 23, 25, 27)
        val delta = diffs[rng.nextInt(diffs.size)]
        val a = b + delta
        val extra = if (diff == 3) rng.nextInt(15, 85) else 0
        val ans = Rational.of(delta * k + extra)
        val expr = if (extra > 0) "$a * $k - $b * $k + $extra" else "$a * $k - $b * $k"
        val disp = if (extra > 0) "$a × $k - $b × $k + $extra" else "$a × $k - $b × $k"
        val dList = listOf(
            Rational.of((delta + 1) * k + extra),
            Rational.of((delta - 1) * k + extra),
            ans + Rational.of(10),
            ans - Rational.of(10),
            Rational.of((a + b) * k + extra),
        )
        val expl = if (extra > 0) {
            "Gunakan sifat distributif: ($a - $b) × $k + $extra = $delta × $k + $extra = $ans."
        } else {
            "Gunakan sifat distributif: ($a - $b) × $k = $delta × $k = $ans."
        }
        return BuiltArith(expr, disp, ans, "int", dList, expl)
    }

    private fun buildMixedOps(rng: Random, diff: Int): BuiltArith {
        val d = rng.nextInt(3, if (diff == 1) 8 else 14)
        val q = rng.nextInt(3, if (diff == 1) 10 else 22)
        val m = d * q
        val a = rng.nextInt(if (diff == 3) 40 else 12, if (diff == 3) 140 else 65)
        val b = rng.nextInt(3, if (diff == 3) 18 else 12)
        val c = rng.nextInt(2, if (diff == 3) 14 else 9)
        val ans = if (diff == 1) Rational.of(a + b * c) else Rational.of(a + b * c - q)
        val expr = if (diff == 1) "$a + $b * $c" else "$a + $b * $c - $m / $d"
        val disp = if (diff == 1) "$a + $b × $c" else "$a + $b × $c - $m : $d"
        val dList = listOf(
            Rational.of((a + b) * c - if (diff == 1) 0 else q),
            ans + Rational.of(2),
            ans - Rational.of(2),
            ans + Rational.of(4),
            ans - Rational.of(4),
        )
        val expl = if (diff == 1) {
            "Dahulukan perkalian: $a + (${b * c}) = $ans."
        } else {
            "Dahulukan perkalian dan pembagian: $a + (${b * c}) - ($q) = $ans."
        }
        return BuiltArith(expr, disp, ans, "int", dList, expl)
    }

    private fun buildUniqueNumericOptions(
        answer: Rational,
        format: String,
        candidates: List<Rational>,
        rng: Random,
    ): List<ResolvedOption>? {
        val step = if (format == "fraction") Rational.of(1, 6) else Rational.of(5)
        return NumericOptionBuilder.buildRationalOptions(
            answer = answer,
            format = format,
            step = step,
            plausibleMistakes = candidates,
            rng = rng,
            allowNegative = answer.isNegative,
        ) ?: NumericOptionBuilder.buildRationalOptions(
            answer = answer,
            format = format,
            step = if (format == "fraction") Rational.of(1, 12) else Rational.ONE,
            plausibleMistakes = candidates,
            rng = rng,
            allowNegative = answer.isNegative,
        )
    }
}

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

class QuantCompareGenerator(
    private val randomProvider: RandomProvider,
) : QuestionGenerator {
    override val name: String = "numeric.quant_compare"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        // Balance A (P>Q), B (P<Q), C (P=Q), D (ND) near ~25% each so letter-position guessing fails.
        val desiredRelation = QuantRelation.entries[rng.nextInt(4)]
        repeat(160) { attempt ->
            val spec = when {
                desiredRelation == QuantRelation.EQUAL && attempt < 120 -> buildBalancedEqualSpec(rng, diff)
                desiredRelation == QuantRelation.INDETERMINATE && attempt < 120 -> buildBalancedIndeterminateSpec(rng, diff)
                else -> when (diff) {
                    1 -> when (rng.nextInt(6)) {
                        0 -> buildConcreteComparison(rng)
                        1 -> buildLinearPositiveDomain(rng)
                        2 -> buildNegativeDomainVaried(rng)
                        3 -> buildQuadraticVariedDomain(rng)
                        4 -> NumericExtraBuilders.buildQuantExtra(0, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        else -> NumericExtraBuilders.buildQuantExtra(2, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                    }
                    2 -> when (rng.nextInt(7)) {
                        0 -> buildConcreteComparison(rng)
                        1 -> buildNegativeDomainVaried(rng)
                        2 -> buildThreeDataComparison(rng, allowNegative = true)
                        3 -> buildQuadraticVariedDomain(rng)
                        4 -> NumericExtraBuilders.buildQuantExtra(0, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        5 -> NumericExtraBuilders.buildQuantExtra(1, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        else -> NumericExtraBuilders.buildQuantExtra(2, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                    }
                    else -> when (rng.nextInt(7)) {
                        0 -> buildNegativeDomainVaried(rng)
                        1 -> buildQuadraticVariedDomain(rng)
                        2 -> buildThreeDataComparison(rng, allowNegative = true)
                        3 -> buildShiftedLinearDomain(rng)
                        4 -> NumericExtraBuilders.buildQuantExtra(0, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        5 -> NumericExtraBuilders.buildQuantExtra(1, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        else -> NumericExtraBuilders.buildQuantExtra(3, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                    }
                }
            }
            val proved = QuantCompareVerifier.proveRelation(spec.pExpr, spec.qExpr, spec.domain) ?: return@repeat
            if (attempt < 120 && proved != desiredRelation) return@repeat
            val options = listOf(
                ResolvedOption("gt", "P > Q", if (proved == QuantRelation.GREATER) 5 else 0),
                ResolvedOption("lt", "P < Q", if (proved == QuantRelation.LESS) 5 else 0),
                ResolvedOption("eq", "P = Q", if (proved == QuantRelation.EQUAL) 5 else 0),
                ResolvedOption(
                    "nd",
                    "Hubungan P dan Q tidak dapat ditentukan",
                    if (proved == QuantRelation.INDETERMINATE) 5 else 0,
                ),
            )
            if (!QuantCompareVerifier.verify(spec.pExpr, spec.qExpr, spec.domain, options)) return@repeat

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.PERBANDINGAN_KUANTITATIF,
                difficulty = diff,
                stem = spec.stem,
                options = options,
                explanation = "${spec.explanation} Cara cepat: uji 2–3 angka ekstrem sesuai domain (termasuk pecahan 0 < x < 1 bila diizinkan) pada P − Q.",
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private fun buildBalancedEqualSpec(rng: Random, diff: Int): QuantSpec {
        val a = rng.nextInt(2, 9)
        val b = rng.nextInt(2, 12)
        val swap = rng.nextBoolean()
        return when (rng.nextInt(if (diff == 1) 2 else 3)) {
            0 -> {
                val pct = listOf(20, 25, 40, 50, 60, 75, 80)[rng.nextInt(7)]
                val base = rng.nextInt(2, 15) * 20
                val exact = pct * base / 100
                val div = listOf(2, 4, 5)[rng.nextInt(3)]
                val numer = exact * div
                val pExpr = if (swap) "$numer / $div" else "($pct/100)*$base"
                val qExpr = if (swap) "($pct/100)*$base" else "$numer / $div"
                val pTxt = if (swap) "$numer/$div" else "$pct% dari $base"
                val qTxt = if (swap) "$pct% dari $base" else "$numer/$div"
                QuantSpec(
                    stem = "Diketahui P = $pTxt dan Q = $qTxt. Manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.Constant,
                    explanation = "P = $exact dan Q = $exact, sehingga P = Q.",
                )
            }
            1 -> {
                val d = rng.nextInt(2, 10)
                val pExpr = if (swap) "$a * x + ${a * d}" else "$a * (x + $d)"
                val qExpr = if (swap) "$a * (x + $d)" else "$a * x + ${a * d}"
                val pTxt = if (swap) "${a}x + ${a * d}" else "$a(x + $d)"
                val qTxt = if (swap) "$a(x + $d)" else "${a}x + ${a * d}"
                val dom = if (diff == 1) QuantDomain.XGreaterThan(0) else QuantDomain.XLessThan(0)
                val domTxt = if (diff == 1) "x > 0" else "x < 0"
                QuantSpec(
                    stem = "Diketahui $domTxt. Jika P = $pTxt dan Q = $qTxt, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = dom,
                    explanation = "Dengan sifat distributif, $a(x + $d) = ${a}x + ${a * d} untuk seluruh nilai x, sehingga P = Q.",
                )
            }
            else -> {
                val pDisp = "(x + $b)² - ${2 * b}x"
                val qDisp = "x² + ${b * b}"
                val pExpr = if (swap) "x ^ 2 + ${b * b}" else "(x + $b) ^ 2 - ${2 * b} * x"
                val qExpr = if (swap) "(x + $b) ^ 2 - ${2 * b} * x" else "x ^ 2 + ${b * b}"
                QuantSpec(
                    stem = "Diketahui x > 0. Jika P = ${if (swap) qDisp else pDisp} dan Q = ${if (swap) pDisp else qDisp}, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XGreaterThan(0),
                    explanation = "Penjabaran (x + $b)² - ${2 * b}x = x² + ${2 * b}x + ${b * b} - ${2 * b}x = x² + ${b * b}, sehingga P = Q.",
                )
            }
        }
    }

    private fun buildBalancedIndeterminateSpec(rng: Random, diff: Int): QuantSpec {
        val k = rng.nextInt(2, 9)
        val swap = rng.nextBoolean()
        return when (rng.nextInt(if (diff == 1) 2 else 3)) {
            0 -> {
                val pExpr = if (swap) "$k * x" else "x ^ 2"
                val qExpr = if (swap) "x ^ 2" else "$k * x"
                val pDisp = if (swap) "${k}x" else "x²"
                val qDisp = if (swap) "x²" else "${k}x"
                QuantSpec(
                    stem = "Diketahui x adalah bilangan bulat positif. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XPositiveInt,
                    explanation = "Saat x = 1 nilai x² < ${k}x, saat x = $k bernilai sama, dan saat x = ${k + 1} nilai x² > ${k}x. Hubungan P dan Q tidak dapat ditentukan.",
                )
            }
            1 -> {
                val a = rng.nextInt(2, 6)
                val b = a + rng.nextInt(1, 4)
                val cross = rng.nextInt(2, 7)
                val c1 = (b - a) * cross
                val pExpr = if (swap) "$b * x" else "$a * x - $c1"
                val qExpr = if (swap) "$a * x - $c1" else "$b * x"
                val pDisp = if (swap) "${b}x" else "${a}x - $c1"
                val qDisp = if (swap) "${a}x - $c1" else "${b}x"
                QuantSpec(
                    stem = "Diketahui x < 0. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XLessThan(0),
                    explanation = "Garis berpotongan di x = -$cross sehingga di sekitar titik tersebut urutan besar P dan Q berbalik. Hubungan P dan Q tidak dapat ditentukan.",
                )
            }
            else -> {
                val add = rng.nextInt(2, 16)
                QuantSpec(
                    stem = "Diketahui a > 0 > b dengan konstanta $add. Jika P = a + b + $add dan Q = $add, manakah hubungan yang benar antara P dan Q?",
                    pExpr = "a + b + $add",
                    qExpr = "$add",
                    domain = QuantDomain.AGtZeroGtB,
                    explanation = "Tanda a + b bergantung pada perbandingan |a| dan |b| (bisa positif, nol, atau negatif), sehingga hubungan P dan Q tidak dapat ditentukan.",
                )
            }
        }
    }

    private data class QuantSpec(
        val stem: String,
        val pExpr: String,
        val qExpr: String,
        val domain: QuantDomain,
        val explanation: String,
    )

    private fun buildConcreteComparison(rng: Random): QuantSpec {
        val p1 = listOf(15, 20, 25, 30, 40, 50, 60)[rng.nextInt(7)]
        val base1 = rng.nextInt(3, 15) * 20
        val num = rng.nextInt(1, 6)
        val den = listOf(4, 5, 8, 10)[rng.nextInt(4)]
        val base2 = rng.nextInt(2, 12) * den * 5
        val pctExpr = "($p1/100)*$base1"
        val fracExpr = "($num/$den)*$base2"
        val pctLabel = "$p1% dari $base1"
        val fracLabel = "$num/$den dari $base2"
        val swap = rng.nextBoolean()
        val pExpr = if (swap) fracExpr else pctExpr
        val qExpr = if (swap) pctExpr else fracExpr
        val pText = if (swap) fracLabel else pctLabel
        val qText = if (swap) pctLabel else fracLabel
        val pVal = ExprEvaluator.evalRational(pExpr)
        val qVal = ExprEvaluator.evalRational(qExpr)
        val sym = when {
            pVal > qVal -> "P > Q"
            pVal < qVal -> "P < Q"
            else -> "P = Q"
        }
        return QuantSpec(
            stem = "Diketahui P = $pText dan Q = $qText. Manakah hubungan yang benar antara P dan Q?",
            pExpr = pExpr,
            qExpr = qExpr,
            domain = QuantDomain.Constant,
            explanation = "P = $pVal dan Q = $qVal, sehingga berlaku $sym.",
        )
    }

    private fun buildLinearPositiveDomain(rng: Random): QuantSpec {
        val m = rng.nextInt(2, 9)
        val c1 = rng.nextInt(1, 20)
        val c2 = rng.nextInt(1, 20)
        val rel = when {
            c1 > c2 -> "P > Q"
            c1 < c2 -> "P < Q"
            else -> "P = Q"
        }
        return QuantSpec(
            stem = "Diketahui x > 0. Jika P = ${m}x + $c1 dan Q = ${m}x + $c2, manakah hubungan yang benar antara P dan Q?",
            pExpr = "$m * x + $c1",
            qExpr = "$m * x + $c2",
            domain = QuantDomain.XGreaterThan(0),
            explanation = "Selisih P - Q = (${m}x + $c1) - (${m}x + $c2) = ${c1 - c2}, berlaku tetap untuk setiap x > 0 sehingga $rel.",
        )
    }

    /**
     * Non-guessable x < 0 family: produces P > Q, P < Q, P = Q, AND INDETERMINATE unpredictably!
     */
    private fun buildNegativeDomainVaried(rng: Random): QuantSpec {
        return when (rng.nextInt(4)) {
            0 -> {
                // Random order of coefficients a vs b -> equally likely P > Q or P < Q!
                val a = rng.nextInt(2, 9)
                val delta = rng.nextInt(1, 5)
                val swap = rng.nextBoolean()
                val pCoef = if (swap) a + delta else a
                val qCoef = if (swap) a else a + delta
                val c = rng.nextInt(1, 18)
                val rel = if (pCoef < qCoef) "P > Q" else "P < Q"
                QuantSpec(
                    stem = "Diketahui x < 0. Jika P = ${pCoef}x + $c dan Q = ${qCoef}x + $c, manakah hubungan yang benar antara P dan Q?",
                    pExpr = "$pCoef * x + $c",
                    qExpr = "$qCoef * x + $c",
                    domain = QuantDomain.XLessThan(0),
                    explanation = "Karena x < 0, mengalikan x dengan koefisien lebih besar menghasilkan nilai lebih kecil. Di sini $pCoef vs $qCoef menghasilkan $rel.",
                )
            }
            1 -> {
                // Algebraic equivalence even on x < 0 -> P = Q!
                val a = rng.nextInt(2, 9)
                val d = rng.nextInt(2, 12)
                QuantSpec(
                    stem = "Diketahui x < 0. Jika P = $a(x + $d) dan Q = ${a}x + ${a * d}, manakah hubungan yang benar antara P dan Q?",
                    pExpr = "$a * (x + $d)",
                    qExpr = "$a * x + ${a * d}",
                    domain = QuantDomain.XLessThan(0),
                    explanation = "Dengan sifat distributif, $a(x + $d) = ${a}x + ${a * d} untuk semua x, sehingga P = Q.",
                )
            }
            2 -> {
                // Lines cross at negative x = -k -> INDETERMINATE on x < 0!
                val a = rng.nextInt(2, 6)
                val b = a + rng.nextInt(1, 4)
                val cross = rng.nextInt(2, 8) // lines meet at x = -cross < 0
                val c1 = (b - a) * cross
                val swap = rng.nextBoolean()
                val pExpr = if (swap) "$b * x" else "$a * x - $c1"
                val qExpr = if (swap) "$a * x - $c1" else "$b * x"
                val pDisp = if (swap) "${b}x" else "${a}x - $c1"
                val qDisp = if (swap) "${a}x - $c1" else "${b}x"
                QuantSpec(
                    stem = "Diketahui x < 0. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XLessThan(0),
                    explanation = "Untuk x = -$cross diperoleh P = Q, sedangkan untuk x = -1 dan x = -${cross + 5} tanda perbandingannya berbalik. Jadi hubungan P dan Q tidak dapat ditentukan.",
                )
            }
            else -> {
                // x^2 vs k*x on x < 0 (always positive vs negative, swapped 50% for P < Q or P > Q!)
                val k = rng.nextInt(2, 10)
                val swap = rng.nextBoolean()
                val pExpr = if (swap) "$k * x" else "x ^ 2"
                val qExpr = if (swap) "x ^ 2" else "$k * x"
                val pDisp = if (swap) "${k}x" else "x²"
                val qDisp = if (swap) "x²" else "${k}x"
                val rel = if (swap) "P < Q" else "P > Q"
                QuantSpec(
                    stem = "Diketahui x < 0. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XLessThan(0),
                    explanation = "Karena x < 0, maka x² selalu positif sedangkan ${k}x selalu negatif, sehingga $rel.",
                )
            }
        }
    }

    /**
     * Non-guessable x² vs kx family: varies domain across x > k (strict), 0 < x < k (strict opposite),
     * algebraic identity (P = Q), and x > 0 / positive int (INDETERMINATE)!
     */
    private fun buildQuadraticVariedDomain(rng: Random): QuantSpec {
        val k = rng.nextInt(2, 10)
        val swap = rng.nextBoolean()
        return when (rng.nextInt(4)) {
            0 -> {
                // x > k -> x² > kx (or swapped -> P < Q)
                val pExpr = if (swap) "$k * x" else "x ^ 2"
                val qExpr = if (swap) "x ^ 2" else "$k * x"
                val pDisp = if (swap) "${k}x" else "x²"
                val qDisp = if (swap) "x²" else "${k}x"
                val rel = if (swap) "P < Q" else "P > Q"
                QuantSpec(
                    stem = "Diketahui x > $k. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XGreaterThan(k),
                    explanation = "Karena x > $k > 0, maka x² - ${k}x = x(x - $k) > 0, sehingga x² > ${k}x dan berlaku $rel.",
                )
            }
            1 -> {
                // 0 < x < k -> x² < kx (or swapped -> P > Q)
                val pExpr = if (swap) "$k * x" else "x ^ 2"
                val qExpr = if (swap) "x ^ 2" else "$k * x"
                val pDisp = if (swap) "${k}x" else "x²"
                val qDisp = if (swap) "x²" else "${k}x"
                val rel = if (swap) "P > Q" else "P < Q"
                QuantSpec(
                    stem = "Diketahui 0 < x < $k. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XBetween(0, k),
                    explanation = "Untuk 0 < x < $k, nilai x - $k negatif sehingga x(x - $k) < 0, maka x² < ${k}x dan berlaku $rel.",
                )
            }
            2 -> {
                // Algebraic quadratic identity -> P = Q
                val pDisp = "(x + $k)² - ${2 * k}x"
                val qDisp = "x² + ${k * k}"
                QuantSpec(
                    stem = "Diketahui x > 0. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = "(x + $k) ^ 2 - ${2 * k} * x",
                    qExpr = "x ^ 2 + ${k * k}",
                    domain = QuantDomain.XGreaterThan(0),
                    explanation = "Jabarkan P = x² + ${2 * k}x + ${k * k} - ${2 * k}x = x² + ${k * k} = Q, sehingga P = Q.",
                )
            }
            else -> {
                // Unbounded positive int -> crosses at x = k -> INDETERMINATE
                val pExpr = if (swap) "$k * x" else "x ^ 2"
                val qExpr = if (swap) "x ^ 2" else "$k * x"
                val pDisp = if (swap) "${k}x" else "x²"
                val qDisp = if (swap) "x²" else "${k}x"
                QuantSpec(
                    stem = "Diketahui x adalah bilangan bulat positif. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XPositiveInt,
                    explanation = "Saat x = 1 nilai x² < ${k}x, saat x = $k nilainya sama, dan saat x = ${k + 1} nilai x² > ${k}x. Hubungan P dan Q tidak dapat ditentukan.",
                )
            }
        }
    }

    private fun buildThreeDataComparison(rng: Random, allowNegative: Boolean): QuantSpec {
        val k = rng.nextInt(2, 8)
        val add = rng.nextInt(2, 18)
        val mode = if (allowNegative) rng.nextInt(3) else 0
        val swap = rng.nextBoolean()
        return when (mode) {
            0 -> {
                val pExpr = if (swap) "$k * b + $add" else "$k * a + $add"
                val qExpr = if (swap) "$k * a + $add" else "$k * b + $add"
                val pDisp = if (swap) "${k}b + $add" else "${k}a + $add"
                val qDisp = if (swap) "${k}a + $add" else "${k}b + $add"
                val rel = if (swap) "P < Q" else "P > Q"
                QuantSpec(
                    stem = "Diketahui a > b > 0 dengan konstanta $add. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.AGtBGtZero,
                    explanation = "Karena a > b > 0 dan pengali $k positif, maka ${k}a > ${k}b sehingga $rel.",
                )
            }
            1 -> {
                // a < b < 0: squares flip inequality (a² > b²)!
                val pExpr = if (swap) "b ^ 2 + $add" else "a ^ 2 + $add"
                val qExpr = if (swap) "a ^ 2 + $add" else "b ^ 2 + $add"
                val pDisp = if (swap) "b² + $add" else "a² + $add"
                val qDisp = if (swap) "a² + $add" else "b² + $add"
                val rel = if (swap) "P < Q" else "P > Q"
                QuantSpec(
                    stem = "Diketahui a < b < 0 dengan konstanta $add. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.ALtBLtZero,
                    explanation = "Karena a < b < 0, maka |a| > |b| sehingga a² > b², menghasilkan $rel.",
                )
            }
            else -> {
                // a > 0 > b: a + b vs 0 is indeterminate, while a - b vs 0 is strictly positive!
                val indeterminate = rng.nextBoolean()
                if (indeterminate) {
                    QuantSpec(
                        stem = "Diketahui a > 0 > b dengan konstanta $add. Jika P = a + b + $add dan Q = $add, manakah hubungan yang benar antara P dan Q?",
                        pExpr = "a + b + $add",
                        qExpr = "$add",
                        domain = QuantDomain.AGtZeroGtB,
                        explanation = "Tanda a + b bergantung pada besar |a| dibanding |b| (bisa positif, nol, atau negatif), sehingga hubungan P dan Q tidak dapat ditentukan.",
                    )
                } else {
                    val pExpr = if (swap) "$add" else "a - b + $add"
                    val qExpr = if (swap) "a - b + $add" else "$add"
                    val pDisp = if (swap) "$add" else "a - b + $add"
                    val qDisp = if (swap) "a - b + $add" else "$add"
                    val rel = if (swap) "P < Q" else "P > Q"
                    QuantSpec(
                        stem = "Diketahui a > 0 > b dengan konstanta $add. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
                        pExpr = pExpr,
                        qExpr = qExpr,
                        domain = QuantDomain.AGtZeroGtB,
                        explanation = "Karena a > 0 dan b < 0, maka a - b selalu positif, sehingga a - b + $add > $add dan berlaku $rel.",
                    )
                }
            }
        }
    }

    private fun buildShiftedLinearDomain(rng: Random): QuantSpec {
        val bound = rng.nextInt(3, 12)
        val m1 = rng.nextInt(2, 7)
        val m2 = m1 + rng.nextInt(1, 4)
        val c1 = rng.nextInt(2, 16)
        // At x = bound, m2*bound - m1*bound = (m2 - m1)*bound; choose c2 so strict inequality holds for x > bound!
        val c2 = c1 - (m2 - m1) * bound + rng.nextInt(0, 5)
        val swap = rng.nextBoolean()
        val pExpr = if (swap) "$m2 * x + $c2" else "$m1 * x + $c1"
        val qExpr = if (swap) "$m1 * x + $c1" else "$m2 * x + $c2"
        val pDisp = if (swap) AlgebraFormatter.linear("x", m2, c2) else AlgebraFormatter.linear("x", m1, c1)
        val qDisp = if (swap) AlgebraFormatter.linear("x", m1, c1) else AlgebraFormatter.linear("x", m2, c2)
        val diffDisp = AlgebraFormatter.linear("x", m2 - m1, c2 - c1)
        val rel = if (swap) "P > Q" else "P < Q"
        return QuantSpec(
            stem = "Diketahui x > $bound. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
            pExpr = pExpr,
            qExpr = qExpr,
            domain = QuantDomain.XGreaterThan(bound),
            explanation = "Bandingkan selisih (${AlgebraFormatter.linear("x", m2, c2)}) - (${AlgebraFormatter.linear("x", m1, c1)}) = $diffDisp. Untuk setiap x > $bound, nilainya selalu positif sehingga $rel.",
        )
    }
}
