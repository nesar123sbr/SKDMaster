package id.projectLatihan.skdmaster.domain.engine.verify

import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.ExprEvaluator
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.model.ResolvedOption

/**
 * Independent verifier for BERHITUNG:
 * parses ONLY the visible expression and verifies that exactly one option equals the exact Rational value.
 */
object ArithmeticVerifier {

    fun verify(visibleExpression: String, options: List<ResolvedOption>): Boolean {
        if (options.size != 5 || options.map { it.text }.toSet().size != 5) return false
        val expected = runCatching { ExprEvaluator.evalRational(visibleExpression) }.getOrNull() ?: return false
        val matching = options.filter { opt ->
            parseOptionAsRational(opt.text)?.let { it == expected } == true
        }
        return matching.size == 1 && matching.first().score == 5 && options.count { it.score == 5 } == 1
    }

    internal fun parseOptionAsRational(text: String): Rational? {
        val clean = text.trim().replace(',', '.')
        return runCatching { ExprEvaluator.evalRational(clean) }.getOrNull()
    }
}

/**
 * Independent verifier for DERET_ANGKA:
 * checks visible terms (>= 5) against the full rule library and requires that:
 * 1) at least one rule matches all visible terms and predicts the score-5 option;
 * 2) NO rule in the library matches all visible terms and predicts any distractor option.
 */
object NumberSeriesVerifier {

    fun interface SeriesRule {
        fun predictNext(terms: List<Long>): Long?
    }

    val ruleLibrary: List<SeriesRule> = listOf(
        // 1. Constant arithmetic difference
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            val d = t[1] - t[0]
            if ((1 until t.lastIndex).all { t[it + 1] - t[it] == d }) t.last() + d else null
        },
        // 2. Second-order arithmetic (constant 2nd difference, non-zero)
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            val diffs = (0 until t.lastIndex).map { t[it + 1] - t[it] }
            val dd = diffs[1] - diffs[0]
            if (dd != 0L && (1 until diffs.lastIndex).all { diffs[it + 1] - diffs[it] == dd }) {
                t.last() + diffs.last() + dd
            } else {
                null
            }
        },
        // 3. Geometric (exact integer ratio r != 0, 1)
        SeriesRule { t ->
            if (t.size < 5 || t[0] == 0L || t[1] % t[0] != 0L) return@SeriesRule null
            val r = t[1] / t[0]
            if (r == 0L || r == 1L) return@SeriesRule null
            val fits = (0 until t.lastIndex).all { t[it] * r == t[it + 1] }
            if (fits) t.last() * r else null
        },
        // 4. Alternating two additive steps: +a, +b, +a, +b...
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            val d0 = t[1] - t[0]
            val d1 = t[2] - t[1]
            if (d0 == d1) return@SeriesRule null
            val fits = (0 until t.lastIndex).all { idx ->
                val expected = if (idx % 2 == 0) d0 else d1
                t[idx + 1] - t[idx] == expected
            }
            if (fits) t.last() + if (t.lastIndex % 2 == 0) d0 else d1 else null
        },
        // 5. Alternating multiply-by-m and add-k: *m, +k, *m, +k...
        SeriesRule { t ->
            if (t.size < 5 || t[0] == 0L || t[1] % t[0] != 0L) return@SeriesRule null
            val m = t[1] / t[0]
            if (m < 2L || m > 5L) return@SeriesRule null
            val k = t[2] - t[1]
            val fits = (0 until t.lastIndex).all { idx ->
                if (idx % 2 == 0) t[idx] * m == t[idx + 1] else t[idx] + k == t[idx + 1]
            }
            if (fits) {
                if (t.lastIndex % 2 == 0) t.last() * m else t.last() + k
            } else {
                null
            }
        },
        // 6. Interleaved two independent arithmetic sequences (even indices & odd indices)
        SeriesRule { t ->
            if (t.size < 6) return@SeriesRule null
            val dEven = t[2] - t[0]
            val dOdd = t[3] - t[1]
            val fitsEven = (2 until t.size step 2).all { t[it] - t[it - 2] == dEven }
            val fitsOdd = (3 until t.size step 2).all { t[it] - t[it - 2] == dOdd }
            if (fitsEven && fitsOdd) {
                val nextIdx = t.size
                if (nextIdx % 2 == 0) t[nextIdx - 2] + dEven else t[nextIdx - 2] + dOdd
            } else {
                null
            }
        },
        // 7. Fibonacci-like additive (t[i] = t[i-1] + t[i-2])
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            val fits = (2 until t.size).all { t[it] == t[it - 1] + t[it - 2] }
            if (fits) t[t.lastIndex] + t[t.lastIndex - 1] else null
        },
        // 8. Shifted cubes: n^3 + c for small starting index n0 in 1..10
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            for (n0 in 1L..10L) {
                val c = t[0] - n0 * n0 * n0
                if (t.indices.all { i -> val n = n0 + i; n * n * n + c == t[i] }) {
                    val nextN = n0 + t.size
                    return@SeriesRule nextN * nextN * nextN + c
                }
            }
            null
        },
        // 9. Doubling step differences: diffs[i+1] = 2 * diffs[i]
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            val diffs = (0 until t.lastIndex).map { t[it + 1] - t[it] }
            if (diffs[0] == 0L) return@SeriesRule null
            val fits = (0 until diffs.lastIndex).all { diffs[it + 1] == diffs[it] * 2L }
            if (fits) t.last() + diffs.last() * 2L else null
        },
        // 10. Linear recurrence t[i+1] = 2 * t[i] + c (c != 0)
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            val c = t[1] - 2L * t[0]
            if (c == 0L) return@SeriesRule null
            val fits = (0 until t.lastIndex).all { t[it + 1] == 2L * t[it] + c }
            if (fits) 2L * t.last() + c else null
        },
        // 11. Interleaved arithmetic (even indices) + geometric x2 (odd indices)
        SeriesRule { t ->
            if (t.size < 6) return@SeriesRule null
            val dEven = t[2] - t[0]
            val fitsEven = (2 until t.size step 2).all { t[it] - t[it - 2] == dEven }
            val fitsOdd = t[1] != 0L && (3 until t.size step 2).all { t[it] == t[it - 2] * 2L }
            if (fitsEven && fitsOdd) {
                if (t.size % 2 == 0) t[t.size - 2] + dEven else t[t.size - 2] * 2L
            } else {
                null
            }
        },
        // 12. Prime-offset cumulative differences: +2, +3, +5, +7, +11, +13, +17, +19
        SeriesRule { t ->
            if (t.size < 5) return@SeriesRule null
            val primes = longArrayOf(2L, 3L, 5L, 7L, 11L, 13L, 17L, 19L)
            if (t.size - 1 >= primes.size) return@SeriesRule null
            val fits = (0 until t.lastIndex).all { t[it + 1] - t[it] == primes[it] }
            if (fits) t.last() + primes[t.lastIndex] else null
        },
    )

    fun verify(visibleTerms: List<Long>, options: List<ResolvedOption>): Boolean {
        if (visibleTerms.size < 5) return false
        if (options.size != 5 || options.map { it.text }.toSet().size != 5) return false

        val predictions = ruleLibrary.mapNotNull { it.predictNext(visibleTerms) }.toSet()
        if (predictions.isEmpty()) return false

        val matchingOptions = options.filter { opt ->
            val v = opt.text.trim().toLongOrNull()
            v != null && v in predictions
        }
        return matchingOptions.size == 1 &&
            matchingOptions.first().score == 5 &&
            options.count { it.score == 5 } == 1
    }
}

