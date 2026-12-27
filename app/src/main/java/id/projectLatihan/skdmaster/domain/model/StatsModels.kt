package id.projectLatihan.skdmaster.domain.model

data class BinaryCategoryStats(
    val total: Int = 0,
    val correct: Int = 0,
    val wrong: Int = 0,
    val empty: Int = 0,
    val accuracyPercent: Double = 0.0,
    val avgTimeSeconds: Double = 0.0,
)

data class TkpCategoryStats(
    val total: Int = 0,
    val score5Count: Int = 0,
    val score3To4Count: Int = 0,
    val score1To2Count: Int = 0,
    val emptyCount: Int = 0,
    val averageScore: Double = 0.0,
    val avgTimeSeconds: Double = 0.0,
)

data class SessionScoreSummary(
    val completedCount: Int = 0,
    val nonFullCompletedCount: Int = 0,
    val bestTwk: Int = 0,
    val avgTwk: Double = 0.0,
    val lastTwk: Int = 0,
    val bestTiu: Int = 0,
    val avgTiu: Double = 0.0,
    val lastTiu: Int = 0,
    val bestTkp: Int = 0,
    val avgTkp: Double = 0.0,
    val lastTkp: Int = 0,
    val bestTotal: Int = 0,
    val avgTotal: Double = 0.0,
    val lastTotal: Int = 0,
    val totalPointsAllSessions: Long = 0L,
)

data class SubCategoryPerformance(
    val category: TestCategory,
    val subCategory: SubCategory,
    val totalCount: Int,
    val answeredCount: Int,
    val emptyCount: Int,
    val optimalCount: Int,
    val wrongCount: Int,
    val scoreEarned: Int,
    val maxPossibleScore: Int,
    val avgTimeSeconds: Double,
) {
    val scoreRatioPercent: Double
        get() = if (maxPossibleScore <= 0) 0.0 else (scoreEarned.toDouble() * 100.0) / maxPossibleScore.toDouble()
}

data class LiveTestTrendPoint(
    val attemptId: String,
    val title: String,
    val timestampMs: Long,
    val scoreTwk: Int,
    val scoreTiu: Int,
    val scoreTkp: Int,
    val total: Int,
    val passed: Boolean,
    val profile: ThresholdProfile,
    val thresholdTotalLine: Int?,
)

data class CategoryAggregateInput(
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

data class SubCategoryAggregateInput(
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

data class SessionAggregateInput(
    val completedCount: Int = 0,
    val nonFullCompletedCount: Int = 0,
    val bestTwk: Int = 0,
    val avgTwk: Double = 0.0,
    val bestTiu: Int = 0,
    val avgTiu: Double = 0.0,
    val bestTkp: Int = 0,
    val avgTkp: Double = 0.0,
    val bestTotal: Int = 0,
    val avgTotal: Double = 0.0,
    val sumTotal: Long = 0L,
)

data class StatsOverview(
    val twk: BinaryCategoryStats = BinaryCategoryStats(),
    val tiu: BinaryCategoryStats = BinaryCategoryStats(),
    val tkp: TkpCategoryStats = TkpCategoryStats(),
    val totalQuestionsAttempted: Int = 0,
    val overallBinaryCorrect: Int = 0,
    val overallBinaryWrong: Int = 0,
    val overallBinaryEmpty: Int = 0,
    val overallBinaryAccuracyPercent: Double = 0.0,
    val overallAvgTimeSeconds: Double = 0.0,
    val sessionScores: SessionScoreSummary = SessionScoreSummary(),
    val subCategories: List<SubCategoryPerformance> = emptyList(),
    val weakestSubCategories: List<SubCategoryPerformance> = emptyList(),
    val liveTestTrend: List<LiveTestTrendPoint> = emptyList(),
    val latestLiveTest: AttemptRecord? = null,
    val completedHistory: List<AttemptRecord> = emptyList(),
) {
    val hasAnyData: Boolean
        get() = totalQuestionsAttempted > 0 || sessionScores.completedCount > 0 || sessionScores.nonFullCompletedCount > 0
}
