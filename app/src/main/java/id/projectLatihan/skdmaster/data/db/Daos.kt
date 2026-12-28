package id.projectLatihan.skdmaster.data.db

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class CategoryCountRow(
    val category: String,
    val count: Int,
)

@Dao
interface QuestionDao {
    @Query("SELECT COUNT(*) FROM questions WHERE active = 1 AND reportedWrong = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT category, COUNT(*) AS count FROM questions WHERE active = 1 AND reportedWrong = 0 GROUP BY category")
    fun observeCategoryCounts(): Flow<List<CategoryCountRow>>

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun getById(id: String): QuestionEntity?

    @Query("SELECT * FROM questions WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE active = 1 AND reportedWrong = 0")
    suspend fun getAllActiveEligible(): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE active = 1 AND reportedWrong = 0 AND category = :category")
    suspend fun getActiveByCategory(category: String): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE active = 1 AND reportedWrong = 0 AND subCategory = :subCategory ORDER BY id ASC")
    suspend fun getActiveBySubCategory(subCategory: String): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE active = 1 AND reportedWrong = 0 AND packId = :packId")
    suspend fun getActiveByPack(packId: String): List<QuestionEntity>

    @Query(
        "SELECT id, packId, kind, category, subCategory, tagsJson, difficulty, contentHash, reviewed, active, reportedWrong, familyId, conceptId, sealedForTryOut, verificationLevel " +
            "FROM questions WHERE active = 1 AND reportedWrong = 0",
    )
    suspend fun getAllActiveEligibleMeta(): List<QuestionMetaRow>

    @Query(
        "SELECT id, packId, kind, category, subCategory, tagsJson, difficulty, contentHash, reviewed, active, reportedWrong, familyId, conceptId, sealedForTryOut, verificationLevel " +
            "FROM questions WHERE active = 1 AND reportedWrong = 0 AND category = :category",
    )
    suspend fun getActiveMetaByCategory(category: String): List<QuestionMetaRow>

    @Query(
        "SELECT id, packId, kind, category, subCategory, tagsJson, difficulty, contentHash, reviewed, active, reportedWrong, familyId, conceptId, sealedForTryOut, verificationLevel " +
            "FROM questions WHERE active = 1 AND reportedWrong = 0 AND packId = :packId",
    )
    suspend fun getActiveMetaByPack(packId: String): List<QuestionMetaRow>

    @Query("SELECT * FROM questions WHERE packId IN (:packIds)")
    suspend fun getByPackIds(packIds: List<String>): List<QuestionEntity>

    @Query("SELECT id FROM questions WHERE packId = :packId AND active = 1")
    suspend fun getActiveIdsByPack(packId: String): List<String>

    @Query("SELECT * FROM questions WHERE packId != :excludePackId AND active = 1 AND kind = 'STATIC'")
    suspend fun getActiveStaticExcludingPack(excludePackId: String): List<QuestionEntity>

    @Query("UPDATE questions SET active = 0 WHERE id IN (:ids)")
    suspend fun deactivateByIds(ids: List<String>)

    @Query("SELECT * FROM questions WHERE active = 1 ORDER BY category, subCategory, id")
    fun pagingAllActive(): PagingSource<Int, QuestionEntity>

    @Query(
        "SELECT id, packId, kind, category, subCategory, difficulty, reviewed, active, reportedWrong " +
            "FROM questions " +
            "WHERE (:category IS NULL OR category = :category) " +
            "AND (:query = '' OR id LIKE '%' || :query || '%' OR subCategory LIKE '%' || :query || '%' OR tagsJson LIKE '%' || :query || '%') " +
            "ORDER BY category ASC, subCategory ASC, id ASC",
    )
    fun pagingBrowse(category: String?, query: String): PagingSource<Int, QuestionBrowseRow>

    @Upsert
    suspend fun upsertAll(questions: List<QuestionEntity>)

    @Query("UPDATE questions SET reportedWrong = 1 WHERE id = :questionId")
    suspend fun markReportedWrong(questionId: String)

    @Query("UPDATE questions SET reportedWrong = 0 WHERE id = :questionId")
    suspend fun clearReportedWrong(questionId: String)

