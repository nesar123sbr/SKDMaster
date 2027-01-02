package id.projectLatihan.skdmaster.bank

import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.quality.GuessabilityAuditor
import id.projectLatihan.skdmaster.domain.quality.OptionTextClassifier
import id.projectLatihan.skdmaster.domain.selector.LiveTestComposer
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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
            val rawReport = GuessabilityAuditor.evaluate("STATIC:$sub", resolved)
            // For shuffled static items, evaluate LETTER_POSITION over 50 shuffles per item so we detect
            // real shuffler bias rather than random single-draw coin-flip noise on small n=3..24 banks.
            val allShuffled = items.all { it.second.shuffleOptions }
            val shuffledSamples = if (allShuffled && items.isNotEmpty()) {
                items.flatMapIndexed { idx, (packId, raw) ->
                    val stored = TestAssetSupport.toStoredQuestion(packId, raw)
                    (0 until 50).mapNotNull { s ->
                        service.resolve(stored, StableSeed.questionSeed(raw.id, "lp-$s", idx), ResolveContext(isLiveTest = false))
                    }
                }
            } else {
                emptyList()
            }
            val lpOverride = if (shuffledSamples.isNotEmpty()) {
                GuessabilityAuditor.evaluate("STATIC:$sub:LP", shuffledSamples).scores
                    .firstOrNull { it.kind == id.projectLatihan.skdmaster.domain.quality.GuesserKind.LETTER_POSITION }
            } else {
                null
            }
            val finalScores = rawReport.scores.map { sc ->
                if (sc.kind == id.projectLatihan.skdmaster.domain.quality.GuesserKind.LETTER_POSITION && lpOverride != null) lpOverride else sc
            }
            val finalFailures = finalScores.filter { !it.passed }
            val clf = OptionTextClassifier.evaluateCrossValidated("STATIC:$sub", resolved, folds = 5)
            val bad = finalFailures.joinToString("; ") {
                "${it.kind.name}=${"%.3f".format(it.accuracyOrAvgScore)}(lim=${"%.2f".format(it.threshold)}) ${it.detail}"
            }
            println(
                "  STATIC:$sub (n=${resolved.size}) clf=${"%.3f".format(clf.accuracyOrAvgScore)} " +
                    if (finalFailures.isEmpty() && clf.passed) "PASS" else "FAIL [$bad] clfPass=${clf.passed}",
            )
            if (finalFailures.isNotEmpty()) failures += "STATIC:$sub -> $bad"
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

        // Cross-pack trigram duplicate check on ALL static questions (Section 7: >=0.85 or 0.70..0.85 require shared familyId)
        println("\n=== CHECK CROSS-PACK TRIGRAM DUPLICATES (ALL STATIC) ===")
        val staticList = all.filter { it.second.kind.equals("STATIC", ignoreCase = true) }
        val triCache = staticList.map { (packId, raw) ->
            val norm = ResolvedQuestion.normalizeForFingerprint("${raw.passage.orEmpty()} ${raw.stem.orEmpty()}")
            val tris = if (norm.length < 3) emptySet() else (0..norm.length - 3).mapTo(hashSetOf()) { norm.substring(it, it + 3) }
            Triple(packId, raw, tris)
        }
        var dupHits = 0
        for (i in triCache.indices) {
            val (pA, rA, tA) = triCache[i]
            if (tA.isEmpty()) continue
            for (j in i + 1 until triCache.size) {
                val (pB, rB, tB) = triCache[j]
                if (tB.isEmpty()) continue
                var inter = 0
                for (x in tA) if (x in tB) inter++
                val union = tA.size + tB.size - inter
                val jac = if (union == 0) 0.0 else inter.toDouble() / union.toDouble()
                if (jac >= 0.70) {
                    val sameFamily = rA.familyId.isNotBlank() && rA.familyId == rB.familyId
                    if (!sameFamily) {
                        dupHits++
                        failures += "TRIGRAM_DUP(${"%.3f".format(jac)}): $pA:${rA.id} <-> $pB:${rB.id} tanpa familyId sama"
                    }
                }
            }
        }
        println("  Cross-pack trigram >=0.70 without shared familyId: $dupHits")

        // Verify source quotes in bundled asset files via verify_source_quotes.py
        println("\n=== CHECK SOURCE QUOTES IN ASSETS ===")
        val quoteScript = listOf(java.io.File("scripts/verify_source_quotes.py"), java.io.File("../scripts/verify_source_quotes.py"))
            .firstOrNull { it.isFile }
        val sourcesDir = listOf(java.io.File("content/sources"), java.io.File("../content/sources"))
            .firstOrNull { it.isDirectory }
        val assetsDir = listOf(java.io.File("app/src/main/assets"), java.io.File("src/main/assets"))
            .firstOrNull { it.isDirectory }
        if (quoteScript != null && sourcesDir != null && assetsDir != null) {
            val (qCode, qOut) = runPython(quoteScript.absolutePath, "--sources-dir", sourcesDir.absolutePath, assetsDir.absolutePath)
            println("  verify_source_quotes exit=$qCode: ${qOut.trim()}")
            if (qCode != 0) failures += "SOURCE_QUOTES_FAILED: ${qOut.trim()}"
        }

        // Also run options-only Naive Bayes classifier on text-based generators without train/test leakage (Section 8)
        println("\n=== OPTIONS-ONLY CLASSIFIER ON TEXT GENERATORS ===")
        run {
            val syllEntries = dynamic.filter { it.second.generator == "logic.syllogism" }
            val seenFp = hashSetOf<String>()
            val uniqueSamples = mutableListOf<ResolvedQuestion>()
            for ((packId, raw) in syllEntries) {
                val stored = TestAssetSupport.toStoredQuestion(packId, raw)
                for (i in 0 until 120) {
                    val res = service.resolve(stored, StableSeed.questionSeed(raw.id, "clf-syl", i), ResolveContext(isLiveTest = false)) ?: continue
                    if (seenFp.add(res.variationFingerprint())) uniqueSamples += res
                    if (uniqueSamples.size >= 160) break
                }
                if (uniqueSamples.size >= 160) break
            }
            if (uniqueSamples.size >= 20) {
                val clf = OptionTextClassifier.evaluateCrossValidated("GEN:logic.syllogism", uniqueSamples, folds = 5)
                println("  GEN:logic.syllogism (unique=${uniqueSamples.size}) clf=${"%.3f".format(clf.accuracyOrAvgScore)}(lim=${clf.threshold}) ${if (clf.passed) "PASS" else "FAIL"}")
                if (!clf.passed) failures += "GEN:logic.syllogism -> CLASSIFIER=${"%.3f".format(clf.accuracyOrAvgScore)} > ${clf.threshold}"
            }
        }
        run {
            val factEntries = dynamic.filter { it.second.generator == "twk.fact_table" }
            val seenFam = hashSetOf<String>()
            val uniqueSamples = mutableListOf<ResolvedQuestion>()
            for ((packId, raw) in factEntries) {
                val stored = TestAssetSupport.toStoredQuestion(packId, raw)
                for (i in 0 until 80) {
                    val res = service.resolve(stored, StableSeed.questionSeed(raw.id, "clf-fact", i), ResolveContext(isLiveTest = false)) ?: continue
                    val famKey = res.familyId.ifBlank { res.variationFingerprint() }
                    if (seenFam.add(famKey)) uniqueSamples += res
                }
            }
            if (uniqueSamples.size >= 20) {
                val clf = OptionTextClassifier.evaluateCrossValidated("GEN:twk.fact_table", uniqueSamples, folds = 5)
                println("  GEN:twk.fact_table (uniqueFacts=${uniqueSamples.size}) clf=${"%.3f".format(clf.accuracyOrAvgScore)}(lim=${clf.threshold}) ${if (clf.passed) "PASS" else "FAIL"}")
                if (!clf.passed) failures += "GEN:twk.fact_table -> CLASSIFIER=${"%.3f".format(clf.accuracyOrAvgScore)} > ${clf.threshold}"
            }
        }
        run {
            // Audit unique effective sentences (single-word KBBI spelling inherently identifies valid spelling from option text alone)
            val biEntries = dynamic.filter { it.second.generator == "twk.bahasa_indonesia" }
            val seenStemOpt = hashSetOf<String>()
            val uniqueSamples = mutableListOf<ResolvedQuestion>()
            for ((packId, raw) in biEntries) {
                val stored = TestAssetSupport.toStoredQuestion(packId, raw)
                for (i in 0 until 200) {
                    val res = service.resolve(stored, StableSeed.questionSeed(raw.id, "clf-bi", i), ResolveContext(isLiveTest = false)) ?: continue
                    if (!res.stem.contains("efektif", ignoreCase = true)) continue
                    val key = res.options.map { it.text }.sorted().joinToString("|")
                    if (seenStemOpt.add(key)) uniqueSamples += res
                }
            }
            if (uniqueSamples.size >= 20) {
                val clf = OptionTextClassifier.evaluateCrossValidated("GEN:twk.bahasa_indonesia(efektif)", uniqueSamples, folds = 5)
                println("  GEN:twk.bahasa_indonesia(efektif) (unique=${uniqueSamples.size}) clf=${"%.3f".format(clf.accuracyOrAvgScore)}(lim=${clf.threshold}) ${if (clf.passed) "PASS" else "FAIL"}")
                if (!clf.passed) failures += "GEN:twk.bahasa_indonesia(efektif) -> CLASSIFIER=${"%.3f".format(clf.accuracyOrAvgScore)} > ${clf.threshold}"
            }
        }

        assertTrue(
            "Quality gate failures (${failures.size}):\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }

    @Test
    fun sealedTryOutPoolIsVerifiedAndSupportsThreeFreshTryOuts() {
        val all = TestAssetSupport.loadAllPackQuestions()
        val allStored = all.map { (packId, raw) -> TestAssetSupport.toStoredQuestion(packId, raw) }
        val config = TestAssetSupport.json.decodeFromString(
            SkdConfig.serializer(),
            File(TestAssetSupport.assetsDir(), "config/skd_config.json").readText(),
        )

        val reviewedItems = all.filter { it.second.reviewed }.map { it.second.id }
        assertTrue("Seluruh soal di aset wajib reviewed=false, ditemukan: $reviewedItems", reviewedItems.isEmpty())

        val allowedVerification = setOf("AI_DUAL_CHECKED", "OFFICIAL_SOURCE")
        val sealedStatic = allStored.filter { it.kind == QuestionKind.STATIC && it.sealedForTryOut }
        val unverifiedSealed = sealedStatic.filter { it.verificationLevel !in allowedVerification }
        assertTrue(
            "Soal Try Out bersegel wajib terverifikasi (AI_DUAL_CHECKED/OFFICIAL_SOURCE), gagal: " +
                unverifiedSealed.map { "${it.id}:${it.verificationLevel}" },
            unverifiedSealed.isEmpty(),
        )

        val bySub = sealedStatic.groupBy { it.subCategory }
        for ((sub, items) in bySub) {
            val blankFam = items.filter { it.familyId.isBlank() }.map { it.id }
            assertTrue("Soal bersegel $sub wajib punya familyId: $blankFam", blankFam.isEmpty())
            val dupFam = items.groupingBy { it.familyId }.eachCount().filter { it.value > 1 }
            assertTrue("familyId soal bersegel $sub harus unik: $dupFam", dupFam.isEmpty())
        }

        val freshRuns = LiveTestComposer.computeFreshTryOutsRemaining(config, allStored, emptySet(), emptySet())
        assertTrue("Try Out segar bersegel harus >= 4, aktual=$freshRuns", freshRuns >= 4)
    }

    private fun runPython(vararg args: String): Pair<Int, String> {
        val candidates = listOf("py", "python3", "python")
        var lastError: String? = null
        for (bin in candidates) {
            try {
                val probe = ProcessBuilder(listOf(bin, "--version")).redirectErrorStream(true).start()
                val probeOut = probe.inputStream.bufferedReader(Charsets.UTF_8).readText()
                val probeCode = probe.waitFor()
                if (probeCode != 0 || probeOut.contains("Microsoft Store", ignoreCase = true) ||
                    probeOut.contains("was not found", ignoreCase = true)
                ) {
                    lastError = "$bin exit=$probeCode"
                    continue
                }
                val proc = ProcessBuilder(listOf(bin) + args.toList()).redirectErrorStream(true).start()
                val output = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                return proc.waitFor() to output
            } catch (e: Exception) {
                lastError = "${e.javaClass.simpleName}: ${e.message}"
            }
        }
        error("Python interpreter tidak tersedia: $lastError")
    }
}
