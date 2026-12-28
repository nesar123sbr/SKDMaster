package id.projectLatihan.skdmaster.bank

import id.projectLatihan.skdmaster.domain.engine.verify.ArithmeticVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.CategoricalStmt
import id.projectLatihan.skdmaster.domain.engine.verify.QuantCompareVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.QuantDomain
import id.projectLatihan.skdmaster.domain.engine.verify.Quantifier
import id.projectLatihan.skdmaster.domain.engine.verify.SyllogismVerifier
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawOptionJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.PackImportProcessor
import id.projectLatihan.skdmaster.domain.pack.QuestionLinter
import id.projectLatihan.skdmaster.domain.pack.QuestionValidator
import id.projectLatihan.skdmaster.domain.quality.GuessabilityAuditor
import id.projectLatihan.skdmaster.domain.quality.GuesserKind
import id.projectLatihan.skdmaster.domain.quality.OptionTextClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Meta-test gerbang kualitas (V4-R2.GATE2):
 * menanam 5 cacat buatan dan membuktikan gerbang menangkap 100% semuanya.
 */
class PlantedDefectMetaTest {

    @Test
    fun allFivePlantedDefectsAreCaught100Percent() {
        val checks = linkedMapOf(
            "1_twin_question" to verifyTwinQuestionCaught(),
            "2_leaked_key_option" to verifyLeakedOptionsCaught(),
            "3_wrong_numeric_or_logic_key" to verifyWrongKeysCaught(),
            "4_two_correct_answers" to verifyTwoCorrectAnswersCaught(),
            "5_fake_source_quote" to verifyFakeSourceQuoteCaught(),
        )
        val caught = checks.count { it.value }
        val missed = checks.filterValues { !it }.keys
        println("META-TEST V4-R2.GATE2: caught=$caught/${checks.size} (${caught * 100 / checks.size}%) missed=$missed")
        assertEquals("Gerbang gagal menangkap cacat: $missed", checks.size, caught)
    }

    private fun verifyTwinQuestionCaught(): Boolean {
        val q1 = rawTwk(
            id = "twin-1",
            stem = "Pancasila menjadi pedoman dasar penyelenggaraan negara serta menjaga persatuan nasional.",
            bestText = "Dasar negara yang menyatukan bangsa",
        )
        val q2ShuffledSame = rawTwk(
            id = "twin-2",
            stem = "  PANCASILA menjadi pedoman dasar, penyelenggaraan negara serta menjaga persatuan nasional! ",
            bestText = "dasar negara yang menyatukan bangsa!",
        ).copy(options = q1.options.reversed())
        val q3NearDup = q1.copy(
            id = "twin-3",
            stem = "Pancasila menjadi pedoman dasar penyelenggaraan negara serta menjaga persatuan Indonesia.",
        )

        val sameFp = PackImportProcessor.staticCanonicalFingerprint(q1) ==
            PackImportProcessor.staticCanonicalFingerprint(q2ShuffledSame)
        val diffQuestion = rawTwk(
            id = "diff-1",
            stem = "Keterbukaan informasi publik meningkatkan akuntabilitas layanan instansi daerah.",
            bestText = "Transparansi pelayanan kepada masyarakat",
        )
        val diffFp = PackImportProcessor.staticCanonicalFingerprint(q1) !=
            PackImportProcessor.staticCanonicalFingerprint(diffQuestion)

        val linter = QuestionLinter()
        val w1 = linter.lintQuestion(q1)
        val w2 = linter.lintQuestion(q2ShuffledSame)
        val w3 = linter.lintQuestion(q3NearDup)
        val linterCaughtExact = w2.any { it.code == "NEAR_DUPLICATE" }
        val linterCaughtNear = w3.any { it.code == "NEAR_DUPLICATE" }
        val linterDidNotFlagFirst = w1.none { it.code == "NEAR_DUPLICATE" }

        assertTrue("Fingerprint harus sama untuk soal kembar", sameFp)
        assertTrue("Fingerprint harus berbeda untuk soal berbeda", diffFp)
        assertTrue("Linter tidak boleh menandai soal pertama", linterDidNotFlagFirst)
        assertTrue("Linter harus menandai duplikat persis", linterCaughtExact)
        assertTrue("Linter harus menandai near-duplicate", linterCaughtNear)
        return sameFp && diffFp && linterDidNotFlagFirst && linterCaughtExact && linterCaughtNear
    }

