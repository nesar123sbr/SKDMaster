package id.projectLatihan.skdmaster.domain.engine.verify

/**
 * 3-term Venn model representation:
 * 8 atomic regions indexed by bitmask r in 0..7:
 *   bit 0 (1): in term 0 (A)
 *   bit 1 (2): in term 1 (B)
 *   bit 2 (4): in term 2 (C)
 * A Venn model is an 8-bit integer m in 0..255 where bit r is 1 iff atomic region r is non-empty.
 */
enum class Quantifier {
    ALL,      // Semua X adalah Y   -> region(X && !Y) == 0
    NO,       // Tidak ada X yang Y -> region(X && Y) == 0
    SOME,     // Sebagian X adalah Y -> region(X && Y) != 0
    SOME_NOT, // Sebagian X bukan Y -> region(X && !Y) != 0
}

data class CategoricalStmt(
    val quantifier: Quantifier,
    val subject: Int,   // 0, 1, or 2
    val predicate: Int, // 0, 1, or 2
) {
    fun holdsInModel(model: Int): Boolean {
        val subjBit = 1 shl subject
        val predBit = 1 shl predicate
        var targetMask = 0
        for (region in 0 until 8) {
            val inS = (region and subjBit) != 0
            val inP = (region and predBit) != 0
            val match = when (quantifier) {
                Quantifier.ALL, Quantifier.SOME_NOT -> inS && !inP
                Quantifier.NO, Quantifier.SOME -> inS && inP
            }
            if (match) targetMask = targetMask or (1 shl region)
        }
        val active = model and targetMask
        return when (quantifier) {
            Quantifier.ALL, Quantifier.NO -> active == 0
            Quantifier.SOME, Quantifier.SOME_NOT -> active != 0
        }
    }
}

object SyllogismVerifier {

    /** All 256 Venn models (no existential import assumed for any term). */
    fun validModels(premises: List<CategoricalStmt>): List<Int> {
        val out = ArrayList<Int>(64)
        for (m in 0 until 256) {
            if (premises.all { it.holdsInModel(m) }) {
                out.add(m)
            }
        }
        return out
    }

    /** True iff conclusion holds in ALL 256-space models satisfying premises (no empty-set assumption). */
    fun entailsWithoutExistentialImport(
        premises: List<CategoricalStmt>,
        conclusion: CategoricalStmt,
    ): Boolean {
        val models = validModels(premises)
        if (models.isEmpty()) return false
        return models.all { conclusion.holdsInModel(it) }
    }

    /**
     * Detects syllogisms that ONLY hold if terms are assumed non-empty (e.g. Barbara -> SOME(A, C)).
     * Per specification 6.3, such questions MUST be rejected.
     */
    fun dependsOnNonEmptySetAssumption(
        premises: List<CategoricalStmt>,
        conclusion: CategoricalStmt,
    ): Boolean {
        val allModels = validModels(premises)
        if (allModels.isEmpty()) return true
        val holdsInAll = allModels.all { conclusion.holdsInModel(it) }
        if (holdsInAll) return false
        val nonEmptyModels = allModels.filter { m ->
            (0..2).all { term ->
                val bit = 1 shl term
                (0 until 8).any { r -> (r and bit) != 0 && (m and (1 shl r)) != 0 }
            }
        }
        return nonEmptyModels.isNotEmpty() && nonEmptyModels.all { conclusion.holdsInModel(it) }
    }

    /**
     * Proves that among candidate statements:
     * - premises are consistent (validModels non-empty)
     * - exact one statement (correctIdx) holds in ALL valid models (0..255)
     * - every other candidate fails in at least one valid model
     */
    fun verifyQuestion(
        premises: List<CategoricalStmt>,
        candidates: List<CategoricalStmt>,
        correctIdx: Int,
    ): Boolean {
        if (candidates.size != 5 || correctIdx !in candidates.indices) return false
        val models = validModels(premises)
        if (models.isEmpty()) return false
        val trueIndices = candidates.indices.filter { idx ->
            models.all { m -> candidates[idx].holdsInModel(m) }
        }
        return trueIndices == listOf(correctIdx)
    }
}

