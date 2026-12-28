package id.projectLatihan.skdmaster.data.repo

import id.projectLatihan.skdmaster.data.db.AttemptEntity
import id.projectLatihan.skdmaster.data.db.AttemptItemEntity
import id.projectLatihan.skdmaster.data.db.BookmarkEntity
import id.projectLatihan.skdmaster.data.db.ExposureLedgerEntity
import id.projectLatihan.skdmaster.data.db.LessonProgressEntity
import id.projectLatihan.skdmaster.data.db.MistakeEntryEntity
import id.projectLatihan.skdmaster.data.db.PackEntity
import id.projectLatihan.skdmaster.data.db.QuestionDeckSeenEntity
import id.projectLatihan.skdmaster.data.db.QuestionEntity
import id.projectLatihan.skdmaster.data.db.QuestionStatEntity
import id.projectLatihan.skdmaster.data.db.ReportedVariationEntity
import id.projectLatihan.skdmaster.data.db.SeenVariationEntity
import id.projectLatihan.skdmaster.domain.model.BackupAttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.BackupAttemptRecord
import id.projectLatihan.skdmaster.domain.model.BackupBookmarkRecord
import id.projectLatihan.skdmaster.domain.model.BackupDeckSeenRecord
import id.projectLatihan.skdmaster.domain.model.BackupExposureRecord
import id.projectLatihan.skdmaster.domain.model.BackupLessonProgressRecord
import id.projectLatihan.skdmaster.domain.model.BackupMistakeRecord
import id.projectLatihan.skdmaster.domain.model.BackupPackRecord
import id.projectLatihan.skdmaster.domain.model.BackupQuestionRecord
import id.projectLatihan.skdmaster.domain.model.BackupQuestionStatRecord
import id.projectLatihan.skdmaster.domain.model.BackupReportedVariationRecord
import id.projectLatihan.skdmaster.domain.model.BackupSeenVariationRecord
import id.projectLatihan.skdmaster.domain.scoring.StatsAggregator

internal fun AttemptEntity.toBackupRecord() = BackupAttemptRecord(
    id = id, mode = mode, title = title, startedAt = startedAt, endsAtEpochMs = endsAtEpochMs,
    finishedAt = finishedAt, status = status, profile = profile, thresholdsJson = thresholdsJson,
    scoreTwk = scoreTwk, scoreTiu = scoreTiu, scoreTkp = scoreTkp, total = total,
    passed = passed, currentPosition = currentPosition, packId = packId,
)

internal fun BackupAttemptRecord.toEntity() = AttemptEntity(
    id = id, mode = mode, title = title, startedAt = startedAt, endsAtEpochMs = endsAtEpochMs,
    finishedAt = finishedAt, status = status, profile = profile, thresholdsJson = thresholdsJson,
    scoreTwk = scoreTwk, scoreTiu = scoreTiu, scoreTkp = scoreTkp, total = total,
    passed = passed, currentPosition = currentPosition, packId = packId,
)

internal fun AttemptItemEntity.toBackupRecord() = BackupAttemptItemRecord(
    id = id, attemptId = attemptId, position = position, questionId = questionId, seed = seed,
    resolvedJson = resolvedJson, selectedOptionId = selectedOptionId, scoreEarned = scoreEarned,
    flagged = flagged, timeSpentMs = timeSpentMs, answeredAt = answeredAt, category = category,
    subCategory = subCategory, maxScore = maxScore, confidence = confidence,
    answerOrderIndex = answerOrderIndex,
)

internal fun BackupAttemptItemRecord.toEntity(): AttemptItemEntity {
    val fallbackMeta = if (category.isBlank() || subCategory.isBlank()) {
        StatsAggregator.extractItemMetadataFromResolvedJson(resolvedJson)
    } else null
    return AttemptItemEntity(
        id = id, attemptId = attemptId, position = position, questionId = questionId, seed = seed,
        resolvedJson = resolvedJson, selectedOptionId = selectedOptionId, scoreEarned = scoreEarned,
        flagged = flagged, timeSpentMs = timeSpentMs, answeredAt = answeredAt,
        category = category.ifBlank { fallbackMeta?.category.orEmpty() },
        subCategory = subCategory.ifBlank { fallbackMeta?.subCategory.orEmpty() },
        maxScore = if (maxScore > 0) maxScore else (fallbackMeta?.maxScore ?: 5),
        confidence = confidence, answerOrderIndex = answerOrderIndex,
    )
}

internal fun LessonProgressEntity.toBackupRecord() =
    BackupLessonProgressRecord(lessonId = lessonId, status = status, scrollPos = scrollPos, completedAt = completedAt)

internal fun BackupLessonProgressRecord.toEntity() =
    LessonProgressEntity(lessonId = lessonId, status = status, scrollPos = scrollPos, completedAt = completedAt)

