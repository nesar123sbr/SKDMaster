package id.projectLatihan.skdmaster.domain.repo

import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import kotlinx.coroutines.flow.Flow

interface QuestionRepository {
    suspend fun ensureBundledPacksLoaded()
    fun observeActiveQuestionCount(): Flow<Int>
    fun observeCategoryCounts(): Flow<Map<TestCategory, Int>>
    fun observePacks(): Flow<List<PackSummary>>
    suspend fun getEligibleQuestions(
        category: TestCategory? = null,
        subCategories: Set<SubCategory> = emptySet(),
        packId: String? = null,
        onlyReviewed: Boolean = false,
    ): List<StoredQuestion>
    suspend fun markQuestionReportedWrong(questionId: String)
}

interface AttemptRepository {
    suspend fun createPracticeAttempt(
        title: String,
        mode: AttemptMode,
        profile: ThresholdProfile,
        category: TestCategory? = null,
        subCategories: Set<SubCategory> = emptySet(),
        packId: String? = null,
        questionCount: Int = 10,
        endsAtEpochMs: Long? = null,
        onlyReviewed: Boolean = false,
    ): String

    fun observeAttempt(attemptId: String): Flow<AttemptRecord?>
    fun observeAttemptItems(attemptId: String): Flow<List<AttemptItemRecord>>
    suspend fun getAttempt(attemptId: String): AttemptRecord?
    suspend fun getAttemptItems(attemptId: String): List<AttemptItemRecord>

    suspend fun recordAnswer(
        attemptId: String,
        itemId: String,
        selectedOptionId: String?,
        timeSpentDeltaMs: Long,
        updateQuestionStat: Boolean,
    )

    suspend fun toggleFlag(itemId: String, flagged: Boolean)
    suspend fun updateCurrentPosition(attemptId: String, position: Int)
    suspend fun finishAttempt(attemptId: String): AttemptRecord
    fun observeRecentAttempts(limit: Int = 20): Flow<List<AttemptRecord>>
}
