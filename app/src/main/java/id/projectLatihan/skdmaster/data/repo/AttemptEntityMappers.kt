package id.projectLatihan.skdmaster.data.repo

import id.projectLatihan.skdmaster.data.db.AttemptEntity
import id.projectLatihan.skdmaster.data.db.AttemptItemEntity
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import kotlinx.serialization.json.Json

internal fun AttemptEntity.toDomain(isFullSkd: Boolean = false): AttemptRecord = AttemptRecord(
    id = id,
    mode = AttemptMode.valueOf(mode),
    title = title,
    startedAt = startedAt,
    endsAtEpochMs = endsAtEpochMs,
    finishedAt = finishedAt,
    status = AttemptStatus.valueOf(status),
    profile = ThresholdProfile.valueOf(profile),
    thresholdsJson = thresholdsJson,
    scoreTwk = scoreTwk,
    scoreTiu = scoreTiu,
    scoreTkp = scoreTkp,
    total = total,
    passed = passed,
    currentPosition = currentPosition,
    isFullSkd = isFullSkd,
)

internal fun AttemptItemEntity.toDomain(json: Json): AttemptItemRecord? {
    val resolved = runCatching {
        json.decodeFromString(ResolvedQuestion.serializer(), resolvedJson)
    }.getOrElse {
        // Safely preserve historical attempts containing removed 2024 subCategories (KISI2)
        when {
            resolvedJson.contains("\"ANALOGI_KATA\"") -> runCatching {
                json.decodeFromString(
                    ResolvedQuestion.serializer(),
                    resolvedJson.replace("\"ANALOGI_KATA\"", "\"INDUKTIF\""),
                ).copy(legacySubCategoryLabel = "Analogi Kata (arsip 2024)")
            }.getOrNull()
            resolvedJson.contains("\"KETIDAKSAMAAN_GAMBAR\"") -> runCatching {
                json.decodeFromString(
                    ResolvedQuestion.serializer(),
                    resolvedJson.replace("\"KETIDAKSAMAAN_GAMBAR\"", "\"FIGURAL_ANALOGI\""),
                ).copy(legacySubCategoryLabel = "Ketidaksamaan Gambar (arsip 2024)")
            }.getOrNull()
            else -> null
        }
    } ?: return null
    return AttemptItemRecord(
        id = id,
        attemptId = attemptId,
        position = position,
        questionId = questionId,
        seed = seed,
        resolved = resolved,
        selectedOptionId = selectedOptionId,
        scoreEarned = scoreEarned,
        flagged = flagged,
        timeSpentMs = timeSpentMs,
        answeredAt = answeredAt,
        confidence = confidence,
        answerOrderIndex = answerOrderIndex,
    )
}
