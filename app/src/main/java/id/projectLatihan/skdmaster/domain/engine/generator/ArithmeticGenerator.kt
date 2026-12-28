package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.engine.verify.ArithmeticVerifier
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