enum class QuantRelation(val optionId: String) {
    GREATER("gt"),
    LESS("lt"),
    EQUAL("eq"),
    INDETERMINATE("nd"),
}

sealed interface QuantDomain {
    data object Constant : QuantDomain
    data class XGreaterThan(val bound: Int) : QuantDomain
    data class XLessThan(val bound: Int) : QuantDomain
    data class XBetween(val low: Int, val high: Int) : QuantDomain
    data object XPositiveInt : QuantDomain
    data object XNonZeroInt : QuantDomain
    data object AGtBGtZero : QuantDomain
    data object ALtBLtZero : QuantDomain
    data object AGtZeroGtB : QuantDomain

    companion object {
        val CONSTANT: QuantDomain = Constant
        val X_GT_ZERO: QuantDomain = XGreaterThan(0)
        val X_LT_ZERO: QuantDomain = XLessThan(0)
        val X_POS_INT: QuantDomain = XPositiveInt
        val X_NONZERO_INT: QuantDomain = XNonZeroInt
        val A_GT_B_GT_ZERO: QuantDomain = AGtBGtZero
    }
}

/**
 * Independent verifier for PERBANDINGAN_KUANTITATIF:
 * evaluates P and Q across exact Rational sample points covering the visible domain constraints
 * (including parameterized intervals x > k, x < k, low < x < high, and 2-variable domains)
 * before concluding the relationship.
 */
object QuantCompareVerifier {

