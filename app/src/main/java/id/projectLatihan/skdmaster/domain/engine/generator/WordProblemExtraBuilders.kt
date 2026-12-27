package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import kotlin.random.Random

/**
 * 14 additional exact-Rational word-problem families (types 12..25 of SOAL_CERITA,
 * satisfying TUGAS V4 Section 10 minimum of >= 25 types).
 */
internal object WordProblemExtraBuilders {

    val ALL_EXTRA_TYPES = listOf(
        "perbandingan_senilai",
        "skala_peta",
        "bruto_neto_tara",
        "pajak_ppn",
        "kecepatan_rata",
        "dua_tahap_perjalanan",
        "keliling_luas_persegi",
        "tabungan_berkala",
        "bagi_hasil_modal",
        "konversi_debit",
        "persen_perubahan",
        "kombinasi_pilih",
        "permutasi_susun",
        "sisa_bagi_kalender",
    )

    fun build(
        type: String,
        rng: Random,
        names: List<String>,
        items: List<String>,
        diff: Int,
    ): WordProblemGenerator.BuiltWord? = when (type) {
        "perbandingan_senilai" -> buildDirectProportion(rng, diff)
        "skala_peta" -> buildMapScale(rng, diff)
        "bruto_neto_tara" -> buildGrossNetTare(rng, diff)
        "pajak_ppn" -> buildTaxPrice(rng, items, diff)
        "kecepatan_rata" -> buildAverageSpeed(rng, diff)
        "dua_tahap_perjalanan" -> buildTwoSegmentTrip(rng, diff)
        "keliling_luas_persegi" -> buildRectangleGeometry(rng, diff)
        "tabungan_berkala" -> buildArithmeticSavings(rng, names, diff)
        "bagi_hasil_modal" -> buildCapitalShare(rng, names, diff)
        "konversi_debit" -> buildFlowRateVolume(rng, diff)
        "persen_perubahan" -> buildPercentChange(rng, diff)
        "kombinasi_pilih" -> buildCombinations(rng, diff)
        "permutasi_susun" -> buildPermutations(rng, diff)
        "sisa_bagi_kalender" -> buildCalendarModulo(rng, diff)
        else -> null
    }

    private fun fmtRp(v: Int): String? = ValueFormatter.format(EvalValue.Num(Rational.of(v)), "rupiah")

    private fun intOpts(ans: Int, unit: String, step: Long, mistakes: List<Int>, rng: Random): List<ResolvedOption>? =
        NumericOptionBuilder.buildLongOptions(ans.toLong(), step, mistakes.map { it.toLong() }, rng, unit, allowNegative = false)

    private fun rpOpts(ans: Int, step: Long, mistakes: List<Int>, rng: Random): List<ResolvedOption>? =
        NumericOptionBuilder.buildRationalOptions(
            answer = Rational.of(ans),
            format = "rupiah",
            step = Rational.of(step),
            plausibleMistakes = mistakes.filter { it > 0 }.map { Rational.of(it) },
            rng = rng,
            allowNegative = false,
        )

    private fun buildDirectProportion(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val rate = rng.nextInt(8, if (diff == 3) 20 else 15) // km per liter
        val l1 = rng.nextInt(3, 12)
        val l2 = l1 + rng.nextInt(2, 11)
        val d1 = l1 * rate
        val ans = l2 * rate
        val opts = intOpts(ans, "km", rate.toLong(), listOf(ans - rate, ans + rate, ans + 2 * rate, d1 + l2), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Sebuah kendaraan membutuhkan $l1 liter bahan bakar untuk menempuh jarak $d1 km. Dengan konsumsi yang sama, berapa km jarak yang dapat ditempuh dengan $l2 liter bahan bakar?",
            verifyExpr = "($d1 * $l2) / $l1",
            format = "int",
            unit = "km",
            options = opts,
            explanation = "Perbandingan senilai: laju = $d1 / $l1 = $rate km/liter, sehingga $l2 × $rate = $ans km.",
        )
    }

    private fun buildMapScale(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val scaleKmPerCm = listOf(2, 4, 5, 10, 15, 20, 25)[rng.nextInt(7)]
        val scaleDen = scaleKmPerCm * 100_000
        val cm = rng.nextInt(3, if (diff == 3) 24 else 16)
        val ansKm = cm * scaleKmPerCm
        val opts = intOpts(ansKm, "km", scaleKmPerCm.toLong(), listOf(ansKm + scaleKmPerCm, ansKm - scaleKmPerCm, ansKm * 2), rng) ?: return null
        val scaleLabel = ValueFormatter.formatThousandsDot(java.math.BigInteger.valueOf(scaleDen.toLong()))
        return WordProblemGenerator.BuiltWord(
            stem = "Pada peta berskala 1 : $scaleLabel, jarak antara dua gedung adalah $cm cm. Berapakah jarak sebenarnya kedua gedung tersebut dalam kilometer?",
            verifyExpr = "($cm * $scaleDen) / 100000",
            format = "int",
            unit = "km",
            options = opts,
            explanation = "1 cm mewakili $scaleKmPerCm km (karena $scaleLabel cm = $scaleKmPerCm km), sehingga $cm cm = $ansKm km.",
        )
    }

