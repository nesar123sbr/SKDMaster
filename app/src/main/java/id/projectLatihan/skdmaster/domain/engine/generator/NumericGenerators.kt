package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.PoolProvider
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
        repeat(60) {
            val variant = rng.nextInt(4)
            val built = when (variant) {
                0 -> buildFractionSum(rng)
                1 -> buildPercentSum(rng)
                2 -> buildDistributive(rng)
                else -> buildMixedOps(rng)
            } ?: return@repeat

            val options = buildUniqueNumericOptions(built.answer, built.format, built.distractors, rng) ?: return@repeat
            if (!ArithmeticVerifier.verify(built.visibleExpr, options)) return@repeat

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.BERHITUNG,
                difficulty = raw.difficulty.coerceIn(1, 3),
                stem = "Hasil dari ${built.displayExpr} adalah...",
                options = options,
                explanation = built.explanation,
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

    private fun buildFractionSum(rng: Random): BuiltArith {
        val dens = listOf(4, 5, 6, 8, 10, 12)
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

    private fun buildPercentSum(rng: Random): BuiltArith {
        val pcts = listOf(10, 15, 20, 25, 30, 40, 50)
        val p1 = pcts[rng.nextInt(pcts.size)]
        val p2 = pcts[rng.nextInt(pcts.size)]
        val b1 = rng.nextInt(2, 10) * 40
        val b2 = rng.nextInt(2, 10) * 20
        val part1 = Rational.of(p1 * b1, 100)
        val part2 = Rational.of(p2 * b2, 100)
        val ans = part1 + part2
        val expr = "($p1/100)*$b1 + ($p2/100)*$b2"
        val disp = "$p1% × $b1 + $p2% × $b2"
        val dList = listOf(ans + Rational.of(5), ans - Rational.of(5), ans + Rational.of(10), ans - Rational.of(10), ans + Rational.of(15))
        return BuiltArith(
            visibleExpr = expr,
            displayExpr = disp,
            answer = ans,
            format = "int",
            distractors = dList,
            explanation = "$p1% × $b1 = $part1 dan $p2% × $b2 = $part2, sehingga jumlahnya $part1 + $part2 = $ans.",
        )
    }

    private fun buildDistributive(rng: Random): BuiltArith {
        val k = rng.nextInt(11, 29)
        val b = rng.nextInt(8, 25)
        val diff = listOf(5, 10, 12, 15, 20)[rng.nextInt(5)]
        val a = b + diff
        val ans = Rational.of(diff * k)
        val expr = "$a * $k - $b * $k"
        val disp = "$a × $k - $b × $k"
        val dList = listOf(
            Rational.of((diff + 1) * k),
            Rational.of((diff - 1) * k),
            ans + Rational.of(10),
            ans - Rational.of(10),
            Rational.of((a + b) * k),
        )
        return BuiltArith(
            visibleExpr = expr,
            displayExpr = disp,
            answer = ans,
            format = "int",
            distractors = dList,
            explanation = "Gunakan sifat distributif: ($a - $b) × $k = $diff × $k = $ans.",
        )
    }

    private fun buildMixedOps(rng: Random): BuiltArith {
        val d = rng.nextInt(3, 12)
        val q = rng.nextInt(4, 15)
        val m = d * q
        val a = rng.nextInt(15, 60)
        val b = rng.nextInt(3, 12)
        val c = rng.nextInt(2, 9)
        val ans = Rational.of(a + b * c - q)
        val expr = "$a + $b * $c - $m / $d"
        val disp = "$a + $b × $c - $m : $d"
        val dList = listOf(
            Rational.of((a + b) * c - q),
            ans + Rational.of(2),
            ans - Rational.of(2),
            ans + Rational.of(4),
            ans - Rational.of(4),
        )
        return BuiltArith(
            visibleExpr = expr,
            displayExpr = disp,
            answer = ans,
            format = "int",
            distractors = dList,
            explanation = "Dahulukan perkalian dan pembagian: $a + (${b * c}) - ($q) = $ans.",
        )
    }

    private fun buildUniqueNumericOptions(
        answer: Rational,
        format: String,
        candidates: List<Rational>,
        rng: Random,
    ): List<ResolvedOption>? {
        val ansText = ValueFormatter.format(EvalValue.Num(answer), format) ?: return null
        val distractors = linkedSetOf<String>()
        for (c in candidates) {
            if (distractors.size >= 4) break
            val txt = ValueFormatter.format(EvalValue.Num(c), format) ?: continue
            if (txt != ansText) distractors.add(txt)
        }
        var offset = 1
        while (distractors.size < 4 && offset <= 20) {
            val delta = if (format == "fraction") Rational.of(offset, 6) else Rational.of(offset)
            for (cand in listOf(answer + delta, answer - delta)) {
                if (distractors.size >= 4) break
                if (cand.isNegative && !answer.isNegative) continue
                val txt = ValueFormatter.format(EvalValue.Num(cand), format) ?: continue
                if (txt != ansText) distractors.add(txt)
            }
            offset++
        }
        if (distractors.size < 4) return null
        return buildList {
            add(ResolvedOption("ans", ansText, 5))
            distractors.take(4).forEachIndexed { i, t -> add(ResolvedOption("d${i + 1}", t, 0)) }
        }.shuffled(rng)
    }
}

class NumberSeriesGenerator(
    private val randomProvider: RandomProvider,
) : QuestionGenerator {
    override val name: String = "numeric.series"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        repeat(80) {
            val family = rng.nextInt(6)
            val built = when (family) {
                0 -> buildArithmetic(rng)
                1 -> buildSecondOrder(rng)
                2 -> buildGeometric(rng)
                3 -> buildAlternatingAdd(rng)
                4 -> buildAlternatingMulSub(rng)
                else -> buildInterleaved(rng)
            }
            val options = buildOptions(built.nextVal, built.stepHint, rng) ?: return@repeat
            if (!NumberSeriesVerifier.verify(built.terms, options)) return@repeat

            val displayTerms = built.terms.joinToString(", ")
            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.DERET_ANGKA,
                difficulty = raw.difficulty.coerceIn(1, 3),
                stem = "Lanjutkan deret angka berikut: $displayTerms, ...",
                options = options,
                explanation = built.explanation,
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

    private fun buildArithmetic(rng: Random): BuiltSeries {
        val start = rng.nextInt(5, 40).toLong()
        val diff = listOf(-9L, -7L, -5L, -4L, 4L, 6L, 7L, 8L, 9L, 11L, 13L)[rng.nextInt(11)]
        val actualStart = if (diff < 0) start + (-diff * 7) else start
        val terms = List(6) { i -> actualStart + diff * i }
        val next = actualStart + diff * 6
        val sign = if (diff > 0) "+$diff" else "$diff"
        return BuiltSeries(terms, next, kotlin.math.abs(diff), "Setiap suku berubah tetap sebesar $sign, sehingga suku berikutnya ${terms.last()} $sign = $next.")
    }

    private fun buildSecondOrder(rng: Random): BuiltSeries {
        val start = rng.nextInt(2, 20).toLong()
        val d0 = rng.nextInt(2, 7).toLong()
        val dd = rng.nextInt(1, 5).toLong()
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
        val start = rng.nextInt(2, 6).toLong()
        val ratio = listOf(2L, 3L)[rng.nextInt(2)]
        val count = if (ratio == 2L) 6 else 5
        val terms = mutableListOf(start)
        repeat(count - 1) { terms.add(terms.last() * ratio) }
        val next = terms.last() * ratio
        return BuiltSeries(terms, next, terms.last() / 2L, "Setiap suku dikalikan $ratio dari suku sebelumnya, sehingga ${terms.last()} × $ratio = $next.")
    }

    private fun buildAlternatingAdd(rng: Random): BuiltSeries {
        val start = rng.nextInt(10, 40).toLong()
        val a = rng.nextInt(4, 12).toLong()
        val b = -rng.nextInt(2, 7).toLong()
        val terms = mutableListOf(start)
        repeat(5) { idx ->
            terms.add(terms.last() + if (idx % 2 == 0) a else b)
        }
        val next = terms.last() + b // index 5 -> odd step -> b
        return BuiltSeries(
            terms = terms,
            nextVal = next,
            stepHint = 2L,
            explanation = "Pola bergantian +$a lalu $b. Setelah +$a pada suku terakhir, langkah berikutnya adalah ${terms.last()} $b = $next.",
        )
    }

    private fun buildAlternatingMulSub(rng: Random): BuiltSeries {
        val start = rng.nextInt(3, 9).toLong()
        val sub = rng.nextInt(1, 5).toLong()
        val terms = mutableListOf(start)
        repeat(5) { idx ->
            terms.add(if (idx % 2 == 0) terms.last() * 2L else terms.last() - sub)
        }
        val next = terms.last() - sub // step index 5 -> subtract
        return BuiltSeries(
            terms = terms,
            nextVal = next,
            stepHint = sub.coerceAtLeast(2L),
            explanation = "Pola bergantian ×2 lalu -$sub. Suku berikutnya adalah ${terms.last()} - $sub = $next.",
        )
    }

    private fun buildInterleaved(rng: Random): BuiltSeries {
        val a0 = rng.nextInt(3, 20).toLong()
        val b0 = rng.nextInt(25, 50).toLong()
        val da = rng.nextInt(3, 8).toLong()
        val db = -rng.nextInt(2, 6).toLong()
        val terms = listOf(a0, b0, a0 + da, b0 + db, a0 + 2 * da, b0 + 2 * db)
        val next = a0 + 3 * da
        return BuiltSeries(
            terms = terms,
            nextVal = next,
            stepHint = da,
            explanation = "Deret terdiri dari dua pola selang-seling: suku ganjil (+$da) dan suku genap ($db). Suku ke-7 mengikuti pola ganjil: ${terms[4]} + $da = $next.",
        )
    }

    private fun buildOptions(answer: Long, stepHint: Long, rng: Random): List<ResolvedOption>? {
        val s = stepHint.coerceIn(1L, 12L)
        val rawOffsets = listOf(-2 * s, -s, -1L, 1L, s, 2 * s, 3L, -3L, s + 2L).shuffled(rng)
        val distractors = linkedSetOf<Long>()
        for (off in rawOffsets) {
            if (distractors.size >= 4) break
            val cand = answer + off
            if (cand != answer && (answer < 0 || cand > 0)) {
                distractors.add(cand)
            }
        }
        if (distractors.size < 4) return null
        return buildList {
            add(ResolvedOption("ans", answer.toString(), 5))
            distractors.take(4).forEachIndexed { i, v -> add(ResolvedOption("d${i + 1}", v.toString(), 0)) }
        }.shuffled(rng)
    }
}

class QuantCompareGenerator(
    private val randomProvider: RandomProvider,
) : QuestionGenerator {
    override val name: String = "numeric.quant_compare"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        repeat(60) {
            val variant = rng.nextInt(5)
            val spec = when (variant) {
                0 -> buildConcreteComparison(rng)
                1 -> buildLinearPositiveDomain(rng)
                2 -> buildLinearNegativeDomain(rng)
                3 -> buildThreeDataComparison(rng)
                else -> buildIndeterminateQuadratic(rng)
            }
            val proved = QuantCompareVerifier.proveRelation(spec.pExpr, spec.qExpr, spec.domain) ?: return@repeat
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
                difficulty = raw.difficulty.coerceIn(1, 3),
                stem = spec.stem,
                options = options,
                explanation = spec.explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class QuantSpec(
        val stem: String,
        val pExpr: String,
        val qExpr: String,
        val domain: QuantDomain,
        val explanation: String,
    )

    private fun buildConcreteComparison(rng: Random): QuantSpec {
        val p1 = listOf(20, 25, 30, 40, 50)[rng.nextInt(5)]
        val base1 = rng.nextInt(3, 10) * 20
        val num = rng.nextInt(1, 5)
        val den = listOf(4, 5, 8, 10)[rng.nextInt(4)]
        val base2 = rng.nextInt(2, 8) * den * 5
        val pExpr = "($p1/100)*$base1"
        val qExpr = "($num/$den)*$base2"
        val pVal = ExprEvaluator.evalRational(pExpr)
        val qVal = ExprEvaluator.evalRational(qExpr)
        val sym = when {
            pVal > qVal -> "P > Q"
            pVal < qVal -> "P < Q"
            else -> "P = Q"
        }
        return QuantSpec(
            stem = "Diketahui P = $p1% dari $base1 dan Q = $num/$den dari $base2. Manakah hubungan yang benar antara P dan Q?",
            pExpr = pExpr,
            qExpr = qExpr,
            domain = QuantDomain.CONSTANT,
            explanation = "P = $pVal dan Q = $qVal, sehingga berlaku $sym.",
        )
    }

    private fun buildLinearPositiveDomain(rng: Random): QuantSpec {
        val m = rng.nextInt(2, 7)
        val c1 = rng.nextInt(1, 15)
        val c2 = rng.nextInt(1, 15)
        val rel = when {
            c1 > c2 -> "P > Q"
            c1 < c2 -> "P < Q"
            else -> "P = Q"
        }
        return QuantSpec(
            stem = "Diketahui x > 0. Jika P = ${m}x + $c1 dan Q = ${m}x + $c2, manakah hubungan yang benar antara P dan Q?",
            pExpr = "$m * x + $c1",
            qExpr = "$m * x + $c2",
            domain = QuantDomain.X_GT_ZERO,
            explanation = "Selisih P - Q = (${m}x + $c1) - (${m}x + $c2) = ${c1 - c2}, berlaku konstan untuk setiap x > 0 sehingga $rel.",
        )
    }

    private fun buildLinearNegativeDomain(rng: Random): QuantSpec {
        val a = rng.nextInt(2, 6)
        val b = a + rng.nextInt(1, 4)
        val c = rng.nextInt(1, 10)
        // Since x < 0 and a < b, a*x > b*x!
        return QuantSpec(
            stem = "Diketahui x < 0. Jika P = ${a}x + $c dan Q = ${b}x + $c, manakah hubungan yang benar antara P dan Q?",
            pExpr = "$a * x + $c",
            qExpr = "$b * x + $c",
            domain = QuantDomain.X_LT_ZERO,
            explanation = "Karena x negatif dan $a < $b, maka ${a}x lebih besar daripada ${b}x. Penambahan $c tidak mengubah tanda pertidaksamaan, sehingga P > Q.",
        )
    }

    private fun buildThreeDataComparison(rng: Random): QuantSpec {
        val k = rng.nextInt(2, 6)
        val add = rng.nextInt(2, 12)
        val swap = rng.nextBoolean()
        val pExpr = if (swap) "$k * b + $add" else "$k * a + $add"
        val qExpr = if (swap) "$k * a + $add" else "$k * b + $add"
        val pDisp = if (swap) "${k}b + $add" else "${k}a + $add"
        val qDisp = if (swap) "${k}a + $add" else "${k}b + $add"
        val rel = if (swap) "P < Q" else "P > Q"
        return QuantSpec(
            stem = "Diketahui a > b > 0 dengan tiga besaran: a, b, dan konstanta $add. Jika P = $pDisp dan Q = $qDisp, manakah hubungan yang benar antara P dan Q?",
            pExpr = pExpr,
            qExpr = qExpr,
            domain = QuantDomain.A_GT_B_GT_ZERO,
            explanation = "Karena a > b > 0 dan pengali $k bernilai positif, maka ${k}a > ${k}b, sehingga $rel.",
        )
    }

    private fun buildIndeterminateQuadratic(rng: Random): QuantSpec {
        val k = rng.nextInt(2, 5)
        return QuantSpec(
            stem = "Diketahui x adalah bilangan bulat positif. Jika P = x² dan Q = ${k}x, manakah hubungan yang benar antara P dan Q?",
            pExpr = "x ^ 2",
            qExpr = "$k * x",
            domain = QuantDomain.X_POS_INT,
            explanation = "Untuk x = 1 diperoleh P = 1 < Q = $k, untuk x = $k diperoleh P = ${k * k} = Q = ${k * k}, sedangkan untuk x = ${k + 1} diperoleh P = ${(k + 1) * (k + 1)} > Q = ${k * (k + 1)}. Hubungannya tidak tetap sehingga tidak dapat ditentukan.",
        )
    }
}

class WordProblemGenerator(
    private val randomProvider: RandomProvider,
    private val poolProvider: PoolProvider,
) : QuestionGenerator {
    override val name: String = "numeric.word_problem"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val names = poolProvider.getPool("names").ifEmpty { listOf("Adi", "Bima", "Citra", "Dina") }
        val items = poolProvider.getPool("items").ifEmpty { listOf("buku catatan", "map arsip") }
        val tasks = poolProvider.getPool("tasks").ifEmpty { listOf("renovasi ruang arsip") }

        repeat(50) {
            val built = when (rng.nextInt(3)) {
                0 -> buildInverseWorkers(rng, tasks)
                1 -> buildDiscountPrice(rng, items)
                else -> buildAgeRatio(rng, names)
            } ?: return@repeat

            // Independent recomputation check
            val verifiedVal = runCatching { ExprEvaluator.evalRational(built.verifyExpr) }.getOrNull() ?: return@repeat
            val expectedText = ValueFormatter.format(EvalValue.Num(verifiedVal), built.format)
                ?.let { if (built.unit.isBlank()) it else "$it ${built.unit}" } ?: return@repeat

            val match = built.options.filter { it.text == expectedText }
            if (match.size != 1 || match.first().score != 5 || built.options.map { it.text }.toSet().size != 5) {
                return@repeat
            }

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.SOAL_CERITA,
                difficulty = raw.difficulty.coerceIn(1, 3),
                stem = built.stem,
                options = built.options,
                explanation = built.explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class BuiltWord(
        val stem: String,
        val verifyExpr: String,
        val format: String,
        val unit: String,
        val options: List<ResolvedOption>,
        val explanation: String,
    )

    private fun buildInverseWorkers(rng: Random, tasks: List<String>): BuiltWord? {
        val pairs = listOf(
            Triple(12, 15, 10),
            Triple(10, 18, 12),
            Triple(8, 15, 10),
            Triple(15, 12, 9),
            Triple(16, 15, 12),
            Triple(9, 20, 12),
            Triple(14, 15, 10),
            Triple(18, 10, 12),
        )
        val (w1, d1, d2) = pairs[rng.nextInt(pairs.size)]
        val totalEffort = w1 * d1
        if (totalEffort % d2 != 0) return null
        val ans = totalEffort / d2
        val task = tasks[rng.nextInt(tasks.size)]
        val distractors = linkedSetOf(ans - 2, ans + 2, ans + 4, (w1 * d2) / d1, ans - 3, ans + 3)
            .filter { it > 0 && it != ans }
            .take(4)
        if (distractors.size < 4) return null
        val options = buildList {
            add(ResolvedOption("ans", "$ans orang", 5))
            distractors.forEachIndexed { i, v -> add(ResolvedOption("d${i + 1}", "$v orang", 0)) }
        }.shuffled(rng)
        return BuiltWord(
            stem = "Pekerjaan $task dapat diselesaikan oleh $w1 pekerja dalam $d1 hari. Jika pekerjaan harus selesai dalam $d2 hari dengan kemampuan kerja yang sama, berapa jumlah pekerja yang dibutuhkan?",
            verifyExpr = "($w1 * $d1) / $d2",
            format = "int",
            unit = "orang",
            options = options,
            explanation = "Perbandingan berbalik nilai: $w1 × $d1 = n × $d2, sehingga n = $totalEffort / $d2 = $ans orang.",
        )
    }

    private fun buildDiscountPrice(rng: Random, items: List<String>): BuiltWord? {
        val item = items[rng.nextInt(items.size)]
        val price = rng.nextInt(4, 21) * 10_000
        val disc = listOf(10, 15, 20, 25, 30, 40)[rng.nextInt(6)]
        val pay = price * (100 - disc) / 100
        val priceFmt = ValueFormatter.format(EvalValue.Num(Rational.of(price)), "rupiah") ?: return null
        val payFmt = ValueFormatter.format(EvalValue.Num(Rational.of(pay)), "rupiah") ?: return null
        val offsets = listOf(-10_000, -5_000, 5_000, 10_000, 15_000, -15_000).shuffled(rng)
        val distTexts = linkedSetOf<String>()
        for (off in offsets) {
            if (distTexts.size >= 4) break
            val v = pay + off
            if (v > 0 && v != pay) {
                ValueFormatter.format(EvalValue.Num(Rational.of(v)), "rupiah")?.let { distTexts.add(it) }
            }
        }
        if (distTexts.size < 4) return null
        val options = buildList {
            add(ResolvedOption("ans", payFmt, 5))
            distTexts.forEachIndexed { i, t -> add(ResolvedOption("d${i + 1}", t, 0)) }
        }.shuffled(rng)
        return BuiltWord(
            stem = "Sebuah $item berharga $priceFmt dijual dengan diskon $disc%. Berapakah harga yang harus dibayar setelah diskon?",
            verifyExpr = "$price * (100 - $disc) / 100",
            format = "rupiah",
            unit = "",
            options = options,
            explanation = "Harga bayar = (100% - $disc%) × $priceFmt = ${100 - disc}% × $priceFmt = $payFmt.",
        )
    }

    private fun buildAgeRatio(rng: Random, names: List<String>): BuiltWord? {
        val n1 = names[rng.nextInt(names.size)]
        val n2 = names.filter { it != n1 }[rng.nextInt(names.size - 1)]
        val r1 = rng.nextInt(2, 6)
        val r2 = r1 + rng.nextInt(1, 4)
        val unitVal = rng.nextInt(3, 9)
        val total = (r1 + r2) * unitVal
        val ans = r2 * unitVal
        val distractors = linkedSetOf(r1 * unitVal, ans + unitVal, ans - unitVal, ans + 2, ans - 2, ans + 4)
            .filter { it > 0 && it != ans }
            .take(4)
        if (distractors.size < 4) return null
        val options = buildList {
            add(ResolvedOption("ans", "$ans tahun", 5))
            distractors.forEachIndexed { i, v -> add(ResolvedOption("d${i + 1}", "$v tahun", 0)) }
        }.shuffled(rng)
        return BuiltWord(
            stem = "Perbandingan usia $n1 dan $n2 adalah $r1 : $r2. Jika jumlah usia mereka berdua adalah $total tahun, berapakah usia $n2?",
            verifyExpr = "$total * $r2 / ($r1 + $r2)",
            format = "int",
            unit = "tahun",
            options = options,
            explanation = "Usia $n2 = ($r2 / ($r1 + $r2)) × $total = ($r2 / ${r1 + r2}) × $total = $ans tahun.",
        )
    }
}
