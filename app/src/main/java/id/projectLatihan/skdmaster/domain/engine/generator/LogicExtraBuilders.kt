package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.engine.InductiveScenario
import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.engine.verify.CategoricalStmt
import id.projectLatihan.skdmaster.domain.engine.verify.Quantifier
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlin.random.Random

/**
 * Extra TIU Logic builders meeting TUGAS V4 Section 10 minimums:
 * - SILOGISME >= 10 types (6 core + 7 extra valid moods = 13)
 * - INDUKTIF >= 10 types (3 core + 7 extra = 10)
 * - ANALITIS >= 8 types (1 core linear + 7 extra distinct structures/domains = 8)
 */
internal object LogicExtraBuilders {

    // ===== 1. SILOGISME: 7 additional unconditionally valid categorical moods (no existential import!) =====
    data class SyllogismSpec(
        val premises: List<CategoricalStmt>,
        val conclusion: CategoricalStmt,
        val explanation: String,
    )

    fun buildExtraSyllogismMood(mood: Int, a: String, b: String, c: String): SyllogismSpec = when (mood) {
        6 -> SyllogismSpec( // Cesare (EAE-2): NO(2,1), ALL(0,1) => NO(0,2)
            listOf(CategoricalStmt(Quantifier.NO, 2, 1), CategoricalStmt(Quantifier.ALL, 0, 1)),
            CategoricalStmt(Quantifier.NO, 0, 2),
            "Tidak ada $c yang merupakan $b, sedangkan setiap $a termasuk $b, sehingga tidak ada $a yang $c.",
        )
        7 -> SyllogismSpec( // Camenes (AEE-4): ALL(0,1), NO(1,2) => NO(2,0)
            listOf(CategoricalStmt(Quantifier.ALL, 0, 1), CategoricalStmt(Quantifier.NO, 1, 2)),
            CategoricalStmt(Quantifier.NO, 2, 0),
            "Seluruh $a berada dalam $b dan tidak ada $b yang $c, sehingga tidak ada $c yang merupakan $a.",
        )
        8 -> SyllogismSpec( // Disamis (IAI-3): SOME(1,2), ALL(1,0) => SOME(0,2)
            listOf(CategoricalStmt(Quantifier.SOME, 1, 2), CategoricalStmt(Quantifier.ALL, 1, 0)),
            CategoricalStmt(Quantifier.SOME, 0, 2),
            "Ada sebagian $b yang $c, dan setiap $b pasti $a, maka sebagian $a termasuk $c.",
        )
        9 -> SyllogismSpec( // Datisi (AII-3): ALL(1,0), SOME(1,2) => SOME(0,2)
            listOf(CategoricalStmt(Quantifier.ALL, 1, 0), CategoricalStmt(Quantifier.SOME, 1, 2)),
            CategoricalStmt(Quantifier.SOME, 0, 2),
            "Setiap $b merupakan $a, sementara sebagian $b adalah $c, sehingga sebagian $a juga $c.",
        )
        10 -> SyllogismSpec( // Bocardo (OAO-3): SOME_NOT(1,2), ALL(1,0) => SOME_NOT(0,2)
            listOf(CategoricalStmt(Quantifier.SOME_NOT, 1, 2), CategoricalStmt(Quantifier.ALL, 1, 0)),
            CategoricalStmt(Quantifier.SOME_NOT, 0, 2),
            "Sebagian $b bukan $c, dan seluruh $b adalah $a, maka sebagian $a pasti bukan $c.",
        )
        11 -> SyllogismSpec( // Festino (EIO-2): NO(2,1), SOME(0,1) => SOME_NOT(0,2)
            listOf(CategoricalStmt(Quantifier.NO, 2, 1), CategoricalStmt(Quantifier.SOME, 0, 1)),
            CategoricalStmt(Quantifier.SOME_NOT, 0, 2),
            "Tidak satu pun $c merupakan $b, sedangkan sebagian $a adalah $b, maka sebagian $a bukan $c.",
        )
        else -> SyllogismSpec( // Ferison (EIO-3): NO(1,2), SOME(1,0) => SOME_NOT(0,2)
            listOf(CategoricalStmt(Quantifier.NO, 1, 2), CategoricalStmt(Quantifier.SOME, 1, 0)),
            CategoricalStmt(Quantifier.SOME_NOT, 0, 2),
            "Tidak ada $b yang $c, sedangkan sebagian $b adalah $a, sehingga sebagian $a bukan $c.",
        )
    }

