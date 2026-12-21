package id.projectLatihan.skdmaster.domain.engine.expr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExprEvaluatorTest {

    @Test
    fun operatorPrecedenceAndRightAssociativePower() {
        assertEquals(Rational.of(14), ExprEvaluator.evalRational("2 + 3 * 4"))
        assertEquals(Rational.of(20), ExprEvaluator.evalRational("(2 + 3) * 4"))
        // 2^3^2 = 2^(3^2) = 2^9 = 512 (right-associative)
        assertEquals(Rational.of(512), ExprEvaluator.evalRational("2 ^ 3 ^ 2"))
        // -2^2 = -(2^2) = -4
        assertEquals(Rational.of(-4), ExprEvaluator.evalRational("-2 ^ 2"))
        assertEquals(Rational.of(4), ExprEvaluator.evalRational("(-2) ^ 2"))
    }

    @Test
    fun exactRationalMathHasNoFloatingPointDrift() {
        assertEquals(Rational.of(1, 2), ExprEvaluator.evalRational("1/3 + 1/6"))
        assertEquals(Rational.of(3, 10), ExprEvaluator.evalRational("0.1 + 0.2"))
        assertTrue(ExprEvaluator.evalBool("0.1 + 0.2 == 3/10"))
        assertEquals(Rational.of(1, 8), ExprEvaluator.evalRational("2 ^ -3"))
    }

    @Test
    fun allBuiltInFunctionsWorkAccurately() {
        assertEquals(Rational.of(7), ExprEvaluator.evalRational("abs(-7)"))
        assertEquals(Rational.of(3), ExprEvaluator.evalRational("round(5/2)"))
        assertEquals(Rational.of(-3), ExprEvaluator.evalRational("round(-5/2)"))
        assertEquals(Rational.of(2), ExprEvaluator.evalRational("floor(5/2)"))
        assertEquals(Rational.of(-3), ExprEvaluator.evalRational("floor(-5/2)"))
        assertEquals(Rational.of(3), ExprEvaluator.evalRational("ceil(5/2)"))
        assertEquals(Rational.of(-2), ExprEvaluator.evalRational("ceil(-5/2)"))
        assertEquals(Rational.of(3, 2), ExprEvaluator.evalRational("sqrt(9/4)"))
        assertEquals(Rational.of(2), ExprEvaluator.evalRational("min(9, 2, 5)"))
        assertEquals(Rational.of(9), ExprEvaluator.evalRational("max(9, 2, 5)"))
        assertEquals(Rational.of(81), ExprEvaluator.evalRational("pow(3, 4)"))
        assertEquals(Rational.of(6), ExprEvaluator.evalRational("gcd(18, 24)"))
        assertEquals(Rational.of(72), ExprEvaluator.evalRational("lcm(18, 24)"))
        assertEquals(Rational.of(3), ExprEvaluator.evalRational("mod(-2, 5)"))
        assertTrue(ExprEvaluator.evalBool("5 > 3 && 2 != 4"))
        assertFalse(ExprEvaluator.evalBool("5 < 3 || 2 == 4"))
    }

    @Test
    fun valueFormatterSupportsAllSpecFormatsAndRejectsMismatches() {
        assertEquals("42", ValueFormatter.format(EvalValue.Num(Rational.of(42)), "int"))
        assertNull(ValueFormatter.format(EvalValue.Num(Rational.of(3, 2)), "int"))
        assertEquals("1,50", ValueFormatter.format(EvalValue.Num(Rational.of(3, 2)), "decimal:2"))
        assertEquals("Rp120.000", ValueFormatter.format(EvalValue.Num(Rational.of(120_000)), "rupiah"))
        assertNull(ValueFormatter.format(EvalValue.Num(Rational.of(-5000)), "rupiah"))
        assertEquals("25%", ValueFormatter.format(EvalValue.Num(Rational.of(1, 4)), "percent"))
        assertEquals("12,5%", ValueFormatter.format(EvalValue.Num(Rational.of(1, 8)), "percent"))
        assertEquals("3/4", ValueFormatter.format(EvalValue.Num(Rational.of(6, 8)), "fraction"))
        assertEquals("09.30", ValueFormatter.format(EvalValue.Num(Rational.of(570)), "clock"))
        assertNull(ValueFormatter.format(EvalValue.Num(Rational.of(570, 4)), "clock"))
        assertEquals("halo", ValueFormatter.format(EvalValue.Str("halo"), "text"))
    }

    @Test
    fun rejectsMaliciousAndMalformedInputsSafely() {
        val maliciousInputs = listOf(
            "",
            "   ",
            "1 / 0",
            "5 % 0",
            "9 ^ 9 ^ 9",
            "2 ^ 5000",
            "(".repeat(60) + "1" + ")".repeat(60),
            "1 + ".repeat(300) + "1",
            "sqrt(-9)",
            "sqrt(2)",
            "System.exit(0)",
            "eval('1+1')",
            "1; drop table questions;",
            "unknownFunc(1)",
            "missingVar + 1",
        )
        for (bad in maliciousInputs) {
            var threw = false
            try {
                ExprEvaluator.eval(bad)
            } catch (_: ExprException) {
                threw = true
            }
            assertTrue("Expected ExprException for malicious input: '$bad'", threw)
        }
    }
}
