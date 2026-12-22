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
 * Resolves a candidate question while enforcing:
 * 1. Hard exclusion of reported-wrong variation fingerprints and in-session duplicates.
 * 2. Soft avoidance of generator/template variations seen in the last [RECENT_SESSION_WINDOW] (10) sessions.
 * 3. Graceful fallback to the least-recently-seen variation if every seed attempt lands on recent variations.
 */
object VariationMemoryResolver {

    const val RECENT_SESSION_WINDOW = 10
    private const val MAX_VARIATION_ATTEMPTS = 32

    fun resolveWithMemory(
        candidate: StoredQuestion,
        attemptId: String,
        position: Int,
        seenRendered: Set<String>,
        blockedVariationFingerprints: Set<String>,
        seenVariations: Map<String, SeenVariationInfo>,
        currentSessionSeq: Int,
        resolve: (StoredQuestion, Long) -> ResolvedQuestion?,
    ): Pair<Long, ResolvedQuestion>? {
        val maxTries = if (candidate.kind == QuestionKind.STATIC) 1 else MAX_VARIATION_ATTEMPTS
        var bestFallback: Triple<Long, ResolvedQuestion, SeenVariationInfo>? = null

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
                return seed to resolved
            }

            val seenInfo = seenVariations[fp]
            val isRecent = seenInfo != null && (currentSessionSeq - seenInfo.lastSessionSeq) < RECENT_SESSION_WINDOW
            if (!isRecent) {
                return seed to resolved
            }

            // Track the oldest (least-recently-seen) candidate as fallback
            val prev = bestFallback
            if (prev == null ||
                seenInfo.lastSessionSeq < prev.third.lastSessionSeq ||
                (seenInfo.lastSessionSeq == prev.third.lastSessionSeq && seenInfo.lastSeenAt < prev.third.lastSeenAt)
            ) {
                bestFallback = Triple(seed, resolved, seenInfo)
            }
        }
        return bestFallback?.let { it.first to it.second }
    }
}
