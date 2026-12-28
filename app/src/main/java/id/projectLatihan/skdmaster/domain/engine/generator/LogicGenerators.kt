package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.FactDataProvider
import id.projectLatihan.skdmaster.domain.engine.PoolProvider
import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.engine.verify.AnalyticalConstraint
import id.projectLatihan.skdmaster.domain.engine.verify.AnalyticalVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.CategoricalStmt
import id.projectLatihan.skdmaster.domain.engine.verify.InductiveVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.Quantifier
import id.projectLatihan.skdmaster.domain.engine.verify.SyllogismVerifier
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlin.random.Random

class SyllogismGenerator(
    private val randomProvider: RandomProvider,
    private val factDataProvider: FactDataProvider,
) : QuestionGenerator {
    override val name: String = "logic.syllogism"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val triples = factDataProvider.getLogicPools().syllogismTriples
        if (triples.isEmpty()) return null
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)

        val noMoods = if (diff == 1) listOf(1, 6, 7) else listOf(1, 4, 6, 7)
        val someMoods = if (diff == 1) listOf(2) else listOf(2, 8, 9)
        val someNotMoods = when (diff) {
            1 -> listOf(3)
            2 -> listOf(3, 11)
            else -> listOf(3, 5, 10, 11, 12)
        }

        repeat(80) { attemptIdx ->
            val t = triples[rng.nextInt(triples.size)]
            val terms = listOf(t.a, t.b, t.c)

            // Balanced 25/25/25/25 conclusion quantifier selection so options-only classifiers cannot game priors
            val qClass = if (attemptIdx == 0 && context.preferredPatternIndex != null) {
                Math.floorMod(context.preferredPatternIndex, 4)
            } else {
                rng.nextInt(4)
            }
            val mood = when (qClass) {
                0 -> 0 // ALL (Barbara)
                1 -> noMoods[rng.nextInt(noMoods.size)]
                2 -> someMoods[rng.nextInt(someMoods.size)]
                else -> someNotMoods[rng.nextInt(someNotMoods.size)]
            }
            val (basePremises, conclusion, explanationTemplate) = when (mood) {
                0 -> if (diff >= 2 && rng.nextBoolean()) {
                    Triple( // Reversed-term Barbara: ALL(2,1), ALL(1,0) => ALL(2,0)
                        listOf(CategoricalStmt(Quantifier.ALL, 2, 1), CategoricalStmt(Quantifier.ALL, 1, 0)),
                        CategoricalStmt(Quantifier.ALL, 2, 0),
                        "Karena seluruh ${t.c} termasuk ${t.b} dan seluruh ${t.b} adalah ${t.a}, maka semua ${t.c} pasti ${t.a}.",
                    )
                } else {
                    Triple( // Barbara: ALL(0,1), ALL(1,2) => ALL(0,2)
                        listOf(CategoricalStmt(Quantifier.ALL, 0, 1), CategoricalStmt(Quantifier.ALL, 1, 2)),
                        CategoricalStmt(Quantifier.ALL, 0, 2),
                        "Karena seluruh ${t.a} termasuk ${t.b} dan seluruh ${t.b} adalah ${t.c}, maka semua ${t.a} pasti ${t.c}.",
                    )
                }
                1 -> Triple( // Celarent: ALL(0,1), NO(1,2) => NO(0,2)
                    listOf(CategoricalStmt(Quantifier.ALL, 0, 1), CategoricalStmt(Quantifier.NO, 1, 2)),
                    CategoricalStmt(Quantifier.NO, 0, 2),
                    "Seluruh ${t.a} berada di dalam ${t.b}, sedangkan tidak ada ${t.b} yang merupakan ${t.c}, sehingga tidak ada ${t.a} yang ${t.c}.",
                )
                2 -> Triple( // Darii: ALL(1,2), SOME(0,1) => SOME(0,2)
                    listOf(CategoricalStmt(Quantifier.ALL, 1, 2), CategoricalStmt(Quantifier.SOME, 0, 1)),
                    CategoricalStmt(Quantifier.SOME, 0, 2),
                    "Sebagian ${t.a} termasuk ${t.b}, dan setiap ${t.b} adalah ${t.c}, sehingga pasti ada sebagian ${t.a} yang ${t.c}.",
                )
                3 -> Triple( // Ferio: NO(1,2), SOME(0,1) => SOME_NOT(0,2)
                    listOf(CategoricalStmt(Quantifier.NO, 1, 2), CategoricalStmt(Quantifier.SOME, 0, 1)),
                    CategoricalStmt(Quantifier.SOME_NOT, 0, 2),
                    "Sebagian ${t.a} merupakan ${t.b}, sedangkan tidak ada ${t.b} yang ${t.c}, maka sebagian ${t.a} bukan ${t.c}.",
                )
                4 -> Triple( // Camestres: ALL(0,1), NO(2,1) => NO(0,2)
                    listOf(CategoricalStmt(Quantifier.ALL, 0, 1), CategoricalStmt(Quantifier.NO, 2, 1)),
                    CategoricalStmt(Quantifier.NO, 0, 2),
                    "Seluruh ${t.a} adalah ${t.b}, sementara tidak ada ${t.c} yang merupakan ${t.b}, sehingga tidak ada ${t.a} yang ${t.c}.",
                )
                5 -> Triple( // Baroco: ALL(1,0), SOME_NOT(2,0) => SOME_NOT(2,1)
                    listOf(CategoricalStmt(Quantifier.ALL, 1, 0), CategoricalStmt(Quantifier.SOME_NOT, 2, 0)),
                    CategoricalStmt(Quantifier.SOME_NOT, 2, 1),
                    "Setiap ${t.b} adalah ${t.a}, sedangkan sebagian ${t.c} bukan ${t.a}, sehingga sebagian ${t.c} pasti bukan ${t.b}.",
                )
                else -> LogicExtraBuilders.buildExtraSyllogismMood(mood, t.a, t.b, t.c).let {
                    Triple(it.premises, it.conclusion, it.explanation)
                }
            }
            val premises = if (diff >= 2 && rng.nextBoolean()) basePremises.reversed() else basePremises

            // Prefer distractors sharing the exact (0, 2) or (2, 0) term pair so stem-similarity cannot guess!
            val prioritizedSamePair = listOf(
                Quantifier.entries.map { CategoricalStmt(it, conclusion.subject, conclusion.predicate) },
                Quantifier.entries.map { CategoricalStmt(it, conclusion.predicate, conclusion.subject) },
            ).flatten().shuffled(rng)
            val allCandidatePool = (prioritizedSamePair + buildList {
                for (q in Quantifier.entries) {
                    add(CategoricalStmt(q, 0, 2))
                    add(CategoricalStmt(q, 2, 0))
                    add(CategoricalStmt(q, 2, 1))
                    add(CategoricalStmt(q, 1, 0))
                }
            }.shuffled(rng)).distinct()

            val models = SyllogismVerifier.validModels(premises)
            if (models.isEmpty()) return@repeat
            if (SyllogismVerifier.dependsOnNonEmptySetAssumption(premises, conclusion)) return@repeat

            val distractors = mutableListOf<CategoricalStmt>()
            val seenTexts = hashSetOf(renderStmt(conclusion, terms))
            for (cand in allCandidatePool) {
                if (distractors.size >= 4) break
                if (models.all { m -> cand.holdsInModel(m) }) continue
                val text = renderStmt(cand, terms)
                if (seenTexts.add(text)) distractors.add(cand)
            }
            if (distractors.size < 4) return@repeat

            val orderedStmts = (listOf(conclusion) + distractors).shuffled(rng)
            val correctIdx = orderedStmts.indexOf(conclusion)
            if (!SyllogismVerifier.verifyQuestion(premises, orderedStmts, correctIdx)) return@repeat

            val stem = premises.joinToString(" ") { renderPremise(it, terms) } +
                " Manakah simpulan yang sah?"
            val options = orderedStmts.mapIndexed { idx, stmt ->
                ResolvedOption(
                    id = if (idx == correctIdx) "ans" else "d$idx",
                    text = renderStmt(stmt, terms),
                    score = if (idx == correctIdx) 5 else 0,
                )
            }

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.SILOGISME,
                difficulty = diff,
                stem = stem,
                options = options,
                explanation = "$explanationTemplate Cara cepat: gambar irisan 3 lingkaran/himpunan (atau uji satu kasus tandingan) dan jangan berasumsi himpunan tidak kosong.",
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private fun renderPremise(stmt: CategoricalStmt, terms: List<String>): String {
        val s = terms[stmt.subject]
        val p = terms[stmt.predicate]
        return when (stmt.quantifier) {
            Quantifier.ALL -> "Setiap $s merupakan $p."
            Quantifier.NO -> "Tidak satu pun $s merupakan $p."
            Quantifier.SOME -> "Beberapa $s termasuk $p."
            Quantifier.SOME_NOT -> "Beberapa $s bukan $p."
        }
    }

    /** Equal-length (15 + |s| + |p|) option phrasings eliminate length & stem-overlap cues. */
    private fun renderStmt(stmt: CategoricalStmt, terms: List<String>): String {
        val s = terms[stmt.subject]
        val p = terms[stmt.predicate]
        return when (stmt.quantifier) {
            Quantifier.ALL -> "Semua $s adalah $p."
            Quantifier.NO -> "Tiada $s adalah $p."
            Quantifier.SOME -> "Sebagian $s itu $p."
            Quantifier.SOME_NOT -> "Sebagian $s tak $p."
        }
    }
}