    @Query("UPDATE questions SET reportedWrong = 0")
    suspend fun clearAllReportedWrong()

    @Query("UPDATE questions SET reportedWrong = 1 WHERE id IN (:questionIds)")
    suspend fun markReportedWrongByIds(questionIds: List<String>)

    @Query("UPDATE questions SET reviewed = 1 WHERE id = :questionId")
    suspend fun markReviewed(questionId: String)

    @Query("SELECT * FROM questions WHERE packId LIKE 'ai-%' AND reviewed = 0 AND active = 1 AND reportedWrong = 0 ORDER BY id DESC")
    fun observeUnreviewedAiQuestions(): Flow<List<QuestionEntity>>

    @Query("SELECT id FROM questions WHERE reportedWrong = 1 ORDER BY id ASC")
    suspend fun getReportedWrongIds(): List<String>

    @Query("UPDATE questions SET active = :active WHERE packId = :packId")
    suspend fun setPackQuestionsActive(packId: String, active: Boolean)

    @Query("DELETE FROM questions WHERE packId = :packId")
    suspend fun deleteByPack(packId: String)

    @Query("DELETE FROM questions WHERE packId IN (SELECT packId FROM packs WHERE source NOT LIKE 'ASSET:%') OR packId LIKE 'ai-%'")
    suspend fun deleteNonAssetQuestions()
}

data class QuestionMetaRow(
    val id: String,
    val packId: String,
    val kind: String,
    val category: String,
    val subCategory: String,
    val tagsJson: String,
    val difficulty: Int,
    val contentHash: String,
    val reviewed: Boolean,
    val active: Boolean,
    val reportedWrong: Boolean,
    val familyId: String = "",
    val conceptId: String = "",
    val sealedForTryOut: Boolean = false,
    val verificationLevel: String = "UNVERIFIED",
)

data class QuestionBrowseRow(
    val id: String,
    val packId: String,
    val kind: String,
    val category: String,
    val subCategory: String,
    val difficulty: Int,
    val reviewed: Boolean,
    val active: Boolean,
    val reportedWrong: Boolean,
)

@Dao
interface PackDao {
    @Query("SELECT * FROM packs ORDER BY importedAt DESC, packId ASC")
    fun observeAll(): Flow<List<PackEntity>>

    @Query("SELECT * FROM packs WHERE packId = :packId")
    suspend fun getById(packId: String): PackEntity?

    @Query("SELECT * FROM packs WHERE source NOT LIKE 'ASSET:%' ORDER BY importedAt ASC")
    suspend fun getNonAssetPacks(): List<PackEntity>

    @Upsert
    suspend fun upsert(pack: PackEntity)

    @Upsert
    suspend fun upsertAll(packs: List<PackEntity>)

    @Query("UPDATE packs SET active = :active WHERE packId = :packId")
    suspend fun setActive(packId: String, active: Boolean)

    @Query("DELETE FROM packs WHERE packId = :packId")
    suspend fun delete(packId: String)

    @Query("DELETE FROM packs WHERE source NOT LIKE 'ASSET:%'")
    suspend fun deleteNonAssetPacks()
}

