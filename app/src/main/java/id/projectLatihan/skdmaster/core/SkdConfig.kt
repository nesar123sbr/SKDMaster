package id.projectLatihan.skdmaster.core

import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import kotlinx.serialization.Serializable
import kotlin.math.ceil

@Serializable
data class SkdConfig(
    val syllabusYear: Int,
    val referenceRegulation: String,
    val defaultDurationMinutes: Int,
    val visualImpairmentDurationMinutes: Int,
    val simulationQuotaDisclaimer: String,
    val categories: List<CategoryRule>,
    val thresholds: List<ThresholdRule>,
    val subCategoryQuotas: List<SubCategoryQuota>,
) {
    val totalQuestions: Int
        get() = categories.sumOf { it.questionCount }

    val maxTotalScore: Int
        get() = categories.sumOf { it.maxTotalScore }

    fun categoryRule(category: TestCategory): CategoryRule =
        categories.first { it.category == category }

    fun thresholdFor(profile: ThresholdProfile): ThresholdRule =
        thresholds.first { it.profile == profile }

    fun quotasFor(category: TestCategory): Map<SubCategory, Int> =
        subCategoryQuotas
            .filter { it.subCategory.category == category }
            .associate { it.subCategory to it.quota }

    fun allQuotas(): Map<SubCategory, Int> =
        subCategoryQuotas.associate { it.subCategory to it.quota }

    fun durationMinutes(useVisualImpairmentDuration: Boolean): Int =
        if (useVisualImpairmentDuration) visualImpairmentDurationMinutes else defaultDurationMinutes

    fun proportionalDurationMinutes(
        questionCount: Int,
        useVisualImpairmentDuration: Boolean,
    ): Int {
        if (questionCount <= 0 || totalQuestions <= 0) return 1
        val fullDuration = durationMinutes(useVisualImpairmentDuration)
        return ceil(fullDuration.toDouble() * questionCount / totalQuestions).toInt().coerceAtLeast(1)
    }
}

@Serializable
data class CategoryRule(
    val category: TestCategory,
    val questionCount: Int,
    val correctScore: Int,
    val wrongScore: Int,
    val emptyScore: Int,
    val minOptionScore: Int,
    val maxOptionScore: Int,
    val maxTotalScore: Int,
)

@Serializable
data class ThresholdRule(
    val profile: ThresholdProfile,
    val minTwk: Int? = null,
    val minTiu: Int? = null,
    val minTkp: Int? = null,
    val minTotal: Int? = null,
) {
    val hasFixedThresholds: Boolean
        get() = minTwk != null || minTiu != null || minTkp != null || minTotal != null
}

@Serializable
data class SubCategoryQuota(
    val subCategory: SubCategory,
    val quota: Int,
)
