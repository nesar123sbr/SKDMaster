package id.projectLatihan.skdmaster.domain.engine.expr

import kotlin.math.abs

/**
 * Formats algebraic terms cleanly for Indonesian math display,
 * preventing ugly outputs like "5x + -12" or "3x + (-12)" or "1x" or "x + 0".
 */
object AlgebraFormatter {

    /** Formats `a * varName + c` cleanly, e.g. `linear("x", 5, -12)` -> `"5x - 12"`. */
    fun linear(varName: String, coef: Int, constant: Int): String {
        val term = formatCoefVar(coef, varName)
        return when {
            term.isEmpty() -> "$constant"
            constant == 0 -> term
            constant > 0 -> "$term + $constant"
            else -> "$term - ${abs(constant)}"
        }
    }

    /** Formats `expr + c` cleanly, e.g. `appendConstant("x²", -5)` -> `"x² - 5"`. */
    fun appendConstant(baseExpr: String, constant: Int): String = when {
        constant == 0 -> baseExpr
        constant > 0 -> "$baseExpr + $constant"
        else -> "$baseExpr - ${abs(constant)}"
    }

    /** Normalizes any rendered algebraic string containing `+ -`, `- -`, or `+ (-n)`. */
    fun normalizeSignedDisplay(input: String): String {
        var out = input
        out = out.replace(Regex("""\+\s*\(\s*-\s*(\d+)\s*\)"""), "- $1")
        out = out.replace(Regex("""-\s*\(\s*-\s*(\d+)\s*\)"""), "+ $1")
        out = out.replace(Regex("""\+\s*-\s*(\d+)"""), "- $1")
        out = out.replace(Regex("""-\s*-\s*(\d+)"""), "+ $1")
        out = out.replace(Regex("""\+\s*\(\s*(\d+)\s*\)"""), "+ $1")
        return out
    }

    private fun formatCoefVar(coef: Int, varName: String): String = when (coef) {
        0 -> ""
        1 -> varName
        -1 -> "-$varName"
        else -> "$coef$varName"
    }
}
