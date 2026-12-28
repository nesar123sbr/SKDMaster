package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightedQuestionSelectorTest {

    private val now = 30L * 24L * 60L * 60L * 1000L // day 30
    private val oneDay = 24L * 60L * 60L * 1000L

    private fun q(
        id: String,
        sub: SubCategory = SubCategory.NASIONALISME,
        difficulty: Int = 2,
        reviewed: Boolean = true,
        active: Boolean = true,
        reportedWrong: Boolean = false,
    ) = StoredQuestion(
        id = id,
        packId = "p1",
        kind = QuestionKind.STATIC,
        category = sub.category,
        subCategory = sub,
        tags = emptyList(),
        difficulty = difficulty,
        payloadJson = "{}",
        contentHash = "h",
        reviewed = reviewed,
        active = active,
        reportedWrong = reportedWrong,
    )

    @Test
    fun weightOrderingPrioritizesUnseenOverWrongOverOldOverRecent() {
        val unseenQ = q("unseen")
        val wrongOldQ = q("wrong-old")
        val oldCorrectQ = q("old-ok")
        val recentCorrectQ = q("recent-ok")

        val wUnseen = WeightedQuestionSelector.computeWeight(unseenQ, null, now, false, emptyMap())
        val wWrongOld = WeightedQuestionSelector.computeWeight(
            wrongOldQ,
            QuestionStatSnapshot("wrong-old", 1, 0, now - 10 * oneDay, true),
            now,
            false,
            emptyMap(),
        )
        val wOldOk = WeightedQuestionSelector.computeWeight(
            oldCorrectQ,
            QuestionStatSnapshot("old-ok", 2, 2, now - 14 * oneDay, false),
            now,
            false,
            emptyMap(),
        )
        val wRecentOk = WeightedQuestionSelector.computeWeight(
            recentCorrectQ,
            QuestionStatSnapshot("recent-ok", 2, 2, now - 2 * oneDay, false),
            now,
            false,
            emptyMap(),
        )

        assertTrue(wUnseen > wWrongOld)
        assertTrue(wWrongOld > wOldOk)
        assertTrue(wOldOk > wRecentOk)
    }

    @Test
    fun weakSubCategoryBoostAppliesOnlyWhenEnabled() {
        val weakQ = q("weak", sub = SubCategory.SILOGISME)
        val strongQ = q("strong", sub = SubCategory.BERHITUNG)
        val weakness = mapOf(SubCategory.SILOGISME to 0.9, SubCategory.BERHITUNG to 0.0)

        val wWeakPractice = WeightedQuestionSelector.computeWeight(weakQ, null, now, true, weakness)
        val wStrongPractice = WeightedQuestionSelector.computeWeight(strongQ, null, now, true, weakness)
        assertTrue(wWeakPractice > wStrongPractice * 2.0)

        val wWeakLive = WeightedQuestionSelector.computeWeight(weakQ, null, now, false, weakness)
        val wStrongLive = WeightedQuestionSelector.computeWeight(strongQ, null, now, false, weakness)
        assertEquals(wWeakLive, wStrongLive, 0.0001)
    }

    @Test
    fun filtersReportedWrongReviewedSourceDifficultyAndNeverDuplicates() {
        val pool = listOf(
            q("q1", difficulty = 1, reviewed = true),
            q("q2", difficulty = 2, reviewed = false),
            q("q3", difficulty = 3, reviewed = true, reportedWrong = true),
            q("q4", difficulty = 1, reviewed = true, active = false),
            q("q5", difficulty = 2, reviewed = true),
        )
        val stats = mapOf(
            "q1" to QuestionStatSnapshot("q1", 1, 0, now - 3 * oneDay, true),
            "q5" to QuestionStatSnapshot("q5", 2, 2, now - 1 * oneDay, false),
        )
        val bookmarks = setOf("q5")
        val rng = SeededRandomProvider().create(42L)

        // Exclude reportedWrong & inactive, respect onlyReviewed
        val allReviewed = WeightedQuestionSelector.selectOrdered(
            candidates = pool,
            statsById = stats,
            bookmarkedIds = bookmarks,
            criteria = SelectionCriteria(onlyReviewed = true),
            nowEpochMs = now,
            maxCount = 20, // request MORE than available -> must NOT duplicate!
            rng = rng,
        )
        assertEquals(setOf("q1", "q5"), allReviewed.map { it.id }.toSet())
        assertEquals(2, allReviewed.size)
        assertFalse(allReviewed.any { it.id == "q3" || it.id == "q4" || it.id == "q2" })

        // Source = WRONG_BEFORE -> only q1
        val wrongOnly = WeightedQuestionSelector.selectOrdered(
            candidates = pool,
            statsById = stats,
            bookmarkedIds = bookmarks,
            criteria = SelectionCriteria(source = QuestionSourceFilter.WRONG_BEFORE),
            nowEpochMs = now,
            rng = rng,
        )
        assertEquals(listOf("q1"), wrongOnly.map { it.id })

        // Source = BOOKMARKED -> only q5
        val bmOnly = WeightedQuestionSelector.selectOrdered(
            candidates = pool,
            statsById = stats,
            bookmarkedIds = bookmarks,
            criteria = SelectionCriteria(source = QuestionSourceFilter.BOOKMARKED),
            nowEpochMs = now,
            rng = rng,
        )
        assertEquals(listOf("q5"), bmOnly.map { it.id })

        // Source = UNSEEN -> only q2
        val unseenOnly = WeightedQuestionSelector.selectOrdered(
            candidates = pool,
            statsById = stats,
            bookmarkedIds = bookmarks,
            criteria = SelectionCriteria(source = QuestionSourceFilter.UNSEEN),
            nowEpochMs = now,
            rng = rng,
        )
        assertEquals(listOf("q2"), unseenOnly.map { it.id })
    }

    @Test
    fun familyIdExclusionAndConceptSpacedRepetitionWork() {
        val qFamA1 = q("a1").copy(familyId = "fam-a", conceptId = "konsep-x")
        val qFamA2 = q("a2").copy(familyId = "fam-a", conceptId = "konsep-y")
        val qSibling = q("b1").copy(familyId = "fam-b", conceptId = "konsep-x")
        val qOther = q("c1").copy(familyId = "fam-c", conceptId = "konsep-z")

        val filtered = WeightedQuestionSelector.filterEligible(
            candidates = listOf(qFamA1, qFamA2, qSibling, qOther),
            statsById = emptyMap(),
            bookmarkedIds = emptySet(),
            criteria = SelectionCriteria(permanentlyExposedFamilyIds = setOf("fam-a")),
        )
        assertEquals(setOf("b1", "c1"), filtered.map { it.id }.toSet())

        val wDue = WeightedQuestionSelector.computeWeight(
            question = qSibling,
            stat = null,
            nowEpochMs = 10_000L,
            boostWeakSubCategories = false,
            subCategoryWeakness = emptyMap(),
            enableSpacedRepetition = true,
            dueReviewConceptIds = setOf("konsep-x"),
        )
        val wNormal = WeightedQuestionSelector.computeWeight(
            question = qOther,
            stat = null,
            nowEpochMs = 10_000L,
            boostWeakSubCategories = false,
            subCategoryWeakness = emptyMap(),
            enableSpacedRepetition = true,
            dueReviewConceptIds = setOf("konsep-x"),
        )
        assertTrue("Concept sibling should be prioritized ($wDue > $wNormal)", wDue > wNormal)
    }
}
