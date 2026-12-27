package id.projectLatihan.skdmaster.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TestCategory {
    TWK,
    TIU,
    TKP,
}

@Serializable
enum class SubCategoryGroup {
    TWK_CORE,
    TIU_VERBAL,
    TIU_NUMERIK,
    TIU_FIGURAL,
    TKP_CORE,
}

@Serializable
enum class SubCategory(
    val category: TestCategory,
    val group: SubCategoryGroup,
    val displayTitle: String,
    val isFigural: Boolean = false,
) {
    // TWK (5)
    NASIONALISME(TestCategory.TWK, SubCategoryGroup.TWK_CORE, "Nasionalisme"),
    INTEGRITAS(TestCategory.TWK, SubCategoryGroup.TWK_CORE, "Integritas"),
    BELA_NEGARA(TestCategory.TWK, SubCategoryGroup.TWK_CORE, "Bela Negara"),
    EMPAT_KONSENSUS(TestCategory.TWK, SubCategoryGroup.TWK_CORE, "Empat Konsensus Dasar"),
    BAHASA_INDONESIA(TestCategory.TWK, SubCategoryGroup.TWK_CORE, "Bahasa Indonesia"),

    // TIU Verbal (3)
    SILOGISME(TestCategory.TIU, SubCategoryGroup.TIU_VERBAL, "Silogisme"),
    INDUKTIF(TestCategory.TIU, SubCategoryGroup.TIU_VERBAL, "Penalaran Induktif"),
    ANALITIS(TestCategory.TIU, SubCategoryGroup.TIU_VERBAL, "Penalaran Analitis"),

    // TIU Numerik (4)
    BERHITUNG(TestCategory.TIU, SubCategoryGroup.TIU_NUMERIK, "Berhitung"),
    DERET_ANGKA(TestCategory.TIU, SubCategoryGroup.TIU_NUMERIK, "Deret Angka"),
    PERBANDINGAN_KUANTITATIF(TestCategory.TIU, SubCategoryGroup.TIU_NUMERIK, "Perbandingan Kuantitatif"),
    SOAL_CERITA(TestCategory.TIU, SubCategoryGroup.TIU_NUMERIK, "Soal Cerita"),

    // TIU Figural (3)
    FIGURAL_SERIAL(TestCategory.TIU, SubCategoryGroup.TIU_FIGURAL, "Figural Serial", isFigural = true),
    FIGURAL_ANALOGI(TestCategory.TIU, SubCategoryGroup.TIU_FIGURAL, "Figural Analogi", isFigural = true),
    FIGURAL_MATRIKS(TestCategory.TIU, SubCategoryGroup.TIU_FIGURAL, "Figural Matriks", isFigural = true),

    // TKP (6)
    PELAYANAN_PUBLIK(TestCategory.TKP, SubCategoryGroup.TKP_CORE, "Pelayanan Publik"),
    JEJARING_KERJA(TestCategory.TKP, SubCategoryGroup.TKP_CORE, "Jejaring Kerja"),
    SOSIAL_BUDAYA(TestCategory.TKP, SubCategoryGroup.TKP_CORE, "Sosial Budaya"),
    ADAPTASI_TIK(TestCategory.TKP, SubCategoryGroup.TKP_CORE, "Adaptasi TIK"),
    PROFESIONALISME(TestCategory.TKP, SubCategoryGroup.TKP_CORE, "Profesionalisme"),
    ANTI_RADIKALISME(TestCategory.TKP, SubCategoryGroup.TKP_CORE, "Anti Radikalisme");

    companion object {
        fun byCategory(category: TestCategory): List<SubCategory> =
            entries.filter { it.category == category }

        fun fromCodeOrNull(code: String): SubCategory? =
            entries.firstOrNull { it.name.equals(code.trim(), ignoreCase = true) }
    }
}

@Serializable
enum class ThresholdProfile(val displayTitle: String) {
    UMUM("Umum"),
    CUMLAUDE_DIASPORA("Cumlaude / Diaspora"),
    DISABILITAS_PAPUA("Disabilitas / Putra-Putri Papua"),
    OLAHRAGAWAN_BERPRESTASI("Olahragawan Berprestasi"),
}
