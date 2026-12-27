package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.engine.verify.QuantDomain
import kotlin.random.Random

/**
 * Extra TIU Numeric generator builders meeting TUGAS V4 Section 10 minimums:
 * - BERHITUNG >= 10 types (4 core + 6 extra = 10)
 * - DERET_ANGKA >= 15 types (7 core + 8 extra = 15)
 * - PERBANDINGAN_KUANTITATIF >= 10 types (6 core + 4 extra = 10)
 */
internal object NumericExtraBuilders {

    // ===== BERHITUNG (6 extra: squareDiff, sqrtSum, decimalOps, ratioScale, powerMod, fractionMulDiv) =====
    data class ExtraArith(
        val visibleExpr: String,
        val displayExpr: String,
        val answer: Rational,
        val format: String,
        val distractors: List<Rational>,
        val explanation: String,
    )

    fun buildArithExtra(typeIdx: Int, rng: Random, diff: Int): ExtraArith? = when (typeIdx) {
        0 -> { // a^2 - b^2 identity
            val b = rng.nextInt(4, if (diff == 3) 26 else 16)
            val d = rng.nextInt(2, if (diff == 3) 12 else 7)
            val a = b + d
            val ans = Rational.of((a - b) * (a + b))
            ExtraArith(
                visibleExpr = "$a^2 - $b^2",
                displayExpr = "${a}² - ${b}²",
                answer = ans,
                format = "int",
                distractors = listOf(Rational.of((a - b) * (a - b)), ans + Rational.of(10), ans - Rational.of(10)),
                explanation = "Gunakan identitas a² - b² = (a - b)(a + b) = $d × ${a + b} = $ans.",
            )
        }
        1 -> { // sqrt(a^2) + sqrt(b^2)
            val x = rng.nextInt(4, if (diff == 3) 21 else 14)
            val y = rng.nextInt(3, if (diff == 3) 19 else 12)
            val isSub = diff >= 2 && x > y && rng.nextBoolean()
            val ans = Rational.of(if (isSub) x - y else x + y)
            val op = if (isSub) "-" else "+"
            ExtraArith(
                visibleExpr = "sqrt(${x * x}) $op sqrt(${y * y})",
                displayExpr = "√${x * x} $op √${y * y}",
                answer = ans,
                format = "int",
                distractors = listOf(ans + Rational.of(2), ans - Rational.of(2), ans + Rational.of(4)),
                explanation = "√${x * x} = $x dan √${y * y} = $y, sehingga $x $op $y = $ans.",
            )
        }
        2 -> { // Exact decimal sum/diff rendered cleanly with Indonesian comma
            val a = rng.nextInt(12, 95)
            val b = rng.nextInt(11, 88)
            val isAdd = rng.nextBoolean() || a <= b
            val op = if (isAdd) "+" else "-"
            val ans = if (isAdd) Rational.of(a + b, 10) else Rational.of(a - b, 10)
            val aDisp = "${a / 10},${a % 10}"
            val bDisp = "${b / 10},${b % 10}"
            ExtraArith(
                visibleExpr = "($a/10) $op ($b/10)",
                displayExpr = "$aDisp $op $bDisp",
                answer = ans,
                format = "decimal:1",
                distractors = listOf(ans + Rational.of(1, 2), ans - Rational.of(1, 2), ans + Rational.ONE),
                explanation = "Hitung nilai desimal per sepuluhan: $aDisp $op $bDisp = ${ValueFormatter.format(EvalValue.Num(ans), "decimal:1")}.",
            )
        }
        3 -> { // Exact fraction multiplication (a/b * c/d)
            val d1 = listOf(2, 3, 4, 5, 6, 8)[rng.nextInt(6)]
            val d2 = listOf(2, 3, 4, 5, 6)[rng.nextInt(5)]
            val n1 = rng.nextInt(1, d1)
            val n2 = rng.nextInt(1, d2)
            val ans = Rational.of(n1 * n2, d1 * d2)
            ExtraArith(
                visibleExpr = "($n1/$d1) * ($n2/$d2)",
                displayExpr = "$n1/$d1 × $n2/$d2",
                answer = ans,
                format = "fraction",
                distractors = listOf(ans + Rational.of(1, d1), ans + Rational.of(1, 4), Rational.of(n1 + n2, d1 + d2)),
                explanation = "Kalikan pembilang dengan pembilang dan penyebut dengan penyebut lalu sederhanakan: ${n1 * n2}/${d1 * d2} = ${ValueFormatter.format(EvalValue.Num(ans), "fraction")}.",
            )
        }
        4 -> { // Exact fraction division (a/b : c/d)
            val d1 = listOf(2, 3, 4, 5, 6)[rng.nextInt(5)]
            val d2 = listOf(2, 3, 4, 5, 6)[rng.nextInt(5)]
            val n1 = rng.nextInt(1, d1 + 1)
            val n2 = rng.nextInt(1, d2)
            val ans = Rational.of(n1 * d2, d1 * n2)
            ExtraArith(
                visibleExpr = "($n1/$d1) / ($n2/$d2)",
                displayExpr = "$n1/$d1 : $n2/$d2",
                answer = ans,
                format = "fraction",
                distractors = listOf(ans + Rational.of(1, 2), Rational.of(n1 * n2, d1 * d2), ans + Rational.of(1, 4)),
                explanation = "Pembagian pecahan sama dengan mengalikan kebalikannya: $n1/$d1 × $d2/$n2 = ${ValueFormatter.format(EvalValue.Num(ans), "fraction")}.",
            )
        }
        else -> { // Parenthesized grouping (a + b) * (c - d)
            val a = rng.nextInt(6, 22)
            val b = rng.nextInt(4, 18)
            val d = rng.nextInt(2, 12)
            val c = d + rng.nextInt(3, 12)
            val ans = Rational.of((a + b) * (c - d))
            ExtraArith(
                visibleExpr = "($a + $b) * ($c - $d)",
                displayExpr = "($a + $b) × ($c - $d)",
                answer = ans,
                format = "int",
                distractors = listOf(Rational.of(a + b * c - d), ans + Rational.of(a + b), ans - Rational.of(c - d)),
                explanation = "Kerjakan tanda kurung terlebih dahulu: (${a + b}) × (${c - d}) = $ans.",
            )
        }
    }

