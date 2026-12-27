package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.engine.expr.AlgebraFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class R1GeneratorRegressionTest {

    @Test
    fun algebraFormatterNeverEmitsPlusMinus() {
        assertEquals("4x - 2", AlgebraFormatter.linear("x", 4, -2))
        assertEquals("2x + 5", AlgebraFormatter.linear("x", 2, 5))
        assertEquals("3x", AlgebraFormatter.linear("x", 3, 0))
        assertEquals("x - 12", AlgebraFormatter.linear("x", 1, -12))
        assertEquals("-x + 4", AlgebraFormatter.linear("x", -1, 4))
        assertEquals("5", AlgebraFormatter.linear("x", 0, 5))
        assertEquals("0", AlgebraFormatter.linear("x", 0, 0))
        for (c in -20..20) {
            val out = AlgebraFormatter.linear("x", 5, c)
            assertFalse("Unexpected '+ -' in $out", out.contains("+ -"))
            assertFalse("Unexpected '+ (' in $out", out.contains("+ ("))
        }
    }

    @Test
    fun numericOptionBuilderDistributesCorrectRankUniformly() {
        val rng = Random(20261227)
        val rankCounts = IntArray(5)
        val trials = 2_000
        for (i in 0 until trials) {
            val ans = 200L + (i % 50) * 5L
            val opts = NumericOptionBuilder.buildLongOptions(
                answer = ans,
                step = 5L,
                plausibleMistakes = listOf(ans - 5L, ans + 5L, ans - 10L, ans + 10L),
                rng = rng,
            )
            assertNotNull(opts)
            assertEquals(5, opts!!.size)
            val values = opts.map { it.text.toLong() }.sorted()
            val rank = values.indexOf(ans)
            assertTrue("Answer rank out of bounds: $rank", rank in 0..4)
            rankCounts[rank]++
        }
        // Each rank should appear ~20% (400/2000), strictly below 28% (560/2000)
        for (r in 0..4) {
            val ratio = rankCounts[r].toDouble() / trials.toDouble()
            assertTrue("Rank $r biased: ${rankCounts[r]}/$trials ($ratio)", ratio in 0.14..0.28)
        }
    }
}
