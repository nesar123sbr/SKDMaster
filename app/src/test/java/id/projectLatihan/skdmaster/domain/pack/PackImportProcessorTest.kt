package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.core.AppClock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class PackImportProcessorTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val fakeClock = object : AppClock {
        override fun nowEpochMs(): Long = 1_700_000_000_000L
    }

    @Test
    fun partialCorruptionDoesNotAbortPackAndPreservesReportedWrongOnUpsert() = runTest {
        val storage = InMemoryPackStorage()
        storage.existing["q-1"] = ExistingQuestionMeta(
            id = "q-1",
            contentHash = "old-hash",
            active = false,
            reportedWrong = true,
        )

        val packJson = """
            {
              "schemaVersion": 1,
              "syllabus": "2026",
              "packId": "pack_mixed",
              "title": "Pack Campuran",
              "version": 2,
              "questions": [
                {
                  "id": "q-1",
                  "kind": "STATIC",
                  "category": "TWK",
                  "subCategory": "INTEGRITAS",
                  "difficulty": 2,
                  "stem": "Menolak suap adalah wujud integritas aparatur.",
                  "options": [
                    {"id": "a", "text": "Benar sekali", "score": 5},
                    {"id": "b", "text": "Salah satu", "score": 0},
                    {"id": "c", "text": "Salah dua", "score": 0},
                    {"id": "d", "text": "Salah tiga", "score": 0},
                    {"id": "e", "text": "Salah empat", "score": 0}
                  ],
                  "explanation": "Menolak suap menjaga kejujuran.",
                  "reviewed": true
                },
                { "id": "q-broken-schema", "category": "TWK" },
                {
                  "id": "q-invalid-sub",
                  "kind": "STATIC",
                  "category": "TIU",
                  "subCategory": "ANALOGI_KATA",
                  "difficulty": 1,
                  "stem": "Kisi lama",
                  "options": [
                    {"id": "a", "text": "A", "score": 5},
                    {"id": "b", "text": "B", "score": 0},
                    {"id": "c", "text": "C", "score": 0},
                    {"id": "d", "text": "D", "score": 0},
                    {"id": "e", "text": "E", "score": 0}
                  ],
                  "explanation": "Tidak valid"
                },
                {
                  "id": "q-2",
                  "kind": "STATIC",
                  "category": "TIU",
                  "subCategory": "BERHITUNG",
                  "difficulty": 1,
                  "stem": "Hasil 12 + 13 adalah...",
                  "options": [
                    {"id": "a", "text": "25", "score": 5},
                    {"id": "b", "text": "24", "score": 0},
                    {"id": "c", "text": "26", "score": 0},
                    {"id": "d", "text": "27", "score": 0},
                    {"id": "e", "text": "28", "score": 0}
                  ],
                  "explanation": "12 + 13 = 25.",
                  "reviewed": true
                }
              ]
            }
        """.trimIndent()

        val processor = PackImportProcessor(json = json, clock = fakeClock)
        val report = processor.importFromStream(
            inputStream = ByteArrayInputStream(packJson.toByteArray(StandardCharsets.UTF_8)),
            source = "TEST",
            isExternalImport = true,
            storage = storage,
        )

        assertEquals(4, report.totalRead)
        assertEquals(1, report.insertedCount) // q-2
        assertEquals(1, report.updatedCount) // q-1 changed hash
        assertEquals(2, report.skippedCount) // q-broken-schema & q-invalid-sub

        // Verify q-1 preserved reportedWrong = true and active = false
        val savedQ1 = storage.saved["q-1"]!!
        assertTrue(savedQ1.reportedWrong)
        assertEquals(false, savedQ1.active)

        // Re-import identical pack -> unchangedCount == 2, 0 writes
        val writeBatchesBefore = storage.batchSizes.size
        val secondReport = processor.importFromStream(
            inputStream = ByteArrayInputStream(packJson.toByteArray(StandardCharsets.UTF_8)),
            source = "TEST",
            isExternalImport = true,
            storage = storage,
        )
        assertEquals(0, secondReport.insertedCount)
        assertEquals(0, secondReport.updatedCount)
        assertEquals(2, secondReport.unchangedCount)
        assertEquals(writeBatchesBefore, storage.batchSizes.size)
    }

    @Test
    fun streamingImportsLargePackIn500QuestionTransactions() = runTest {
        val sb = StringBuilder(200_000)
        sb.append("""{"schemaVersion":1,"syllabus":"2026","packId":"big","title":"Big Pack","version":1,"questions":[""")
        val total = 1_120
        for (i in 0 until total) {
            if (i > 0) sb.append(',')
            sb.append(
                """{"id":"big-$i","kind":"STATIC","category":"TIU","subCategory":"BERHITUNG","difficulty":1,""" +
                    """"stem":"Hitung $i + 1 = ?","options":[""" +
                    """{"id":"a","text":"${i + 1}","score":5},""" +
                    """{"id":"b","text":"${i + 2}","score":0},""" +
                    """{"id":"c","text":"${i + 3}","score":0},""" +
                    """{"id":"d","text":"${i + 4}","score":0},""" +
                    """{"id":"e","text":"${i + 5}","score":0}],""" +
                    """"explanation":"Hasil penjumlahan $i + 1 adalah ${i + 1}.","reviewed":true}""",
            )
        }
        sb.append("]}")

        val storage = InMemoryPackStorage()
        val processor = PackImportProcessor(json = json, clock = fakeClock, batchSize = 500)
        val report = processor.importFromStream(
            inputStream = ByteArrayInputStream(sb.toString().toByteArray(StandardCharsets.UTF_8)),
            source = "TEST_BIG",
            isExternalImport = true,
            storage = storage,
        )

        assertEquals(total, report.insertedCount)
        assertEquals(0, report.skippedCount)
        assertEquals(listOf(500, 500, 120), storage.batchSizes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsStreamExceedingMaxBytesCap() = runTest {
        val oversized = " ".repeat(2048).toByteArray(StandardCharsets.UTF_8)
        val processor = PackImportProcessor(json = json, clock = fakeClock, maxBytes = 1024)
        processor.importFromStream(
            inputStream = ByteArrayInputStream(oversized),
            source = "HUGE",
            isExternalImport = true,
            storage = InMemoryPackStorage(),
        )
    }

    @Test
    fun blocksForeignPackIdOverwriteCrossPackDuplicateAndDeactivatesRemovedQuestions() = runTest {
        val storage = InMemoryPackStorage()
        storage.existing["shared-id"] = ExistingQuestionMeta(
            id = "shared-id",
            contentHash = "other-hash",
            active = true,
            reportedWrong = false,
            packId = "pack_other",
        )
        storage.existing["pack_a-old"] = ExistingQuestionMeta(
            id = "pack_a-old",
            contentHash = "old-a-hash",
            active = true,
            reportedWrong = true,
            packId = "pack_a",
        )
        val dupRaw = id.projectLatihan.skdmaster.domain.model.RawQuestionJson(
            id = "other-dup",
            kind = "STATIC",
            category = "TIU",
            subCategory = "BERHITUNG",
            stem = "Berapa hasil 25 x 4?",
            options = listOf(
                id.projectLatihan.skdmaster.domain.model.RawOptionJson("a", "100", 5),
                id.projectLatihan.skdmaster.domain.model.RawOptionJson("b", "90", 0),
                id.projectLatihan.skdmaster.domain.model.RawOptionJson("c", "110", 0),
                id.projectLatihan.skdmaster.domain.model.RawOptionJson("d", "120", 0),
                id.projectLatihan.skdmaster.domain.model.RawOptionJson("e", "80", 0),
            ),
            explanation = "25 x 4 = 100.",
        )
        storage.foreignFingerprints.add(PackImportProcessor.staticCanonicalFingerprint(dupRaw))

        val packJson = """
            {
              "schemaVersion": 1,
              "syllabus": "2026",
              "packId": "pack_a",
              "title": "Pack A v2",
              "version": 2,
              "questions": [
                {
                  "id": "shared-id",
                  "kind": "STATIC",
                  "category": "TIU",
                  "subCategory": "BERHITUNG",
                  "stem": "Berapa 10 + 10?",
                  "options": [
                    {"id":"a","text":"20","score":5},
                    {"id":"b","text":"19","score":0},
                    {"id":"c","text":"21","score":0},
                    {"id":"d","text":"22","score":0},
                    {"id":"e","text":"18","score":0}
                  ],
                  "explanation": "10 + 10 = 20."
                },
                {
                  "id": "dup-id",
                  "kind": "STATIC",
                  "category": "TIU",
                  "subCategory": "BERHITUNG",
                  "stem": "Berapa hasil 25 x 4?",
                  "options": [
                    {"id":"a","text":"100","score":5},
                    {"id":"b","text":"95","score":0},
                    {"id":"c","text":"105","score":0},
                    {"id":"d","text":"115","score":0},
                    {"id":"e","text":"85","score":0}
                  ],
                  "explanation": "25 x 4 = 100."
                },
                {
                  "id": "pack_a-keep",
                  "kind": "STATIC",
                  "category": "TIU",
                  "subCategory": "BERHITUNG",
                  "stem": "Berapa 30 + 15?",
                  "options": [
                    {"id":"a","text":"45","score":5},
                    {"id":"b","text":"40","score":0},
                    {"id":"c","text":"50","score":0},
                    {"id":"d","text":"55","score":0},
                    {"id":"e","text":"35","score":0}
                  ],
                  "explanation": "30 + 15 = 45."
                }
              ]
            }
        """.trimIndent()

        val processor = PackImportProcessor(json = json, clock = fakeClock)
        val report = processor.importFromStream(
            inputStream = ByteArrayInputStream(packJson.toByteArray(StandardCharsets.UTF_8)),
            source = "TEST_C10",
            isExternalImport = true,
            storage = storage,
        )

        assertEquals(1, report.insertedCount)
        assertEquals(2, report.skippedCount)
        assertTrue(report.issues.any { it.code == "ID_COLLISION_OTHER_PACK" })
        assertTrue(report.issues.any { it.code == "DUPLICATE_CROSS_PACK" })
        assertEquals("other-hash", storage.existing["shared-id"]?.contentHash)
        // Omitted old question deactivated while preserving reportedWrong!
        assertEquals(false, storage.existing["pack_a-old"]?.active)
        assertEquals(true, storage.existing["pack_a-old"]?.reportedWrong)
        assertEquals(true, storage.existing["pack_a-keep"]?.active)
    }
}

private class InMemoryPackStorage : PackStorageTarget {
    val existing = mutableMapOf<String, ExistingQuestionMeta>()
    val foreignFingerprints = mutableSetOf<String>()
    val saved = mutableMapOf<String, PreparedQuestionWrite>()
    val batchSizes = mutableListOf<Int>()
    val reports = mutableListOf<ImportReportSummary>()

    override suspend fun getExistingMeta(ids: List<String>): Map<String, ExistingQuestionMeta> =
        ids.mapNotNull { id -> existing[id]?.let { id to it } }.toMap()

    override suspend fun getOtherPackStaticFingerprints(excludePackId: String): Set<String> =
        foreignFingerprints.toSet()

    override suspend fun deactivateMissingPackQuestions(packId: String, retainedIds: Set<String>) {
        for ((id, meta) in existing.toMap()) {
            if (meta.packId == packId && id !in retainedIds) {
                existing[id] = meta.copy(active = false)
            }
        }
    }

    override suspend fun upsertQuestionBatch(batch: List<PreparedQuestionWrite>) {
        batchSizes.add(batch.size)
        for (item in batch) {
            saved[item.id] = item
            existing[item.id] = ExistingQuestionMeta(
                id = item.id,
                contentHash = item.contentHash,
                active = item.active,
                reportedWrong = item.reportedWrong,
                packId = item.packId,
            )
        }
    }

    override suspend fun upsertPackMeta(
        packId: String,
        title: String,
        version: Int,
        source: String,
        questionCount: Int,
        importedAt: Long,
    ) = Unit

    override suspend fun saveImportReport(report: ImportReportSummary) {
        reports.add(report)
    }
}
