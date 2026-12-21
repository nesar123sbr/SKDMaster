package id.projectLatihan.skdmaster.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class StableSeedTest {

    @Test
    fun fnv1a64IsDeterministicAndStable() {
        val first = StableSeed.fnv1a64("tiu-001|attempt-1|0")
        val second = StableSeed.fnv1a64("tiu-001|attempt-1|0")
        assertEquals(first, second)
        assertEquals(-3750763034362895579L, StableSeed.fnv1a64(""))
    }

    @Test
    fun questionSeedChangesAcrossAttemptsAndPositions() {
        val s1 = StableSeed.questionSeed("q-1", "att-1", 0)
        val s2 = StableSeed.questionSeed("q-1", "att-2", 0)
        val s3 = StableSeed.questionSeed("q-1", "att-1", 1)
        val s4 = StableSeed.questionSeed("q-2", "att-1", 0)

        assertNotEquals(s1, s2)
        assertNotEquals(s1, s3)
        assertNotEquals(s1, s4)
    }

    @Test
    fun seededRandomProviderReproducesIdenticalSequence() {
        val provider = SeededRandomProvider()
        val seed = StableSeed.questionSeed("q-1", "att-1", 3)
        val r1 = provider.create(seed)
        val r2 = provider.create(seed)
        val seq1 = List(10) { r1.nextInt(1000) }
        val seq2 = List(10) { r2.nextInt(1000) }
        assertEquals(seq1, seq2)
    }
}
