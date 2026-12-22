package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.selector.LiveTestComposer
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AiQuestionProcessorTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun assetFile(rel: String): File {
        val candidates = listOf(File("src/main/assets/$rel"), File("app/src/main/assets/$rel"))
        return candidates.first { it.exists() }
    }

    @Test
    fun stripsMarkdownCodeFencesAndSurroundingChatter() {
        val raw = """
            Berikut hasil JSON sesuai permintaan Anda:
            ```json
            {"schemaVersion":1,"syllabus":"2026","packId":"should-ignore","title":"Tes","questions":[]}
            ```
            Semoga bermanfaat!
        """.trimIndent()
        val cleaned = AiQuestionProcessor.stripMarkdownCodeFences(raw)
        assertTrue(cleaned.startsWith("{"))
        assertTrue(cleaned.endsWith("}"))
        assertFalse(cleaned.contains("```"))
        assertFalse(cleaned.contains("Semoga"))
    }

    @Test
    fun forcesAiPrefixIdsAndUnreviewedAndRejectsNonStaticOrFigural() {
        val pasted = """
            ```json
            {
              "schemaVersion": 1,
              "syllabus": "2026",
              "packId": "hacker-custom-pack",
              "title": "Latihan Pelayanan AI",
              "questions": [
                {
                  "id": "ai-provided-id-999",
                  "kind": "STATIC",
                  "category": "TKP",
                  "subCategory": "PELAYANAN_PUBLIK",
                  "difficulty": 2,
                  "stem": "Seorang warga kebingungan membaca alur pendaftaran di papan lobi kantor. Sikap Anda...",
                  "options": [
                    {"id": "a", "text": "Menghampiri dengan ramah lalu memandu langkah pengisian secara jelas.", "score": 5},
                    {"id": "b", "text": "Menjelaskan ringkas dari meja loket lalu menunjuk petunjuk antrean.", "score": 4},
                    {"id": "c", "text": "Meminta petugas keamanan mengarahkan pemohon menuju meja informasi.", "score": 3},
                    {"id": "d", "text": "Meminta pemohon membaca lebih teliti papan petunjuk yang sudah dipasang.", "score": 2},
                    {"id": "e", "text": "Menunggu sampai pemohon bertanya sendiri ke meja pelayanan Anda.", "score": 1}
                  ],
                  "explanation": "Layanan proaktif dan ramah membantu warga memahami alur tanpa kebingungan.",
                  "reviewed": true
                },
                {
                  "id": "gen-sneaky",
                  "kind": "GENERATOR",
                  "category": "TIU",
                  "subCategory": "BERHITUNG",
                  "generator": "numeric.arithmetic"
                },
                {
                  "id": "fig-sneaky",
                  "kind": "STATIC",
                  "category": "TIU",
                  "subCategory": "FIGURAL_SERIAL",
                  "stem": "Soal figural",
                  "options": [
                    {"id":"a","text":"1","score":5},{"id":"b","text":"2","score":0},{"id":"c","text":"3","score":0},{"id":"d","text":"4","score":0},{"id":"e","text":"5","score":0}
                  ],
                  "explanation": "Pembahasan"
                }
              ]
            }
            ```
        """.trimIndent()

        val result = AiQuestionProcessor.parseAndSanitize(
            rawPastedText = pasted,
            selectedSubCategory = SubCategory.PELAYANAN_PUBLIK,
            nowEpochMs = 123456789L,
            json = json,
        )

        assertTrue("packId must start with ai-", result.packId.startsWith("ai-"))
        assertFalse(result.packId.contains("hacker-custom-pack"))
        assertEquals(3, result.totalRead)
        assertEquals(1, result.validQuestions.size)
        assertEquals(2, result.skippedCount)

        val validQ = result.validQuestions.first()
        assertTrue("Question ID must be generated with ai- prefix", validQ.id.startsWith("ai-"))
        assertFalse("AI-provided ID must be ignored", validQ.id == "ai-provided-id-999")
        assertFalse("reviewed MUST be forced false even when AI sets true", validQ.reviewed)
        assertTrue(result.issues.any { it.code == "AI_ONLY_STATIC" })
        assertTrue(result.issues.any { it.code == "AI_NON_FIGURAL_ONLY" })
    }

    @Test
    fun buildsPromptFromBundledTemplateIncludingExistingStems() {
        val template = assetFile("prompts/ai_question_prompt_template.txt").readText()
        val prompt = AiQuestionProcessor.buildPrompt(
            template = template,
            subCategory = SubCategory.NASIONALISME,
            count = 10,
            existingStemSnippets = listOf("Makna utama ikrar Sumpah Pemuda", "Sikap ASN sebagai perekat bangsa"),
        )
        assertTrue(prompt.contains("10 soal"))
        assertTrue(prompt.contains("NASIONALISME"))
        assertTrue(prompt.contains("Makna utama ikrar Sumpah Pemuda"))
        assertFalse(prompt.contains("{SUBCATEGORY_CODE}"))
        assertFalse(prompt.contains("{EXISTING_SUMMARY}"))
    }

    @Test
    fun unreviewedAiQuestionsAreExcludedFromLiveTestUntilMarkedReviewed() {
        val config = json.decodeFromString(SkdConfig.serializer(), assetFile("config/skd_config.json").readText())
        val unreviewedAi = StoredQuestion(
            id = "ai-nas-1",
            packId = "ai-nasionalisme-1000",
            kind = QuestionKind.STATIC,
            category = TestCategory.TWK,
            subCategory = SubCategory.NASIONALISME,
            tags = emptyList(),
            difficulty = 2,
            payloadJson = json.encodeToString(
                RawQuestionJson.serializer(),
                RawQuestionJson(
                    id = "ai-nas-1",
                    kind = "STATIC",
                    category = "TWK",
                    subCategory = "NASIONALISME",
                    stem = "Soal AI belum dicek",
                    explanation = "E",
                    reviewed = false,
                ),
            ),
            contentHash = "h",
            reviewed = false,
            active = true,
            reportedWrong = false,
        )

        // Before "Sudah kucek": excluded from Live Test availability!
        val before = LiveTestComposer.inspectAvailability(
            config = config,
            scope = LiveTestScope.TWK_ONLY,
            eligibleQuestions = listOf(unreviewedAi),
            useVisualImpairmentDuration = false,
        )
        assertEquals(0, before.availableByCategory[TestCategory.TWK])

        // After user taps "Sudah kucek" (reviewed = true): included in Live Test availability!
        val after = LiveTestComposer.inspectAvailability(
            config = config,
            scope = LiveTestScope.TWK_ONLY,
            eligibleQuestions = listOf(unreviewedAi.copy(reviewed = true)),
            useVisualImpairmentDuration = false,
        )
        assertEquals(1, after.availableByCategory[TestCategory.TWK])
    }
}
