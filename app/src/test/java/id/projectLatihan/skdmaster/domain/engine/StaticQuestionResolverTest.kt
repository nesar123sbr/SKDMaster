package id.projectLatihan.skdmaster.domain.engine

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.model.RawOptionJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticQuestionResolverTest {

    private val resolver = StaticQuestionResolver(SeededRandomProvider())

    @Test
    fun resolvesSlotsDeterministicallyAndKeepsPinnedOptionsFixed() {
        val raw = RawQuestionJson(
            id = "tkp-test-01",
            kind = "STATIC",
            category = "TKP",
            subCategory = "PELAYANAN_PUBLIK",
            stem = "Loket {layanan} mengalami gangguan.",
            slots = mapOf("layanan" to listOf("kependudukan", "perizinan", "pajak")),
            options = listOf(
                RawOptionJson("a", "Opsi 1", 5),
                RawOptionJson("b", "Opsi 2", 4),
                RawOptionJson("c", "Opsi 3", 3),
                RawOptionJson("d", "Opsi 4", 2),
                RawOptionJson("e", "Opsi 5 (tetap di akhir)", 1, pinned = true),
            ),
            explanation = "Penjelasan layanan {layanan}.",
        )

        val seed = StableSeed.questionSeed(raw.id, "att-1", 0)
        val first = resolver.resolve(raw, seed)
        val second = resolver.resolve(raw, seed)

        assertEquals(first, second)
        assertFalse(first.stem.contains("{layanan}"))
        assertFalse(first.explanation.contains("{layanan}"))
        assertEquals("e", first.options.last().id)
        assertTrue(first.options.map { it.score }.sorted() == listOf(1, 2, 3, 4, 5))
    }
}