@Dao
interface AttemptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: AttemptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<AttemptItemEntity>)

    @Query("SELECT * FROM attempts WHERE id = :attemptId")
    fun observeAttempt(attemptId: String): Flow<AttemptEntity?>

    @Query("SELECT * FROM attempts WHERE id = :attemptId")
    suspend fun getAttempt(attemptId: String): AttemptEntity?

    @Query("SELECT * FROM attempt_items WHERE attemptId = :attemptId ORDER BY position ASC")
    fun observeItems(attemptId: String): Flow<List<AttemptItemEntity>>

    @Query("SELECT * FROM attempt_items WHERE attemptId = :attemptId ORDER BY position ASC")
    suspend fun getItems(attemptId: String): List<AttemptItemEntity>

    @Query("SELECT * FROM attempt_items WHERE id = :itemId")
    suspend fun getItem(itemId: String): AttemptItemEntity?

    @Query("SELECT * FROM attempt_items WHERE id IN (:itemIds)")
    suspend fun getItemsByIds(itemIds: List<String>): List<AttemptItemEntity>

    @Query(
        "UPDATE attempt_items SET selectedOptionId = :selectedOptionId, scoreEarned = :scoreEarned, " +
            "timeSpentMs = timeSpentMs + :timeSpentDeltaMs, answeredAt = :answeredAt, confidence = :confidence, " +
            "answerOrderIndex = CASE WHEN :selectedOptionId IS NULL THEN -1 WHEN answerOrderIndex >= 0 THEN answerOrderIndex ELSE :answerOrderIndex END " +
            "WHERE id = :itemId",
    )
    suspend fun updateItemAnswer(
        itemId: String,
        selectedOptionId: String?,
        scoreEarned: Int,
        timeSpentDeltaMs: Long,
        answeredAt: Long?,
        confidence: String = "",
        answerOrderIndex: Int = -1,
    )

    @Query("SELECT COALESCE(MAX(answerOrderIndex), -1) FROM attempt_items WHERE attemptId = :attemptId")
    suspend fun getMaxAnswerOrderIndex(attemptId: String): Int

    @Query(
        "SELECT ai.id AS id, ai.questionId AS questionId, ai.category AS category, ai.subCategory AS subCategory, " +
            "ai.scoreEarned AS scoreEarned, ai.maxScore AS maxScore, ai.confidence AS confidence, " +
            "COALESCE(ai.answeredAt, a.finishedAt, a.startedAt, 0) AS answeredAt, ai.resolvedJson AS resolvedJson, COALESCE(q.kind, 'STATIC') AS kind " +
            "FROM attempt_items ai " +
            "INNER JOIN attempts a ON a.id = ai.attemptId " +
            "LEFT JOIN questions q ON q.id = ai.questionId " +
            "WHERE ai.category != '' AND ai.subCategory != '' AND (" +
            "a.status = 'COMPLETED' OR " +
            "(a.mode IN ('PRACTICE_TOPIC', 'MINI_QUIZ') AND ai.selectedOptionId IS NOT NULL)" +
            ") " +
            "ORDER BY COALESCE(ai.answeredAt, a.finishedAt, a.startedAt, 0) ASC",
    )
    fun observeAllAnsweredItems(): Flow<List<AnsweredItemMasteryRow>>

    @Query("UPDATE attempt_items SET flagged = :flagged WHERE id = :itemId")
    suspend fun updateItemFlag(itemId: String, flagged: Boolean)

    @Query("UPDATE attempt_items SET timeSpentMs = timeSpentMs + :timeSpentDeltaMs WHERE id = :itemId")
    suspend fun addItemTimeSpent(itemId: String, timeSpentDeltaMs: Long)

    @Query("UPDATE attempts SET currentPosition = :position WHERE id = :attemptId")
    suspend fun updateCurrentPosition(attemptId: String, position: Int)

    @Query(
        "UPDATE attempts SET status = :status, finishedAt = :finishedAt, scoreTwk = :scoreTwk, " +
            "scoreTiu = :scoreTiu, scoreTkp = :scoreTkp, total = :total, passed = :passed " +
            "WHERE id = :attemptId AND status = 'IN_PROGRESS'",
    )
    suspend fun completeAttemptIfInProgress(
        attemptId: String,
        status: String,
        finishedAt: Long,
        scoreTwk: Int,
        scoreTiu: Int,
        scoreTkp: Int,
        total: Int,
        passed: Boolean,
    ): Int

    @Query("SELECT * FROM attempts ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecentAttempts(limit: Int): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts WHERE status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    fun observeLatestInProgress(): Flow<AttemptEntity?>

    @Query("SELECT * FROM attempts WHERE mode = 'LIVE_TEST' AND status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    fun observeLatestInProgressLiveTest(): Flow<AttemptEntity?>

    @Query("SELECT * FROM attempts WHERE status = 'IN_PROGRESS' AND endsAtEpochMs IS NOT NULL AND endsAtEpochMs <= :nowEpochMs")
    suspend fun getExpiredInProgressAttempts(nowEpochMs: Long): List<AttemptEntity>

    @Query("SELECT * FROM attempts ORDER BY startedAt ASC")
    suspend fun getAllAttempts(): List<AttemptEntity>

    @Query("SELECT * FROM attempt_items ORDER BY attemptId ASC, position ASC")
    suspend fun getAllAttemptItems(): List<AttemptItemEntity>

    @Query("DELETE FROM attempt_items")
    suspend fun deleteAllAttemptItems()

    @Query("DELETE FROM attempts")
    suspend fun deleteAllAttempts()

    @Query(
        "SELECT packId, COUNT(*) AS attemptCount, MAX(total) AS bestScore, MAX(finishedAt) AS lastFinishedAt " +
            "FROM attempts WHERE packId IS NOT NULL AND status = 'COMPLETED' GROUP BY packId",
    )
    fun observePackStats(): Flow<List<PackAttemptStatRow>>
}

data class PackAttemptStatRow(
    val packId: String,
    val attemptCount: Int,
    val bestScore: Int,
    val lastFinishedAt: Long?,
)

data class AnsweredItemMasteryRow(
    val id: String,
    val questionId: String,
    val category: String,
    val subCategory: String,
    val scoreEarned: Int,
    val maxScore: Int,
    val confidence: String,
    val answeredAt: Long?,
    val resolvedJson: String,
    val kind: String,
)

@Dao
interface QuestionStatDao {
    @Query("SELECT * FROM question_stats WHERE questionId = :questionId")
    suspend fun getByQuestionId(questionId: String): QuestionStatEntity?

    @Query("SELECT * FROM question_stats")
    suspend fun getAll(): List<QuestionStatEntity>

    @Upsert
    suspend fun upsert(stat: QuestionStatEntity)

    @Upsert
    suspend fun upsertAll(stats: List<QuestionStatEntity>)

    @Query("DELETE FROM question_stats")
    suspend fun deleteAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt ASC")
    suspend fun getAll(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(bookmarks: List<BookmarkEntity>)

    @Query("DELETE FROM bookmarks")
    suspend fun deleteAll()

    @Query("SELECT targetId FROM bookmarks WHERE targetType = :targetType")
    fun observeTargetIds(targetType: String): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE targetType = :targetType AND targetId = :targetId)")
    suspend fun exists(targetType: String, targetId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE targetType = :targetType AND targetId = :targetId)")
    fun observeIsBookmarked(targetType: String, targetId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE targetType = :targetType AND targetId = :targetId")
    suspend fun delete(targetType: String, targetId: String)
}

@Dao
interface LessonDao {
    @Query("SELECT * FROM lessons ORDER BY orderIndex ASC, lessonId ASC")
    fun observeAllLessons(): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE lessonId = :lessonId")
    fun observeLesson(lessonId: String): Flow<LessonEntity?>

    @Query("SELECT * FROM lesson_progress")
    fun observeAllProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress")
    suspend fun getAllProgress(): List<LessonProgressEntity>

    @Query("SELECT completedAt FROM lesson_progress WHERE completedAt IS NOT NULL")
    fun observeCompletedTimestamps(): Flow<List<Long>>

    @Upsert
    suspend fun upsertProgressAll(items: List<LessonProgressEntity>)

    @Query("DELETE FROM lesson_progress")
    suspend fun deleteAllProgress()

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId")
    fun observeProgress(lessonId: String): Flow<LessonProgressEntity?>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun getProgress(lessonId: String): LessonProgressEntity?

    @Upsert
    suspend fun upsertLessons(lessons: List<LessonEntity>)

    @Upsert
    suspend fun upsertProgress(progress: LessonProgressEntity)
}

@Dao
interface ImportReportDao {
    @Query("SELECT * FROM import_reports ORDER BY importedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<ImportReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: ImportReportEntity)

    @Query("DELETE FROM import_reports")
    suspend fun clearAll()
}

@Dao
interface ReportedVariationDao {
    @Upsert
    suspend fun upsert(entity: ReportedVariationEntity)

    @Upsert
    suspend fun upsertAll(entities: List<ReportedVariationEntity>)

    @Query("SELECT fingerprint FROM reported_variations")
    suspend fun getAllFingerprints(): List<String>

    @Query("SELECT * FROM reported_variations ORDER BY reportedAt DESC")
    suspend fun getAll(): List<ReportedVariationEntity>

    @Query("SELECT * FROM reported_variations ORDER BY reportedAt DESC")
    fun observeAll(): Flow<List<ReportedVariationEntity>>

    @Query("DELETE FROM reported_variations WHERE fingerprint = :fingerprint")
    suspend fun deleteByFingerprint(fingerprint: String)

    @Query("DELETE FROM reported_variations")
    suspend fun clearAll()
}

data class CategoryItemAggRow(
    val category: String,
    val totalCount: Int,
    val answeredCount: Int,
    val emptyCount: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val tkpScore5Count: Int,
    val tkpScore3To4Count: Int,
    val tkpScore1To2Count: Int,
    val totalScoreEarned: Long,
    val totalTimeSpentMs: Long,
    val timedCount: Int,
)

data class SubCategoryItemAggRow(
    val category: String,
    val subCategory: String,
    val totalCount: Int,
    val answeredCount: Int,
    val emptyCount: Int,
    val optimalCount: Int,
    val wrongCount: Int,
    val totalScoreEarned: Int,
    val totalMaxScore: Int,
    val totalTimeSpentMs: Long,
    val timedCount: Int,
)

data class SessionScoreAggRow(
    val completedCount: Int,
    val bestTwk: Int,
    val avgTwk: Double,
    val bestTiu: Int,
    val avgTiu: Double,
    val bestTkp: Int,
    val avgTkp: Double,
    val bestTotal: Int,
    val avgTotal: Double,
    val sumTotal: Long,
)

@Dao
interface StatsDao {
    @Query(
        "SELECT ai.category AS category, " +
            "COUNT(*) AS totalCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL THEN 1 ELSE 0 END), 0) AS answeredCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NULL THEN 1 ELSE 0 END), 0) AS emptyCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL AND ai.scoreEarned >= ai.maxScore AND ai.maxScore > 0 THEN 1 ELSE 0 END), 0) AS correctCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL AND ai.scoreEarned < ai.maxScore THEN 1 ELSE 0 END), 0) AS wrongCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL AND ai.scoreEarned = 5 THEN 1 ELSE 0 END), 0) AS tkpScore5Count, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL AND ai.scoreEarned IN (3, 4) THEN 1 ELSE 0 END), 0) AS tkpScore3To4Count, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL AND ai.scoreEarned IN (1, 2) THEN 1 ELSE 0 END), 0) AS tkpScore1To2Count, " +
            "COALESCE(SUM(ai.scoreEarned), 0) AS totalScoreEarned, " +
            "COALESCE(SUM(ai.timeSpentMs), 0) AS totalTimeSpentMs, " +
            "COALESCE(SUM(CASE WHEN ai.timeSpentMs > 0 THEN 1 ELSE 0 END), 0) AS timedCount " +
            "FROM attempt_items ai " +
            "INNER JOIN attempts a ON a.id = ai.attemptId " +
            "WHERE ai.category != '' AND (" +
            "a.status = 'COMPLETED' OR " +
            "(a.mode IN ('PRACTICE_TOPIC', 'MINI_QUIZ') AND ai.selectedOptionId IS NOT NULL)" +
            ") " +
            "GROUP BY ai.category",
    )
    fun observeCategoryItemAggregates(): Flow<List<CategoryItemAggRow>>

    @Query(
        "SELECT ai.category AS category, " +
            "ai.subCategory AS subCategory, " +
            "COUNT(*) AS totalCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL THEN 1 ELSE 0 END), 0) AS answeredCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NULL THEN 1 ELSE 0 END), 0) AS emptyCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL AND ai.scoreEarned >= ai.maxScore AND ai.maxScore > 0 THEN 1 ELSE 0 END), 0) AS optimalCount, " +
            "COALESCE(SUM(CASE WHEN ai.selectedOptionId IS NOT NULL AND ai.scoreEarned < ai.maxScore THEN 1 ELSE 0 END), 0) AS wrongCount, " +
            "COALESCE(SUM(ai.scoreEarned), 0) AS totalScoreEarned, " +
            "COALESCE(SUM(ai.maxScore), 0) AS totalMaxScore, " +
            "COALESCE(SUM(ai.timeSpentMs), 0) AS totalTimeSpentMs, " +
            "COALESCE(SUM(CASE WHEN ai.timeSpentMs > 0 THEN 1 ELSE 0 END), 0) AS timedCount " +
            "FROM attempt_items ai " +
            "INNER JOIN attempts a ON a.id = ai.attemptId " +
            "WHERE ai.category != '' AND ai.subCategory != '' AND (" +
            "a.status = 'COMPLETED' OR " +
            "(a.mode IN ('PRACTICE_TOPIC', 'MINI_QUIZ') AND ai.selectedOptionId IS NOT NULL)" +
            ") " +
            "GROUP BY ai.category, ai.subCategory",
    )
    fun observeSubCategoryItemAggregates(): Flow<List<SubCategoryItemAggRow>>

    @Query(
        "SELECT COUNT(*) AS completedCount, " +
            "COALESCE(MAX(scoreTwk), 0) AS bestTwk, " +
            "COALESCE(AVG(scoreTwk), 0.0) AS avgTwk, " +
            "COALESCE(MAX(scoreTiu), 0) AS bestTiu, " +
            "COALESCE(AVG(scoreTiu), 0.0) AS avgTiu, " +
            "COALESCE(MAX(scoreTkp), 0) AS bestTkp, " +
            "COALESCE(AVG(scoreTkp), 0.0) AS avgTkp, " +
            "COALESCE(MAX(total), 0) AS bestTotal, " +
            "COALESCE(AVG(total), 0.0) AS avgTotal, " +
            "COALESCE(SUM(total), 0) AS sumTotal " +
            "FROM attempts WHERE status = 'COMPLETED' AND mode = 'LIVE_TEST' " +
            "AND (SELECT COUNT(*) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullQuestionCount " +
            "AND (SELECT COUNT(DISTINCT ai.category) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullCategoryCount " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TWK' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 30 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TIU' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 35 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TKP' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 45",
    )
    fun observeCompletedSessionScoreAggregate(
        fullQuestionCount: Int,
        fullCategoryCount: Int,
    ): Flow<SessionScoreAggRow>

    @Query(
        "SELECT COUNT(*) FROM attempts WHERE status = 'COMPLETED' AND NOT (" +
            "mode = 'LIVE_TEST' " +
            "AND (SELECT COUNT(*) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullQuestionCount " +
            "AND (SELECT COUNT(DISTINCT ai.category) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullCategoryCount " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TWK' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 30 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TIU' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 35 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TKP' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 45" +
            ")",
    )
    fun observeNonFullCompletedCount(
        fullQuestionCount: Int,
        fullCategoryCount: Int,
    ): Flow<Int>

    @Query(
        "SELECT id FROM attempts WHERE status = 'COMPLETED' AND mode = 'LIVE_TEST' " +
            "AND (SELECT COUNT(*) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullQuestionCount " +
            "AND (SELECT COUNT(DISTINCT ai.category) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullCategoryCount " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TWK' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 30 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TIU' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 35 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TKP' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 45",
    )
    fun observeFullLiveTestIds(
        fullQuestionCount: Int,
        fullCategoryCount: Int,
    ): Flow<List<String>>

    @Query("SELECT * FROM attempts WHERE status = 'COMPLETED' ORDER BY COALESCE(finishedAt, startedAt) DESC LIMIT 1")
    fun observeLatestCompletedAttempt(): Flow<AttemptEntity?>

    @Query(
        "SELECT * FROM attempts WHERE mode = 'LIVE_TEST' AND status = 'COMPLETED' " +
            "AND (SELECT COUNT(*) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullQuestionCount " +
            "AND (SELECT COUNT(DISTINCT ai.category) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullCategoryCount " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TWK' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 30 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TIU' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 35 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TKP' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 45 " +
            "ORDER BY COALESCE(finishedAt, startedAt) DESC LIMIT 1",
    )
    fun observeLatestCompletedLiveTest(
        fullQuestionCount: Int,
        fullCategoryCount: Int,
    ): Flow<AttemptEntity?>

    @Query(
        "SELECT * FROM attempts WHERE mode = 'LIVE_TEST' AND status = 'COMPLETED' " +
            "AND (SELECT COUNT(*) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullQuestionCount " +
            "AND (SELECT COUNT(DISTINCT ai.category) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = :fullCategoryCount " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TWK' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 30 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TIU' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 35 " +
            "AND (SELECT SUM(CASE WHEN ai.category = 'TKP' THEN 1 ELSE 0 END) FROM attempt_items ai WHERE ai.attemptId = attempts.id) = 45 " +
            "ORDER BY COALESCE(finishedAt, startedAt) ASC",
    )
    fun observeCompletedLiveTestsAsc(
        fullQuestionCount: Int,
        fullCategoryCount: Int,
    ): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts WHERE status = 'COMPLETED' ORDER BY COALESCE(finishedAt, startedAt) DESC LIMIT :limit")
    fun observeCompletedHistory(limit: Int = 100): Flow<List<AttemptEntity>>

    @Query("SELECT answeredAt FROM attempt_items WHERE answeredAt IS NOT NULL")
    fun observeAnsweredTimestamps(): Flow<List<Long>>
}

@Dao
interface QuestionMemoryDao {
    @Query("SELECT questionId FROM question_deck_seen")
    suspend fun getAllDeckSeenIds(): List<String>

    @Query("SELECT * FROM question_deck_seen")
    suspend fun getAllDeckSeen(): List<QuestionDeckSeenEntity>

    @Upsert
    suspend fun upsertDeckSeen(items: List<QuestionDeckSeenEntity>)

    @Query("DELETE FROM question_deck_seen WHERE subCategory = :subCategory")
    suspend fun clearDeckForSubCategory(subCategory: String)

    @Query("DELETE FROM question_deck_seen")
    suspend fun clearAllDeck()

    @Query("SELECT * FROM seen_variations")
    suspend fun getAllSeenVariations(): List<SeenVariationEntity>

    @Upsert
    suspend fun upsertSeenVariations(items: List<SeenVariationEntity>)

    @Query("SELECT COALESCE(MAX(lastSessionSeq), 0) FROM seen_variations")
    suspend fun getMaxSessionSeq(): Int

    @Query("DELETE FROM seen_variations")
    suspend fun clearAllSeenVariations()
}

@Dao
interface ExposureLedgerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entry: ExposureLedgerEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entries: List<ExposureLedgerEntity>)

    @Query("SELECT exposureKey FROM exposure_ledger")
    suspend fun getAllKeys(): List<String>

    @Query("SELECT DISTINCT familyId FROM exposure_ledger WHERE familyId != ''")
    suspend fun getAllFamilyIds(): List<String>

    @Query("SELECT * FROM exposure_ledger ORDER BY displayedAt ASC")
    suspend fun getAll(): List<ExposureLedgerEntity>

    @Query("SELECT exposureKey FROM exposure_ledger WHERE exposureKey LIKE 'VAR:%'")
    suspend fun getAllVariationKeys(): List<String>

    @Query("DELETE FROM exposure_ledger")
    suspend fun clearAll()
}

@Dao
interface MistakeEntryDao {
    @Upsert
    suspend fun upsert(entry: MistakeEntryEntity)

    @Upsert
    suspend fun upsertAll(entries: List<MistakeEntryEntity>)

    @Query("SELECT * FROM mistake_entries ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MistakeEntryEntity>>

    @Query("SELECT * FROM mistake_entries ORDER BY createdAt ASC")
    suspend fun getAll(): List<MistakeEntryEntity>

    @Query("UPDATE mistake_entries SET cause = :cause WHERE attemptItemId = :attemptItemId")
    suspend fun updateCause(attemptItemId: String, cause: String)

    @Query("UPDATE mistake_entries SET resolved = :resolved WHERE attemptItemId = :attemptItemId")
    suspend fun setResolved(attemptItemId: String, resolved: Boolean)

    @Query("DELETE FROM mistake_entries WHERE attemptItemId = :attemptItemId")
    suspend fun deleteByAttemptItemId(attemptItemId: String)

    @Query("DELETE FROM mistake_entries")
    suspend fun clearAll()
}