/** Analytical constraint model for permutation puzzles over entity indices 0 until n. */
sealed interface AnalyticalConstraint {
    data class Before(val first: Int, val second: Int) : AnalyticalConstraint
    data class AdjacentBefore(val first: Int, val second: Int) : AnalyticalConstraint
    data class AtPosition(val entity: Int, val position: Int) : AnalyticalConstraint
    data class NotAtPosition(val entity: Int, val position: Int) : AnalyticalConstraint
    data class Between(val target: Int, val left: Int, val right: Int) : AnalyticalConstraint

    fun holds(perm: IntArray): Boolean {
        fun posOf(entity: Int): Int {
            for (i in perm.indices) if (perm[i] == entity) return i
            return -1
        }
        return when (this) {
            is Before -> posOf(first) < posOf(second)
            is AdjacentBefore -> posOf(first) + 1 == posOf(second)
            is AtPosition -> perm[position] == entity
            is NotAtPosition -> perm[position] != entity
            is Between -> {
                val pT = posOf(target)
                val pL = posOf(left)
                val pR = posOf(right)
                (pL < pT && pT < pR) || (pR < pT && pT < pL)
            }
        }
    }
}

object AnalyticalVerifier {

    fun allConsistentPermutations(
        entityCount: Int,
        constraints: List<AnalyticalConstraint>,
    ): List<IntArray> {
        require(entityCount in 3..6)
        val result = mutableListOf<IntArray>()
        val cur = IntArray(entityCount) { it }
        permute(cur, 0) { perm ->
            if (constraints.all { it.holds(perm) }) {
                result.add(perm.copyOf())
            }
        }
        return result
    }

    /**
     * Verifies that across ALL consistent permutations, exact ONE entity option holds the target position
     * (or exact one predicate holds for all consistent permutations).
     */
    fun verifyPositionQuestion(
        entityCount: Int,
        constraints: List<AnalyticalConstraint>,
        targetPosition: Int,
        candidateEntities: List<Int>,
        expectedEntity: Int,
    ): Boolean {
        val perms = allConsistentPermutations(entityCount, constraints)
        if (perms.isEmpty()) return false
        val alwaysMatches = candidateEntities.filter { ent ->
            perms.all { p -> p[targetPosition] == ent }
        }
        return alwaysMatches == listOf(expectedEntity)
    }

    private fun permute(arr: IntArray, start: Int, visit: (IntArray) -> Unit) {
        if (start == arr.size) {
            visit(arr)
            return
        }
        for (i in start until arr.size) {
            val tmp = arr[start]
            arr[start] = arr[i]
            arr[i] = tmp
            permute(arr, start + 1, visit)
            arr[i] = arr[start]
            arr[start] = tmp
        }
    }
}

object InductiveVerifier {