internal fun BookmarkEntity.toBackupRecord() =
    BackupBookmarkRecord(id = id, targetType = targetType, targetId = targetId, createdAt = createdAt)

internal fun BackupBookmarkRecord.toEntity() =
    BookmarkEntity(id = id, targetType = targetType, targetId = targetId, createdAt = createdAt)

internal fun QuestionStatEntity.toBackupRecord() = BackupQuestionStatRecord(
    questionId = questionId, timesSeen = timesSeen, timesBest = timesBest,
    lastSeenAt = lastSeenAt, lastWasWrong = lastWasWrong, reviewStage = reviewStage,
)

internal fun BackupQuestionStatRecord.toEntity() = QuestionStatEntity(
    questionId = questionId, timesSeen = timesSeen, timesBest = timesBest,
    lastSeenAt = lastSeenAt, lastWasWrong = lastWasWrong, reviewStage = reviewStage,
)

internal fun QuestionDeckSeenEntity.toBackupRecord() =
    BackupDeckSeenRecord(subCategory = subCategory, questionId = questionId, seenAt = seenAt)

internal fun BackupDeckSeenRecord.toEntity() =
    QuestionDeckSeenEntity(subCategory = subCategory, questionId = questionId, seenAt = seenAt)

internal fun SeenVariationEntity.toBackupRecord() = BackupSeenVariationRecord(
    fingerprint = fingerprint, questionId = questionId, subCategory = subCategory,
    lastSessionSeq = lastSessionSeq, lastSeenAt = lastSeenAt,
)

internal fun BackupSeenVariationRecord.toEntity() = SeenVariationEntity(
    fingerprint = fingerprint, questionId = questionId, subCategory = subCategory,
    lastSessionSeq = lastSessionSeq, lastSeenAt = lastSeenAt,
)

internal fun ReportedVariationEntity.toBackupRecord() = BackupReportedVariationRecord(
    fingerprint = fingerprint, questionId = questionId, kind = kind, subCategory = subCategory,
    snapshotJson = snapshotJson, reportedAt = reportedAt, reason = reason,
)

internal fun BackupReportedVariationRecord.toEntity() = ReportedVariationEntity(
    fingerprint = fingerprint, questionId = questionId, kind = kind, subCategory = subCategory,
    snapshotJson = snapshotJson, reportedAt = reportedAt, reason = reason,
)

internal fun ExposureLedgerEntity.toBackupRecord() = BackupExposureRecord(
    exposureKey = exposureKey, questionId = questionId, familyId = familyId, conceptId = conceptId,
    kind = kind, subCategory = subCategory, displayedAt = displayedAt, attemptId = attemptId, mode = mode,
)

internal fun BackupExposureRecord.toEntity() = ExposureLedgerEntity(
    exposureKey = exposureKey, questionId = questionId, familyId = familyId, conceptId = conceptId,
    kind = kind, subCategory = subCategory, displayedAt = displayedAt, attemptId = attemptId, mode = mode,
)

internal fun MistakeEntryEntity.toBackupRecord() = BackupMistakeRecord(
    attemptItemId = attemptItemId, questionId = questionId, subCategory = subCategory,
    conceptId = conceptId, cause = cause, createdAt = createdAt, resolved = resolved,
)

internal fun BackupMistakeRecord.toEntity() = MistakeEntryEntity(
    attemptItemId = attemptItemId, questionId = questionId, subCategory = subCategory,
    conceptId = conceptId, cause = cause, createdAt = createdAt, resolved = resolved,
)

internal fun PackEntity.toBackupRecord() = BackupPackRecord(
    packId = packId, title = title, version = version, source = source,
    questionCount = questionCount, importedAt = importedAt, active = active,
)

internal fun BackupPackRecord.toEntity() = PackEntity(
    packId = packId, title = title, version = version, source = source,
    questionCount = questionCount, importedAt = importedAt, active = active,
)

internal fun QuestionEntity.toBackupRecord() = BackupQuestionRecord(
    id = id, packId = packId, kind = kind, category = category, subCategory = subCategory,
    tagsJson = tagsJson, difficulty = difficulty, payloadJson = payloadJson, contentHash = contentHash,
    reviewed = reviewed, active = active, reportedWrong = reportedWrong, familyId = familyId,
    conceptId = conceptId, sealedForTryOut = sealedForTryOut, verificationLevel = verificationLevel,
)

internal fun BackupQuestionRecord.toEntity() = QuestionEntity(
    id = id, packId = packId, kind = kind, category = category, subCategory = subCategory,
    tagsJson = tagsJson, difficulty = difficulty, payloadJson = payloadJson, contentHash = contentHash,
    reviewed = reviewed, active = active, reportedWrong = reportedWrong,
    familyId = familyId.ifBlank { id }, conceptId = conceptId.ifBlank { subCategory },
    sealedForTryOut = sealedForTryOut, verificationLevel = verificationLevel.ifBlank { "UNVERIFIED" },
)
