package id.projectLatihan.skdmaster.domain.repo

import id.projectLatihan.skdmaster.domain.model.ActivityTimestamps
import id.projectLatihan.skdmaster.domain.model.AppThemeMode
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.LessonWithProgress
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.QuestionMeta
import id.projectLatihan.skdmaster.domain.model.ReportedVariationRecord
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.RestoreProgressSummary
import id.projectLatihan.skdmaster.domain.model.StatsOverview
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.model.UserPreferences
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import id.projectLatihan.skdmaster.domain.selector.LiveTestAvailability
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import id.projectLatihan.skdmaster.domain.selector.QuestionSourceFilter
import kotlinx.coroutines.flow.Flow

sealed interface StartLiveTestOutcome {
    data class Started(val attemptId: String) : StartLiveTestOutcome
    data class Shortage(val availability: LiveTestAvailability) : StartLiveTestOutcome
}

data class PracticeAttemptRequest(
    val title: String,
    val mode: AttemptMode,
    val profile: ThresholdProfile = ThresholdProfile.UMUM,
    val category: TestCategory? = null,
    val subCategories: Set<SubCategory> = emptySet(),
    val packId: String? = null,
    val questionCount: Int = 10,
    val difficulties: Set<Int> = emptySet(),
    val source: QuestionSourceFilter = QuestionSourceFilter.ALL,
    val endsAtEpochMs: Long? = null,
    val onlyReviewed: Boolean = false,
    val boostWeakSubCategories: Boolean = true,
    val allowRepeat: Boolean = false,
)

data class PackAttemptStats(
    val packId: String,
    val attemptCount: Int,
    val bestScore: Int,
    val lastFinishedAt: Long?,
)

interface QuestionRepository {
    suspend fun ensureBundledPacksLoaded()
    fun observeActiveQuestionCount(): Flow<Int>
    fun observeCategoryCounts(): Flow<Map<TestCategory, Int>>
    fun observePacks(): Flow<List<PackSummary>>
    fun observeImportReports(): Flow<List<ImportReportSummary>>
    suspend fun getEligibleQuestions(
        category: TestCategory? = null,
        subCategories: Set<SubCategory> = emptySet(),
        packId: String? = null,
        onlyReviewed: Boolean = false,
    ): List<StoredQuestion>
    suspend fun getEligibleQuestionMetas(
        category: TestCategory? = null,
        subCategories: Set<SubCategory> = emptySet(),
        packId: String? = null,
        onlyReviewed: Boolean = false,
    ): List<QuestionMeta>
    suspend fun getQuestionsByIds(ids: List<String>): List<StoredQuestion>
    suspend fun setPackActive(packId: String, active: Boolean)
    suspend fun deletePack(packId: String)
    suspend fun markQuestionReportedWrong(questionId: String)
    suspend fun clearQuestionReportedWrong(questionId: String)
    suspend fun getReportedWrongIds(): List<String>
    suspend fun reportVariationWrong(resolved: ResolvedQuestion, snapshotJson: String, reason: String = "")
    suspend fun getReportedVariationFingerprints(): Set<String>
    suspend fun getReportedVariations(): List<ReportedVariationRecord>
    suspend fun clearReportedVariation(fingerprint: String)
    fun observeUnreviewedAiQuestions(): Flow<List<StoredQuestion>>
    suspend fun markQuestionReviewed(questionId: String)
    suspend fun getExistingStemSnippets(subCategory: SubCategory, limit: Int = 25): List<String>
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
        confidence: String = "",
    )

    suspend fun toggleFlag(itemId: String, flagged: Boolean)
    suspend fun recordTimeSpent(itemId: String, timeSpentDeltaMs: Long)
    suspend fun markItemDisplayed(attemptId: String, itemId: String)
    suspend fun updateCurrentPosition(attemptId: String, position: Int)
    suspend fun createConfiguredPracticeAttempt(request: PracticeAttemptRequest): String
    suspend fun createDiagnosticAttempt(profile: ThresholdProfile): String
    suspend fun createTodayPracticeAttempt(
        profile: ThresholdProfile,
        focusSubCategories: List<SubCategory>,
        questionCount: Int,
        title: String,
    ): String
    suspend fun createSiblingQuestionAttempt(
        subCategory: SubCategory,
        profile: ThresholdProfile,
        conceptId: String = "",
    ): String
    suspend fun createWrongRetryAttempt(
        sourceAttemptId: String,
        profile: ThresholdProfile = ThresholdProfile.UMUM,
    ): String
    suspend fun createSameAttemptReplay(
        sourceAttemptId: String,
        profile: ThresholdProfile = ThresholdProfile.UMUM,
    ): String = createWrongRetryAttempt(sourceAttemptId, profile)
    suspend fun createSingleQuestionReplayAttempt(
        questionId: String,
        profile: ThresholdProfile = ThresholdProfile.UMUM,
    ): String = error("Not implemented")
    suspend fun countMatchingQuestions(request: PracticeAttemptRequest): Int
    fun observePackAttemptStats(): Flow<Map<String, PackAttemptStats>>
    suspend fun inspectLiveTestAvailability(
        scope: LiveTestScope,
        useVisualImpairmentDuration: Boolean,
        onlyReviewed: Boolean = false,
        dailyTargetQuestions: Int = 20,
    ): LiveTestAvailability
    suspend fun startLiveTestAttempt(
        scope: LiveTestScope,
        profile: ThresholdProfile,
        useVisualImpairmentDuration: Boolean,
        allowMiniProportional: Boolean,
        onlyReviewed: Boolean = false,
    ): StartLiveTestOutcome
    fun observeLatestInProgressLiveTest(): Flow<AttemptRecord?>
    fun observeLatestInProgressAttempt(): Flow<AttemptRecord?>
    suspend fun autoFinishExpiredLiveTests(): List<String>
    suspend fun finishAttempt(attemptId: String): AttemptRecord
    fun observeRecentAttempts(limit: Int = 20): Flow<List<AttemptRecord>>
}