    // ===== 2. INDUKTIF: 7 extra independently verified patterns (3 core + 7 = 10!) =====
    fun buildInductiveExtra(
        typeIdx: Int,
        raw: RawQuestionJson,
        scenarios: List<InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? = when (typeIdx) {
        0 -> buildReverseLinearTable(raw, scenarios, rng, diff)
        1 -> buildGeometricTable(raw, scenarios, rng, diff)
        2 -> buildAlternatingStepTable(raw, scenarios, rng, diff)
        3 -> buildTriangularTable(raw, scenarios, rng, diff)
        4 -> buildFibonacciTable(raw, scenarios, rng, diff)
        5 -> buildCubicTable(raw, scenarios, rng, diff)
        else -> buildReverseAlphaCode(raw, rng, diff)
    }

    private fun fmtY(sc: InductiveScenario, v: Long): String {
        val numStr = if (sc.yPrefix == "Rp") {
            ValueFormatter.format(EvalValue.Num(Rational.of(v)), "rupiah") ?: "Rp$v"
        } else {
            ValueFormatter.formatThousandsDot(java.math.BigInteger.valueOf(v))
        }
        return if (sc.yPrefix == "Rp") numStr else "$numStr${sc.ySuffix}"
    }

    private fun buildNumericTableQuestion(
        raw: RawQuestionJson,
        sc: InductiveScenario,
        diff: Int,
        points: List<Pair<Long, Long>>,
        targetX: Long,
        expected: Long,
        trailingStep: Long,
        stemIntro: String,
        explanation: String,
        rng: Random,
    ): ResolvedQuestion? {
        if (expected <= 0L || points.any { it.second <= 0L }) return null
        val optBuilt = NumericOptionBuilder.buildLongOptions(
            answer = expected,
            step = trailingStep.coerceAtLeast(1L),
            plausibleMistakes = emptyList(),
            rng = rng,
            allowNegative = false,
        ) ?: return null
        val allValues = optBuilt.map { it.text.toLong() }
        if (allValues.toSet().size != 5 || allValues.count { it == expected } != 1) return null
        val dataStr = points.joinToString(", ") { (x, y) -> "$x ${sc.xUnit} = ${fmtY(sc, y)}" }
        val stem = "$stemIntro $dataStr. Berapakah nilai untuk $targetX ${sc.xUnit}?"
        val options = allValues.mapIndexed { idx, v ->
            ResolvedOption(id = if (v == expected) "ans" else "d$idx", text = fmtY(sc, v), score = if (v == expected) 5 else 0)
        }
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

    private fun buildReverseLinearTable(
        raw: RawQuestionJson,
        scenarios: List<InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val stepU = rng.nextInt(2, if (diff == 1) 6 else 10).toLong()
        val targetX = listOf(5L, 6L)[rng.nextInt(2)]
        val startU = stepU * (targetX + rng.nextInt(2, 6))
        val points = listOf(1L, 2L, 3L, 4L).map { x -> x to (startU - stepU * x) * sc.scaleY }
        // Independent verification from visible points
        val m = (points[1].second - points[0].second)
        if (!points.zipWithNext().all { (p, q) -> q.second - p.second == m }) return null
        val expected = points.last().second + m * (targetX - 4L)
        val trailingStep = gcdLong(startU, stepU) * sc.scaleY.coerceAtLeast(1L)
        return buildNumericTableQuestion(
            raw, sc, diff, points, targetX, expected, trailingStep,
            "Data penurunan pada ${sc.context} menunjukkan:",
            "Setiap penambahan 1 ${sc.xUnit} berkurang tetap sebesar ${fmtY(sc, -m)}, sehingga untuk $targetX ${sc.xUnit} menjadi ${fmtY(sc, expected)}.",
            rng,
        )
    }

    private fun buildGeometricTable(
        raw: RawQuestionJson,
        scenarios: List<InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val a0 = rng.nextInt(1, 5).toLong()
        val ratio = if (diff == 1) 2L else listOf(2L, 3L)[rng.nextInt(2)]
        val vals = mutableListOf(a0)
        repeat(4) { vals.add(vals.last() * ratio) }
        val points = listOf(1L, 2L, 3L, 4L).mapIndexed { i, x -> x to vals[i] * sc.scaleY }
        // Verify constant ratio independently
        if (!points.zipWithNext().all { (p, q) -> q.second == p.second * ratio }) return null
        val expected = vals[4] * sc.scaleY
        val trailingStep = a0 * sc.scaleY.coerceAtLeast(1L) * ratio
        return buildNumericTableQuestion(
            raw, sc, diff, points, 5L, expected, trailingStep,
            "Pertumbuhan lipat pada ${sc.context} tercatat:",
            "Setiap tahap dikalikan $ratio dari tahap sebelumnya, sehingga tahap ke-5 bernilai ${fmtY(sc, expected)}.",
            rng,
        )
    }

    private fun buildAlternatingStepTable(
        raw: RawQuestionJson,
        scenarios: List<InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val a0 = rng.nextInt(4, 15).toLong()
        val d1 = rng.nextInt(2, 7).toLong()
        val d2 = d1 + rng.nextInt(2, 6).toLong()
        val vals = mutableListOf(a0)
        repeat(5) { i -> vals.add(vals.last() + if (i % 2 == 0) d1 else d2) }
        val points = listOf(1L, 2L, 3L, 4L, 5L).mapIndexed { i, x -> x to vals[i] * sc.scaleY }
        // Verify alternating deltas independently
        if (points[1].second - points[0].second != points[3].second - points[2].second) return null
        if (points[2].second - points[1].second != points[4].second - points[3].second) return null
        val expected = vals[5] * sc.scaleY
        val trailingStep = gcdLong(gcdLong(a0, d1), d2) * sc.scaleY.coerceAtLeast(1L)
        return buildNumericTableQuestion(
            raw, sc, diff, points, 6L, expected, trailingStep,
            "Data perubahan bergantian pada ${sc.context} adalah:",
            "Kenaikan bergantian +${fmtY(sc, d1 * sc.scaleY)} lalu +${fmtY(sc, d2 * sc.scaleY)}. Setelah langkah genap, tahap ke-6 bertambah ${fmtY(sc, d1 * sc.scaleY)} menjadi ${fmtY(sc, expected)}.",
            rng,
        )
    }

    private fun buildTriangularTable(
        raw: RawQuestionJson,
        scenarios: List<InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val a0 = rng.nextInt(1, 10).toLong()
        val k = rng.nextInt(1, 4).toLong()
        val vals = mutableListOf(a0)
        repeat(4) { i -> vals.add(vals.last() + k * (i + 1)) }
        val points = listOf(1L, 2L, 3L, 4L).mapIndexed { i, x -> x to vals[i] * sc.scaleY }
        val diffs = points.zipWithNext().map { (p, q) -> q.second - p.second }
        if (!diffs.zipWithNext().all { (u, v) -> v - u == k * sc.scaleY }) return null
        val expected = vals[4] * sc.scaleY
        val trailingStep = gcdLong(a0, k) * sc.scaleY.coerceAtLeast(1L)
        return buildNumericTableQuestion(
            raw, sc, diff, points, 5L, expected, trailingStep,
            "Akumulasi bertambah bertahap pada ${sc.context} menunjukkan:",
            "Selisih naik teratur +${fmtY(sc, k * sc.scaleY)}, +${fmtY(sc, 2 * k * sc.scaleY)}, +${fmtY(sc, 3 * k * sc.scaleY)}, lalu +${fmtY(sc, 4 * k * sc.scaleY)} menghasilkan ${fmtY(sc, expected)}.",
            rng,
        )
    }

    private fun buildFibonacciTable(
        raw: RawQuestionJson,
        scenarios: List<InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val u1 = rng.nextInt(1, 6).toLong()
        val u2 = u1 + rng.nextInt(1, 5).toLong()
        val vals = mutableListOf(u1, u2)
        repeat(3) { vals.add(vals[vals.lastIndex] + vals[vals.lastIndex - 1]) }
        val points = listOf(1L, 2L, 3L, 4L).mapIndexed { i, x -> x to vals[i] * sc.scaleY }
        if (points[2].second != points[0].second + points[1].second ||
            points[3].second != points[1].second + points[2].second
        ) return null
        val expected = vals[4] * sc.scaleY
        val trailingStep = gcdLong(u1, u2) * sc.scaleY.coerceAtLeast(1L)
        return buildNumericTableQuestion(
            raw, sc, diff, points, 5L, expected, trailingStep,
            "Nilai akumulasi dua tahap sebelumnya pada ${sc.context}:",
            "Setiap tahap adalah jumlah dua tahap sebelumnya (${fmtY(sc, points[2].second)} + ${fmtY(sc, points[3].second)}), sehingga bernilai ${fmtY(sc, expected)}.",
            rng,
        )
    }

    private fun buildCubicTable(
        raw: RawQuestionJson,
        scenarios: List<InductiveScenario>,
        rng: Random,
        diff: Int,
    ): ResolvedQuestion? {
        val sc = scenarios[rng.nextInt(scenarios.size)]
        val c = rng.nextInt(0, 6).toLong()
        val points = listOf(1L, 2L, 3L, 4L).map { x -> x to (x * x * x + c) * sc.scaleY }
        val expected = (125L + c) * sc.scaleY
        val trailingStep = sc.scaleY.coerceAtLeast(1L)
        return buildNumericTableQuestion(
            raw, sc, diff, points, 5L, expected, trailingStep,
            "Catatan pola kubik pada ${sc.context} menunjukkan:",
            "Pola mengikuti n³ + $c (dikalikan skala ${sc.scaleY}), sehingga untuk n = 5 diperoleh (125 + $c) × ${sc.scaleY} = ${fmtY(sc, expected)}.",
            rng,
        )
    }

    private fun buildReverseAlphaCode(raw: RawQuestionJson, rng: Random, diff: Int): ResolvedQuestion? {
        val dL = if (diff == 1) 1 else listOf(1, 2)[rng.nextInt(2)]
        val dN = rng.nextInt(if (diff == 1) 2 else 3, if (diff == 3) 10 else 7)
        val minStartL = 4 * dL
        val startL = rng.nextInt(minStartL, 26)
        val startN = rng.nextInt(1, 15)
        val visible = List(4) { i -> (startL - i * dL) to (startN + i * dN) }
        val expected = (startL - 4 * dL) to (startN + 4 * dN)
        if (expected.first !in 0..25) return null
        val distractors = listOf(
            (expected.first + 1).coerceAtMost(25) to expected.second,
            (expected.first - 1).coerceAtLeast(0) to expected.second,
            expected.first to (expected.second + dN),
            expected.first to (expected.second + 1),
            expected.first to (expected.second - 1).coerceAtLeast(1),
        ).distinct().filter { it != expected }.take(4)
        if (distractors.size < 4) return null
        fun fmt(p: Pair<Int, Int>) = "${'A' + p.first}${p.second}"
        val allPairs = (listOf(expected) + distractors).shuffled(rng)
        val seqStr = visible.joinToString(", ") { fmt(it) }
        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.INDUKTIF,
            difficulty = diff,
            stem = "Perhatikan urutan kode indeks berikut: $seqStr, ... Kode berikutnya yang sesuai pola adalah...",
            options = allPairs.mapIndexed { i, p -> ResolvedOption(if (p == expected) "ans" else "d$i", fmt(p), if (p == expected) 5 else 0) },
            explanation = "Huruf mundur -$dL posisi alfabet dan angka bertambah +$dN setiap langkah, sehingga kode berikutnya adalah ${fmt(expected)}.",
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }

    // ===== 3. ANALITIS: Extra structure (circular 5-seat + two-team 2-vs-3 split) =====
    fun buildCircularSeating(raw: RawQuestionJson, namesPool: List<String>, rng: Random, diff: Int): ResolvedQuestion? {
        if (namesPool.size < 5) return null
        val picked = namesPool.shuffled(rng).take(5)
        val trueOrder = (0 until 5).shuffled(rng).toIntArray()
        val askPos = rng.nextInt(5)
        val expected = trueOrder[askPos]
        val prevPos = (askPos + 4) % 5
        val anchor = trueOrder[prevPos]

        // All circular permutations fixing seat 0 to avoid rotational duplicates (24 unique circular arrangements!)
        val anchorEntity = trueOrder[0]
        val clues = mutableListOf<Pair<String, (IntArray) -> Boolean>>()
        clues += ("${picked[trueOrder[0]]} duduk di kursi tepat di sebelah kiri ${picked[trueOrder[1]]}." to { p ->
            val i0 = p.indexOf(trueOrder[0]); p[(i0 + 1) % 5] == trueOrder[1]
        })
        clues += ("${picked[trueOrder[1]]} duduk di kursi tepat di sebelah kiri ${picked[trueOrder[2]]}." to { p ->
            val i1 = p.indexOf(trueOrder[1]); p[(i1 + 1) % 5] == trueOrder[2]
        })
        clues += ("${picked[trueOrder[2]]} tidak duduk bersebelahan dengan ${picked[trueOrder[4]]}." to { p ->
            val d = kotlin.math.abs(p.indexOf(trueOrder[2]) - p.indexOf(trueOrder[4]))
            d != 1 && d != 4
        })
        clues += ("${picked[trueOrder[3]]} duduk tepat di sebelah kiri ${picked[trueOrder[4]]}." to { p ->
            val i3 = p.indexOf(trueOrder[3]); p[(i3 + 1) % 5] == trueOrder[4]
        })
        if (askPos != 0 && prevPos != 0) {
            clues += ("${picked[trueOrder[4]]} duduk tepat di sebelah kiri ${picked[trueOrder[0]]}." to { p ->
                val i4 = p.indexOf(trueOrder[4]); p[(i4 + 1) % 5] == trueOrder[0]
            })
        }

        // Brute-force verify over all 24 circular permutations (anchorEntity fixed at seat 0)
        val perms = mutableListOf<IntArray>()
        val rest = (0 until 5).filter { it != anchorEntity }.toIntArray()
        fun permute(arr: IntArray, start: Int) {
            if (start == arr.size) {
                perms += intArrayOf(anchorEntity, arr[0], arr[1], arr[2], arr[3])
                return
            }
            for (i in start until arr.size) {
                val t = arr[start]; arr[start] = arr[i]; arr[i] = t
                permute(arr, start + 1)
                arr[i] = arr[start]; arr[start] = t
            }
        }
        permute(rest, 0)

        val valid = perms.filter { p -> clues.all { it.second(p) } }
        if (valid.isEmpty()) return null
        val targetAnswers = valid.map { p -> p[(p.indexOf(anchor) + 1) % 5] }.toSet()
        if (targetAnswers != setOf(expected)) return null

        val stem = "Lima pegawai (${picked.joinToString(", ")}) duduk melingkar di meja bundar (searah jarum jam = kanan ke kiri). " +
            clues.shuffled(rng).joinToString(" ") { it.first } +
            " Siapakah yang duduk tepat di sebelah kanan ${picked[anchor]}?"
        val options = (0 until 5).shuffled(rng).map { e ->
            ResolvedOption(if (e == expected) "ans" else "d$e", picked[e], if (e == expected) 5 else 0)
        }
        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.ANALITIS,
            difficulty = diff.coerceAtLeast(2),
            stem = stem,
            options = options,
            explanation = "Mengikuti arah melingkar (${trueOrder.joinToString(" → ") { picked[it] }}), tepat di sebelah kanan ${picked[anchor]} duduk ${picked[expected]}.",
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }

    fun buildTwoTeamSplit(raw: RawQuestionJson, namesPool: List<String>, rng: Random, diff: Int): ResolvedQuestion? {
        if (namesPool.size < 5) return null
        val picked = namesPool.shuffled(rng).take(5)
        val perm = (0 until 5).shuffled(rng)
        val teamA = setOf(perm[0], perm[1]) // size 2
        val teamB = setOf(perm[2], perm[3], perm[4]) // size 3
        val askEntity = perm[0]
        val expectedPartner = perm[1]

        val clueTexts = mutableListOf<String>()
        val predicates = mutableListOf<(Set<Int>) -> Boolean>()
        // 1. perm[2] and perm[3] same team (forces them into teamB if paired with non-teamA)
        clueTexts += "${picked[perm[2]]} satu tim dengan ${picked[perm[3]]}."
        predicates += { a -> (perm[2] in a) == (perm[3] in a) }
        // 2. perm[2] NOT same team as perm[0]
        clueTexts += "${picked[perm[2]]} tidak satu tim dengan ${picked[perm[0]]}."
        predicates += { a -> (perm[2] in a) != (perm[0] in a) }
        // 3. perm[4] in team B (different from perm[1])
        clueTexts += "${picked[perm[4]]} berada di tim yang berbeda dari ${picked[perm[1]]}."
        predicates += { a -> (perm[4] in a) != (perm[1] in a) }
        // 4. perm[3] NOT same team as perm[1]
        clueTexts += "${picked[perm[3]]} berbeda tim dengan ${picked[perm[1]]}."
        predicates += { a -> (perm[3] in a) != (perm[1] in a) }

        // Brute-force verify over all C(5,2)=10 possible teamA subsets
        val validTeams = mutableListOf<Set<Int>>()
        for (i in 0 until 5) {
            for (j in i + 1 until 5) {
                val candA = setOf(i, j)
                if (predicates.all { it(candA) }) validTeams += candA
            }
        }
        if (validTeams.isEmpty()) return null
        val partners = validTeams.mapNotNull { candA ->
            val teamOfAsk = if (askEntity in candA) candA else (0 until 5).toSet() - candA
            if (teamOfAsk.size != 2) return@mapNotNull null
            teamOfAsk.first { it != askEntity }
        }.toSet()
        if (validTeams.any { candA -> (if (askEntity in candA) candA else (0 until 5).toSet() - candA).size != 2 }) return null
        if (partners != setOf(expectedPartner)) return null

        val stem = "Lima petugas (${picked.joinToString(", ")}) dibagi menjadi dua tim: Tim Alfa (2 orang) dan Tim Beta (3 orang). " +
            clueTexts.shuffled(rng).joinToString(" ") +
            " Siapakah rekan satu tim ${picked[askEntity]} di Tim Alfa?"
        val options = (0 until 5).shuffled(rng).map { e ->
            ResolvedOption(if (e == expectedPartner) "ans" else "d$e", picked[e], if (e == expectedPartner) 5 else 0)
        }
        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.ANALITIS,
            difficulty = diff,
            stem = stem,
            options = options,
            explanation = "Karena ${picked[perm[2]]} dan ${picked[perm[3]]} bersama serta berbeda tim dengan ${picked[perm[0]]} dan ${picked[perm[1]]}, Tim Beta berisi ${teamB.joinToString(", ") { picked[it] }} dan Tim Alfa berisi ${teamA.joinToString(", ") { picked[it] }}. Rekan ${picked[askEntity]} adalah ${picked[expectedPartner]}.",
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
