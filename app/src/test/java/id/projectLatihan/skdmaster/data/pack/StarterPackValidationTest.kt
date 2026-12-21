package id.projectLatihan.skdmaster.data.pack

import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.QuestionValidator
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StarterPackValidationTest {

    private val json = Json { ignoreUnknownKeys = false }
    private val placeholderRegex = Regex("""\{([a-zA-Z0-9_]+)\}""")
    private val optionLetterRegex = Regex("""\b(opsi|pilihan|jawaban)\s+[A-E]\b""", RegexOption.IGNORE_CASE)

    private fun packFiles(): List<File> {
        val dirs = listOf(
            File("src/main/assets/packs"),
            File("app/src/main/assets/packs"),
        )
        val dir = dirs.firstOrNull { it.exists() && it.isDirectory }
            ?: error("assets/packs folder not found")
        return dir.listFiles { f -> f.extension == "json" }?.sortedBy { it.name }.orEmpty()
    }

    @Test
    fun allAssetPacksAreValidAndCoverAllNonFiguralSubCategories() {
        val files = packFiles()
        assertTrue("Expected at least 1 asset pack", files.isNotEmpty())

        val seenIds = mutableSetOf<String>()
        val subCounts = mutableMapOf<SubCategory, Int>()
        var longestBestCount = 0
        var totalStatic = 0

        for (file in files) {
            val pack = json.decodeFromString(PackFileJson.serializer(), file.readText())
            assertEquals("2026", pack.syllabus)
            for (q in pack.questions) {
                val valErrors = QuestionValidator.validate(q, seenIds, isExternalImport = false)
                assertTrue(
                    "Validation errors on ${q.id}: ${valErrors.joinToString { "${it.code}:${it.message}" }}",
                    valErrors.isEmpty(),
                )
                seenIds.add(q.id)
                val cat = TestCategory.valueOf(q.category)
                val sub = SubCategory.fromCodeOrNull(q.subCategory)
                assertNotNull("Unknown subCategory ${q.subCategory} on ${q.id}", sub)
                assertEquals("Category mismatch on ${q.id}", cat, sub!!.category)
                if (q.kind != "GENERATOR") {
                    assertTrue("Missing explanation on ${q.id}", q.explanation.isNotBlank())
                    assertFalse(
                        "Explanation mentions option letter on ${q.id}: ${q.explanation}",
                        optionLetterRegex.containsMatchIn(q.explanation),
                    )
                }

                subCounts[sub] = (subCounts[sub] ?: 0) + 1

                if (q.kind == "STATIC") {
                    totalStatic++
                    val validSize = q.options.size == 5 ||
                        (sub == SubCategory.PERBANDINGAN_KUANTITATIF && q.options.size == 4)
                    assertTrue("Invalid option count on ${q.id}", validSize)

                    val texts = q.options.map { it.text.trim() }
                    assertEquals("Duplicate option text on ${q.id}", texts.size, texts.toSet().size)

                    if (cat == TestCategory.TKP) {
                        assertEquals(listOf(1, 2, 3, 4, 5), q.options.map { it.score }.sorted())
                    } else {
                        assertEquals("Exactly one 5-point option on ${q.id}", 1, q.options.count { it.score == 5 })
                        assertEquals(
                            "Remaining options must be 0 on ${q.id}",
                            q.options.size - 1,
                            q.options.count { it.score == 0 },
                        )
                    }

                    // Placeholders check
                    val allText = listOfNotNull(q.stem, q.passage, q.explanation) + q.options.map { it.text }
                    for (txt in allText) {
                        for (m in placeholderRegex.findAll(txt)) {
                            val key = m.groupValues[1]
                            assertTrue(
                                "Missing slot '$key' on ${q.id}",
                                q.slots.containsKey(key) && q.slots[key]!!.isNotEmpty(),
                            )
                        }
                    }

                    val bestOpt = q.options.maxBy { it.score }
                    val maxLen = q.options.maxOf { it.text.length }
                    if (bestOpt.text.length == maxLen && q.options.count { it.text.length == maxLen } == 1) {
                        longestBestCount++
                    }
                }
            }
        }

        val nonFiguralSubs = SubCategory.entries.filter { !it.isFigural }
        for (sub in nonFiguralSubs) {
            val count = subCounts[sub] ?: 0
            assertTrue("Expected at least 3 questions for ${sub.name}, found $count", count >= 3)
        }

        val longestBestRatio = longestBestCount.toDouble() / totalStatic.coerceAtLeast(1)
        assertTrue(
            "Best option is strictly longest too often (${(longestBestRatio * 100).toInt()}% > 40%)",
            longestBestRatio <= 0.40,
        )
    }
}