    private fun verifyLeakedOptionsCaught(): Boolean {
        val twkLeaked = (0 until 30).map { i ->
            val opts = listOf(
                ResolvedOption(
                    "k",
                    "Menjaga persatuan dan kesatuan serta kedaulatan konstitusi sambil bermusyawarah lalu mufakat demi rakyat nomor $i",
                    5,
                ),
                ResolvedOption("d1", "Menilai dokumen arsip $i", 0),
                ResolvedOption("d2", "Membahas jadwal rapat $i", 0),
                ResolvedOption("d3", "Mengatur anggaran kas $i", 0),
                ResolvedOption("d4", "Mencatat surat masuk $i", 0),
            ).rotatedBy(i)
            resolvedQuestion("leak-twk-$i", TestCategory.TWK, SubCategory.NASIONALISME, "Pertanyaan uji $i?", opts)
        }
        val twkReport = GuessabilityAuditor.evaluate("PLANTED_TWK_LEAK", twkLeaked)
        val twkLongest = twkReport.scores.firstOrNull { it.kind == GuesserKind.LONGEST }
        val twkConnectors = twkReport.scores.firstOrNull { it.kind == GuesserKind.MOST_CONNECTORS }
        val twkClf = OptionTextClassifier.evaluateCrossValidated("PLANTED_TWK_LEAK", twkLeaked, folds = 5)

        assertFalse("GuessabilityAuditor TWK harus gagal", twkReport.allPassed)
        assertFalse("Heuristik LONGEST harus gagal", twkLongest?.passed ?: true)
        assertFalse("Heuristik MOST_CONNECTORS harus gagal", twkConnectors?.passed ?: true)
        assertFalse("OptionTextClassifier TWK harus gagal", twkClf.passed)

        val tkpLeaked = (0 until 30).map { i ->
            val opts = listOf(
                ResolvedOption("s5", "Segera koordinasi bersama atasan dengan inisiatif untuk lapor tindak lanjut layanan ke-$i", 5),
                ResolvedOption("s4", "Melakukan lapor berkala terkait catatan kasus pada agenda ke-$i", 4),
                ResolvedOption("s3", "Menunggu arahan petugas piket pada agenda ke-$i", 3),
                ResolvedOption("s2", "Menunda jawaban sementara hingga waktu berikutnya ke-$i", 2),
                ResolvedOption("s1", "Mengabaikan keluhan warga tanpa catatan arsip ke-$i", 1),
            ).rotatedBy(i)
            resolvedQuestion("leak-tkp-$i", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, "Situasi layanan $i?", opts)
        }
        val tkpReport = GuessabilityAuditor.evaluate("PLANTED_TKP_LEAK", tkpLeaked)
        val tkpKw = tkpReport.scores.firstOrNull { it.kind == GuesserKind.TKP_KEYWORDS }
        val tkpClf = OptionTextClassifier.evaluateCrossValidated("PLANTED_TKP_LEAK", tkpLeaked, folds = 5)

        assertFalse("GuessabilityAuditor TKP harus gagal", tkpReport.allPassed)
        assertFalse("Heuristik TKP_KEYWORDS harus gagal", tkpKw?.passed ?: true)
        assertFalse("OptionTextClassifier TKP harus gagal", tkpClf.passed)

        return !twkReport.allPassed &&
            twkLongest?.passed == false &&
            twkConnectors?.passed == false &&
            !twkClf.passed &&
            !tkpReport.allPassed &&
            tkpKw?.passed == false &&
            !tkpClf.passed
    }

