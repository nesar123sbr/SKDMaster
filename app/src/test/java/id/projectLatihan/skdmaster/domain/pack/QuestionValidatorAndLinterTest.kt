package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.domain.model.RawOptionJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionValidatorAndLinterTest {

    private fun validTwk(
        id: String = "twk-1",
        stem: String = "Pancasila merupakan dasar negara Republik Indonesia yang menyatukan bangsa.",
        explanation: String = "Pancasila adalah dasar negara yang disepakati bersama.",
        reviewed: Boolean = true,
        bestText: String = "Dasar negara",
        otherTextPrefix: String = "Pilihan pengalih yang agak panjang nomor",
    ): RawQuestionJson = RawQuestionJson(
        id = id,
        kind = "STATIC",
        category = "TWK",
        subCategory = "EMPAT_KONSENSUS",
        difficulty = 2,
        stem = stem,
        options = listOf(
            RawOptionJson("a", bestText, 5),
            RawOptionJson("b", "$otherTextPrefix 1", 0),
            RawOptionJson("c", "$otherTextPrefix 2", 0),
            RawOptionJson("d", "$otherTextPrefix 3", 0),
            RawOptionJson("e", "$otherTextPrefix 4", 0),
        ),
        explanation = explanation,
        reviewed = reviewed,
    )

    @Test
    fun validatorRejectsInvalidSubCategoryScoresPlaceholdersAndUnsafeImages() {
        val removedSub = validTwk(id = "bad-1").copy(category = "TIU", subCategory = "ANALOGI_KATA")
        assertTrue(
            QuestionValidator.validate(removedSub, emptySet(), false)
                .any { it.code == "UNKNOWN_SUBCATEGORY" },
        )

        val badTkp = validTwk(id = "bad-tkp").copy(
            category = "TKP",
            subCategory = "PELAYANAN_PUBLIK",
            options = listOf(
                RawOptionJson("a", "Satu", 5),
                RawOptionJson("b", "Dua", 5),
                RawOptionJson("c", "Tiga", 3),
                RawOptionJson("d", "Empat", 2),
                RawOptionJson("e", "Lima", 1),
            ),
        )
        assertTrue(
            QuestionValidator.validate(badTkp, emptySet(), false)
                .any { it.code == "INVALID_TKP_SCORES" },
        )

        val missingSlot = validTwk(id = "bad-slot", stem = "Loket {tidak_ada} sedang ramai.")
        assertTrue(
            QuestionValidator.validate(missingSlot, emptySet(), false)
                .any { it.code == "MISSING_PLACEHOLDER_SOURCE" },
        )

        val traversalAsset = validTwk(id = "bad-img").copy(stemImage = "../../secret.png")
        assertTrue(
            QuestionValidator.validate(traversalAsset, emptySet(), isExternalImport = false)
                .any { it.code == "UNSAFE_IMAGE" },
        )

        val externalPath = validTwk(id = "bad-ext").copy(stemImage = "images/a.png")
        assertTrue(
            QuestionValidator.validate(externalPath, emptySet(), isExternalImport = true)
                .any { it.code == "UNSAFE_IMAGE" },
        )

        val validBase64 = validTwk(id = "ok-ext").copy(
            stemImage = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
        )
        assertTrue(QuestionValidator.validate(validBase64, emptySet(), isExternalImport = true).isEmpty())
    }

    @Test
    fun linterFlagsOptionLettersUnreviewedNearDuplicatesAndLongestBias() {
        val linter = QuestionLinter()

        val q1 = validTwk(
            id = "q-1",
            stem = "Aparatur sipil negara wajib menjaga netralitas dalam penyelenggaraan pemilu nasional.",
            explanation = "Berdasarkan aturan, jawaban A adalah pilihan paling tepat.",
            reviewed = false,
            bestText = "Jawaban yang sangat panjang sekali melebihi seluruh opsi pengecoh lainnya",
            otherTextPrefix = "Pendek",
        )
        val w1 = linter.lintQuestion(q1)
        assertTrue(w1.any { it.code == "UNREVIEWED" })
        assertTrue(w1.any { it.code == "EXPLANATION_MENTIONS_LETTER" })

        val q2 = q1.copy(
            id = "q-2",
            stem = "Aparatur sipil negara wajib menjaga netralitas dalam penyelenggaraan pemilu nasional!",
            explanation = "Netralitas adalah kewajiban.",
            reviewed = true,
        )
        val w2 = linter.lintQuestion(q2)
        assertTrue(w2.any { it.code == "NEAR_DUPLICATE" })

        // Add 3 more questions where best option is strictly longest so ratio = 5/5 = 100% > 40%
        repeat(3) { idx ->
            linter.lintQuestion(
                validTwk(
                    id = "q-long-$idx",
                    stem = "Soal berbeda nomor $idx tentang tata kelola pemerintahan yang bersih.",
                    bestText = "Ini merupakan jawaban benar yang paling panjang dibandingkan seluruh pengecoh",
                    otherTextPrefix = "Opsi",
                ),
            )
        }
        val packWarnings = linter.finishPackLint("pack-bias")
        assertEquals(1, packWarnings.size)
        assertEquals("LONGEST_OPTION_BIAS", packWarnings.first().code)
    }
}