/**
 * Dynamic random-constraint analytical reasoning generator (V2 Tahap 3):
 * Randomly assembles true relational constraints for a hidden permutation,
 * filters/minimizes via brute-force [AnalyticalVerifier], and verifies that
 * exact ONE candidate entity consistently occupies the asked position across all valid permutations.
 */
class AnalyticalGenerator(
    private val randomProvider: RandomProvider,
    private val poolProvider: PoolProvider,
    private val factDataProvider: FactDataProvider,
) : QuestionGenerator {
    override val name: String = "logic.analytical"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val namesPool = poolProvider.getPool("names")
        val scenarios = factDataProvider.getLogicPools().analyticalScenarios
        if (namesPool.size < 5 || scenarios.isEmpty()) return null
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)

        repeat(100) {
            if (diff >= 2 && rng.nextInt(8) == 0) {
                LogicExtraBuilders.buildCircularSeating(raw, namesPool, rng, diff)?.let { return it }
            }
            if (rng.nextInt(8) == 0) {
                LogicExtraBuilders.buildTwoTeamSplit(raw, namesPool, rng, diff)?.let { return it }
            }
            val scenario = scenarios[rng.nextInt(scenarios.size)]
            val entityCount = 5
            val pickedNames = namesPool.shuffled(rng).take(entityCount)
            val trueOrder = (0 until entityCount).shuffled(rng).toIntArray()
            val askPos = rng.nextInt(entityCount)
            val expectedEntity = trueOrder[askPos]

            // Build full pool of true constraints excluding trivial AtPosition(expectedEntity, askPos)
            val candidateClues = buildTrueConstraintPool(trueOrder, askPos, diff).shuffled(rng)
            val selected = mutableListOf<AnalyticalConstraint>()
            var currentPerms = AnalyticalVerifier.allConsistentPermutations(entityCount, emptyList())
            val maxClues = when (diff) {
                1 -> 4
                2 -> 5
                else -> 6
            }

            // Greedily pick random informative clues that actually narrow the consistent permutations
            for (clue in candidateClues) {
                if (selected.size >= maxClues) break
                val narrowed = currentPerms.filter { clue.holds(it) }
                if (narrowed.isEmpty() || narrowed.size == currentPerms.size) continue
                selected.add(clue)
                currentPerms = narrowed
                val targetFixed = currentPerms.all { it[askPos] == expectedEntity }
                if (targetFixed && selected.size >= (diff + 2).coerceAtMost(4)) {
                    break
                }
            }

            if (selected.size < 3) return@repeat
            val candidateEntities = (0 until entityCount).toList()
            if (!AnalyticalVerifier.verifyPositionQuestion(entityCount, selected, askPos, candidateEntities, expectedEntity)) {
                return@repeat
            }

            // Prune any redundant clue while preserving unique answer to keep puzzle crisp
            val minimal = selected.toMutableList()
            var idx = minimal.lastIndex
            while (idx >= 0 && minimal.size > 3) {
                val without = minimal.toMutableList().apply { removeAt(idx) }
                if (AnalyticalVerifier.verifyPositionQuestion(entityCount, without, askPos, candidateEntities, expectedEntity)) {
                    minimal.removeAt(idx)
                }
                idx--
            }

            // Final independent brute-force verification on the exact visible clues
            if (!AnalyticalVerifier.verifyPositionQuestion(entityCount, minimal, askPos, candidateEntities, expectedEntity)) {
                return@repeat
            }

            val clueSentences = minimal.shuffled(rng).map { c ->
                renderConstraint(
                    c = c,
                    names = pickedNames,
                    slots = scenario.slotNames,
                    beforeVerb = scenario.beforeVerb,
                    adjBeforeVerb = scenario.adjacentBeforeVerb,
                    atVerb = scenario.atVerb,
                    notAtVerb = scenario.notAtVerb,
                )
            }
            val namesList = pickedNames.joinToString(", ")
            val slotLabel = scenario.slotNames[askPos]
            val stem = "Lima orang ($namesList) disusun dalam ${scenario.unitLabel} (${scenario.slotNames.first()} sampai ${scenario.slotNames.last()}). " +
                clueSentences.joinToString(" ") +
                " Siapakah yang berada pada $slotLabel?"

            val options = candidateEntities.shuffled(rng).map { ent ->
                ResolvedOption(
                    id = if (ent == expectedEntity) "ans" else "d$ent",
                    text = pickedNames[ent],
                    score = if (ent == expectedEntity) 5 else 0,
                )
            }

            val orderDesc = trueOrder.mapIndexed { pos, ent -> "${scenario.slotNames[pos]}: ${pickedNames[ent]}" }
                .joinToString(", ")
            val explanation = "Dari seluruh syarat yang diberikan, susunan yang memenuhi (misalnya: $orderDesc) selalu menempatkan ${pickedNames[expectedEntity]} pada $slotLabel. Cara cepat: kunci syarat posisi pasti lebih dulu, lalu susun blok yang berdekatan."

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.ANALITIS,
                difficulty = diff,
                stem = stem,
                options = options,
                explanation = explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private fun buildTrueConstraintPool(
        trueOrder: IntArray,
        askPos: Int,
        diff: Int,
    ): List<AnalyticalConstraint> {
        val n = trueOrder.size
        val pool = mutableListOf<AnalyticalConstraint>()
        // AdjacentBefore clues
        for (i in 0 until n - 1) {
            pool.add(AnalyticalConstraint.AdjacentBefore(trueOrder[i], trueOrder[i + 1]))
        }
        // Before clues
        for (i in 0 until n) {
            for (j in i + 2 until n) {
                pool.add(AnalyticalConstraint.Before(trueOrder[i], trueOrder[j]))
            }
        }
        // Between clues (emphasized at diff 2..3)
        if (diff >= 2) {
            for (mid in 1 until n - 1) {
                pool.add(AnalyticalConstraint.Between(trueOrder[mid], trueOrder[mid - 1], trueOrder[mid + 1]))
            }
        }
        // NotAtPosition clues (emphasized at diff 2..3)
        if (diff >= 2) {
            for (pos in 0 until n) {
                for (otherPos in 0 until n) {
                    if (otherPos != pos) {
                        pool.add(AnalyticalConstraint.NotAtPosition(trueOrder[pos], otherPos))
                    }
                }
            }
        }
        // AtPosition anchor clues (allowed on diff 1..2, minimized on diff 3; NEVER for askPos!)
        if (diff <= 2) {
            for (pos in 0 until n) {
                if (pos != askPos) {
                    pool.add(AnalyticalConstraint.AtPosition(trueOrder[pos], pos))
                }
            }
        }
        return pool
    }

    private fun renderConstraint(
        c: AnalyticalConstraint,
        names: List<String>,
        slots: List<String>,
        beforeVerb: String,
        adjBeforeVerb: String,
        atVerb: String,
        notAtVerb: String,
    ): String = when (c) {
        is AnalyticalConstraint.Before -> "${names[c.first]} $beforeVerb ${names[c.second]}."
        is AnalyticalConstraint.AdjacentBefore -> "${names[c.first]} $adjBeforeVerb ${names[c.second]}."
        is AnalyticalConstraint.AtPosition -> "${names[c.entity]} $atVerb ${slots[c.position]}."
        is AnalyticalConstraint.NotAtPosition -> "${names[c.entity]} $notAtVerb ${slots[c.position]}."
        is AnalyticalConstraint.Between -> "${names[c.target]} berada di antara ${names[c.left]} dan ${names[c.right]}."
    }
}

