package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * TUGAS V4 Section 7 proof:
 * - 50 practice sessions + 10 full Try Outs consecutively produce ZERO repeated questions/variations
 *   (or honest exhaustion when pool runs out).
 * - Randomized action stress test (simulated date shift, backup restore snapshot, pack toggle, practice/try-out mix)
 *   never exposes the same key twice.
 * - Sealed Try Out questions never appear in Practice!
 */
class AntiRepeatStressTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val rngProvider = SeededRandomProvider()

    private fun loadConfig(): SkdConfig {
        val f = listOf(File("src/main/assets/config/skd_config.json"), File("app/src/main/assets/config/skd_config.json"))
            .first { it.exists() }
        return json.decodeFromString(SkdConfig.serializer(), f.readText())
    }

    private fun buildSyntheticBank(): List<StoredQuestion> {
        val out = mutableListOf<StoredQuestion>()
        for (sub in SubCategory.entries) {
            // 100 practice statics + 100 sealed Try Out statics per subCategory (supports 10+ full Try Outs & 50 practices!)
            val isDynamicSub = sub.category == TestCategory.TIU
            if (isDynamicSub) {
                out.add(
                    StoredQuestion(
                        id = "dyn-${sub.name}",
                        packId = "p-dyn",
                        kind = QuestionKind.GENERATOR,
                        category = sub.category,
                        subCategory = sub,
                        tags = emptyList(),
                        difficulty = 2,
                        payloadJson = "{}",
                        contentHash = "h",
                        reviewed = true,
                        active = true,
                        reportedWrong = false,
                        sealedForTryOut = false,
                    ),
                )
            } else {
                repeat(120) { i ->
                    out.add(
                        StoredQuestion(
                            id = "prac-${sub.name}-$i",
                            packId = "p-prac",
                            kind = QuestionKind.STATIC,
                            category = sub.category,
                            subCategory = sub,
                            tags = emptyList(),
                            difficulty = (i % 3) + 1,
                            payloadJson = "{}",
                            contentHash = "hp-$i",
                            reviewed = true,
                            active = true,
                            reportedWrong = false,
                            sealedForTryOut = false,
                        ),
                    )
                }
                repeat(90) { i ->
                    out.add(
                        StoredQuestion(
                            id = "seal-${sub.name}-$i",
                            packId = "p-seal",
                            kind = QuestionKind.STATIC,
                            category = sub.category,
                            subCategory = sub,
                            tags = emptyList(),
                            difficulty = (i % 3) + 1,
                            payloadJson = "{}",
                            contentHash = "hs-$i",
                            reviewed = true,
                            active = true,
                            reportedWrong = false,
                            sealedForTryOut = true,
                        ),
                    )
                }
            }
        }
        return out
    }

    private fun fakeResolve(q: StoredQuestion, seed: Long): ResolvedQuestion =
        ResolvedQuestion(
            questionId = q.id,
            kind = q.kind,
            category = q.category,
            subCategory = q.subCategory,
            difficulty = q.difficulty,
            stem = if (q.kind == QuestionKind.STATIC) "Static ${q.id}" else "Gen ${q.id} seed=$seed",
            options = listOf(ResolvedOption("a", "Benar $seed", 5), ResolvedOption("b", "Salah $seed", 0)),
            explanation = "E",
        )

    @Test
    fun fiftyPracticesAndTenTryOutsHaveZeroRepeatsAndSealedNeverLeak() {
        val config = loadConfig()
        val bank = buildSyntheticBank()
        val exposed = mutableSetOf<String>()
        val seenVars = mutableMapOf<String, SeenVariationInfo>()
        var seq = 0

        // 50 practice sessions x 10 questions = 500 displayed questions
        for (p in 1..50) {
            seq++
            val picked = WeightedQuestionSelector.selectOrdered(
                candidates = bank,
                statsById = emptyMap(),
                bookmarkedIds = emptySet(),
                criteria = SelectionCriteria(
                    source = QuestionSourceFilter.ALL,
                    excludeSealedForTryOut = true,
                    permanentlyExposedKeys = exposed,
                    allowRepeat = false,
                ),
                nowEpochMs = 1_000_000L * seq,
                maxCount = 10,
                rng = rngProvider.create(p.toLong()),
            )
            for (q in picked) {
                assertTrue("Sealed Try Out item leaked into Practice: ${q.id}", !q.sealedForTryOut)
                val resolvedPair = VariationMemoryResolver.resolveWithMemory(
                    candidate = q,
                    attemptId = "prac-$p",
                    position = 0,
                    seenRendered = emptySet(),
                    blockedVariationFingerprints = emptySet(),
                    seenVariations = seenVars,
                    currentSessionSeq = seq,
                    permanentlyExposedKeys = exposed,
                    allowRepeat = false,
                    resolve = ::fakeResolve,
                ) ?: continue
                val key = if (q.kind == QuestionKind.STATIC) "STATIC:${q.id}" else "VAR:${resolvedPair.second.variationFingerprint()}"
                assertTrue("Duplicate exposed in Practice #$p: $key", exposed.add(key))
                if (q.kind != QuestionKind.STATIC) {
                    val fp = resolvedPair.second.variationFingerprint()
                    seenVars[fp] = SeenVariationInfo(fp, seq, seq * 1_000L)
                }
            }
        }

        // 10 consecutive full 110-question Try Outs = 1,100 displayed questions -> ZERO repeats!
        var freshRemainingBefore = LiveTestComposer.computeFreshTryOutsRemaining(config, bank, exposed)
        assertTrue("Expected >= 10 fresh Try Outs available, got $freshRemainingBefore", freshRemainingBefore >= 10)
        for (t in 1..10) {
            seq++
            val res = LiveTestComposer.compose(
                config = config,
                scope = LiveTestScope.FULL_SKD,
                eligibleQuestions = bank,
                statsById = emptyMap(),
                nowEpochMs = 2_000_000L * seq,
                attemptId = "to-$t",
                useVisualImpairmentDuration = false,
                allowMiniProportional = false,
                rng = rngProvider.create(9000L + t),
                seenVariations = seenVars,
                currentSessionSeq = seq,
                permanentlyExposedKeys = exposed,
                resolve = ::fakeResolve,
            )
            assertTrue("Try Out #$t failed: $res", res is LiveTestCompositionResult.Ready)
            val ready = res as LiveTestCompositionResult.Ready
            assertEquals(110, ready.items.size)
            for (item in ready.items) {
                val key = if (item.resolved.kind == QuestionKind.STATIC) {
                    "STATIC:${item.questionId}"
                } else {
                    "VAR:${item.resolved.variationFingerprint()}"
                }
                assertTrue("Duplicate exposed in Try Out #$t: $key", exposed.add(key))
                if (item.resolved.kind != QuestionKind.STATIC) {
                    val fp = item.resolved.variationFingerprint()
                    seenVars[fp] = SeenVariationInfo(fp, seq, seq * 1_000L)
                }
            }
        }
        val freshAfter = LiveTestComposer.computeFreshTryOutsRemaining(config, bank, exposed)
        assertTrue("Fresh Try Outs count must decrease after 10 runs ($freshRemainingBefore -> $freshAfter)", freshAfter < freshRemainingBefore)
    }

    @Test
    fun randomizedMultiActionStressNeverDuplicatesExposureKey() {
        val bank = buildSyntheticBank()
        val exposed = mutableSetOf<String>()
        var snapshotBackup = emptySet<String>()
        val seenVars = mutableMapOf<String, SeenVariationInfo>()
        val rng = Random(20270202)
        var nowMs = 1_800_000_000_000L
        var activePackDisabled = false

        for (step in 1..2_000) {
            when (rng.nextInt(5)) {
                0 -> nowMs += rng.nextLong(1, 10) * 86_400_000L // date shift
                1 -> snapshotBackup = exposed.toSet() // export backup
                2 -> exposed.addAll(snapshotBackup) // restore backup (never loses exposure!)
                3 -> activePackDisabled = !activePackDisabled // toggle pack
                else -> {
                    val eligible = if (activePackDisabled) bank.filter { it.packId != "p-prac" } else bank
                    val q = WeightedQuestionSelector.selectOrdered(
                        candidates = eligible,
                        statsById = emptyMap(),
                        bookmarkedIds = emptySet(),
                        criteria = SelectionCriteria(
                            excludeSealedForTryOut = true,
                            permanentlyExposedKeys = exposed,
                            allowRepeat = false,
                        ),
                        nowEpochMs = nowMs,
                        maxCount = 1,
                        rng = rng,
                    ).firstOrNull() ?: continue
                    val resolved = VariationMemoryResolver.resolveWithMemory(
                        candidate = q,
                        attemptId = "rand-$step",
                        position = 0,
                        seenRendered = emptySet(),
                        blockedVariationFingerprints = emptySet(),
                        seenVariations = seenVars,
                        currentSessionSeq = step,
                        permanentlyExposedKeys = exposed,
                        allowRepeat = false,
                        resolve = ::fakeResolve,
                    ) ?: continue
                    val key = if (q.kind == QuestionKind.STATIC) "STATIC:${q.id}" else "VAR:${resolved.second.variationFingerprint()}"
                    assertTrue("Stress step #$step repeated $key!", exposed.add(key))
                    if (q.kind != QuestionKind.STATIC) {
                        val fp = resolved.second.variationFingerprint()
                        seenVars[fp] = SeenVariationInfo(fp, step, nowMs)
                    }
                }
            }
        }
        assertTrue("Expected > 200 unique exposures in stress test, got ${exposed.size}", exposed.size > 200)
    }
}
