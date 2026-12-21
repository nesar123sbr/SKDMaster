package id.projectLatihan.skdmaster.domain.engine.expr

import java.math.BigInteger

class ExprException(message: String) : IllegalArgumentException(message)

/**
 * Exact arbitrary-precision rational number backed by BigInteger (never Double).
 * Always stored in canonical reduced form with denominator > 0.
 */
@ConsistentCopyVisibility
data class Rational private constructor(
    val num: BigInteger,
    val den: BigInteger,
) : Comparable<Rational> {

    val isZero: Boolean get() = num == BigInteger.ZERO
    val isInteger: Boolean get() = den == BigInteger.ONE
    val isNegative: Boolean get() = num.signum() < 0
    val isPositive: Boolean get() = num.signum() > 0

    operator fun unaryMinus(): Rational = Rational(num.negate(), den)

    operator fun plus(other: Rational): Rational =
        of(num.multiply(other.den).add(other.num.multiply(den)), den.multiply(other.den))

    operator fun minus(other: Rational): Rational =
        of(num.multiply(other.den).subtract(other.num.multiply(den)), den.multiply(other.den))

    operator fun times(other: Rational): Rational =
        of(num.multiply(other.num), den.multiply(other.den))

    operator fun div(other: Rational): Rational {
        if (other.isZero) throw ExprException("Pembagian dengan nol.")
        return of(num.multiply(other.den), den.multiply(other.num))
    }

    operator fun rem(other: Rational): Rational {
        if (other.isZero) throw ExprException("Modulo dengan nol.")
        val q = (this / other).truncateTowardZero()
        return this - (other * q)
    }

    fun modEuclid(other: Rational): Rational {
        if (other.isZero) throw ExprException("Mod dengan nol.")
        val q = (this / other).floor()
        return this - (other * q)
    }

    fun pow(exp: Rational): Rational {
        if (!exp.isInteger) throw ExprException("Pangkat harus berupa bilangan bulat.")
        val eInt = runCatching { exp.num.intValueExact() }
            .getOrElse { throw ExprException("Pangkat terlalu besar.") }
        if (eInt > MAX_EXPONENT || eInt < -MAX_EXPONENT) {
            throw ExprException("Pangkat melebihi batas aman (±$MAX_EXPONENT).")
        }
        if (eInt == 0) return ONE
        val base = if (eInt < 0) {
            if (isZero) throw ExprException("Nol dipangkatkan negatif tidak terdefinisi.")
            Rational(den, num)
        } else {
            this
        }
        val absExp = kotlin.math.abs(eInt)
        // Guard bit-length growth before computing BigInteger.pow
        val estBits = maxOf(base.num.abs().bitLength(), base.den.bitLength()).toLong() * absExp
        if (estBits > MAX_BIT_LENGTH) {
            throw ExprException("Hasil pangkat melebihi batas ukuran aman.")
        }
        return of(base.num.pow(absExp), base.den.pow(absExp))
    }

    fun abs(): Rational = if (isNegative) -this else this

    fun floor(): Rational {
        if (isInteger) return this
        val qr = num.divideAndRemainder(den)
        val q = if (qr[1].signum() < 0) qr[0].subtract(BigInteger.ONE) else qr[0]
        return of(q)
    }

    fun ceil(): Rational {
        if (isInteger) return this
        val qr = num.divideAndRemainder(den)
        val q = if (qr[1].signum() > 0) qr[0].add(BigInteger.ONE) else qr[0]
        return of(q)
    }

    fun truncateTowardZero(): Rational = of(num.divide(den))

    /** Half-up rounding away from zero on exact half (.5 -> next integer magnitude). */
    fun roundHalfUp(): Rational {
        if (isInteger) return this
        val absNum = num.abs()
        val qr = absNum.divideAndRemainder(den)
        val twiceRem = qr[1].shiftLeft(1)
        val roundedAbs = if (twiceRem >= den) qr[0].add(BigInteger.ONE) else qr[0]
        return of(if (isNegative) roundedAbs.negate() else roundedAbs)
    }

    fun exactSqrt(): Rational {
        if (isNegative) throw ExprException("Akar kuadrat dari bilangan negatif.")
        if (isZero) return ZERO
        val sn = exactBigIntSqrt(num)
            ?: throw ExprException("Akar kuadrat bukan bilangan rasional tepat.")
        val sd = exactBigIntSqrt(den)
            ?: throw ExprException("Akar kuadrat penyebut bukan bilangan rasional tepat.")
        return of(sn, sd)
    }

    fun toLongExact(): Long {
        if (!isInteger) throw ExprException("Nilai bukan bilangan bulat: $this")
        return runCatching { num.longValueExact() }
            .getOrElse { throw ExprException("Bilangan bulat melampaui rentang Long.") }
    }

    fun toIntExact(): Int {
        if (!isInteger) throw ExprException("Nilai bukan bilangan bulat: $this")
        return runCatching { num.intValueExact() }
            .getOrElse { throw ExprException("Bilangan bulat melampaui rentang Int.") }
    }

    override fun compareTo(other: Rational): Int =
        num.multiply(other.den).compareTo(other.num.multiply(den))

    override fun toString(): String = if (isInteger) num.toString() else "$num/$den"

    companion object {
        private const val MAX_EXPONENT = 64
        private const val MAX_BIT_LENGTH = 2048

        val ZERO = Rational(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Rational(BigInteger.ONE, BigInteger.ONE)

        fun of(value: Long): Rational = Rational(BigInteger.valueOf(value), BigInteger.ONE)
        fun of(value: Int): Rational = Rational(BigInteger.valueOf(value.toLong()), BigInteger.ONE)
        fun of(numerator: Int, denominator: Int): Rational =
            of(BigInteger.valueOf(numerator.toLong()), BigInteger.valueOf(denominator.toLong()))
        fun of(numerator: Long, denominator: Long): Rational =
            of(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator))
        fun of(value: BigInteger): Rational = of(value, BigInteger.ONE)

        fun of(numerator: BigInteger, denominator: BigInteger): Rational {
            if (denominator == BigInteger.ZERO) throw ExprException("Penyebut tidak boleh nol.")
            if (numerator == BigInteger.ZERO) return ZERO
            var n = numerator
            var d = denominator
            if (d.signum() < 0) {
                n = n.negate()
                d = d.negate()
            }
            val g = n.abs().gcd(d)
            if (g > BigInteger.ONE) {
                n = n.divide(g)
                d = d.divide(g)
            }
            if (n.bitLength() > MAX_BIT_LENGTH || d.bitLength() > MAX_BIT_LENGTH) {
                throw ExprException("Angka melebihi batas presisi aman.")
            }
            return Rational(n, d)
        }

        fun parseDecimal(literal: String): Rational {
            val clean = literal.trim()
            val dotIdx = clean.indexOf('.')
            if (dotIdx < 0) {
                return of(BigInteger(clean))
            }
            val intPart = clean.substring(0, dotIdx)
            val fracPart = clean.substring(dotIdx + 1)
            if (fracPart.isEmpty()) throw ExprException("Angka desimal tidak valid: $literal")
            val combined = BigInteger(intPart + fracPart)
            val scale = BigInteger.TEN.pow(fracPart.length)
            return of(combined, scale)
        }

        fun gcd(a: Rational, b: Rational): Rational {
            if (!a.isInteger || !b.isInteger) throw ExprException("gcd membutuhkan bilangan bulat.")
            return of(a.num.abs().gcd(b.num.abs()))
        }

        fun lcm(a: Rational, b: Rational): Rational {
            if (!a.isInteger || !b.isInteger) throw ExprException("lcm membutuhkan bilangan bulat.")
            if (a.isZero || b.isZero) return ZERO
            val g = a.num.abs().gcd(b.num.abs())
            return of(a.num.abs().divide(g).multiply(b.num.abs()))
        }

        private fun exactBigIntSqrt(x: BigInteger): BigInteger? {
            if (x.signum() < 0) return null
            if (x == BigInteger.ZERO || x == BigInteger.ONE) return x
            var low = BigInteger.ONE
            var high = BigInteger.ONE.shiftLeft((x.bitLength() + 1) / 2)
            while (low <= high) {
                val mid = low.add(high).shiftRight(1)
                val sq = mid.multiply(mid)
                val cmp = sq.compareTo(x)
                when {
                    cmp == 0 -> return mid
                    cmp < 0 -> low = mid.add(BigInteger.ONE)
                    else -> high = mid.subtract(BigInteger.ONE)
                }
            }
            return null
        }
    }
}