    private fun buildGrossNetTare(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val bruto = rng.nextInt(4, if (diff == 3) 25 else 15) * 20 // 80..500 kg
        val taraPct = listOf(5, 10, 15, 20)[rng.nextInt(4)]
        val tara = bruto * taraPct / 100
        val neto = bruto - tara
        val opts = intOpts(neto, "kg", 2L, listOf(tara, bruto + tara, neto + 4, neto - 4), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Sebuah karung berisi beras memiliki berat kotor (bruto) $bruto kg dengan tara $taraPct%. Berapakah berat bersih (neto) beras di dalam karung tersebut?",
            verifyExpr = "$bruto - ($bruto * $taraPct / 100)",
            format = "int",
            unit = "kg",
            options = opts,
            explanation = "Tara = $taraPct% × $bruto = $tara kg, sehingga neto = $bruto - $tara = $neto kg.",
        )
    }

    private fun buildTaxPrice(rng: Random, items: List<String>, diff: Int): WordProblemGenerator.BuiltWord? {
        val item = items[rng.nextInt(items.size)]
        val base = rng.nextInt(4, if (diff == 3) 40 else 25) * 50_000
        val taxPct = listOf(10, 11, 12, 15)[rng.nextInt(4)]
        val tax = base * taxPct / 100
        val total = base + tax
        val bFmt = fmtRp(base) ?: return null
        val tFmt = fmtRp(tax) ?: return null
        val totFmt = fmtRp(total) ?: return null
        val opts = rpOpts(total, 5_000L, listOf(base - tax, total + 10_000, total - 10_000, tax), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Harga sebelum pajak sebuah $item adalah $bFmt. Jika dikenakan pajak $taxPct%, berapakah total harga yang harus dibayar?",
            verifyExpr = "$base * (100 + $taxPct) / 100",
            format = "rupiah",
            unit = "",
            options = opts,
            explanation = "Pajak = $taxPct% × $bFmt = $tFmt, sehingga total bayar = $bFmt + $tFmt = $totFmt.",
        )
    }

    private fun buildAverageSpeed(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        // Exact integer harmonic mean 2*v1*v2/(v1+v2) using v1 = k*r*(r+s), v2 = k*s*(r+s) -> 2*k*r*s
        val pairs = listOf(Pair(1, 2), Pair(1, 3), Pair(2, 3), Pair(1, 4), Pair(3, 5))
        val (r, s) = pairs[rng.nextInt(pairs.size)]
        val k = rng.nextInt(if (diff == 3) 4 else 2, if (diff == 3) 7 else 6)
        val v1 = k * r * (r + s)
        val v2 = k * s * (r + s)
        if (v1 < 15 || v2 > 130) return null
        val ans = 2 * k * r * s
        val opts = intOpts(ans, "km/jam", 2L, listOf((v1 + v2) / 2, ans + 4, ans - 4, ans + 2), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Kurir menempuh perjalanan pulang-pergi pada rute yang sama. Saat berangkat kecepatannya $v1 km/jam dan saat pulang $v2 km/jam. Berapakah kecepatan rata-rata seluruh perjalanan?",
            verifyExpr = "(2 * $v1 * $v2) / ($v1 + $v2)",
            format = "int",
            unit = "km/jam",
            options = opts,
            explanation = "Untuk jarak pergi-pulang sama, kecepatan rata-rata = 2·v₁·v₂ / (v₁ + v₂) = ${2 * v1 * v2} / ${v1 + v2} = $ans km/jam.",
        )
    }

    private fun buildTwoSegmentTrip(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val v1 = rng.nextInt(3, if (diff == 3) 9 else 7) * 10
        val t1 = rng.nextInt(1, 4)
        val v2 = rng.nextInt(4, if (diff == 3) 10 else 8) * 10
        val t2 = rng.nextInt(1, 4)
        if (v1 == v2) return null
        val ans = v1 * t1 + v2 * t2
        val opts = intOpts(ans, "km", 10L, listOf(ans + 20, ans - 20, (v1 + v2) * (t1 + t2) / 2, ans + 10), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Sebuah mobil melaju $v1 km/jam selama $t1 jam, kemudian melanjutkan perjalanan dengan kecepatan $v2 km/jam selama $t2 jam. Berapakah total jarak yang ditempuh?",
            verifyExpr = "$v1 * $t1 + $v2 * $t2",
            format = "int",
            unit = "km",
            options = opts,
            explanation = "Jarak tahap 1 = ${v1 * t1} km, tahap 2 = ${v2 * t2} km, sehingga total jarak = $ans km.",
        )
    }

