package id.projectLatihan.skdmaster.bank

import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.model.SubCategory
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/**
 * TUGAS V4 Section 10 uniqueness proof:
 * For all 10 TIU subCategories, fuzz generator entries and count distinct canonical fingerprints
 * (stem + figurePromptJson + sorted winning option text), proving:
 * - each TIU subCategory >= 1,000 unique variations
 * - total unique variations across TIU >= 30,000
 */
class TiuUniquenessAuditTest {

    @Test
    fun tiuGeneratorsProduceAtLeast1000PerSubCategoryAnd30000Total() {
        val service = TestAssetSupport.buildResolutionService()
        val tiuSubs = setOf(
            SubCategory.SILOGISME.name,
            SubCategory.INDUKTIF.name,
            SubCategory.ANALITIS.name,
            SubCategory.BERHITUNG.name,
            SubCategory.DERET_ANGKA.name,
            SubCategory.PERBANDINGAN_KUANTITATIF.name,
            SubCategory.SOAL_CERITA.name,
            SubCategory.FIGURAL_SERIAL.name,
            SubCategory.FIGURAL_ANALOGI.name,
            SubCategory.FIGURAL_MATRIKS.name,
        )
        val tiuDynamic = TestAssetSupport.loadAllPackQuestions()
            .filter { (_, raw) ->
                !raw.kind.equals("STATIC", ignoreCase = true) && raw.subCategory in tiuSubs
            }
            .groupBy { (_, raw) -> raw.subCategory }
            .toSortedMap()

        val md = MessageDigest.getInstance("SHA-256")
        val allGlobalFingerprints = hashSetOf<String>()
        val perSubCounts = linkedMapOf<String, Int>()
        val failures = mutableListOf<String>()

        println("=== TIU UNIQUENESS AUDIT (Section 10) ===")
        for (sub in tiuSubs.sorted()) {
            val entries = tiuDynamic[sub].orEmpty()
            if (entries.isEmpty()) {
                failures += "$sub has no dynamic entries"
                continue
            }
            val subFingerprints = hashSetOf<String>()
            // Target ~3,400 attempts per subCategory (so total >= 34,000 attempts -> >= 30,000 unique)
            val perEntry = ((4500 / entries.size) + 1).coerceAtLeast(1000)
            for ((packId, raw) in entries) {
                val stored = TestAssetSupport.toStoredQuestion(packId, raw)
                for (i in 0 until perEntry) {
                    val seed = StableSeed.questionSeed(raw.id, "uniq-v4", i)
                    val res = service.resolve(stored, seed, ResolveContext(isLiveTest = false)) ?: continue
                    val winning = res.options
                        .filter { it.score == 5 }
                        .map { "${id.projectLatihan.skdmaster.domain.model.ResolvedQuestion.normalizeForFingerprint(it.text)}:${it.figureJson.orEmpty()}" }
                        .sorted()
                        .joinToString("|")
                    val stemNorm = id.projectLatihan.skdmaster.domain.model.ResolvedQuestion.normalizeForFingerprint(res.stem)
                    val key = "${res.subCategory.name}\n$stemNorm\n${res.figurePromptJson.orEmpty()}\n$winning"
                    val digest = md.digest(key.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
                    subFingerprints.add(digest)
                    allGlobalFingerprints.add(digest)
                }
            }
            perSubCounts[sub] = subFingerprints.size
            println("  $sub: unique=${subFingerprints.size} (entries=${entries.size}, perEntry=$perEntry)")
            if (subFingerprints.size < 1000) {
                failures += "$sub unique=${subFingerprints.size} < 1000"
            }
        }
        println("  TOTAL UNIQUE TIU VARIATIONS: ${allGlobalFingerprints.size}")
        if (allGlobalFingerprints.size < 30_000) {
            failures += "TOTAL unique=${allGlobalFingerprints.size} < 30000"
        }

        assertTrue(
            "TIU uniqueness failures:\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }
}