    fun proveRelation(
        pExpr: String,
        qExpr: String,
        domain: QuantDomain,
    ): QuantRelation? {
        val samples: List<Map<String, EvalValue>> = when (domain) {
            QuantDomain.Constant -> listOf(emptyMap())
            is QuantDomain.XGreaterThan -> {
                val b = Rational.of(domain.bound)
                listOf(
                    b + Rational.of(1, 20),
                    b + Rational.of(1, 4),
                    b + Rational.of(1, 2),
                    b + Rational.ONE,
                    b + Rational.of(2),
                    b + Rational.of(5),
                    b + Rational.of(15),
                    b + Rational.of(60),
                ).map { mapOf("x" to EvalValue.Num(it)) }
            }
            is QuantDomain.XLessThan -> {
                val b = Rational.of(domain.bound)
                listOf(
                    b - Rational.of(60),
                    b - Rational.of(15),
                    b - Rational.of(5),
                    b - Rational.of(2),
                    b - Rational.ONE,
                    b - Rational.of(1, 2),
                    b - Rational.of(1, 4),
                    b - Rational.of(1, 20),
                ).map { mapOf("x" to EvalValue.Num(it)) }
            }
            is QuantDomain.XBetween -> {
                if (domain.high <= domain.low) return null
                val lo = Rational.of(domain.low)
                val span = Rational.of(domain.high - domain.low)
                listOf(1, 2, 3, 5, 7, 8, 9).map { num ->
                    val v = lo + span * Rational.of(num, 10)
                    mapOf("x" to EvalValue.Num(v))
                }
            }
            QuantDomain.XPositiveInt -> listOf(1, 2, 3, 4, 5, 6, 8, 12, 25)
                .map { mapOf("x" to EvalValue.Num(Rational.of(it))) }
            QuantDomain.XNonZeroInt -> listOf(-12, -5, -3, -2, -1, 1, 2, 3, 5, 12)
                .map { mapOf("x" to EvalValue.Num(Rational.of(it))) }
            QuantDomain.AGtBGtZero -> listOf(
                Rational.of(2) to Rational.ONE,
                Rational.of(3) to Rational.ONE,
                Rational.of(5) to Rational.of(2),
                Rational.of(10) to Rational.of(3),
                Rational.of(20) to Rational.of(19),
                Rational.of(1, 2) to Rational.of(1, 4),
            ).map { (a, b) ->
                mapOf("a" to EvalValue.Num(a), "b" to EvalValue.Num(b))
            }
            QuantDomain.ALtBLtZero -> listOf(
                Rational.of(-10) to Rational.of(-2),
                Rational.of(-5) to Rational.of(-1),
                Rational.of(-3) to Rational.of(-2),
                Rational.of(-1) to Rational.of(-1, 2),
                Rational.of(-20) to Rational.of(-19),
            ).map { (a, b) ->
                mapOf("a" to EvalValue.Num(a), "b" to EvalValue.Num(b))
            }
            QuantDomain.AGtZeroGtB -> listOf(
                Rational.of(5) to Rational.of(-1),
                Rational.ONE to Rational.of(-5),
                Rational.of(2) to Rational.of(-2),
                Rational.of(10) to Rational.of(-3),
                Rational.of(1, 2) to Rational.of(-1, 2),
            ).map { (a, b) ->
                mapOf("a" to EvalValue.Num(a), "b" to EvalValue.Num(b))
            }
        }

        var sawGt = false
        var sawLt = false
        var sawEq = false

        for (env in samples) {
            val pVal = runCatching { ExprEvaluator.evalRational(pExpr, env) }.getOrNull() ?: return null
            val qVal = runCatching { ExprEvaluator.evalRational(qExpr, env) }.getOrNull() ?: return null
            val cmp = pVal.compareTo(qVal)
            when {
                cmp > 0 -> sawGt = true
                cmp < 0 -> sawLt = true
                else -> sawEq = true
            }
        }

        val count = listOf(sawGt, sawLt, sawEq).count { it }
        return when {
            count > 1 -> QuantRelation.INDETERMINATE
            sawGt -> QuantRelation.GREATER
            sawLt -> QuantRelation.LESS
            sawEq -> QuantRelation.EQUAL
            else -> null
        }
    }

    fun verify(
        pExpr: String,
        qExpr: String,
        domain: QuantDomain,
        options: List<ResolvedOption>,
    ): Boolean {
        if (options.size != 4) return false
        val proved = proveRelation(pExpr, qExpr, domain) ?: return false
        val best = options.filter { it.score == 5 }
        return best.size == 1 && best.first().id == proved.optionId
    }
}
