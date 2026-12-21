package id.projectLatihan.skdmaster.domain.engine.expr

import java.math.BigInteger

/**
 * Formats evaluated values strictly without Double conversion.
 * Returns null when a value does not match its required format (e.g. non-integer for `int`),
 * allowing the template engine to resample cleanly.
 */
object ValueFormatter {

    fun format(value: EvalValue, formatSpec: String): String? {
        val spec = formatSpec.trim().lowercase()
        if (spec == "text") {
            return when (value) {
                is EvalValue.Str -> value.value
                is EvalValue.Num -> value.value.toString()
                is EvalValue.Bool -> value.value.toString()
            }
        }
        val num = (value as? EvalValue.Num)?.value ?: return null
        return when {
            spec == "int" -> {
                if (!num.isInteger) null else num.num.toString()
            }
            spec.startsWith("decimal:") -> {
                val places = spec.removePrefix("decimal:").toIntOrNull() ?: return null
                if (places !in 0..6) return null
                formatExactDecimal(num, places)
            }
            spec == "rupiah" -> {
                if (!num.isInteger || num.isNegative) return null
                "Rp${formatThousandsDot(num.num)}"
            }
            spec == "percent" -> {
                val scaled = num * Rational.of(100)
                if (scaled.isInteger) {
                    "${scaled.num}%"
                } else {
                    val dec = formatExactDecimal(scaled, 2).trimEnd('0').trimEnd(',')
                    "$dec%"
                }
            }
            spec == "fraction" -> {
                if (num.isInteger) num.num.toString() else "${num.num}/${num.den}"
            }
            spec == "clock" -> {
                if (!num.isInteger || num.isNegative) return null
                val totalMin = runCatching { num.num.longValueExact() }.getOrNull() ?: return null
                val modDay = ((totalMin % 1440L) + 1440L) % 1440L
                val hh = (modDay / 60L).toInt()
                val mm = (modDay % 60L).toInt()
                "${hh.toString().padStart(2, '0')}.${mm.toString().padStart(2, '0')}"
            }
            else -> null
        }
    }

    fun formatThousandsDot(value: BigInteger): String {
        val sign = if (value.signum() < 0) "-" else ""
        val digits = value.abs().toString()
        val sb = StringBuilder(digits.length + digits.length / 3 + 1)
        val firstGroup = digits.length % 3
        var idx = 0
        if (firstGroup > 0) {
            sb.append(digits, 0, firstGroup)
            idx = firstGroup
        }
        while (idx < digits.length) {
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(digits, idx, idx + 3)
            idx += 3
        }
        return sign + sb.toString()
    }

    private fun formatExactDecimal(r: Rational, places: Int): String {
        val scale = BigInteger.TEN.pow(places)
        val scaled = (r * Rational.of(scale)).roundHalfUp().num
        val sign = if (scaled.signum() < 0) "-" else ""
        val absScaled = scaled.abs()
        if (places == 0) return sign + absScaled.toString()
        val qr = absScaled.divideAndRemainder(scale)
        val frac = qr[1].toString().padStart(places, '0')
        return "$sign${qr[0]},$frac"
    }
}
