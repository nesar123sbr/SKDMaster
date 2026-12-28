package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion

data class SeenVariationInfo(
    val fingerprint: String,
    val lastSessionSeq: Int,
    val lastSeenAt: Long,
)

/**
 * Resolves a candidate question while enforcing strict anti-repeat rules (TUGAS V4 Section 7):
 * 1. Hard exclusion of reported-wrong variation fingerprints and in-session duplicates.
 * 2. Permanent exclusion of any variation fingerprint present in [permanentlyExposedKeys] ("VAR:<fp>")
 *    or static ID ("STATIC:<id>") when [allowRepeat] is false.
 * 3. Soft avoidance of generator/template variations seen in the last [RECENT_SESSION_WINDOW] sessions
 *    ONLY when [allowRepeat] is false; NEVER silently recycles an already-exposed variation!
 */
object VariationMemoryResolver {

    const val RECENT_SESSION_WINDOW = 10
    private const val MAX_VARIATION_ATTEMPTS = 64

    fun resolveWithMemory(
        candidate: StoredQuestion,
        attemptId: String,
        position: Int,
        seenRendered: Set<String>,
        blockedVariationFingerprints: Set<String>,
        seenVariations: Map<String, SeenVariationInfo>,
        currentSessionSeq: Int,
        permanentlyExposedKeys: Set<String> = emptySet(),
        allowRepeat: Boolean = false,
        permanentlyExposedFamilyIds: Set<String> = emptySet(),
        resolve: (StoredQuestion, Long) -> ResolvedQuestion?,
    ): Pair<Long, ResolvedQuestion>? {
        val maxTries = if (candidate.kind == QuestionKind.STATIC) 1 else MAX_VARIATION_ATTEMPTS

        for (retry in 0 until maxTries) {
            val seed = if (retry == 0) {
                StableSeed.questionSeed(candidate.id, attemptId, position)
            } else {
                StableSeed.fnv1a64("${candidate.id}|$attemptId|$position|v$retry")
            }
            val resolved = resolve(candidate, seed) ?: continue
            val fp = resolved.variationFingerprint()
            if (fp in blockedVariationFingerprints) continue
            if (resolved.renderedDedupKey() in seenRendered) continue

            if (candidate.kind == QuestionKind.STATIC) {
                if (!allowRepeat && "STATIC:${candidate.id}" in permanentlyExposedKeys) return null
                if (!allowRepeat && resolved.familyId.isNotBlank() && resolved.familyId in permanentlyExposedFamilyIds) return null
                return seed to resolved
            }

            if (!allowRepeat) {
                if ("VAR:$fp" in permanentlyExposedKeys) continue
                if (resolved.familyId.isNotBlank() && resolved.familyId in permanentlyExposedFamilyIds) continue
                val seenInfo = seenVariations[fp]
                if (seenInfo != null) continue
            }

            return seed to resolved
        }
        // Honest exhaustion: NEVER silently recycle an already-seen variation!
        return null
    }
}