    private fun buildRectangleGeometry(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val l = rng.nextInt(6, if (diff == 3) 26 else 18)
        val p = l + rng.nextInt(3, 14)
        val askArea = rng.nextBoolean()
        return if (askArea) {
            val area = p * l
            val perim = 2 * (p + l)
            val opts = intOpts(area, "m²", l.toLong(), listOf(perim, area + l, area - l, area + p), rng) ?: return null
            WordProblemGenerator.BuiltWord(
                stem = "Sebuah taman berbentuk persegi panjang memiliki keliling $perim m dan panjang $p m. Berapakah luas taman tersebut?",
                verifyExpr = "$p * ($perim / 2 - $p)",
                format = "int",
                unit = "m²",
                options = opts,
                explanation = "Lebar = ($perim / 2) - $p = $l m, sehingga luas = $p × $l = $area m².",
            )
        } else {
            val perim = 2 * (p + l)
            val opts = intOpts(perim, "m", 2L, listOf(p + l, perim + 4, perim - 4, p * l), rng) ?: return null
            WordProblemGenerator.BuiltWord(
                stem = "Ruang arsip berbentuk persegi panjang memiliki panjang $p m dan lebar $l m. Berapakah keliling ruangan tersebut?",
                verifyExpr = "2 * ($p + $l)",
                format = "int",
                unit = "m",
                options = opts,
                explanation = "Keliling = 2 × ($p + $l) = $perim m.",
            )
        }
    }

    private fun buildArithmeticSavings(rng: Random, names: List<String>, diff: Int): WordProblemGenerator.BuiltWord? {
        val name = names[rng.nextInt(names.size)]
        val a = rng.nextInt(2, 10) * 50_000
        val b = rng.nextInt(1, 5) * 20_000
        val n = rng.nextInt(4, if (diff == 3) 12 else 9)
        val total = n * (2 * a + (n - 1) * b) / 2
        val aFmt = fmtRp(a) ?: return null
        val bFmt = fmtRp(b) ?: return null
        val totFmt = fmtRp(total) ?: return null
        val opts = rpOpts(total, 10_000L, listOf(total + b, total - b, a * n, total + 50_000), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Bulan pertama $name menabung $aFmt. Setiap bulan berikutnya jumlah tabungan selalu bertambah $bFmt dari bulan sebelumnya. Berapakah total tabungan setelah $n bulan?",
            verifyExpr = "($n * (2 * $a + ($n - 1) * $b)) / 2",
            format = "rupiah",
            unit = "",
            options = opts,
            explanation = "Deret aritmetika: Sₙ = n/2 × (2a + (n-1)b) = $n/2 × (2×$a + ${n - 1}×$b) = $totFmt.",
        )
    }

    private fun buildCapitalShare(rng: Random, names: List<String>, diff: Int): WordProblemGenerator.BuiltWord? {
        val n1 = names[rng.nextInt(names.size)]
        val n2 = names.filter { it != n1 }[rng.nextInt((names.size - 1).coerceAtLeast(1))]
        val r1 = rng.nextInt(2, 6)
        val r2 = r1 + rng.nextInt(1, 5)
        val unitShare = rng.nextInt(3, if (diff == 3) 14 else 10) * 50_000
        val profit = (r1 + r2) * unitShare
        val askFirst = rng.nextBoolean()
        val ans = (if (askFirst) r1 else r2) * unitShare
        val targetName = if (askFirst) n1 else n2
        val otherAns = (if (askFirst) r2 else r1) * unitShare
        val pFmt = fmtRp(profit) ?: return null
        val aFmt = fmtRp(ans) ?: return null
        val opts = rpOpts(ans, 50_000L, listOf(otherAns, ans + 50_000, ans - 50_000, profit / 2), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Modal usaha $n1 dan $n2 berbanding $r1 : $r2. Jika keuntungan bersih sebesar $pFmt dibagi sesuai perbandingan modal, berapakah bagian $targetName?",
            verifyExpr = "$profit * ${if (askFirst) r1 else r2} / ($r1 + $r2)",
            format = "rupiah",
            unit = "",
            options = opts,
            explanation = "Total bagian = $r1 + $r2 = ${r1 + r2}. Bagian $targetName = (${if (askFirst) r1 else r2}/${r1 + r2}) × $pFmt = $aFmt.",
        )
    }

