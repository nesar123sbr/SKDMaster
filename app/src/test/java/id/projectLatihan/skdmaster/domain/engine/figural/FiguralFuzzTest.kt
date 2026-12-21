package id.projectLatihan.skdmaster.domain.engine.figural

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FiguralFuzzTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val randomProvider = SeededRandomProvider()

    @Test
    fun symmetryAwareCanonicalizerDetectsVisualEquivalenceAndChirality() {
        // Square rotated 90°, 180°, 270° is visually identical to 0°
        val sq0 = Figure(listOf(FigureElement(ShapeType.SQUARE, rotationDeg = 0, fill = FillPattern.STRIPED)))
        val sq90 = Figure(listOf(FigureElement(ShapeType.SQUARE, rotationDeg = 90, fill = FillPattern.STRIPED)))
        val sq270 = Figure(listOf(FigureElement(ShapeType.SQUARE, rotationDeg = 270, fill = FillPattern.STRIPED)))
        assertTrue(FigureCanonicalizer.areVisuallyIdentical(sq0, sq90))
        assertTrue(FigureCanonicalizer.areVisuallyIdentical(sq0, sq270))

        // Circle at any rotation is identical
        val c0 = Figure(listOf(FigureElement(ShapeType.CIRCLE, rotationDeg = 0)))
        val c45 = Figure(listOf(FigureElement(ShapeType.CIRCLE, rotationDeg = 45)))
        assertTrue(FigureCanonicalizer.areVisuallyIdentical(c0, c45))

        // Rectangle has 180° symmetry, not 90°
        val r0 = Figure(listOf(FigureElement(ShapeType.RECTANGLE, rotationDeg = 0)))
        val r180 = Figure(listOf(FigureElement(ShapeType.RECTANGLE, rotationDeg = 180)))
        val r90 = Figure(listOf(FigureElement(ShapeType.RECTANGLE, rotationDeg = 90)))
        assertTrue(FigureCanonicalizer.areVisuallyIdentical(r0, r180))
        assertFalse(FigureCanonicalizer.areVisuallyIdentical(r0, r90))

        // Arrow mirrored horizontally at 90° equals arrow at 270°
        val arrowRight = Figure(listOf(FigureElement(ShapeType.ARROW, rotationDeg = 90)))
        val arrowLeft = Figure(listOf(FigureElement(ShapeType.ARROW, rotationDeg = 270)))
        assertTrue(FigureCanonicalizer.areVisuallyIdentical(FigureTransforms.mirrorHorizontal(arrowRight), arrowLeft))

        // Chiral L-shape mirrored is visually distinct from unmirrored, and double-mirror is identity
        val lShape = Figure(listOf(FigureElement(ShapeType.L_SHAPE, slot = GridSlot.TOP_LEFT, rotationDeg = 90)))
        val lMirrored = FigureTransforms.mirrorHorizontal(lShape)
        assertFalse(FigureCanonicalizer.areVisuallyIdentical(lShape, lMirrored))
        assertTrue(FigureCanonicalizer.areVisuallyIdentical(lShape, FigureTransforms.mirrorHorizontal(lMirrored)))

        // Verifier MUST reject duplicate visual options (e.g. square 0° and square 90°)
        val dupOptions = listOf(
            sq0,
            sq90,
            Figure(listOf(FigureElement(ShapeType.CIRCLE))),
            Figure(listOf(FigureElement(ShapeType.TRIANGLE))),
            Figure(listOf(FigureElement(ShapeType.ARROW))),
        )
        assertFalse(FiguralVerifier.verifyOptions(sq0, dupOptions, listOf(5, 0, 0, 0, 0)))
    }

    @Test
    fun fuzz1000SeedsAllFiguralGeneratorsHaveZeroVisualDuplicates() {
        val serialGen = FiguralSerialGenerator(randomProvider, json)
        val analogyGen = FiguralAnalogyGenerator(randomProvider, json)
        val matrixGen = FiguralMatrixGenerator(randomProvider, json)

        val generators = listOf(
            serialGen to RawQuestionJson("fuzz-fig-ser", "GENERATOR", "TIU", "FIGURAL_SERIAL", generator = "figural.serial"),
            analogyGen to RawQuestionJson("fuzz-fig-ana", "GENERATOR", "TIU", "FIGURAL_ANALOGI", generator = "figural.analogy"),
            matrixGen to RawQuestionJson("fuzz-fig-mat", "GENERATOR", "TIU", "FIGURAL_MATRIKS", generator = "figural.matrix"),
        )

        for ((gen, raw) in generators) {
            val promptKeys = HashSet<String>()
            for (i in 0 until 1_000) {
                val seed = StableSeed.questionSeed(raw.id, "fuzz-fig-6", i)
                val resolved = gen.generate(raw, seed)
                assertNotNull("Figural generator ${gen.name} failed at seed #$i", resolved)
                val q = resolved!!
                assertNotNull(q.figurePromptJson)
                assertEquals(5, q.options.size)
                assertEquals(1, q.options.count { it.score == 5 })
                assertEquals(4, q.options.count { it.score == 0 })

                val optionFigures = q.options.map { opt ->
                    assertNotNull(opt.figureJson)
                    assertTrue(opt.text.isNotBlank()) // TalkBack description
                    json.decodeFromString(Figure.serializer(), opt.figureJson!!)
                }
                assertTrue(
                    "Visual duplicate options detected in ${gen.name} at seed #$i!",
                    FigureCanonicalizer.allVisuallyDistinct(optionFigures),
                )
                promptKeys.add(q.figurePromptJson!!)
            }
            assertTrue("Expected rich variety for ${gen.name}", promptKeys.size > 50)
            // Determinism
            val detSeed = StableSeed.questionSeed(raw.id, "det-fig", 101)
            assertEquals(gen.generate(raw, detSeed), gen.generate(raw, detSeed))
        }
    }
}
