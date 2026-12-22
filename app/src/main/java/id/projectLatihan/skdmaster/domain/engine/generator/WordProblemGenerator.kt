package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.PoolProvider
import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.ExprEvaluator
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random

/**
 * Dynamic word-problem generator covering 11 distinct SKD TIU word-problem families
 * (3 core + 8 V2 Tahap 3 types: saling_susul, campuran, untung_rugi, bunga_tunggal,
 * rata_rata_gabungan, peluang, himpunan, pipa_kran).
 * Every single instance is independently recomputed with exact Rational math via [ExprEvaluator].
 */
class WordProblemGenerator(
    private val randomProvider: RandomProvider,
    private val poolProvider: PoolProvider,
) : QuestionGenerator {
    override val name: String = "numeric.word_problem"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        val names = poolProvider.getPool("names").ifEmpty { listOf("Adi", "Bima", "Citra", "Dina") }
        val items = poolProvider.getPool("items").ifEmpty { listOf("buku catatan", "map arsip") }
        val tasks = poolProvider.getPool("tasks").ifEmpty { listOf("renovasi ruang arsip") }
        val forcedType = raw.config?.get("type")?.jsonPrimitive?.content

        val poolByDifficulty = when (diff) {
            1 -> listOf("diskon", "untung_rugi", "bunga_tunggal", "rata_rata_gabungan", "peluang")
            2 -> listOf("pekerja", "usia", "saling_susul", "campuran", "himpunan", "peluang", "untung_rugi")
            else -> listOf("saling_susul", "campuran", "bunga_tunggal", "rata_rata_gabungan", "himpunan", "pipa_kran", "pekerja")
        }

        repeat(60) {
            val chosenType = forcedType ?: poolByDifficulty[rng.nextInt(poolByDifficulty.size)]
            val built = when (chosenType) {
                "pekerja" -> buildInverseWorkers(rng, tasks, diff)
                "diskon" -> buildDiscountPrice(rng, items, diff)
                "usia" -> buildAgeRatio(rng, names, diff)
                "saling_susul" -> buildCatchUp(rng, names, diff)
                "campuran" -> buildMixture(rng, diff)
                "untung_rugi" -> buildProfitLoss(rng, items, diff)
                "bunga_tunggal" -> buildSimpleInterest(rng, names, diff)
                "rata_rata_gabungan" -> buildCombinedAverage(rng, diff)
                "peluang" -> buildProbability(rng, diff)
                "himpunan" -> buildSetVenn(rng, diff)
                "pipa_kran" -> buildPipes(rng, diff)
                else -> buildInverseWorkers(rng, tasks, diff)
            } ?: return@repeat

            val verifiedVal = runCatching { ExprEvaluator.evalRational(built.verifyExpr) }.getOrNull() ?: return@repeat
            val expectedText = ValueFormatter.format(EvalValue.Num(verifiedVal), built.format)
                ?.let { if (built.unit.isBlank()) it else "$it ${built.unit}" } ?: return@repeat

            val match = built.options.filter { it.text == expectedText }
            if (match.size != 1 || match.first().score != 5 || built.options.map { it.text }.toSet().size != 5) {
                return@repeat
            }

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.SOAL_CERITA,
                difficulty = diff,
                stem = built.stem,
                options = built.options,
                explanation = built.explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class BuiltWord(
        val stem: String,
        val verifyExpr: String,
        val format: String,
        val unit: String,
        val options: List<ResolvedOption>,
        val explanation: String,
    )

    private fun buildInverseWorkers(rng: Random, tasks: List<String>, diff: Int): BuiltWord? {
        // Parametric exact integer solution: w1 = k*a, d1 = m*b, d2 = m*a -> ans = k*b
        val a = rng.nextInt(2, 7)
        val b = rng.nextInt(2, 9)
        if (a == b) return null
        val k = rng.nextInt(2, if (diff == 3) 9 else 6)
        val m = rng.nextInt(2, if (diff == 3) 8 else 5)
        val w1 = k * a
        val d1 = m * b
        val d2 = m * a
        val ans = k * b
        val task = tasks[rng.nextInt(tasks.size)]
        val opts = buildIntOptions(ans, "orang", listOf(ans - 2, ans + 2, ans + 4, ans - 1, ans + 1, w1 + 2), rng) ?: return null
        return BuiltWord(
            stem = "Pekerjaan $task dapat diselesaikan oleh $w1 pekerja dalam $d1 hari. Jika pekerjaan harus selesai dalam $d2 hari dengan kemampuan kerja yang sama, berapa jumlah pekerja yang dibutuhkan?",
            verifyExpr = "($w1 * $d1) / $d2",
            format = "int",
            unit = "orang",
            options = opts,
            explanation = "Perbandingan berbalik nilai: $w1 × $d1 = n × $d2, sehingga n = ${w1 * d1} / $d2 = $ans orang.",
        )
    }

    private fun buildDiscountPrice(rng: Random, items: List<String>, diff: Int): BuiltWord? {
        val item = items[rng.nextInt(items.size)]
        val price = rng.nextInt(5, 45) * 10_000
        val disc = listOf(10, 15, 20, 25, 30, 35, 40)[rng.nextInt(7)]
        if (diff == 3) {
            val disc2 = listOf(10, 20)[rng.nextInt(2)]
            val pay = price * (100 - disc) * (100 - disc2) / 10_000
            val pFmt = fmtRupiah(price) ?: return null
            val payFmt = fmtRupiah(pay) ?: return null
            val opts = buildRupiahOptions(pay, listOf(pay + 5_000, pay - 5_000, pay + 10_000, price * (100 - disc - disc2) / 100), rng) ?: return null
            return BuiltWord(
                stem = "Sebuah $item berharga $pFmt mendapat diskon bertingkat $disc% + $disc2%. Berapakah harga akhir yang harus dibayar?",
                verifyExpr = "$price * (100 - $disc) * (100 - $disc2) / 10000",
                format = "rupiah",
                unit = "",
                options = opts,
                explanation = "Setelah diskon $disc% menjadi ${fmtRupiah(price * (100 - disc) / 100)}, lalu didiskon lagi $disc2% menjadi $payFmt.",
            )
        }
        val pay = price * (100 - disc) / 100
        val pFmt = fmtRupiah(price) ?: return null
        val payFmt = fmtRupiah(pay) ?: return null
        val opts = buildRupiahOptions(pay, listOf(pay - 10_000, pay - 5_000, pay + 5_000, pay + 10_000, price - pay), rng) ?: return null
        return BuiltWord(
            stem = "Sebuah $item berharga $pFmt dijual dengan diskon $disc%. Berapakah harga yang harus dibayar setelah diskon?",
            verifyExpr = "$price * (100 - $disc) / 100",
            format = "rupiah",
            unit = "",
            options = opts,
            explanation = "Harga bayar = ${100 - disc}% × $pFmt = $payFmt.",
        )
    }

    private fun buildAgeRatio(rng: Random, names: List<String>, diff: Int): BuiltWord? {
        val (n1, n2) = pickTwoNames(names, rng)
        val r1 = rng.nextInt(2, 7)
        val r2 = r1 + rng.nextInt(1, 5)
        val unitVal = rng.nextInt(3, 12)
        val total = (r1 + r2) * unitVal
        val futureAdd = if (diff == 3) rng.nextInt(2, 7) else 0
        val ans = r2 * unitVal + futureAdd
        val opts = buildIntOptions(ans, "tahun", listOf(r1 * unitVal + futureAdd, ans + unitVal, ans - unitVal, ans + 2, ans - 2), rng) ?: return null
        val stem = if (futureAdd > 0) {
            "Perbandingan usia $n1 dan $n2 saat ini adalah $r1 : $r2. Jika jumlah usia mereka saat ini $total tahun, berapakah usia $n2 $futureAdd tahun lagi?"
        } else {
            "Perbandingan usia $n1 dan $n2 adalah $r1 : $r2. Jika jumlah usia mereka berdua adalah $total tahun, berapakah usia $n2?"
        }
        val expr = if (futureAdd > 0) "$total * $r2 / ($r1 + $r2) + $futureAdd" else "$total * $r2 / ($r1 + $r2)"
        val expl = "Usia $n2 saat ini = ($r2 / ${r1 + r2}) × $total = ${r2 * unitVal} tahun" +
            if (futureAdd > 0) ", sehingga $futureAdd tahun lagi menjadi $ans tahun." else "."
        return BuiltWord(stem, expr, "int", "tahun", opts, expl)
    }

    /** 1. Saling susul */
    private fun buildCatchUp(rng: Random, names: List<String>, diff: Int): BuiltWord? {
        val (n1, n2) = pickTwoNames(names, rng)
        val gapMin = listOf(30, 45, 60, 90, 120)[rng.nextInt(5)]
        val dv = listOf(8, 10, 12, 15, 16, 20, 24, 25, 30)[rng.nextInt(9)]
        val tCatchHours = rng.nextInt(2, if (diff == 3) 6 else 5)
        // v1 * (gapMin/60) = dv * tCatchHours -> v1 = dv * tCatchHours * 60 / gapMin
        val num = dv * tCatchHours * 60
        if (num % gapMin != 0) return null
        val v1 = num / gapMin
        val v2 = v1 + dv
        if (v1 !in 20..85 || v2 !in 32..120) return null
        val startHour = rng.nextInt(6, 11)
        val startMinOffset = if (rng.nextBoolean()) 30 else 0
        val n1StartMin = startHour * 60 + startMinOffset
        val n2StartMin = n1StartMin + gapMin
        val catchMin = n2StartMin + tCatchHours * 60
        val startClock = fmtClock(n1StartMin) ?: return null
        val n2Clock = fmtClock(n2StartMin) ?: return null
        val catchClock = fmtClock(catchMin) ?: return null
        val opts = buildClockOptions(catchMin, listOf(catchMin - 30, catchMin + 30, catchMin + 60, catchMin - 60, n1StartMin + tCatchHours * 60), rng) ?: return null
        return BuiltWord(
            stem = "Pukul $startClock, $n1 berangkat mengendarai motor dengan kecepatan $v1 km/jam. Pukul $n2Clock, $n2 menyusul dari tempat dan rute yang sama dengan kecepatan $v2 km/jam. Pukul berapa $n2 berhasil menyusul $n1?",
            verifyExpr = "$n2StartMin + ($v1 * $gapMin) / ($v2 - $v1)",
            format = "clock",
            unit = "",
            options = opts,
            explanation = "Jarak awal saat $n2 berangkat = $v1 × ($gapMin/60) km. Waktu susul = selisih jarak / ($v2 - $v1) = $tCatchHours jam setelah pukul $n2Clock, yaitu pukul $catchClock.",
        )
    }

    /** 2. Campuran (weighted average price/kg) */
    private fun buildMixture(rng: Random, diff: Int): BuiltWord? {
        val m1 = rng.nextInt(2, if (diff == 3) 12 else 8)
        val m2 = rng.nextInt(2, if (diff == 3) 12 else 8)
        if (m1 == m2) return null
        val totalM = m1 + m2
        val basePrice = rng.nextInt(8, 22) * 1_000
        val stepK = rng.nextInt(1, 6) * 500
        val p1 = basePrice
        val p2 = basePrice + stepK * totalM
        // Exact integer avg = (m1*p1 + m2*p2)/(m1+m2) = basePrice + m2 * stepK
        val ans = basePrice + m2 * stepK
        val p1Fmt = fmtRupiah(p1) ?: return null
        val p2Fmt = fmtRupiah(p2) ?: return null
        val ansFmt = fmtRupiah(ans) ?: return null
        val opts = buildRupiahOptions(ans, listOf((p1 + p2) / 2, ans + 500, ans - 500, ans + 1_000, ans - 1_000, basePrice + m1 * stepK), rng) ?: return null
        return BuiltWord(
            stem = "Seorang pedagang mencampur $m1 kg beras jenis A seharga $p1Fmt/kg dengan $m2 kg beras jenis B seharga $p2Fmt/kg. Berapakah harga rata-rata campuran beras tersebut per kg?",
            verifyExpr = "($m1 * $p1 + $m2 * $p2) / ($m1 + $m2)",
            format = "rupiah",
            unit = "",
            options = opts,
            explanation = "Total nilai = ($m1 × $p1Fmt) + ($m2 × $p2Fmt), dibagi total berat $totalM kg menghasilkan $ansFmt per kg.",
        )
    }

    /** 3. Untung-rugi */
    private fun buildProfitLoss(rng: Random, items: List<String>, diff: Int): BuiltWord? {
        val item = items[rng.nextInt(items.size)]
        val beli = rng.nextInt(6, 50) * 10_000
        val pct = listOf(10, 15, 20, 25, 30, 40)[rng.nextInt(6)]
        val isProfit = rng.nextBoolean()
        val jual = if (isProfit) beli * (100 + pct) / 100 else beli * (100 - pct) / 100
        val label = if (isProfit) "keuntungan" else "kerugian"
        val beliFmt = fmtRupiah(beli) ?: return null
        val jualFmt = fmtRupiah(jual) ?: return null

        if (diff == 3) {
            // Find original buy price from selling price!
            val opts = buildRupiahOptions(beli, listOf(beli + 10_000, beli - 10_000, beli + 20_000, beli - 20_000, jual), rng) ?: return null
            val denom = if (isProfit) 100 + pct else 100 - pct
            return BuiltWord(
                stem = "Sebuah $item terjual dengan harga $jualFmt dan menghasilkan $label sebesar $pct% dari harga beli. Berapakah harga beli semula?",
                verifyExpr = "$jual * 100 / $denom",
                format = "rupiah",
                unit = "",
                options = opts,
                explanation = "Harga jual = $denom% dari harga beli, sehingga harga beli = ($jualFmt × 100) / $denom = $beliFmt.",
            )
        }
        val opts = buildRupiahOptions(jual, listOf(jual + 5_000, jual - 5_000, jual + 10_000, jual - 10_000, beli * pct / 100), rng) ?: return null
        val expr = if (isProfit) "$beli * (100 + $pct) / 100" else "$beli * (100 - $pct) / 100"
        return BuiltWord(
            stem = "Pedagang membeli $item seharga $beliFmt lalu menjualnya dengan $label $pct%. Berapakah harga jual $item tersebut?",
            verifyExpr = expr,
            format = "rupiah",
            unit = "",
            options = opts,
            explanation = "Harga jual = (${if (isProfit) "100% + $pct%" else "100% - $pct%"}) × $beliFmt = $jualFmt.",
        )
    }

    /** 4. Bunga tunggal */
    private fun buildSimpleInterest(rng: Random, names: List<String>, diff: Int): BuiltWord? {
        val name = names[rng.nextInt(names.size)]
        val principal = rng.nextInt(5, 40) * 200_000 // Rp1.000.000 .. Rp7.800.000
        val rate = listOf(6, 8, 9, 10, 12, 15, 18)[rng.nextInt(7)]
        val months = listOf(4, 6, 8, 9, 10, 12, 15, 18)[rng.nextInt(8)]
        if ((principal.toLong() * rate * months) % 1200L != 0L) return null
        val interest = (principal.toLong() * rate * months / 1200L).toInt()
        val askTotal = diff >= 2 && rng.nextBoolean()
        val ans = if (askTotal) principal + interest else interest
        val pFmt = fmtRupiah(principal) ?: return null
        val ansFmt = fmtRupiah(ans) ?: return null
        val opts = buildRupiahOptions(ans, listOf(ans + 20_000, ans - 20_000, ans + 50_000, ans - 50_000, ans + 10_000), rng) ?: return null
        val stem = if (askTotal) {
            "$name menabung sebesar $pFmt di koperasi dengan bunga tunggal $rate% per tahun. Berapakah jumlah seluruh tabungan $name setelah $months bulan?"
        } else {
            "$name menabung sebesar $pFmt dengan bunga tunggal $rate% per tahun. Berapakah besar bunga yang diperoleh setelah $months bulan?"
        }
        val expr = if (askTotal) "$principal + ($principal * $rate * $months) / 1200" else "($principal * $rate * $months) / 1200"
        val expl = "Bunga = $pFmt × $rate% × ($months/12) = ${fmtRupiah(interest)}" +
            if (askTotal) ", sehingga total tabungan = $pFmt + ${fmtRupiah(interest)} = $ansFmt." else "."
        return BuiltWord(stem, expr, "rupiah", "", opts, expl)
    }

    /** 5. Rata-rata gabungan */
    private fun buildCombinedAverage(rng: Random, diff: Int): BuiltWord? {
        val k = rng.nextInt(2, 7)
        val n1 = k * rng.nextInt(2, 6)
        val n2 = k * rng.nextInt(1, 5)
        if (n1 == n2) return null
        val totalN = n1 + n2
        val baseAvg = rng.nextInt(60, 82)
        val step = rng.nextInt(1, 4)
        // Choose x2 = x1 + step * totalN / gcd(n2, totalN) -> exact integer combined average!
        val g = gcdInt(n2, totalN)
        val jump = step * (totalN / g)
        if (baseAvg + jump > 98) return null
        val x1 = baseAvg
        val x2 = baseAvg + jump
        val avg = (n1 * x1 + n2 * x2) / totalN
        if (diff == 3) {
            val opts = buildIntOptions(x2, "", listOf(x2 + 2, x2 - 2, x2 + 4, avg, x1 + 4), rng) ?: return null
            return BuiltWord(
                stem = "Nilai rata-rata $n1 peserta kelas A adalah $x1. Ketika digabung dengan $n2 peserta kelas B, rata-rata seluruh peserta menjadi $avg. Berapakah nilai rata-rata kelas B?",
                verifyExpr = "($avg * ($n1 + $n2) - $n1 * $x1) / $n2",
                format = "int",
                unit = "",
                options = opts,
                explanation = "Jumlah nilai total = $avg × $totalN = ${avg * totalN}. Jumlah nilai kelas B = ${avg * totalN} - ($n1 × $x1) = ${n2 * x2}, sehingga rata-rata kelas B = $x2.",
            )
        }
        val opts = buildIntOptions(avg, "", listOf((x1 + x2) / 2, avg + 1, avg - 1, avg + 2, avg - 2, avg + 3), rng) ?: return null
        return BuiltWord(
            stem = "Rata-rata nilai $n1 peserta sesi pagi adalah $x1, sedangkan rata-rata nilai $n2 peserta sesi siang adalah $x2. Berapakah nilai rata-rata gabungan seluruh peserta?",
            verifyExpr = "($n1 * $x1 + $n2 * $x2) / ($n1 + $n2)",
            format = "int",
            unit = "",
            options = opts,
            explanation = "Rata-rata gabungan = ($n1 × $x1 + $n2 × $x2) / ($n1 + $n2) = ${n1 * x1 + n2 * x2} / $totalN = $avg.",
        )
    }

    /** 6. Peluang */
    private fun buildProbability(rng: Random, diff: Int): BuiltWord? {
        val red = rng.nextInt(2, if (diff == 3) 14 else 9)
        val blue = rng.nextInt(2, if (diff == 3) 14 else 9)
        val green = rng.nextInt(2, if (diff == 3) 12 else 8)
        val total = red + blue + green
        val askCombined = diff >= 2 && rng.nextBoolean()
        val fav = if (askCombined) red + blue else red
        val ans = Rational.of(fav, total)
        val ansText = ValueFormatter.format(EvalValue.Num(ans), "fraction") ?: return null
        val rawCands = listOf(
            Rational.of(blue, total),
            Rational.of(green, total),
            Rational.of(fav + 1, total),
            Rational.of((fav - 1).coerceAtLeast(1), total),
            Rational.of(fav, total + 1),
            Rational.of(fav, (total - 1).coerceAtLeast(fav + 1)),
        )
        val distTexts = linkedSetOf<String>()
        for (c in rawCands) {
            if (distTexts.size >= 4) break
            if (c < Rational.ONE && !c.isNegative && c != ans) {
                ValueFormatter.format(EvalValue.Num(c), "fraction")?.let { if (it != ansText) distTexts.add(it) }
            }
        }
        if (distTexts.size < 4) return null
        val options = buildList {
            add(ResolvedOption("ans", ansText, 5))
            distTexts.take(4).forEachIndexed { i, t -> add(ResolvedOption("d${i + 1}", t, 0)) }
        }.shuffled(rng)
        val stem = if (askCombined) {
            "Di dalam sebuah kotak terdapat $red bola merah, $blue bola biru, dan $green bola hijau. Jika diambil 1 bola secara acak, berapakah peluang terambil bola merah atau biru?"
        } else {
            "Di dalam sebuah kotak terdapat $red bola merah, $blue bola biru, dan $green bola hijau. Jika diambil 1 bola secara acak, berapakah peluang terambil bola merah?"
        }
        val expr = if (askCombined) "($red + $blue) / ($red + $blue + $green)" else "$red / ($red + $blue + $green)"
        return BuiltWord(
            stem = stem,
            verifyExpr = expr,
            format = "fraction",
            unit = "",
            options = options,
            explanation = "Total bola = $red + $blue + $green = $total. Kejadian yang diharapkan = $fav, sehingga peluangnya $fav/$total = $ansText.",
        )
    }

    /** 7. Himpunan (2-group Venn diagram) */
    private fun buildSetVenn(rng: Random, diff: Int): BuiltWord? {
        val both = rng.nextInt(4, 22)
        val onlyA = rng.nextInt(6, 28)
        val onlyB = rng.nextInt(6, 28)
        val neither = rng.nextInt(2, 16)
        val total = onlyA + onlyB + both + neither
        val nA = onlyA + both
        val nB = onlyB + both
        if (diff == 3 && rng.nextBoolean()) {
            val opts = buildIntOptions(onlyA, "orang", listOf(both, onlyB, onlyA + 2, onlyA - 2, nA - neither), rng) ?: return null
            return BuiltWord(
                stem = "Dari $total peserta pelatihan, $nA orang mengikuti kelas data, $nB orang mengikuti kelas bahasa, dan $neither orang tidak mengikuti keduanya. Berapa orang yang hanya mengikuti kelas data saja?",
                verifyExpr = "$nA - ($nA + $nB + $neither - $total)",
                format = "int",
                unit = "orang",
                options = opts,
                explanation = "Peserta yang ikut keduanya = ($nA + $nB + $neither) - $total = $both orang. Peserta yang hanya kelas data = $nA - $both = $onlyA orang.",
            )
        }
        val opts = buildIntOptions(both, "orang", listOf(both + 2, both - 2, both + 4, onlyA, neither + both), rng) ?: return null
        return BuiltWord(
            stem = "Dari $total pegawai, $nA orang gemar membaca, $nB orang gemar olahraga, dan $neither orang tidak gemar keduanya. Berapa orang yang gemar keduanya?",
            verifyExpr = "$nA + $nB + $neither - $total",
            format = "int",
            unit = "orang",
            options = opts,
            explanation = "n(S) = n(A) + n(B) - n(A∩B) + tidak keduanya, sehingga n(A∩B) = $nA + $nB + $neither - $total = $both orang.",
        )
    }

    /** 8. Pipa / Kran (exact integer harmonic construction) */
    private fun buildPipes(rng: Random, diff: Int): BuiltWord? {
        val r = rng.nextInt(1, 6)
        val s = rng.nextInt(r + 1, 9)
        val k = rng.nextInt(1, 4)
        val isDrain = diff == 3 && rng.nextBoolean()
        if (isDrain) {
            // Fill in a, drain in b > a: 1/a - 1/b = 1/t -> a = k*r*(s-r), b = k*s*(s-r), t = k*r*s
            val a = k * r * (s - r)
            val b = k * s * (s - r)
            val ans = k * r * s
            if (a < 2 || b > 96 || a == b) return null
            val opts = buildIntOptions(ans, "jam", listOf(ans + 2, ans - 2, b - a, ans + 4, (a + b) / 2), rng) ?: return null
            return BuiltWord(
                stem = "Kran A dapat mengisi penuh sebuah bak dalam $a jam, sedangkan kran pembuangan B dapat mengosongkan bak penuh dalam $b jam. Jika kedua kran dibuka bersamaan saat bak kosong, berapa jam bak terisi penuh?",
                verifyExpr = "($a * $b) / ($b - $a)",
                format = "int",
                unit = "jam",
                options = opts,
                explanation = "Laju bersih = 1/$a - 1/$b = ($b - $a)/($a × $b), sehingga waktu penuh = ($a × $b)/($b - $a) = $ans jam.",
            )
        }
        // Two fill pipes: a = k*r*(r+s), b = k*s*(r+s), t = k*r*s
        val a = k * r * (r + s)
        val b = k * s * (r + s)
        val ans = k * r * s
        if (b > 96) return null
        val opts = buildIntOptions(ans, "jam", listOf(ans + 1, ans + 2, ans - 1, (a + b) / 2, a), rng) ?: return null
        return BuiltWord(
            stem = "Pipa A dapat mengisi penuh tangki air dalam $a jam, sedangkan pipa B dapat mengisi penuh tangki yang sama dalam $b jam. Jika kedua pipa dibuka bersamaan, berapa jam tangki terisi penuh?",
            verifyExpr = "($a * $b) / ($a + $b)",
            format = "int",
            unit = "jam",
            options = opts,
            explanation = "Laju gabungan = 1/$a + 1/$b = ($a + $b)/($a × $b), sehingga waktu penuh = ($a × $b)/($a + $b) = $ans jam.",
        )
    }

    private fun pickTwoNames(names: List<String>, rng: Random): Pair<String, String> {
        val n1 = names[rng.nextInt(names.size)]
        val others = names.filter { it != n1 }
        return n1 to others[rng.nextInt(others.size)]
    }

    private fun fmtRupiah(v: Int): String? = ValueFormatter.format(EvalValue.Num(Rational.of(v)), "rupiah")

    private fun fmtClock(min: Int): String? = ValueFormatter.format(EvalValue.Num(Rational.of(min)), "clock")

    private fun buildIntOptions(ans: Int, unit: String, candidates: List<Int>, rng: Random): List<ResolvedOption>? {
        val dist = linkedSetOf<Int>()
        for (c in candidates) {
            if (dist.size >= 4) break
            if (c > 0 && c != ans) dist.add(c)
        }
        var d = 1
        while (dist.size < 4 && d <= 20) {
            if (ans + d > 0) dist.add(ans + d)
            if (dist.size < 4 && ans - d > 0) dist.add(ans - d)
            d++
        }
        if (dist.size < 4) return null
        fun fmt(v: Int): String = if (unit.isBlank()) "$v" else "$v $unit"
        return buildList {
            add(ResolvedOption("ans", fmt(ans), 5))
            dist.take(4).forEachIndexed { i, v -> add(ResolvedOption("d${i + 1}", fmt(v), 0)) }
        }.shuffled(rng)
    }

    private fun buildRupiahOptions(ans: Int, candidates: List<Int>, rng: Random): List<ResolvedOption>? {
        val ansFmt = fmtRupiah(ans) ?: return null
        val dist = linkedSetOf<String>()
        for (c in candidates) {
            if (dist.size >= 4) break
            if (c > 0 && c != ans) fmtRupiah(c)?.let { if (it != ansFmt) dist.add(it) }
        }
        var step = 5_000
        while (dist.size < 4 && step <= 100_000) {
            for (v in listOf(ans + step, ans - step)) {
                if (dist.size >= 4) break
                if (v > 0 && v != ans) fmtRupiah(v)?.let { if (it != ansFmt) dist.add(it) }
            }
            step += 5_000
        }
        if (dist.size < 4) return null
        return buildList {
            add(ResolvedOption("ans", ansFmt, 5))
            dist.take(4).forEachIndexed { i, t -> add(ResolvedOption("d${i + 1}", t, 0)) }
        }.shuffled(rng)
    }

    private fun buildClockOptions(ansMin: Int, candidates: List<Int>, rng: Random): List<ResolvedOption>? {
        val ansFmt = fmtClock(ansMin) ?: return null
        val dist = linkedSetOf<String>()
        for (c in candidates) {
            if (dist.size >= 4) break
            if (c in 0 until 1440 && c != ansMin) fmtClock(c)?.let { if (it != ansFmt) dist.add(it) }
        }
        var off = 15
        while (dist.size < 4 && off <= 180) {
            for (v in listOf(ansMin + off, ansMin - off)) {
                if (dist.size >= 4) break
                if (v in 0 until 1440 && v != ansMin) fmtClock(v)?.let { if (it != ansFmt) dist.add(it) }
            }
            off += 15
        }
        if (dist.size < 4) return null
        return buildList {
            add(ResolvedOption("ans", ansFmt, 5))
            dist.take(4).forEachIndexed { i, t -> add(ResolvedOption("d${i + 1}", t, 0)) }
        }.shuffled(rng)
    }

    private fun gcdInt(a: Int, b: Int): Int {
        var x = kotlin.math.abs(a)
        var y = kotlin.math.abs(b)
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return x.coerceAtLeast(1)
    }
}
