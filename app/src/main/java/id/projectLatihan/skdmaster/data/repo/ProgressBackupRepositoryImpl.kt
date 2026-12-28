package id.projectLatihan.skdmaster.data.repo

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.data.db.ExposureLedgerEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.model.ProgressBackupPayload
import id.projectLatihan.skdmaster.domain.model.ProgressBackupSerializer
import id.projectLatihan.skdmaster.domain.model.RestoreProgressSummary
import id.projectLatihan.skdmaster.domain.repo.ProgressBackupRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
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
            val attempts = database.attemptDao().getAllAttempts().map { it.toBackupRecord() }
            val items = database.attemptDao().getAllAttemptItems().map { it.toBackupRecord() }
            val lessons = database.lessonDao().getAllProgress().map { it.toBackupRecord() }
            val bookmarks = database.bookmarkDao().getAll().map { it.toBackupRecord() }
            val stats = database.questionStatDao().getAll().map { it.toBackupRecord() }
            val deckSeen = database.questionMemoryDao().getAllDeckSeen().map { it.toBackupRecord() }
            val seenVariations = database.questionMemoryDao().getAllSeenVariations().map { it.toBackupRecord() }
            val reportedVariations = database.reportedVariationDao().getAll().map { it.toBackupRecord() }
            val exposureLedger = database.exposureLedgerDao().getAll().map { it.toBackupRecord() }
            val mistakeEntries = database.mistakeEntryDao().getAll().map { it.toBackupRecord() }
            val reportedWrongIds = database.questionDao().getReportedWrongIds()
            val nonAssetPacks = database.packDao().getNonAssetPacks().map { it.toBackupRecord() }
            val importedQuestions = if (nonAssetPacks.isEmpty()) {
                emptyList()
            } else {
                nonAssetPacks.map { it.packId }.chunked(BATCH_SIZE).flatMap { packIds ->
                    database.questionDao().getByPackIds(packIds).map { it.toBackupRecord() }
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
                    attemptDao.insertAttempt(a.toEntity())
                }
                payload.attemptItems.chunked(BATCH_SIZE).forEach { chunk ->
                    attemptDao.insertItems(chunk.map { it.toEntity() })
                }
                if (payload.lessonProgress.isNotEmpty()) {
                    database.lessonDao().upsertProgressAll(payload.lessonProgress.map { it.toEntity() })
                }
                if (payload.bookmarks.isNotEmpty()) {
                    database.bookmarkDao().upsertAll(payload.bookmarks.map { it.toEntity() })
                }
                payload.questionStats.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionStatDao().upsertAll(chunk.map { it.toEntity() })
                }
                payload.deckSeen.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionMemoryDao().upsertDeckSeen(chunk.map { it.toEntity() })
                }
                payload.seenVariations.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionMemoryDao().upsertSeenVariations(chunk.map { it.toEntity() })
                }
                if (payload.reportedVariations.isNotEmpty()) {
                    database.reportedVariationDao().upsertAll(payload.reportedVariations.map { it.toEntity() })
                }
                val exposureToInsert = resolveExposureToRestore(payload, isLegacyV1, existingExposure)
                exposureToInsert.chunked(BATCH_SIZE).forEach { chunk ->
                    database.exposureLedgerDao().insertAllIgnore(chunk)
                }
                val mistakesToInsert = when {
                    payload.mistakeEntries.isNotEmpty() -> payload.mistakeEntries.map { it.toEntity() }
                    isLegacyV1 -> existingMistakes
                    else -> emptyList()
                }
                mistakesToInsert.chunked(BATCH_SIZE).forEach { chunk ->
                    database.mistakeEntryDao().upsertAll(chunk)
                }
                if (payload.schemaVersion >= 2) {
                    database.questionDao().deleteNonAssetQuestions()
                    database.packDao().deleteNonAssetPacks()
                }
                if (payload.packs.isNotEmpty()) {
                    database.packDao().upsertAll(payload.packs.map { it.toEntity() })
                }
                payload.importedQuestions.chunked(BATCH_SIZE).forEach { chunk ->
                    database.questionDao().upsertAll(chunk.map { it.toEntity() })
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

    private fun resolveExposureToRestore(
        payload: ProgressBackupPayload,
        isLegacyV1: Boolean,
        existingExposure: List<ExposureLedgerEntity>,
    ): List<ExposureLedgerEntity> {
        if (payload.exposureLedger.isNotEmpty()) {
            return payload.exposureLedger.map { it.toEntity() }
        }
        if (!isLegacyV1) return emptyList()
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
        return existingExposure + backfilledStatic + backfilledVars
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
