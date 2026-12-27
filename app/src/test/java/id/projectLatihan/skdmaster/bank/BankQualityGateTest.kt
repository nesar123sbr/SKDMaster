package id.projectLatihan.skdmaster.bank

import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.quality.GuessabilityAuditor
import id.projectLatihan.skdmaster.domain.quality.OptionTextClassifier
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Full SKD Master V4 quality gate executed by `./gradlew checkBank`:
 * - Static bank: every subCategory checked by all Tebak Curang heuristics + Naive Bayes options-only classifier.
 * - Dynamic generators & templates: >= 2,000 seeds per generator/template entry.
 */
class BankQualityGateTest {

    @Test
    fun auditGuessabilityStaticAndGenerators() {
        val service = TestAssetSupport.buildResolutionService()
        val all = TestAssetSupport.loadAllPackQuestions()
        val failures = mutableListOf<String>()

        println("=== STATIC BANK GUESSABILITY AUDIT ===")
        val staticBySub = all
            .filter { it.second.kind.equals("STATIC", ignoreCase = true) }
            .groupBy { it.second.subCategory }
            .toSortedMap()

        for ((sub, items) in staticBySub) {
            val resolved = items.mapIndexedNotNull { idx, (packId, raw) ->
                val stored = TestAssetSupport.toStoredQuestion(packId, raw)
                service.resolve(stored, StableSeed.questionSeed(raw.id, "audit", idx), ResolveContext(isLiveTest = false))
            }
            val report = GuessabilityAuditor.evaluate("STATIC:$sub", resolved)
            val clf = OptionTextClassifier.evaluateCrossValidated("STATIC:$sub", resolved, folds = 5)
            val bad = report.failures.joinToString("; ") {
                "${it.kind.name}=${"%.3f".format(it.accuracyOrAvgScore)}(lim=${"%.2f".format(it.threshold)}) ${it.detail}"
            }
            println(
                "  STATIC:$sub (n=${resolved.size}) clf=${"%.3f".format(clf.accuracyOrAvgScore)} " +
                    if (report.allPassed && clf.passed) "PASS" else "FAIL [$bad] clfPass=${clf.passed}",
            )
            if (!report.allPassed) failures += "STATIC:$sub -> $bad"
            if (!clf.passed) failures += "STATIC:$sub -> CLASSIFIER=${"%.3f".format(clf.accuracyOrAvgScore)} > ${clf.threshold}"
        }

        println("\n=== GENERATOR & TEMPLATE GUESSABILITY AUDIT (2,000 seeds per entry) ===")
        val dynamic = all.filter { !it.second.kind.equals("STATIC", ignoreCase = true) }
        val byGenKey = dynamic.groupBy { (_, raw) ->
            if (raw.kind.equals("GENERATOR", ignoreCase = true)) {
                "GEN:${raw.generator}:${raw.subCategory}:d${raw.difficulty}"
            } else {
                "TPL:${raw.id}"
            }
        }.toSortedMap()

        for ((key, items) in byGenKey) {
            val samples = mutableListOf<ResolvedQuestion>()
            val perItem = (2000 / items.size).coerceAtLeast(1)
            for ((packId, raw) in items) {
                val stored = TestAssetSupport.toStoredQuestion(packId, raw)
                val targetTries = if (items.size == 1) 2000 else perItem
                for (i in 0 until targetTries) {
                    val seed = StableSeed.questionSeed(raw.id, "gate-v4", i)
                    val res = service.resolve(stored, seed, ResolveContext(isLiveTest = false))
                    if (res != null) samples += res
                }
            }
            if (samples.isEmpty()) {
                failures += "$key -> 0 resolved samples!"
                continue
            }
            val report = GuessabilityAuditor.evaluate(key, samples)
            val bad = report.failures.joinToString("; ") {
                "${it.kind.name}=${"%.3f".format(it.accuracyOrAvgScore)}(lim=${"%.2f".format(it.threshold)}) ${it.detail}"
            }
            println(
                "  $key (n=${samples.size}) " +
                    if (report.allPassed) "PASS" else "FAIL [$bad]",
            )
            if (!report.allPassed) failures += "$key -> $bad"
        }

        // Also check negative constant display bug C12!
        println("\n=== CHECK C12 ALGEBRAIC DISPLAY BUG '+ -' ===")
        val plusMinusHits = mutableListOf<String>()
        for ((packId, raw) in dynamic.filter { it.second.subCategory == "PERBANDINGAN_KUANTITATIF" }) {
            val stored = TestAssetSupport.toStoredQuestion(packId, raw)
            for (i in 0 until 500) {
                val res = service.resolve(stored, StableSeed.questionSeed(raw.id, "c12", i)) ?: continue
                if (res.stem.contains("+ -") || res.explanation.contains("+ -") || res.explanation.contains("+ (-")) {
                    plusMinusHits += "${raw.id}@$i: ${res.stem}"
                    break
                }
            }
        }
        println("  C12 '+ -' hits: ${plusMinusHits.size} ${plusMinusHits.take(3)}")
        if (plusMinusHits.isNotEmpty()) failures += "C12 '+ -' found: ${plusMinusHits.first()}"

        assertTrue(
            "Quality gate failures (${failures.size}):\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }
}