    private fun verifyWrongKeysCaught(): Boolean {
        val arithWrong = listOf(
            ResolvedOption("a", "60", 5), // salah, seharusnya 68
            ResolvedOption("b", "68", 0),
            ResolvedOption("c", "64", 0),
            ResolvedOption("d", "70", 0),
            ResolvedOption("e", "72", 0),
        )
        val arithRight = listOf(
            ResolvedOption("a", "60", 0),
            ResolvedOption("b", "68", 5),
            ResolvedOption("c", "64", 0),
            ResolvedOption("d", "70", 0),
            ResolvedOption("e", "72", 0),
        )
        val arithRejected = !ArithmeticVerifier.verify("12 * 5 + 8", arithWrong)
        val arithAccepted = ArithmeticVerifier.verify("12 * 5 + 8", arithRight)

        val premises = listOf(
            CategoricalStmt(Quantifier.ALL, 0, 1),
            CategoricalStmt(Quantifier.ALL, 1, 2),
        )
        val candidates = listOf(
            CategoricalStmt(Quantifier.ALL, 0, 2),
            CategoricalStmt(Quantifier.NO, 0, 2),
            CategoricalStmt(Quantifier.SOME_NOT, 0, 2),
            CategoricalStmt(Quantifier.ALL, 2, 0),
            CategoricalStmt(Quantifier.NO, 2, 0),
        )
        val syllRejected = !SyllogismVerifier.verifyQuestion(premises, candidates, correctIdx = 1)
        val syllAccepted = SyllogismVerifier.verifyQuestion(premises, candidates, correctIdx = 0)

        val quantWrong = listOf(
            ResolvedOption("gt", "P > Q", 0),
            ResolvedOption("lt", "P < Q", 5), // salah, x + 5 > x + 2
            ResolvedOption("eq", "P = Q", 0),
            ResolvedOption("nd", "Tidak dapat ditentukan", 0),
        )
        val quantRight = listOf(
            ResolvedOption("gt", "P > Q", 5),
            ResolvedOption("lt", "P < Q", 0),
            ResolvedOption("eq", "P = Q", 0),
            ResolvedOption("nd", "Tidak dapat ditentukan", 0),
        )
        val quantRejected = !QuantCompareVerifier.verify("x + 5", "x + 2", QuantDomain.XGreaterThan(0), quantWrong)
        val quantAccepted = QuantCompareVerifier.verify("x + 5", "x + 2", QuantDomain.XGreaterThan(0), quantRight)

        assertTrue("ArithmeticVerifier harus menolak kunci salah", arithRejected && arithAccepted)
        assertTrue("SyllogismVerifier harus menolak kunci salah", syllRejected && syllAccepted)
        assertTrue("QuantCompareVerifier harus menolak kunci salah", quantRejected && quantAccepted)
        return arithRejected && arithAccepted && syllRejected && syllAccepted && quantRejected && quantAccepted
    }

    private fun verifyTwoCorrectAnswersCaught(): Boolean {
        val twkTwoFives = rawTwk("two-twk", "Contoh soal dua kunci benar untuk pengujian validator.").copy(
            options = listOf(
                RawOptionJson("a", "Pilihan benar pertama", 5),
                RawOptionJson("b", "Pilihan benar kedua", 5),
                RawOptionJson("c", "Pilihan pengecoh satu", 0),
                RawOptionJson("d", "Pilihan pengecoh dua", 0),
                RawOptionJson("e", "Pilihan pengecoh tiga", 0),
            ),
        )
        val twkErrors = QuestionValidator.validate(twkTwoFives, emptySet(), isExternalImport = false)
        val twkCaught = twkErrors.any { it.code == "INVALID_BINARY_SCORES" }

        val tkpTwoFives = twkTwoFives.copy(
            id = "two-tkp",
            category = "TKP",
            subCategory = "PELAYANAN_PUBLIK",
            options = listOf(
                RawOptionJson("a", "Tindakan pertama", 5),
                RawOptionJson("b", "Tindakan kedua", 5),
                RawOptionJson("c", "Tindakan ketiga", 3),
                RawOptionJson("d", "Tindakan keempat", 2),
                RawOptionJson("e", "Tindakan kelima", 1),
            ),
        )
        val tkpErrors = QuestionValidator.validate(tkpTwoFives, emptySet(), isExternalImport = false)
        val tkpCaught = tkpErrors.any { it.code == "INVALID_TKP_SCORES" }

        // SOME(0,1) + ALL(1,2) entails BOTH SOME(0,2) AND SOME(2,0) in every valid Venn model.
        val premises = listOf(
            CategoricalStmt(Quantifier.SOME, 0, 1),
            CategoricalStmt(Quantifier.ALL, 1, 2),
        )
        val ambiguousCandidates = listOf(
            CategoricalStmt(Quantifier.SOME, 0, 2),
            CategoricalStmt(Quantifier.SOME, 2, 0),
            CategoricalStmt(Quantifier.NO, 0, 2),
            CategoricalStmt(Quantifier.ALL, 0, 2),
            CategoricalStmt(Quantifier.ALL, 2, 0),
        )
        val uniqueCandidates = listOf(
            CategoricalStmt(Quantifier.SOME, 0, 2),
            CategoricalStmt(Quantifier.NO, 1, 2),
            CategoricalStmt(Quantifier.NO, 0, 2),
            CategoricalStmt(Quantifier.ALL, 0, 2),
            CategoricalStmt(Quantifier.ALL, 2, 0),
        )
        val syllAmbiguousRejected = !SyllogismVerifier.verifyQuestion(premises, ambiguousCandidates, correctIdx = 0)
        val syllUniqueAccepted = SyllogismVerifier.verifyQuestion(premises, uniqueCandidates, correctIdx = 0)

        assertTrue("QuestionValidator TWK harus menolak dua skor 5", twkCaught)
        assertTrue("QuestionValidator TKP harus menolak dua skor 5", tkpCaught)
        assertTrue("SyllogismVerifier harus menolak 2 opsi sah", syllAmbiguousRejected && syllUniqueAccepted)
        return twkCaught && tkpCaught && syllAmbiguousRejected && syllUniqueAccepted
    }