class InductiveGenerator(
    private val randomProvider: RandomProvider,
    private val factDataProvider: FactDataProvider,
) : QuestionGenerator {
    override val name: String = "logic.inductive"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val scenarios = factDataProvider.getLogicPools().inductiveScenarios
        if (scenarios.isEmpty()) return null
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)

        repeat(60) {
            val result = when (diff) {
                1 -> when (rng.nextInt(6)) {
                    0 -> buildLinearTable(raw, scenarios, rng, diff)
                    1 -> buildAlphaNum(raw, rng, diff)
                    2 -> LogicExtraBuilders.buildInductiveExtra(0, raw, scenarios, rng, diff)
                    3 -> LogicExtraBuilders.buildInductiveExtra(1, raw, scenarios, rng, diff)
                    4 -> LogicExtraBuilders.buildInductiveExtra(3, raw, scenarios, rng, diff)
                    else -> LogicExtraBuilders.buildInductiveExtra(6, raw, scenarios, rng, diff)
                }
                2 -> when (rng.nextInt(8)) {
                    0 -> buildLinearTable(raw, scenarios, rng, diff)
                    1 -> buildAlphaNum(raw, rng, diff)
                    2 -> LogicExtraBuilders.buildInductiveExtra(0, raw, scenarios, rng, diff)
                    3 -> LogicExtraBuilders.buildInductiveExtra(1, raw, scenarios, rng, diff)
                    4 -> LogicExtraBuilders.buildInductiveExtra(2, raw, scenarios, rng, diff)
                    5 -> LogicExtraBuilders.buildInductiveExtra(3, raw, scenarios, rng, diff)
                    6 -> LogicExtraBuilders.buildInductiveExtra(4, raw, scenarios, rng, diff)
                    else -> LogicExtraBuilders.buildInductiveExtra(6, raw, scenarios, rng, diff)
                }
                else -> when (rng.nextInt(8)) {
                    0 -> buildQuadraticTable(raw, scenarios, rng)
                    1 -> buildAlphaNum(raw, rng, diff)
                    2 -> LogicExtraBuilders.buildInductiveExtra(1, raw, scenarios, rng, diff)
                    3 -> LogicExtraBuilders.buildInductiveExtra(2, raw, scenarios, rng, diff)
                    4 -> LogicExtraBuilders.buildInductiveExtra(3, raw, scenarios, rng, diff)
                    5 -> LogicExtraBuilders.buildInductiveExtra(4, raw, scenarios, rng, diff)
                    6 -> LogicExtraBuilders.buildInductiveExtra(5, raw, scenarios, rng, diff)
                    else -> LogicExtraBuilders.buildInductiveExtra(6, raw, scenarios, rng, diff)
                }
            }
            if (result != null) return result
        }
        return null
    }

    private fun buildLinearTable(
        raw: RawQuestionJson,
        scenarios: List<id.projectLatihan.skdmaster.domain.engine.InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val baseUnits = rng.nextInt(1, if (diff == 1) 5 else 9).toLong()
        val stepUnits = rng.nextInt(if (diff == 1) 1 else 2, if (diff == 1) 5 else 9).toLong()
        val xs = listOf(1L, 2L, 3L, 4L)
        val points = xs.map { x -> x to (baseUnits + stepUnits * x) * sc.scaleY }
        val targetX = if (diff == 1) listOf(5L, 6L)[rng.nextInt(2)] else listOf(6L, 7L, 8L, 9L)[rng.nextInt(4)]
        val expected = (baseUnits + stepUnits * targetX) * sc.scaleY

        val trailingStep = gcdLong(baseUnits, stepUnits) * sc.scaleY.coerceAtLeast(1L)
        val optBuilt = NumericOptionBuilder.buildLongOptions(
            answer = expected,
            step = trailingStep,
            plausibleMistakes = emptyList(),
            rng = rng,
            allowNegative = false,
        ) ?: return null
        val allValues = optBuilt.map { it.text.toLong() }
        if (!InductiveVerifier.verifyLinearTable(points, targetX, allValues, expected)) return null

        fun fmtY(v: Long): String {
            val numStr = if (sc.yPrefix == "Rp") {
                ValueFormatter.format(EvalValue.Num(Rational.of(v)), "rupiah") ?: "Rp$v"
            } else {
                ValueFormatter.formatThousandsDot(java.math.BigInteger.valueOf(v))
            }
            return if (sc.yPrefix == "Rp") numStr else "$numStr${sc.ySuffix}"
        }

        val dataStr = points.joinToString(", ") { (x, y) -> "$x ${sc.xUnit} = ${fmtY(y)}" }
        val stem = "Data ${sc.context} tercatat sebagai berikut: $dataStr. Jika pola kenaikan tetap sama, berapakah nilai untuk $targetX ${sc.xUnit}?"
        val options = allValues.mapIndexed { idx, v ->
            ResolvedOption(
                id = if (v == expected) "ans" else "d$idx",
                text = fmtY(v),
                score = if (v == expected) 5 else 0,
            )
        }
        val stepDisplay = fmtY(stepUnits * sc.scaleY)
        val explanation = "Setiap penambahan 1 ${sc.xUnit} bertambah tetap sebesar $stepDisplay. Dari 4 ${sc.xUnit} ke $targetX ${sc.xUnit} bertambah ${targetX - 4} langkah, sehingga nilainya adalah ${fmtY(expected)}. Cara cepat: hitung selisih per 1 satuan lalu kalikan jarak langkahnya."

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.INDUKTIF,
            difficulty = diff,
            stem = stem,
            options = options,
            explanation = explanation,
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }

    private fun buildQuadraticTable(
        raw: RawQuestionJson,
        scenarios: List<id.projectLatihan.skdmaster.domain.engine.InductiveScenario>,
        rng: Random,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val a = rng.nextInt(1, 4).toLong()
        val b = rng.nextInt(1, 5).toLong()
        val c = rng.nextInt(1, 6).toLong()
        val xs = listOf(1L, 2L, 3L, 4L)
        val points = xs.map { x -> x to (a * x * x + b * x + c) * sc.scaleY }
        val targetX = listOf(5L, 6L)[rng.nextInt(2)]
        val expected = (a * targetX * targetX + b * targetX + c) * sc.scaleY

        val trailingStep = gcdLong(gcdLong(a, b), c) * sc.scaleY.coerceAtLeast(1L)
        val optBuilt = NumericOptionBuilder.buildLongOptions(
            answer = expected,
            step = trailingStep,
            plausibleMistakes = emptyList(),
            rng = rng,
            allowNegative = false,
        ) ?: return null
        val allValues = optBuilt.map { it.text.toLong() }
        if (!InductiveVerifier.verifyLinearTable(points, targetX, allValues, expected)) return null

        fun fmtY(v: Long): String {
            val numStr = if (sc.yPrefix == "Rp") {
                ValueFormatter.format(EvalValue.Num(Rational.of(v)), "rupiah") ?: "Rp$v"
            } else {
                ValueFormatter.formatThousandsDot(java.math.BigInteger.valueOf(v))
            }
            return if (sc.yPrefix == "Rp") numStr else "$numStr${sc.ySuffix}"
        }

        val dataStr = points.joinToString(", ") { (x, y) -> "$x ${sc.xUnit} = ${fmtY(y)}" }
        val stem = "Pengamatan pola bertingkat pada ${sc.context} tercatat: $dataStr. Berdasarkan pola kenaikan bertingkat tersebut, berapakah nilai untuk $targetX ${sc.xUnit}?"
        val options = allValues.mapIndexed { idx, v ->
            ResolvedOption(
                id = if (v == expected) "ans" else "d$idx",
                text = fmtY(v),
                score = if (v == expected) 5 else 0,
            )
        }
        val explanation = "Selisih antartahap meningkat tetap sebesar ${fmtY(2 * a * sc.scaleY)} setiap langkah (pola kuadratik), sehingga untuk $targetX ${sc.xUnit} diperoleh ${fmtY(expected)}. Cara cepat: cek selisih tingkat kedua; jika konstan, tambahkan ke selisih terakhir."

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.INDUKTIF,
            difficulty = 3,
            stem = stem,
            options = options,
            explanation = explanation,
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }

    private fun buildAlphaNum(raw: RawQuestionJson, rng: Random, diff: Int): ResolvedQuestion? {
        val dL = when (diff) {
            1 -> 1
            2 -> listOf(1, 2)[rng.nextInt(2)]
            else -> listOf(2, 3)[rng.nextInt(2)]
        }
        val dN = when (diff) {
            1 -> rng.nextInt(2, 4)
            2 -> rng.nextInt(3, 7)
            else -> rng.nextInt(5, 10)
        }
        val maxStartL = (25 - 4 * dL).coerceAtLeast(0)
        val startL = rng.nextInt(0, maxStartL + 1)
        val startN = rng.nextInt(1, 12)

        val visible = List(4) { i -> (startL + i * dL) to (startN + i * dN) }
        val expected = (startL + 4 * dL) to (startN + 4 * dN)
        if (expected.first !in 0..25) return null

        val candDistractors = listOf(
            (expected.first + 1).coerceAtMost(25) to expected.second,
            (expected.first - 1).coerceAtLeast(0) to expected.second,
            expected.first to (expected.second + 1),
            expected.first to (expected.second + dN),
            expected.first to (expected.second - 1).coerceAtLeast(1),
            (expected.first + 2).coerceAtMost(25) to (expected.second + 1),
        ).distinct().filter { it != expected }.take(4)
        if (candDistractors.size < 4) return null

        val allPairs = (listOf(expected) + candDistractors).shuffled(rng)
        if (!InductiveVerifier.verifyAlphaNumericSequence(visible, allPairs, expected)) return null

        fun fmt(pair: Pair<Int, Int>): String = "${'A' + pair.first}${pair.second}"

        val seqStr = visible.joinToString(", ") { fmt(it) }
        val stem = "Perhatikan urutan kode data terstruktur berikut: $seqStr, ... Kode berikutnya yang sesuai pola adalah..."
        val options = allPairs.mapIndexed { idx, p ->
            ResolvedOption(
                id = if (p == expected) "ans" else "d$idx",
                text = fmt(p),
                score = if (p == expected) 5 else 0,
            )
        }
        val explanation = "Huruf maju +$dL posisi alfabet dan angka bertambah +$dN setiap langkah, sehingga kode berikutnya adalah ${fmt(expected)}. Cara cepat: pisahkan pola huruf dan pola angka lalu hitung masing-masing secara terpisah."

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.INDUKTIF,
            difficulty = diff,
            stem = stem,
            options = options,
            explanation = explanation,
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }

    private fun gcdLong(a: Long, b: Long): Long {
        var x = kotlin.math.abs(a)
        var y = kotlin.math.abs(b)
        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }
        return x.coerceAtLeast(1L)
    }
}
