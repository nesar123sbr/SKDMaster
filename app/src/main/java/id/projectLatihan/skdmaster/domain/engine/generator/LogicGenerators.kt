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

        repeat(80) {
            val t = triples[rng.nextInt(triples.size)]
            val terms = listOf(t.a, t.b, t.c)

            // Valid classical moods that hold in ALL 256 Venn models WITHOUT existential import
            val mood = rng.nextInt(6)
            val (premises, conclusion, explanationTemplate) = when (mood) {
                0 -> Triple( // Barbara: ALL(0,1), ALL(1,2) => ALL(0,2)
                    listOf(CategoricalStmt(Quantifier.ALL, 0, 1), CategoricalStmt(Quantifier.ALL, 1, 2)),
                    CategoricalStmt(Quantifier.ALL, 0, 2),
                    "Karena seluruh ${t.a} termasuk ${t.b} dan seluruh ${t.b} adalah ${t.c}, maka semua ${t.a} pasti ${t.c}.",
                )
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
                else -> Triple( // Baroco: ALL(1,0), SOME_NOT(2,0) => SOME_NOT(2,1)
                    listOf(CategoricalStmt(Quantifier.ALL, 1, 0), CategoricalStmt(Quantifier.SOME_NOT, 2, 0)),
                    CategoricalStmt(Quantifier.SOME_NOT, 2, 1),
                    "Setiap ${t.b} adalah ${t.a}, sedangkan sebagian ${t.c} bukan ${t.a}, sehingga sebagian ${t.c} pasti bukan ${t.b}.",
                )
            }

            // Build distractor pool from all statements between (0,2), (2,0), (0,1), (2,1)
            val allCandidatePool = buildList {
                for (q in Quantifier.entries) {
                    add(CategoricalStmt(q, 0, 2))
                    add(CategoricalStmt(q, 2, 0))
                    add(CategoricalStmt(q, 2, 1))
                    add(CategoricalStmt(q, 1, 0))
                }
            }.shuffled(rng)

            val models = SyllogismVerifier.validModels(premises)
            if (models.isEmpty()) return@repeat
            if (SyllogismVerifier.dependsOnNonEmptySetAssumption(premises, conclusion)) return@repeat

            val distractors = mutableListOf<CategoricalStmt>()
            val seenTexts = hashSetOf(renderStmt(conclusion, terms))
            for (cand in allCandidatePool) {
                if (distractors.size >= 4) break
                if (models.all { m -> cand.holdsInModel(m) }) continue // must NOT be entailed
                val text = renderStmt(cand, terms)
                if (seenTexts.add(text)) {
                    distractors.add(cand)
                }
            }
            if (distractors.size < 4) return@repeat

            val orderedStmts = (listOf(conclusion) + distractors).shuffled(rng)
            val correctIdx = orderedStmts.indexOf(conclusion)
            if (!SyllogismVerifier.verifyQuestion(premises, orderedStmts, correctIdx)) return@repeat

            val stem = premises.joinToString(" ") { renderStmt(it, terms) } +
                " Simpulan yang paling tepat adalah..."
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
                difficulty = raw.difficulty.coerceIn(1, 3),
                stem = stem,
                options = options,
                explanation = explanationTemplate,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private fun renderStmt(stmt: CategoricalStmt, terms: List<String>): String {
        val s = terms[stmt.subject]
        val p = terms[stmt.predicate]
        return when (stmt.quantifier) {
            Quantifier.ALL -> "Semua $s adalah $p."
            Quantifier.NO -> "Tidak ada $s yang merupakan $p."
            Quantifier.SOME -> "Sebagian $s adalah $p."
            Quantifier.SOME_NOT -> "Sebagian $s bukan merupakan $p."
        }
    }
}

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

        repeat(80) {
            val scenario = scenarios[rng.nextInt(scenarios.size)]
            val pickedNames = namesPool.shuffled(rng).take(5)
            // Ground-truth permutation: entity idx -> hidden order
            val trueOrder = (0 until 5).shuffled(rng).toIntArray()
            val e0 = trueOrder[0]
            val e1 = trueOrder[1]
            val e2 = trueOrder[2]
            val e3 = trueOrder[3]
            val e4 = trueOrder[4]

            // Build varied minimal constraint sets that force a unique (or target-unique) solution
            val pattern = rng.nextInt(3)
            val constraints = when (pattern) {
                0 -> listOf(
                    AnalyticalConstraint.AtPosition(e0, 0),
                    AnalyticalConstraint.AtPosition(e4, 4),
                    AnalyticalConstraint.AdjacentBefore(e2, e3),
                    AnalyticalConstraint.Between(e1, e0, e2),
                )
                1 -> listOf(
                    AnalyticalConstraint.AtPosition(e1, 1),
                    AnalyticalConstraint.AdjacentBefore(e2, e3),
                    AnalyticalConstraint.Before(e0, e1),
                    AnalyticalConstraint.NotAtPosition(e4, 2),
                    AnalyticalConstraint.Before(e3, e4),
                )
                else -> listOf(
                    AnalyticalConstraint.AtPosition(e2, 2),
                    AnalyticalConstraint.AdjacentBefore(e0, e1),
                    AnalyticalConstraint.AdjacentBefore(e3, e4),
                    AnalyticalConstraint.Before(e1, e2),
                )
            }

            // Pick a target position to ask about (prefer one NOT directly given by AtPosition)
            val givenPos = constraints.filterIsInstance<AnalyticalConstraint.AtPosition>().map { it.position }.toSet()
            val askCandidates = (0 until 5).filter { it !in givenPos }
            val askPos = askCandidates[rng.nextInt(askCandidates.size)]
            val expectedEntity = trueOrder[askPos]

            // Brute-force independent verification across all 120 permutations!
            val candidateEntities = (0 until 5).toList()
            if (!AnalyticalVerifier.verifyPositionQuestion(5, constraints, askPos, candidateEntities, expectedEntity)) {
                return@repeat
            }

            val clueSentences = constraints.shuffled(rng).map { c ->
                renderConstraint(c, pickedNames, scenario.slotNames, scenario.beforeVerb, scenario.adjacentBeforeVerb, scenario.atVerb, scenario.notAtVerb)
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
            val explanation = "Dari seluruh syarat diperoleh susunan konsisten tunggal: $orderDesc. Jadi pada $slotLabel adalah ${pickedNames[expectedEntity]}."

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.ANALITIS,
                difficulty = raw.difficulty.coerceIn(1, 3),
                stem = stem,
                options = options,
                explanation = explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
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

        repeat(60) {
            val useAlphaNum = rng.nextBoolean()
            val result = if (useAlphaNum) buildAlphaNum(raw, rng) else buildLinearTable(raw, scenarios, rng)
            if (result != null) return result
        }
        return null
    }

    private fun buildLinearTable(
        raw: RawQuestionJson,
        scenarios: List<id.projectLatihan.skdmaster.domain.engine.InductiveScenario>,
        rng: Random,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val baseUnits = rng.nextInt(1, 6).toLong()
        val stepUnits = rng.nextInt(2, 6).toLong()
        val xs = listOf(1L, 2L, 3L, 4L)
        val points = xs.map { x -> x to (baseUnits + stepUnits * x) * sc.scaleY }
        val targetX = listOf(6L, 7L, 8L)[rng.nextInt(3)]
        val expected = (baseUnits + stepUnits * targetX) * sc.scaleY

        val offsets = listOf(-2L, -1L, 1L, 2L, 3L).shuffled(rng)
        val distractors = linkedSetOf<Long>()
        for (off in offsets) {
            if (distractors.size >= 4) break
            val cand = expected + off * sc.scaleY
            if (cand > 0 && cand != expected) distractors.add(cand)
        }
        if (distractors.size < 4) return null

        val allValues = (listOf(expected) + distractors).shuffled(rng)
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
        val explanation = "Setiap penambahan 1 ${sc.xUnit} bertambah tetap sebesar $stepDisplay. Dari 4 ${sc.xUnit} ke $targetX ${sc.xUnit} bertambah ${targetX - 4} langkah, sehingga nilainya adalah ${fmtY(expected)}."

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.INDUKTIF,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = stem,
            options = options,
            explanation = explanation,
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }

    private fun buildAlphaNum(raw: RawQuestionJson, rng: Random): ResolvedQuestion? {
        val dL = listOf(1, 2, 3)[rng.nextInt(3)]
        val dN = rng.nextInt(2, 6)
        val maxStartL = (25 - 4 * dL).coerceAtLeast(0)
        val startL = rng.nextInt(0, maxStartL + 1)
        val startN = rng.nextInt(1, 10)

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
        val explanation = "Huruf maju +$dL posisi alfabet dan angka bertambah +$dN setiap langkah, sehingga kode berikutnya adalah ${fmt(expected)}."

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.INDUKTIF,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = stem,
            options = options,
            explanation = explanation,
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }
}
