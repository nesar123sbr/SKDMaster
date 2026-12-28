package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.engine.expr.AlgebraFormatter
import id.projectLatihan.skdmaster.domain.engine.expr.ExprEvaluator
import id.projectLatihan.skdmaster.domain.engine.verify.QuantDomain
import kotlin.random.Random

internal data class QuantSpec(
    val stem: String,
    val pExpr: String,
    val qExpr: String,
    val domain: QuantDomain,
    val explanation: String,
)

internal object QuantCompareSpecs {

    fun buildBalancedEqualSpec(rng: Random, diff: Int): QuantSpec {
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

    fun buildBalancedIndeterminateSpec(rng: Random, diff: Int): QuantSpec {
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

    fun buildConcreteComparison(rng: Random): QuantSpec {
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

    fun buildLinearPositiveDomain(rng: Random): QuantSpec {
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

    fun buildNegativeDomainVaried(rng: Random): QuantSpec {
        return when (rng.nextInt(4)) {
            0 -> {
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
                val a = rng.nextInt(2, 6)
                val b = a + rng.nextInt(1, 4)
                val cross = rng.nextInt(2, 8)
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

    fun buildQuadraticVariedDomain(rng: Random): QuantSpec {
        val k = rng.nextInt(2, 10)
        val swap = rng.nextBoolean()
        return when (rng.nextInt(4)) {
            0 -> {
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

    fun buildThreeDataComparison(rng: Random, allowNegative: Boolean): QuantSpec {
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

    fun buildShiftedLinearDomain(rng: Random): QuantSpec {
        val bound = rng.nextInt(3, 12)
        val m1 = rng.nextInt(2, 7)
        val m2 = m1 + rng.nextInt(1, 4)
        val c1 = rng.nextInt(2, 16)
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