    // ===== DERET_ANGKA (8 extra series patterns: 7 core + 8 = 15!) =====
    data class ExtraSeries(
        val terms: List<Long>,
        val nextVal: Long,
        val stepHint: Long,
        val explanation: String,
    )

    fun buildSeriesExtra(typeIdx: Int, rng: Random): ExtraSeries = when (typeIdx) {
        0 -> { // Squares shifted: n^2 + c
            val startN = rng.nextInt(1, 7)
            val c = rng.nextInt(0, 15).toLong()
            val terms = List(6) { i -> val n = (startN + i).toLong(); n * n + c }
            val nextN = (startN + 6).toLong()
            val next = nextN * nextN + c
            ExtraSeries(terms, next, 3L, "Pola kuadrat n² + $c untuk n = $startN..${startN + 6}, sehingga berikutnya $nextN² + $c = $next.")
        }
        1 -> { // Cubes shifted: n^3 + c
            val startN = rng.nextInt(1, 4)
            val c = rng.nextInt(0, 10).toLong()
            val terms = List(5) { i -> val n = (startN + i).toLong(); n * n * n + c }
            val nextN = (startN + 5).toLong()
            val next = nextN * nextN * nextN + c
            ExtraSeries(terms, next, 5L, "Pola kubik n³ + $c untuk n = $startN..${startN + 5}, sehingga berikutnya $nextN³ + $c = $next.")
        }
        2 -> { // Doubling step differences: +d, +2d, +4d, +8d, +16d
            val a0 = rng.nextInt(2, 20).toLong()
            val d = rng.nextInt(1, 5).toLong()
            val terms = mutableListOf(a0)
            var step = d
            repeat(5) {
                terms.add(terms.last() + step)
                step *= 2L
            }
            val next = terms.last() + step
            ExtraSeries(terms, next, d.coerceAtLeast(2L), "Selisih berlipat dua tiap langkah (terakhir +${step / 2}, berikutnya +$step), menghasilkan $next.")
        }
        3 -> { // Triangular cumulative: +2, +3, +4, +5, +6, +7
            val a0 = rng.nextInt(1, 25).toLong()
            val k0 = rng.nextInt(2, 8).toLong()
            val terms = mutableListOf(a0)
            repeat(5) { i -> terms.add(terms.last() + k0 + i) }
            val next = terms.last() + k0 + 5
            ExtraSeries(terms, next, 2L, "Selisih naik berurutan +$k0, +${k0 + 1}, ..., sehingga berikutnya +${k0 + 5} = $next.")
        }
        4 -> { // Mul by 2 then add c: x_{n+1} = 2*x_n + c
            val a0 = rng.nextInt(1, 8).toLong()
            val c = rng.nextInt(1, 5).toLong()
            val terms = mutableListOf(a0)
            repeat(4) { terms.add(terms.last() * 2L + c) }
            val next = terms.last() * 2L + c
            ExtraSeries(terms, next, c.coerceAtLeast(2L), "Setiap suku adalah 2× suku sebelumnya ditambah $c, sehingga $next.")
        }
        5 -> { // Alternating square/linear? Cleaner: Interleaved arithmetic + geometric!
            val a0 = rng.nextInt(3, 18).toLong()
            val g0 = rng.nextInt(2, 6).toLong()
            val da = rng.nextInt(3, 9).toLong()
            val terms = listOf(a0, g0, a0 + da, g0 * 2, a0 + 2 * da, g0 * 4)
            val next = a0 + 3 * da
            ExtraSeries(terms, next, da, "Suku ganjil naik tetap +$da, suku genap dikali 2. Suku ke-7 = ${terms[4]} + $da = $next.")
        }
        6 -> { // Prime-offset cumulative: +2, +3, +5, +7, +11, +13
            val primes = listOf(2L, 3L, 5L, 7L, 11L, 13L)
            val a0 = rng.nextInt(1, 30).toLong()
            val terms = mutableListOf(a0)
            for (i in 0 until 5) terms.add(terms.last() + primes[i])
            val next = terms.last() + primes[5]
            ExtraSeries(terms, next, 2L, "Selisih merupakan bilangan prima berurutan (+2, +3, +5, +7, +11, +13), menghasilkan $next.")
        }
        else -> { // Constant second difference descending (-1, -2, -3...) -> actually reverse arithmetic step!
            val a0 = rng.nextInt(60, 140).toLong()
            val d0 = rng.nextInt(12, 22).toLong()
            val dd = rng.nextInt(1, 3).toLong()
            val terms = mutableListOf(a0)
            var step = d0
            repeat(5) {
                terms.add(terms.last() - step)
                step -= dd
            }
            val next = terms.last() - step
            ExtraSeries(terms, next, 2L, "Pengurangan mengecil tetap sebesar $dd tiap langkah (berikutnya -$step), menghasilkan $next.")
        }
    }