    private fun buildFlowRateVolume(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val rate = rng.nextInt(4, if (diff == 3) 18 else 12) // liter/menit
        val minutes = rng.nextInt(6, if (diff == 3) 35 else 25)
        val vol = rate * minutes
        val opts = intOpts(vol, "liter", rate.toLong(), listOf(vol + rate, vol - rate, vol + 2 * rate, rate + minutes), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Sebuah keran mengalirkan air dengan debit tetap $rate liter/menit. Jika keran dibuka selama $minutes menit, berapa liter volume air yang tertampung?",
            verifyExpr = "$rate * $minutes",
            format = "int",
            unit = "liter",
            options = opts,
            explanation = "Volume = debit × waktu = $rate × $minutes = $vol liter.",
        )
    }

    private fun buildPercentChange(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val oldVal = rng.nextInt(2, if (diff == 3) 16 else 10) * 50
        val pct = listOf(10, 12, 16, 20, 24, 30, 40)[rng.nextInt(7)]
        if ((oldVal * pct) % 100 != 0) return null
        val isUp = rng.nextBoolean()
        val delta = oldVal * pct / 100
        val newVal = if (isUp) oldVal + delta else oldVal - delta
        val word = if (isUp) "kenaikan" else "penurunan"
        val opts = intOpts(pct, "%", 2L, listOf(pct + 4, pct - 2, pct + 6, delta), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Jumlah pengunjung perpustakaan berubah dari $oldVal orang menjadi $newVal orang. Berapakah persentase $word tersebut?",
            verifyExpr = "abs($newVal - $oldVal) * 100 / $oldVal",
            format = "int",
            unit = "%",
            options = opts,
            explanation = "Perubahan = |$newVal - $oldVal| = $delta orang. Persentase = ($delta / $oldVal) × 100% = $pct%.",
        )
    }

    private fun buildCombinations(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val n = rng.nextInt(5, if (diff == 3) 18 else 12)
        val ans = n * (n - 1) / 2
        val opts = intOpts(ans, "kali", 1L, listOf(n * (n - 1), ans + n, ans - 1, ans + 1), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Dalam suatu rapat terdapat $n orang peserta yang masing-masing saling berjabat tangan tepat satu kali dengan setiap peserta lainnya. Berapa kali jabat tangan yang terjadi?",
            verifyExpr = "$n * ($n - 1) / 2",
            format = "int",
            unit = "kali",
            options = opts,
            explanation = "Kombinasi C($n, 2) = $n × (${n - 1}) / 2 = $ans kali.",
        )
    }

    private fun buildPermutations(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val n = rng.nextInt(5, if (diff == 3) 16 else 11)
        val ans = n * (n - 1)
        val opts = intOpts(ans, "cara", 2L, listOf(n * (n - 1) / 2, ans + n, ans - n, n * n), rng) ?: return null
        return WordProblemGenerator.BuiltWord(
            stem = "Dari $n kandidat pegawai akan dipilih 1 ketua dan 1 wakil ketua yang tidak boleh dirangkap oleh orang yang sama. Berapa banyak susunan pasangan berbeda yang dapat terbentuk?",
            verifyExpr = "$n * ($n - 1)",
            format = "int",
            unit = "cara",
            options = opts,
            explanation = "Urutan jabatan berbeda (ketua vs wakil), sehingga gunakan permutasi P($n, 2) = $n × ${n - 1} = $ans cara.",
        )
    }

    private fun buildCalendarModulo(rng: Random, diff: Int): WordProblemGenerator.BuiltWord? {
        val days = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
        val startIdx = rng.nextInt(7)
        val addDays = rng.nextInt(if (diff == 3) 50 else 15, if (diff == 3) 180 else 90)
        val targetIdx = (startIdx + addDays) % 7
        val targetDay = days[targetIdx]
        val opts = days.shuffled(rng).filter { it != targetDay }.take(4).let { d4 ->
            (listOf(ResolvedOption("ans", targetDay, 5)) + d4.mapIndexed { i, d -> ResolvedOption("d$i", d, 0) }).shuffled(rng)
        }
        return WordProblemGenerator.BuiltWord(
            stem = "Jika rapat evaluasi hari ini berlangsung pada hari ${days[startIdx]}, maka pada hari apakah $addDays hari setelah hari ini?",
            verifyExpr = "($startIdx + $addDays) % 7",
            format = "text",
            unit = "",
            options = opts,
            explanation = "Sisa pembagian $addDays ÷ 7 = ${addDays % 7}. Geser ${addDays % 7} hari setelah ${days[startIdx]} diperoleh hari $targetDay.",
            rawTextAnswer = targetDay,
        )
    }
}