    private fun verifyFakeSourceQuoteCaught(): Boolean {
        val script = listOf(File("scripts/verify_source_quotes.py"), File("../scripts/verify_source_quotes.py"))
            .firstOrNull { it.isFile }
            ?: error("scripts/verify_source_quotes.py not found from ${File(".").absolutePath}")

        val selfTest = runPython(script.absolutePath, "--self-test")
        assertEquals("verify_source_quotes.py --self-test gagal:\n${selfTest.second}", 0, selfTest.first)
        assertTrue("Output self-test harus menyebut 100%: ${selfTest.second}", selfTest.second.contains("100%"))

        val tempRoot = Files.createTempDirectory("skd_quote_meta_").toFile()
        try {
            val sourcesDir = File(tempRoot, "sources").apply { mkdirs() }
            File(sourcesDir, "sumber.md").writeText("Nilai ambang batas TWK 65, TIU 80, TKP 166.", Charsets.UTF_8)
            val fakePack = File(tempRoot, "fake.json")
            fakePack.writeText(
                """{"questions":[{"id":"q-fake","sourceFile":"sumber.md","sourceQuote":"Nilai ambang batas TWK 99, TIU 80."}]}""",
                Charsets.UTF_8,
            )
            val (code, out) = runPython(script.absolutePath, "--sources-dir", sourcesDir.absolutePath, fakePack.absolutePath)
            assertNotEquals("Skrip wajib menolak kutipan palsu dengan exit code != 0", 0, code)
            assertTrue("Output wajib menyebut QUOTE_MISMATCH: $out", out.contains("QUOTE_MISMATCH"))
            return selfTest.first == 0 && code != 0 && out.contains("QUOTE_MISMATCH")
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private fun runPython(vararg args: String): Pair<Int, String> {
        val candidates = listOf("py", "python3", "python")
        var lastError: String? = null
        for (bin in candidates) {
            try {
                val probe = ProcessBuilder(listOf(bin, "--version"))
                    .redirectErrorStream(true)
                    .start()
                val probeOut = probe.inputStream.bufferedReader(Charsets.UTF_8).readText()
                val probeCode = probe.waitFor()
                if (probeCode != 0 || probeOut.contains("Microsoft Store", ignoreCase = true) ||
                    probeOut.contains("was not found", ignoreCase = true)
                ) {
                    lastError = "$bin exit=$probeCode out=${probeOut.trim()}"
                    continue
                }
                val proc = ProcessBuilder(listOf(bin) + args.toList())
                    .redirectErrorStream(true)
                    .start()
                val output = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                return proc.waitFor() to output
            } catch (e: Exception) {
                lastError = "${e.javaClass.simpleName}: ${e.message}"
            }
        }
        error("Python interpreter tidak tersedia untuk verify_source_quotes.py: $lastError")
    }

    private fun rawTwk(
        id: String,
        stem: String,
        bestText: String = "Pilihan utama yang tepat",
    ): RawQuestionJson = RawQuestionJson(
        id = id,
        kind = "STATIC",
        category = "TWK",
        subCategory = "NASIONALISME",
        difficulty = 2,
        stem = stem,
        options = listOf(
            RawOptionJson("a", bestText, 5),
            RawOptionJson("b", "Opsi pengecoh pertama", 0),
            RawOptionJson("c", "Opsi pengecoh kedua", 0),
            RawOptionJson("d", "Opsi pengecoh ketiga", 0),
            RawOptionJson("e", "Opsi pengecoh keempat", 0),
        ),
        explanation = "Penjelasan singkat tanpa menyebut huruf opsi.",
        reviewed = true,
    )

    private fun resolvedQuestion(
        id: String,
        category: TestCategory,
        subCategory: SubCategory,
        stem: String,
        options: List<ResolvedOption>,
    ): ResolvedQuestion = ResolvedQuestion(
        questionId = id,
        kind = QuestionKind.STATIC,
        category = category,
        subCategory = subCategory,
        difficulty = 2,
        stem = stem,
        options = options,
        explanation = "Pembahasan uji.",
        reviewed = true,
    )

    private fun <T> List<T>.rotatedBy(offset: Int): List<T> {
        if (isEmpty()) return this
        val shift = ((offset % size) + size) % size
        return drop(shift) + take(shift)
    }
}
