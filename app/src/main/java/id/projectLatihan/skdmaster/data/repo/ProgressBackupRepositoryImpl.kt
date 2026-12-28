package id.projectLatihan.skdmaster.data.repo

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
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
import id.projectLatihan.skdmaster.data.db.SkdDatabase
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
import id.projectLatihan.skdmaster.domain.model.ProgressBackupPayload
import id.projectLatihan.skdmaster.domain.model.ProgressBackupSerializer
import id.projectLatihan.skdmaster.domain.model.RestoreProgressSummary
import id.projectLatihan.skdmaster.domain.repo.ProgressBackupRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.domain.scoring.StatsAggregator
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressBackupRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: SkdDatabase,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clock: AppClock,
    private val dispatchers: AppDispatchers,
    private val json: Json,
) : ProgressBackupRepository {

    override suspend fun exportProgressJson(): String = withContext(dispatchers.io) {
        val prefs = userPreferencesRepository.getPreferences()
        val payload = database.withTransaction {
            val attempts = database.attemptDao().getAllAttempts().map { a ->
                BackupAttemptRecord(
                    id = a.id,
                    mode = a.mode,
                    title = a.title,
                    startedAt = a.startedAt,
                    endsAtEpochMs = a.endsAtEpochMs,
                    finishedAt = a.finishedAt,
                    status = a.status,
                    profile = a.profile,
                    thresholdsJson = a.thresholdsJson,
                    scoreTwk = a.scoreTwk,
                    scoreTiu = a.scoreTiu,
                    scoreTkp = a.scoreTkp,
                    total = a.total,
                    passed = a.passed,
                    currentPosition = a.currentPosition,
                    packId = a.packId,
                )
            }
            val items = database.attemptDao().getAllAttemptItems().map { i ->
                BackupAttemptItemRecord(
                    id = i.id,
                    attemptId = i.attemptId,
                    position = i.position,
                    questionId = i.questionId,
                    seed = i.seed,
                    resolvedJson = i.resolvedJson,
                    selectedOptionId = i.selectedOptionId,
                    scoreEarned = i.scoreEarned,
                    flagged = i.flagged,
                    timeSpentMs = i.timeSpentMs,
                    answeredAt = i.answeredAt,
                    category = i.category,
                    subCategory = i.subCategory,
                    maxScore = i.maxScore,
                    confidence = i.confidence,
                    answerOrderIndex = i.answerOrderIndex,
                )
            }
            val lessons = database.lessonDao().getAllProgress().map { l ->
                BackupLessonProgressRecord(
                    lessonId = l.lessonId,
                    status = l.status,
                    scrollPos = l.scrollPos,
                    completedAt = l.completedAt,
                )
            }
            val bookmarks = database.bookmarkDao().getAll().map { b ->
                BackupBookmarkRecord(
                    id = b.id,
                    targetType = b.targetType,
                    targetId = b.targetId,
                    createdAt = b.createdAt,
                )
            }
            val stats = database.questionStatDao().getAll().map { s ->
                BackupQuestionStatRecord(
                    questionId = s.questionId,
                    timesSeen = s.timesSeen,
                    timesBest = s.timesBest,
                    lastSeenAt = s.lastSeenAt,
                    lastWasWrong = s.lastWasWrong,
                    reviewStage = s.reviewStage,
                )
            }
            val deckSeen = database.questionMemoryDao().getAllDeckSeen().map { d ->
                BackupDeckSeenRecord(
                    subCategory = d.subCategory,
                    questionId = d.questionId,
                    seenAt = d.seenAt,
                )
            }
            val seenVariations = database.questionMemoryDao().getAllSeenVariations().map { v ->
                BackupSeenVariationRecord(
                    fingerprint = v.fingerprint,
                    questionId = v.questionId,
                    subCategory = v.subCategory,
                    lastSessionSeq = v.lastSessionSeq,
                    lastSeenAt = v.lastSeenAt,
                )
            }
            val reportedVariations = database.reportedVariationDao().getAll().map { r ->
                BackupReportedVariationRecord(
                    fingerprint = r.fingerprint,
                    questionId = r.questionId,
                    kind = r.kind,
                    subCategory = r.subCategory,
                    snapshotJson = r.snapshotJson,
                    reportedAt = r.reportedAt,
                    reason = r.reason,
                )
            }
            val exposureLedger = database.exposureLedgerDao().getAll().map { e ->
                BackupExposureRecord(
                    exposureKey = e.exposureKey,
                    questionId = e.questionId,
                    familyId = e.familyId,
                    conceptId = e.conceptId,
                    kind = e.kind,
                    subCategory = e.subCategory,
                    displayedAt = e.displayedAt,
                    attemptId = e.attemptId,
                    mode = e.mode,
                )
            }
            val mistakeEntries = database.mistakeEntryDao().getAll().map { m ->
                BackupMistakeRecord(
                    attemptItemId = m.attemptItemId,
                    questionId = m.questionId,
                    subCategory = m.subCategory,
                    conceptId = m.conceptId,
                    cause = m.cause,
                    createdAt = m.createdAt,
                    resolved = m.resolved,
                )
            }
            val reportedWrongIds = database.questionDao().getReportedWrongIds()
            val nonAssetPacks = database.packDao().getNonAssetPacks().map { p ->
                BackupPackRecord(
                    packId = p.packId,
                    title = p.title,
                    version = p.version,
                    source = p.source,
                    questionCount = p.questionCount,
                    importedAt = p.importedAt,
                    active = p.active,
                )
            }
            val importedQuestions = if (nonAssetPacks.isEmpty()) {
                emptyList()
            } else {
                nonAssetPacks.map { it.packId }.chunked(BATCH_SIZE).flatMap { packIds ->
                    database.questionDao().getByPackIds(packIds).map { q ->
                        BackupQuestionRecord(
                            id = q.id,
                            packId = q.packId,
                            kind = q.kind,
                            category = q.category,
                            subCategory = q.subCategory,
                            tagsJson = q.tagsJson,
                            difficulty = q.difficulty,
                            payloadJson = q.payloadJson,
                            contentHash = q.contentHash,
                            reviewed = q.reviewed,
                            active = q.active,
                            reportedWrong = q.reportedWrong,
                            familyId = q.familyId,
                            conceptId = q.conceptId,
                            sealedForTryOut = q.sealedForTryOut,
                            verificationLevel = q.verificationLevel,
                        )
                    }
                }
            }

            ProgressBackupPayload(
                schemaVersion = ProgressBackupPayload.CURRENT_SCHEMA_VERSION,
                exportedAtEpochMs = clock.nowEpochMs(),
                preferences = prefs,
                attempts = attempts,
                attemptItems = items,
                lessonProgress = lessons,
                bookmarks = bookmarks,
                questionStats = stats,
                deckSeen = deckSeen,
                seenVariations = seenVariations,
                reportedVariations = reportedVariations,
                reportedWrongQuestionIds = reportedWrongIds,
                packs = nonAssetPacks,
                importedQuestions = importedQuestions,
                exposureLedger = exposureLedger,
                mistakeEntries = mistakeEntries,
            )
        }
        ProgressBackupSerializer.encode(payload, json)
    }

    override suspend fun restoreProgressJson(rawJson: String): RestoreProgressSummary =
        withContext(dispatchers.io) {
            val payload = ProgressBackupSerializer.decodeAndValidate(rawJson, json)
            val isLegacyV1 = payload.schemaVersion < 2
            database.withTransaction {
                val existingExposure = if (isLegacyV1) database.exposureLedgerDao().getAll() else emptyList()
                val existingMistakes = if (isLegacyV1) database.mistakeEntryDao().getAll() else emptyList()
                clearProgressTablesLocked()

                val attemptDao = database.attemptDao()
                for (a in payload.attempts) {
                    attemptDao.insertAttempt(
                        AttemptEntity(
                            id = a.id,
                            mode = a.mode,
                            title = a.title,
                            startedAt = a.startedAt,
                            endsAtEpochMs = a.endsAtEpochMs,
                            finishedAt = a.finishedAt,
                            status = a.status,
                            profile = a.profile,
                            thresholdsJson = a.thresholdsJson,
                            scoreTwk = a.scoreTwk,
                            scoreTiu = a.scoreTiu,
                            scoreTkp = a.scoreTkp,
                            total = a.total,
                            passed = a.passed,
                            currentPosition = a.currentPosition,
                            packId = a.packId,
                        ),
                    )
                }
                payload.attemptItems.chunked(BATCH_SIZE).forEach { chunk ->
                    attemptDao.insertItems(
                        chunk.map { i ->
                            val fallbackMeta = if (i.category.isBlank() || i.subCategory.isBlank()) {
                                StatsAggregator.extractItemMetadataFromResolvedJson(i.resolvedJson)
                            } else {
                                null
                            }
                            AttemptItemEntity(
                                id = i.id,
                                attemptId = i.attemptId,
                                position = i.position,
                                questionId = i.questionId,
                                seed = i.seed,
                                resolvedJson = i.resolvedJson,
                                selectedOptionId = i.selectedOptionId,
                                scoreEarned = i.scoreEarned,
                                flagged = i.flagged,
                                timeSpentMs = i.timeSpentMs,
                                answeredAt = i.answeredAt,
                                category = i.category.ifBlank { fallbackMeta?.category.orEmpty() },
                                subCategory = i.subCategory.ifBlank { fallbackMeta?.subCategory.orEmpty() },
                                maxScore = if (i.maxScore > 0) i.maxScore else (fallbackMeta?.maxScore ?: 5),
                                confidence = i.confidence,
                                answerOrderIndex = i.answerOrderIndex,
                            )
                        },
                    )
                }
                if (payload.lessonProgress.isNotEmpty()) {
                    database.lessonDao().upsertProgressAll(
                        payload.lessonProgress.map { l ->
                            LessonProgressEntity(
                                lessonId = l.lessonId,
                                status = l.status,
                                scrollPos = l.scrollPos,
                                completedAt = l.completedAt,
                            )
                        },
                    )
                }
                if (payload.bookmarks.isNotEmpty()) {
                    database.bookmarkDao().upsertAll(
                        payload.bookmarks.map { b ->
                            BookmarkEntity(
                                id = b.id,
                                targetType = b.targetType,
                                targetId = b.targetId,
                                createdAt = b.createdAt,
                            )
                        },
                    )
                }
                payload.questionStats.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionStatDao().upsertAll(
                        chunk.map { s ->
                            QuestionStatEntity(
                                questionId = s.questionId,
                                timesSeen = s.timesSeen,
                                timesBest = s.timesBest,
                                lastSeenAt = s.lastSeenAt,
                                lastWasWrong = s.lastWasWrong,
                                reviewStage = s.reviewStage,
                            )
                        },
                    )
                }
                payload.deckSeen.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionMemoryDao().upsertDeckSeen(
                        chunk.map { d ->
                            QuestionDeckSeenEntity(
                                subCategory = d.subCategory,
                                questionId = d.questionId,
                                seenAt = d.seenAt,
                            )
                        },
                    )
                }
                payload.seenVariations.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionMemoryDao().upsertSeenVariations(
                        chunk.map { v ->
                            SeenVariationEntity(
                                fingerprint = v.fingerprint,
                                questionId = v.questionId,
                                subCategory = v.subCategory,
                                lastSessionSeq = v.lastSessionSeq,
                                lastSeenAt = v.lastSeenAt,
                            )
                        },
                    )
                }
                if (payload.reportedVariations.isNotEmpty()) {
                    database.reportedVariationDao().upsertAll(
                        payload.reportedVariations.map { r ->
                            ReportedVariationEntity(
                                fingerprint = r.fingerprint,
                                questionId = r.questionId,
                                kind = r.kind,
                                subCategory = r.subCategory,
                                snapshotJson = r.snapshotJson,
                                reportedAt = r.reportedAt,
                                reason = r.reason,
                            )
                        },
                    )
                }
                val exposureToInsert = if (payload.exposureLedger.isNotEmpty()) {
                    payload.exposureLedger.map { e ->
                        ExposureLedgerEntity(
                            exposureKey = e.exposureKey,
                            questionId = e.questionId,
                            familyId = e.familyId,
                            conceptId = e.conceptId,
                            kind = e.kind,
                            subCategory = e.subCategory,
                            displayedAt = e.displayedAt,
                            attemptId = e.attemptId,
                            mode = e.mode,
                        )
                    }
                } else if (isLegacyV1) {
                    val existingKeys = existingExposure.map { it.exposureKey }.toHashSet()
                    val backfilledStatic = payload.attemptItems
                        .filter { it.resolvedJson.contains("\"STATIC\"") }
                        .mapNotNull { item ->
                            val key = "STATIC:${item.questionId}"
                            if (!existingKeys.add(key)) null
                            else ExposureLedgerEntity(
                                exposureKey = key,
                                questionId = item.questionId,
                                familyId = item.questionId,
                                conceptId = item.subCategory,
                                kind = "STATIC",
                                subCategory = item.subCategory,
                                displayedAt = item.answeredAt ?: 0L,
                                attemptId = item.attemptId,
                                mode = "RESTORED_V1",
                            )
                        }
                    val backfilledVars = payload.seenVariations.mapNotNull { sv ->
                        val key = "VAR:${sv.fingerprint}"
                        if (!existingKeys.add(key)) null
                        else ExposureLedgerEntity(
                            exposureKey = key,
                            questionId = sv.questionId,
                            familyId = "",
                            conceptId = sv.subCategory,
                            kind = "GENERATOR",
                            subCategory = sv.subCategory,
                            displayedAt = sv.lastSeenAt,
                            attemptId = "restored-v1",
                            mode = "RESTORED_V1",
                        )
                    }
                    existingExposure + backfilledStatic + backfilledVars
                } else {
                    emptyList()
                }
                exposureToInsert.chunked(BATCH_SIZE).forEach { chunk ->
                    database.exposureLedgerDao().insertAllIgnore(chunk)
                }
                val mistakesToInsert = if (payload.mistakeEntries.isNotEmpty()) {
                    payload.mistakeEntries.map { m ->
                        MistakeEntryEntity(
                            attemptItemId = m.attemptItemId,
                            questionId = m.questionId,
                            subCategory = m.subCategory,
                            conceptId = m.conceptId,
                            cause = m.cause,
                            createdAt = m.createdAt,
                            resolved = m.resolved,
                        )
                    }
                } else if (isLegacyV1) {
                    existingMistakes
                } else {
                    emptyList()
                }
                mistakesToInsert.chunked(BATCH_SIZE).forEach { chunk ->
                    database.mistakeEntryDao().upsertAll(chunk)
                }
                if (payload.schemaVersion >= 2) {
                    database.questionDao().deleteNonAssetQuestions()
                    database.packDao().deleteNonAssetPacks()
                }
                if (payload.packs.isNotEmpty()) {
                    database.packDao().upsertAll(
                        payload.packs.map { p ->
                            PackEntity(
                                packId = p.packId,
                                title = p.title,
                                version = p.version,
                                source = p.source,
                                questionCount = p.questionCount,
                                importedAt = p.importedAt,
                                active = p.active,
                            )
                        },
                    )
                }
                payload.importedQuestions.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionDao().upsertAll(
                        chunk.map { q ->
                            QuestionEntity(
                                id = q.id,
                                packId = q.packId,
                                kind = q.kind,
                                category = q.category,
                                subCategory = q.subCategory,
                                tagsJson = q.tagsJson,
                                difficulty = q.difficulty,
                                payloadJson = q.payloadJson,
                                contentHash = q.contentHash,
                                reviewed = q.reviewed,
                                active = q.active,
                                reportedWrong = q.reportedWrong,
                                familyId = q.familyId.ifBlank { q.id },
                                conceptId = q.conceptId.ifBlank { q.subCategory },
                                sealedForTryOut = q.sealedForTryOut,
                                verificationLevel = q.verificationLevel.ifBlank { "UNVERIFIED" },
                            )
                        },
                    )
                }
                payload.reportedWrongQuestionIds.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionDao().markReportedWrongByIds(chunk)
                }
            }
            // Verify SAF folder URI permission still exists on this device (cross-device restore safety)
            val restoredPrefs = payload.preferences.let { p ->
                val uriStr = p.autoBackupTreeUri
                if (uriStr.isNullOrBlank()) {
                    p
                } else {
                    val target = runCatching { Uri.parse(uriStr) }.getOrNull()
                    val hasGrant = target != null && context.contentResolver.persistedUriPermissions.any {
                        it.uri == target && it.isWritePermission
                    }
                    if (hasGrant) p else p.copy(
                        autoBackupTreeUri = null,
                        lastAutoBackupStatus = "Folder SAF perlu dipilih ulang di perangkat ini.",
                    )
                }
            }
            userPreferencesRepository.replacePreferences(restoredPrefs)

            RestoreProgressSummary(
                attemptsRestored = payload.attempts.size,
                itemsRestored = payload.attemptItems.size,
                lessonsRestored = payload.lessonProgress.size,
                bookmarksRestored = payload.bookmarks.size,
                statsRestored = payload.questionStats.size,
                importedPacksRestored = payload.packs.size,
                importedQuestionsRestored = payload.importedQuestions.size,
            )
        }

    override suspend fun resetAllProgress() {
        withContext(dispatchers.io) {
            database.withTransaction {
                clearProgressTablesLocked()
            }
        }
    }

    private suspend fun clearProgressTablesLocked() {
        database.attemptDao().deleteAllAttemptItems()
        database.attemptDao().deleteAllAttempts()
        database.lessonDao().deleteAllProgress()
        database.bookmarkDao().deleteAll()
        database.questionStatDao().deleteAll()
        database.questionMemoryDao().clearAllDeck()
        database.questionMemoryDao().clearAllSeenVariations()
        database.reportedVariationDao().clearAll()
        database.exposureLedgerDao().clearAll()
        database.mistakeEntryDao().clearAll()
        database.questionDao().clearAllReportedWrong()
    }

    companion object {
        private const val BATCH_SIZE = 500
    }
}
