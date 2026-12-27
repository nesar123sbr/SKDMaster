package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.QuestionMeta
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.system.measureTimeMillis

class Selector50kBenchmarkTest {

    @Test
    fun selects110From50kQuestionMetasUnderOneSecond() {
        val subs = SubCategory.entries
        val pool = List(50_000) { i ->
            val sub = subs[i % subs.size]
            QuestionMeta(
                id = "q-$i",
                packId = "bench",
                kind = QuestionKind.STATIC,
                category = sub.category,
                subCategory = sub,
                tags = emptyList(),
                difficulty = (i % 3) + 1,
                contentHash = "h-$i",
                reviewed = true,
                active = true,
                reportedWrong = false,
            )
        }
        val stats = (0 until 5_000).associate { i ->
            "q-$i" to QuestionStatSnapshot("q-$i", 1, i % 2, 100_000L, i % 2 == 0, 0)
        }
        var picked: List<QuestionMeta> = emptyList()
        val elapsedMs = measureTimeMillis {
            picked = WeightedQuestionSelector.selectOrdered(
                candidates = pool,
                statsById = stats,
                bookmarkedIds = emptySet(),
                criteria = SelectionCriteria(
                    source = QuestionSourceFilter.ALL,
                    boostWeakSubCategories = false,
                    applyStaticDeck = false,
                    enableSpacedRepetition = false,
                ),
                nowEpochMs = 200_000L,
                maxCount = 110,
                rng = Random(20261227),
            )
        }
        println("C9 benchmark: 110 of 50,000 selected in ${elapsedMs} ms")
        assertEquals(110, picked.size)
        assertEquals(110, picked.map { it.id }.toSet().size)
        assertTrue("Selection too slow: ${elapsedMs} ms >= 1000 ms", elapsedMs < 1000L)
    }
}