    fun verifyLinearTable(
        visiblePoints: List<Pair<Long, Long>>,
        targetX: Long,
        optionValues: List<Long>,
        expectedValue: Long,
    ): Boolean {
        if (visiblePoints.size < 4 || optionValues.size != 5 || optionValues.toSet().size != 5) return false
        val predictions = mutableSetOf<Long>()

        // Rule 1: Linear y = m*x + c
        val (x0, y0) = visiblePoints[0]
        val (x1, y1) = visiblePoints[1]
        if (x1 != x0 && (y1 - y0) % (x1 - x0) == 0L) {
            val m = (y1 - y0) / (x1 - x0)
            val c = y0 - m * x0
            if (visiblePoints.all { (x, y) -> m * x + c == y }) {
                predictions.add(m * targetX + c)
            }
        }

        // Rule 2: Quadratic y = a*x^2 + b*x + c (checked from first 3 consecutive points)
        if (visiblePoints.size >= 4) {
            val xs = visiblePoints.map { it.first }
            val ys = visiblePoints.map { it.second }
            if ((1 until xs.size).all { xs[it] - xs[it - 1] == 1L }) {
                val d1 = ys[1] - ys[0]
                val d2 = ys[2] - ys[1]
                val dd = d2 - d1
                if (dd % 2L == 0L) {
                    val a = dd / 2L
                    val b = d1 - a * (2 * xs[0] + 1)
                    val c = ys[0] - a * xs[0] * xs[0] - b * xs[0]
                    if (visiblePoints.all { (x, y) -> a * x * x + b * x + c == y }) {
                        predictions.add(a * targetX * targetX + b * targetX + c)
                    }
                }
                // Rule 3: Geometric (constant integer ratio r != 0, 1)
                if (ys[0] != 0L && ys[1] % ys[0] == 0L) {
                    val r = ys[1] / ys[0]
                    if (r != 0L && r != 1L && (0 until ys.lastIndex).all { ys[it] * r == ys[it + 1] }) {
                        var cur = ys.last()
                        repeat((targetX - xs.last()).toInt().coerceAtLeast(0)) { cur *= r }
                        predictions.add(cur)
                    }
                }
                // Rule 4: Alternating two additive steps
                if (ys.size >= 5) {
                    val s0 = ys[1] - ys[0]
                    val s1 = ys[2] - ys[1]
                    if (s0 != s1 && (0 until ys.lastIndex).all { i -> ys[i + 1] - ys[i] == if (i % 2 == 0) s0 else s1 }) {
                        var cur = ys.last()
                        var idx = ys.lastIndex
                        while (xs.last() + (idx - ys.lastIndex) < targetX) {
                            cur += if (idx % 2 == 0) s0 else s1
                            idx++
                        }
                        predictions.add(cur)
                    }
                }
                // Rule 5: Fibonacci-like additive (y[i] = y[i-1] + y[i-2])
                if (ys.size >= 4 && (2 until ys.size).all { ys[it] == ys[it - 1] + ys[it - 2] }) {
                    var a = ys[ys.lastIndex - 1]
                    var b = ys.last()
                    var steps = (targetX - xs.last()).toInt()
                    while (steps > 0) {
                        val next = a + b
                        a = b
                        b = next
                        steps--
                    }
                    predictions.add(b)
                }
                // Rule 6: Shifted cubic y = scale * (x^3 + c)
                if (xs[0] == 1L && targetX > xs.last()) {
                    val diffCube0 = ys[1] - ys[0]
                    val diffCube1 = ys[2] - ys[1]
                    if (diffCube1 - diffCube0 > 0L && (diffCube1 - diffCube0) % 12L == 0L) {
                        val scale = (diffCube1 - diffCube0) / 12L
                        if (scale > 0L && ys[0] % scale == 0L) {
                            val c = (ys[0] / scale) - 1L
                            if (visiblePoints.all { (x, y) -> scale * (x * x * x + c) == y }) {
                                predictions.add(scale * (targetX * targetX * targetX + c))
                            }
                        }
                    }
                }
            }
        }

        val matching = optionValues.filter { it in predictions }
        return matching == listOf(expectedValue)
    }

    fun verifyAlphaNumericSequence(
        visiblePairs: List<Pair<Int, Int>>, // (letterIndex 0..25, number)
        optionPairs: List<Pair<Int, Int>>,
        expected: Pair<Int, Int>,
    ): Boolean {
        if (visiblePairs.size < 4 || optionPairs.size != 5 || optionPairs.toSet().size != 5) return false
        val dL = visiblePairs[1].first - visiblePairs[0].first
        val dN = visiblePairs[1].second - visiblePairs[0].second
        if (dL == 0 && dN == 0) return false
        val fitsLinear = (1 until visiblePairs.lastIndex).all { i ->
            visiblePairs[i + 1].first - visiblePairs[i].first == dL &&
                visiblePairs[i + 1].second - visiblePairs[i].second == dN
        }
        if (!fitsLinear) return false
        val next = (visiblePairs.last().first + dL) to (visiblePairs.last().second + dN)
        val matching = optionPairs.filter { it == next }
        return matching == listOf(expected)
    }
}
