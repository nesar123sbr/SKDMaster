package id.projectLatihan.skdmaster.core

import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SkdConfigTest {

    private val json = Json { ignoreUnknownKeys = false }

    private fun loadConfig(): SkdConfig {
        val candidates = listOf(
            File("src/main/assets/config/skd_config.json"),
            File("app/src/main/assets/config/skd_config.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("skd_config.json not found from ${File(".").absolutePath}")
        return json.decodeFromString(SkdConfig.serializer(), file.readText())
    }

    @Test
    fun skdConfigMatches2026RulesExactly() {
        val config = loadConfig()
        assertEquals(2026, config.syllabusYear)
        assertEquals(100, config.defaultDurationMinutes)
        assertEquals(130, config.visualImpairmentDurationMinutes)
        assertEquals(110, config.totalQuestions)
        assertEquals(550, config.maxTotalScore)

        val twk = config.categoryRule(TestCategory.TWK)
        assertEquals(30, twk.questionCount)
        assertEquals(150, twk.maxTotalScore)

        val tiu = config.categoryRule(TestCategory.TIU)
        assertEquals(35, tiu.questionCount)
        assertEquals(175, tiu.maxTotalScore)

        val tkp = config.categoryRule(TestCategory.TKP)
        assertEquals(45, tkp.questionCount)
        assertEquals(225, tkp.maxTotalScore)
    }

    @Test
    fun thresholdsMatchAllThreeProfiles() {
        val config = loadConfig()

        val umum = config.thresholdFor(ThresholdProfile.UMUM)
        assertEquals(65, umum.minTwk)
        assertEquals(80, umum.minTiu)
        assertEquals(166, umum.minTkp)
        assertNull(umum.minTotal)

        val cumlaude = config.thresholdFor(ThresholdProfile.CUMLAUDE_DIASPORA)
        assertEquals(311, cumlaude.minTotal)
        assertEquals(85, cumlaude.minTiu)

        val disabilitas = config.thresholdFor(ThresholdProfile.DISABILITAS_PAPUA)
        assertEquals(286, disabilitas.minTotal)
        assertEquals(60, disabilitas.minTiu)

        val atlet = config.thresholdFor(ThresholdProfile.OLAHRAGAWAN_BERPRESTASI)
        assertNull(atlet.minTwk)
        assertNull(atlet.minTiu)
        assertNull(atlet.minTkp)
        assertNull(atlet.minTotal)
        assertTrue(!atlet.hasFixedThresholds)
        assertTrue(config.simulationQuotaDisclaimer.contains("perkiraan", ignoreCase = true))
    }

    @Test
    fun subCategoryQuotasSumToExactCategoryTotalsAndExcludeRemovedTopics() {
        val config = loadConfig()
        assertEquals(21, SubCategory.entries.size)
        assertEquals(21, config.subCategoryQuotas.size)

        assertEquals(30, config.quotasFor(TestCategory.TWK).values.sum())
        assertEquals(35, config.quotasFor(TestCategory.TIU).values.sum())
        assertEquals(45, config.quotasFor(TestCategory.TKP).values.sum())

        val names = SubCategory.entries.map { it.name }.toSet()
        assertTrue("ANALOGI_KATA" !in names)
        assertTrue("KETIDAKSAMAAN_GAMBAR" !in names)
        assertNull(SubCategory.fromCodeOrNull("ANALOGI_KATA"))
        assertNull(SubCategory.fromCodeOrNull("KETIDAKSAMAAN_GAMBAR"))
    }

    @Test
    fun proportionalDurationScalesProperly() {
        val config = loadConfig()
        assertEquals(100, config.proportionalDurationMinutes(110, useVisualImpairmentDuration = false))
        assertEquals(130, config.proportionalDurationMinutes(110, useVisualImpairmentDuration = true))
        assertEquals(28, config.proportionalDurationMinutes(30, useVisualImpairmentDuration = false))
        assertEquals(32, config.proportionalDurationMinutes(35, useVisualImpairmentDuration = false))
        assertEquals(41, config.proportionalDurationMinutes(45, useVisualImpairmentDuration = false))
    }
}