    // ===== PERBANDINGAN_KUANTITATIF (4 extra families: 6 core + 4 = 10!) =====
    data class ExtraQuantSpec(
        val stem: String,
        val pExpr: String,
        val qExpr: String,
        val domain: QuantDomain,
        val explanation: String,
    )

    fun buildQuantExtra(typeIdx: Int, rng: Random): ExtraQuantSpec {
        val swap = rng.nextBoolean()
        return when (typeIdx) {
            0 -> { // Reciprocal comparison on x > 1 (1/x vs 1/(x+k))
                val k = rng.nextInt(1, 7)
                val pExpr = if (swap) "1 / (x + $k)" else "1 / x"
                val qExpr = if (swap) "1 / x" else "1 / (x + $k)"
                val pTxt = if (swap) "1/(x + $k)" else "1/x"
                val qTxt = if (swap) "1/x" else "1/(x + $k)"
                val rel = if (swap) "P < Q" else "P > Q"
                ExtraQuantSpec(
                    stem = "Diketahui x > 1. Jika P = $pTxt dan Q = $qTxt, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XGreaterThan(1),
                    explanation = "Untuk x > 1, penyebut lebih besar menghasilkan pecahan lebih kecil, sehingga 1/x > 1/(x + $k) dan berlaku $rel.",
                )
            }
            1 -> { // Difference of squares vs linear sum (x^2 - c^2) vs (x-c)(x+c) or shifted
                val c = rng.nextInt(2, 9)
                val add = rng.nextInt(1, 6)
                val pExpr = if (swap) "(x - $c) * (x + $c)" else "x^2 - ${c * c} + $add"
                val qExpr = if (swap) "x^2 - ${c * c} + $add" else "(x - $c) * (x + $c)"
                val pTxt = if (swap) "(x - $c)(x + $c)" else "x² - ${c * c} + $add"
                val qTxt = if (swap) "x² - ${c * c} + $add" else "(x - $c)(x + $c)"
                val rel = if (swap) "P < Q" else "P > Q"
                ExtraQuantSpec(
                    stem = "Diketahui x > 0. Jika P = $pTxt dan Q = $qTxt, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.XGreaterThan(0),
                    explanation = "Karena (x - $c)(x + $c) = x² - ${c * c}, maka ekspresi x² - ${c * c} + $add lebih besar $add, sehingga $rel.",
                )
            }
            2 -> { // Percentage of constant vs decimal fraction
                val a = listOf(12, 16, 24, 30, 40, 60)[rng.nextInt(6)]
                val b = rng.nextInt(2, 10) * 25
                val c = rng.nextInt(2, 12) * 10
                val pExpr = if (swap) "$c" else "($a/100) * $b"
                val qExpr = if (swap) "($a/100) * $b" else "$c"
                val pTxt = if (swap) "$c" else "$a% dari $b"
                val qTxt = if (swap) "$a% dari $b" else "$c"
                val pctVal = Rational.of(a * b, 100)
                val rel = when {
                    swap && Rational.of(c) > pctVal -> "P > Q"
                    swap && Rational.of(c) < pctVal -> "P < Q"
                    !swap && pctVal > Rational.of(c) -> "P > Q"
                    !swap && pctVal < Rational.of(c) -> "P < Q"
                    else -> "P = Q"
                }
                ExtraQuantSpec(
                    stem = "Jika P = $pTxt dan Q = $qTxt, manakah hubungan yang benar antara P dan Q?",
                    pExpr = pExpr,
                    qExpr = qExpr,
                    domain = QuantDomain.Constant,
                    explanation = "$a% dari $b adalah $pctVal dibandingkan dengan $c, sehingga $rel.",
                )
            }
            else -> { // Cube vs square on x > 1 (or unbounded x > 0 -> INDETERMINATE!)
                val indeterminate = rng.nextBoolean()
                if (indeterminate) {
                    ExtraQuantSpec(
                        stem = "Diketahui x > 0 (bilangan real positif). Jika P = x³ dan Q = x², manakah hubungan yang benar antara P dan Q?",
                        pExpr = "x ^ 3",
                        qExpr = "x ^ 2",
                        domain = QuantDomain.XGreaterThan(0),
                        explanation = "Untuk 0 < x < 1 berlaku x³ < x², saat x = 1 sama, dan untuk x > 1 berlaku x³ > x². Hubungan P dan Q tidak dapat ditentukan.",
                    )
                } else {
                    val pExpr = if (swap) "x ^ 2" else "x ^ 3"
                    val qExpr = if (swap) "x ^ 3" else "x ^ 2"
                    val pTxt = if (swap) "x²" else "x³"
                    val qTxt = if (swap) "x³" else "x²"
                    val rel = if (swap) "P < Q" else "P > Q"
                    ExtraQuantSpec(
                        stem = "Diketahui x > 1. Jika P = $pTxt dan Q = $qTxt, manakah hubungan yang benar antara P dan Q?",
                        pExpr = pExpr,
                        qExpr = qExpr,
                        domain = QuantDomain.XGreaterThan(1),
                        explanation = "Untuk x > 1, x³ - x² = x²(x - 1) > 0, sehingga x³ > x² dan berlaku $rel.",
                    )
                }
            }
        }
    }
}
