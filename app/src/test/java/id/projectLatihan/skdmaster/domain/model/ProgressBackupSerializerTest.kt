package id.projectLatihan.skdmaster.domain.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ProgressBackupSerializerTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun fullBackupPayloadRoundTripsLosslessly() {
        val original = ProgressBackupPayload(
            schemaVersion = ProgressBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1_750_000_000_000L,
            preferences = UserPreferences(
                themeMode = AppThemeMode.DARK,
                fontScale = 1.15f,
                defaultThresholdProfile = ThresholdProfile.CUMLAUDE_DIASPORA,
                dailyTargetQuestions = 30,
                examDateEpochDay = 20_750L,
                onlyReviewedQuestions = true,
            ),
            attempts = listOf(
                BackupAttemptRecord(
                    id = "att-1",
                    mode = "LIVE_TEST",
                    title = "Live Test SKD Penuh",
                    startedAt = 1000L,
                    endsAtEpochMs = 7000L,
                    finishedAt = 6500L,
                    status = "COMPLETED",
                    profile = "UMUM",
                    thresholdsJson = """{"profile":"UMUM","minTwk":65,"minTiu":80,"minTkp":166,"minTotal":null}""",
                    scoreTwk = 105,
                    scoreTiu = 130,
                    scoreTkp = 190,
                    total = 425,
                    passed = true,
                    currentPosition = 109,
                    packId = null,
                ),
            ),
            attemptItems = listOf(
                BackupAttemptItemRecord(
                    id = "att-1#0",
                    attemptId = "att-1",
                    position = 0,
                    questionId = "twk-nas-001",
                    seed = 999L,
                    resolvedJson = """{"questionId":"twk-nas-001"}""",
                    selectedOptionId = "a",
                    scoreEarned = 5,
                    flagged = false,
                    timeSpentMs = 12_500L,
                    answeredAt = 2000L,
                    category = "TWK",
                    subCategory = "NASIONALISME",
                    maxScore = 5,
                    confidence = "TEBAK",
                    answerOrderIndex = 3,
                ),
                // Orphan item referencing missing attempt must be dropped cleanly
                BackupAttemptItemRecord(
                    id = "orphan#0",
                    attemptId = "missing-attempt",
                    position = 0,
                    questionId = "twk-nas-002",
                    seed = 1L,
                    resolvedJson = "{}",
                    scoreEarned = 0,
                    flagged = false,
                    timeSpentMs = 0L,
                ),
            ),
            lessonProgress = listOf(
                BackupLessonProgressRecord("les-twk-1", "COMPLETED", 120, 5000L),
            ),
            bookmarks = listOf(
                BackupBookmarkRecord("bm-1", "QUESTION", "twk-nas-001", 3000L),
            ),
            questionStats = listOf(
                BackupQuestionStatRecord("twk-nas-001", 2, 2, 4000L, false, -1),
            ),
            deckSeen = listOf(
                BackupDeckSeenRecord("NASIONALISME", "twk-nas-001", 4000L),
            ),
            seenVariations = listOf(
                BackupSeenVariationRecord("fp-abc", "tiu-gen-1", "BERHITUNG", 3, 4000L),
            ),
            reportedVariations = listOf(
                BackupReportedVariationRecord("fp-bad", "tiu-gen-1", "GENERATOR", "BERHITUNG", "{}", 4100L),
            ),
            reportedWrongQuestionIds = listOf("twk-bad-1", "twk-bad-1", "  "),
            packs = listOf(
                BackupPackRecord("ai-twk-1", "Soal AI TWK", 1, "AI_PASTE", 1, 5000L, true),
                BackupPackRecord("pack_user", "Paket Pengguna", 2, "SAF:paket.json", 1, 6000L, true),
            ),
            importedQuestions = listOf(
                BackupQuestionRecord("ai-twk-1-q1", "ai-twk-1", "STATIC", "TWK", "NASIONALISME", "[]", 2, "{}", "h1", false, true, false, familyId = "fam-1", conceptId = "con-1", sealedForTryOut = true, verificationLevel = "AI_DUAL_CHECKED"),
                BackupQuestionRecord("usr-q1", "pack_user", "STATIC", "TIU", "BERHITUNG", "[]", 1, "{}", "h2", true, true, false),
                // Orphan question belonging to missing non-AI pack must be dropped safely
                BackupQuestionRecord("orphan-q", "pack_missing", "STATIC", "TIU", "BERHITUNG", "[]", 1, "{}", "h3", false, true, false),
            ),
            mistakeEntries = listOf(
                BackupMistakeRecord("att-1#0", "twk-nas-001", "NASIONALISME", "con-1", "TERJEBAK", 4200L, false),
                BackupMistakeRecord("orphan#0", "twk-nas-002", "NASIONALISME", "con-2", "", 4200L, false),
            ),
        )

        val encoded = ProgressBackupSerializer.encode(original, json)
        val restored = ProgressBackupSerializer.decodeAndValidate(encoded, json)

        assertEquals(original.preferences, restored.preferences)
        assertEquals(1, restored.attempts.size)
        assertEquals(1, restored.attemptItems.size)
        assertEquals("att-1#0", restored.attemptItems.first().id)
        assertEquals("TEBAK", restored.attemptItems.first().confidence)
        assertEquals(3, restored.attemptItems.first().answerOrderIndex)
        assertEquals(1, restored.mistakeEntries.size)
        assertEquals("att-1#0", restored.mistakeEntries.first().attemptItemId)
        assertEquals(original.lessonProgress, restored.lessonProgress)
        assertEquals(original.bookmarks, restored.bookmarks)
        assertEquals(original.questionStats, restored.questionStats)
        assertEquals(original.deckSeen, restored.deckSeen)
        assertEquals(original.seenVariations, restored.seenVariations)
        assertEquals(original.reportedVariations, restored.reportedVariations)
        assertEquals(listOf("twk-bad-1"), restored.reportedWrongQuestionIds)
        assertEquals(2, restored.packs.size)
        assertEquals(listOf("ai-twk-1-q1", "usr-q1"), restored.importedQuestions.map { it.id })
        assertTrue(restored.importedQuestions.first().sealedForTryOut)
        assertEquals("fam-1", restored.importedQuestions.first().familyId)
        assertEquals("AI_DUAL_CHECKED", restored.importedQuestions.first().verificationLevel)
    }

    @Test
    fun backwardCompatibleWithV1BackupSchema() {
        val v1Json = """{"schemaVersion":1,"exportedAtEpochMs":1000,"reportedWrongQuestionIds":["q1"]}"""
        val restored = ProgressBackupSerializer.decodeAndValidate(v1Json, json)
        assertEquals(1, restored.schemaVersion)
        assertEquals(listOf("q1"), restored.reportedWrongQuestionIds)
        assertTrue(restored.packs.isEmpty())
        assertTrue(restored.importedQuestions.isEmpty())
    }

    @Test
    fun rejectsMalformedJsonAndUnsupportedSchemaVersion() {
        try {
            ProgressBackupSerializer.decodeAndValidate("not-valid-json", json)
            fail("Expected IllegalArgumentException for malformed JSON")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("tidak valid", ignoreCase = true))
        }

        val futureSchema = """{"schemaVersion":99,"exportedAtEpochMs":1000}"""
        try {
            ProgressBackupSerializer.decodeAndValidate(futureSchema, json)
            fail("Expected IllegalArgumentException for unsupported schemaVersion")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("99"))
        }
    }
}
