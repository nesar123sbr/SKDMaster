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
}

private class InMemoryPackStorage : PackStorageTarget {
    val existing = mutableMapOf<String, ExistingQuestionMeta>()
    val saved = mutableMapOf<String, PreparedQuestionWrite>()
    val batchSizes = mutableListOf<Int>()
    val reports = mutableListOf<ImportReportSummary>()

    override suspend fun getExistingMeta(ids: List<String>): Map<String, ExistingQuestionMeta> =
        ids.mapNotNull { id -> existing[id]?.let { id to it } }.toMap()

    override suspend fun upsertQuestionBatch(batch: List<PreparedQuestionWrite>) {
        batchSizes.add(batch.size)
        for (item in batch) {
            saved[item.id] = item
            existing[item.id] = ExistingQuestionMeta(
                id = item.id,
                contentHash = item.contentHash,
                active = item.active,
                reportedWrong = item.reportedWrong,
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