interface LessonRepository {
    suspend fun ensureBundledLessonsLoaded()
    fun observeLessonsWithProgress(): Flow<List<LessonWithProgress>>
    fun observeLesson(lessonId: String): Flow<LessonWithProgress?>
    suspend fun updateProgress(lessonId: String, scrollPos: Int, completed: Boolean)
    suspend fun toggleLessonBookmark(lessonId: String)
    suspend fun resolveDynamicExample(questionId: String, variantIndex: Int): ResolvedQuestion?
}

interface BookmarkRepository {
    fun observeBookmarkedIds(targetType: String): Flow<Set<String>>
    suspend fun toggleBookmark(targetType: String, targetId: String)
}

interface StatsRepository {
    fun observeStatsOverview(): Flow<StatsOverview>
    fun observeActivityTimestamps(): Flow<ActivityTimestamps>
}

interface UserPreferencesRepository {
    fun observePreferences(): Flow<UserPreferences>
    suspend fun getPreferences(): UserPreferences
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setFontScale(scale: Float)
    suspend fun setDefaultThresholdProfile(profile: ThresholdProfile)
    suspend fun setDailyTargetQuestions(target: Int)
    suspend fun setExamDateEpochDay(epochDay: Long?)
    suspend fun setOnlyReviewedQuestions(onlyReviewed: Boolean)
    suspend fun setShowTempoIndicator(enabled: Boolean)
    suspend fun setAutoBackupTreeUri(uriString: String?)
    suspend fun setLastAutoBackupStatus(status: String)
    suspend fun replacePreferences(preferences: UserPreferences)
}

interface ProgressBackupRepository {
    suspend fun exportProgressJson(): String
    suspend fun restoreProgressJson(rawJson: String): RestoreProgressSummary
    suspend fun resetAllProgress()
}

interface MistakeRepository {
    fun observeMistakes(): Flow<List<id.projectLatihan.skdmaster.domain.model.MistakeEntryRecord>>
    suspend fun updateCause(attemptItemId: String, cause: id.projectLatihan.skdmaster.domain.model.MistakeCause)
    suspend fun setResolved(attemptItemId: String, resolved: Boolean)
    suspend fun upsertMistake(
        attemptItemId: String,
        questionId: String,
        subCategory: SubCategory,
        conceptId: String,
        cause: id.projectLatihan.skdmaster.domain.model.MistakeCause?,
        createdAt: Long,
    )
    fun observeMasteryMap(): Flow<id.projectLatihan.skdmaster.domain.scoring.MasteryMap>
}
