package id.projectLatihan.skdmaster.domain.engine.figural

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.generator.QuestionGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.json.Json
import kotlin.random.Random

private val ORIENTED_SHAPES = listOf(
    ShapeType.ARROW,
    ShapeType.TRIANGLE,
    ShapeType.SEMICIRCLE,
    ShapeType.L_SHAPE,
)

private val ALL_SHAPES = listOf(
    ShapeType.CIRCLE,
    ShapeType.SQUARE,
    ShapeType.TRIANGLE,
    ShapeType.ARROW,
    ShapeType.SEMICIRCLE,
    ShapeType.L_SHAPE,
    ShapeType.PLUS,
)

private fun buildVerifiedFiguralOptions(
    expected: Figure,
    distractorCandidates: List<Figure>,
    json: Json,
    rng: Random,
): List<ResolvedOption>? {
    val uniqueDistractors = mutableListOf<Figure>()
    val usedKeys = hashSetOf(FigureCanonicalizer.canonicalKey(expected))
    for (cand in distractorCandidates) {
        if (uniqueDistractors.size >= 4) break
        val key = FigureCanonicalizer.canonicalKey(cand)
        if (usedKeys.add(key)) {
            uniqueDistractors.add(cand)
        }
    }
    if (uniqueDistractors.size < 4) return null

    val paired = (listOf(expected to 5) + uniqueDistractors.map { it to 0 }).shuffled(rng)
    val figs = paired.map { it.first }
    val scores = paired.map { it.second }
    if (!FiguralVerifier.verifyOptions(expected, figs, scores)) return null

    return paired.mapIndexed { idx, (fig, score) ->
        ResolvedOption(
            id = if (score == 5) "ans" else "d$idx",
            text = FigureCanonicalizer.describeFigure(fig),
            score = score,
            figureJson = json.encodeToString(Figure.serializer(), fig),
        )
    }
}

class FiguralSerialGenerator(
    private val randomProvider: RandomProvider,
    private val json: Json,
) : QuestionGenerator {
    override val name: String = "figural.serial"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        repeat(60) {
            val built = when (diff) {
                1 -> when (rng.nextInt(2)) {
                    0 -> buildRotateAndFillSeries(rng)
                    else -> buildCountAndFillSeries(rng)
                }
                2 -> when (rng.nextInt(3)) {
                    0 -> buildRotateAndFillSeries(rng)
                    1 -> buildPerimeterOrbitSeries(rng)
                    else -> buildCountAndFillSeries(rng)
                }
                else -> when (rng.nextInt(2)) {
                    0 -> buildDualElementSeries(rng)
                    else -> buildPerimeterOrbitSeries(rng)
                }
            }
            val options = buildVerifiedFiguralOptions(built.target, built.distractors, json, rng) ?: return@repeat
            val prompt = FiguralPrompt.Serial(built.sequence)

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.FIGURAL_SERIAL,
                difficulty = diff,
                stem = "Perhatikan urutan 4 gambar berikut. Manakah gambar ke-5 yang tepat melanjutkan pola?",
                figurePromptJson = json.encodeToString(FiguralPrompt.serializer(), prompt),
                options = options,
                explanation = built.explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class BuiltSerial(
        val sequence: List<Figure>,
        val target: Figure,
        val distractors: List<Figure>,
        val explanation: String,
    )

    private fun buildRotateAndFillSeries(rng: Random): BuiltSerial {
        val shape = ORIENTED_SHAPES[rng.nextInt(ORIENTED_SHAPES.size)]
        val startRot = listOf(0, 90, 180, 270)[rng.nextInt(4)]
        val stepDeg = if (rng.nextBoolean()) 90 else -90
        val startFill = rng.nextInt(FillPattern.entries.size)
        val fills = FillPattern.entries

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = shape,
                    slot = GridSlot.CENTER,
                    size = FigureSize.LARGE,
                    rotationDeg = ((startRot + i * stepDeg) % 360 + 360) % 360,
                    fill = fills[(startFill + i) % fills.size],
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        val distractors = listOf(
            FigureTransforms.rotateFigureCw(target, 90),
            FigureTransforms.rotateFigureCw(target, 180),
            FigureTransforms.rotateFigureCw(target, 270),
            FigureTransforms.cycleFill(target, 1),
            FigureTransforms.cycleFill(target, 2),
            FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(target, 90), 1),
        )
        val dirWord = if (stepDeg > 0) "searah jarum jam 90°" else "berlawanan arah jarum jam 90°"
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Setiap langkah, ${shape.labelId} berputar $dirWord sekaligus mengganti pola isian secara berurutan (kosong → arsir → titik → penuh).",
        )
    }

    private fun buildPerimeterOrbitSeries(rng: Random): BuiltSerial {
        val shape = ORIENTED_SHAPES[rng.nextInt(ORIENTED_SHAPES.size)]
        val startSlot = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
        val moveStep = if (rng.nextBoolean()) 1 else 2
        val fill = FillPattern.entries[rng.nextInt(FillPattern.entries.size)]

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = shape,
                    slot = startSlot.movePerimeterCw(i * moveStep),
                    size = FigureSize.SMALL,
                    rotationDeg = (i * 90) % 360,
                    fill = fill,
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        val distractors = listOf(
            FigureTransforms.movePerimeterCw(target, 1),
            FigureTransforms.movePerimeterCw(target, -1),
            FigureTransforms.rotateFigureCw(target, 90),
            FigureTransforms.rotateFigureCw(target, 180),
            FigureTransforms.cycleFill(target, 1),
            FigureTransforms.movePerimeterCw(FigureTransforms.rotateFigureCw(target, 90), 1),
        )
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Elemen berpindah $moveStep posisi searah jarum jam di tepi kotak sambil berputar 90° searah jarum jam setiap langkah.",
        )
    }

    private fun buildCountAndFillSeries(rng: Random): BuiltSerial {
        val shape = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE)[rng.nextInt(3)]
        val startFill = rng.nextInt(FillPattern.entries.size)
        val fills = FillPattern.entries

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = shape,
                    count = i + 1,
                    slot = GridSlot.CENTER,
                    size = FigureSize.MEDIUM,
                    fill = fills[(startFill + i) % fills.size],
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        val distractors = listOf(
            FigureTransforms.addCount(target, -1),
            FigureTransforms.addCount(target, 1),
            FigureTransforms.cycleFill(target, 1),
            FigureTransforms.cycleFill(target, 2),
            FigureTransforms.cycleFill(FigureTransforms.addCount(target, -1), 1),
        )
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Jumlah ${shape.labelId} bertambah +1 setiap gambar (1, 2, 3, 4, lalu 5) dan pola isiannya berganti satu tingkat per langkah.",
        )
    }

    private fun buildDualElementSeries(rng: Random): BuiltSerial {
        val orbitSlot = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
        val centerShape = ORIENTED_SHAPES[rng.nextInt(ORIENTED_SHAPES.size)]
        val fills = FillPattern.entries

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = centerShape,
                    slot = GridSlot.CENTER,
                    size = FigureSize.MEDIUM,
                    rotationDeg = (i * 90) % 360,
                    fill = fills[i % fills.size],
                ),
                FigureElement(
                    shape = ShapeType.CIRCLE,
                    slot = orbitSlot.movePerimeterCw(i * 2),
                    size = FigureSize.SMALL,
                    fill = FillPattern.SOLID,
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        val cEl = target.elements[0]
        val oEl = target.elements[1]
        val distractors = listOf(
            Figure(listOf(FigureTransforms.rotateElementCw(cEl, 90), oEl)),
            Figure(listOf(FigureTransforms.rotateElementCw(cEl, 180), oEl)),
            Figure(listOf(cEl, oEl.copy(slot = oEl.slot.movePerimeterCw(2)))),
            Figure(listOf(cEl, oEl.copy(slot = oEl.slot.movePerimeterCw(-2)))),
            Figure(listOf(cEl.copy(fill = FillPattern.DOTTED), oEl)),
        )
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Bentuk tengah berputar 90° searah jarum jam dan mengganti pola isian tiap langkah, sementara lingkaran kecil bergerak 2 langkah searah jarum jam.",
        )
    }
}

class FiguralAnalogyGenerator(
    private val randomProvider: RandomProvider,
    private val json: Json,
) : QuestionGenerator {
    override val name: String = "figural.analogy"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        repeat(60) {
            val built = when (diff) {
                1 -> when (rng.nextInt(2)) {
                    0 -> buildRotateAndFillAnalogy(rng)
                    else -> buildCountAndInvertAnalogy(rng)
                }
                2 -> when (rng.nextInt(3)) {
                    0 -> buildRotateAndFillAnalogy(rng)
                    1 -> buildCountAndInvertAnalogy(rng)
                    else -> buildPositionAndFillAnalogy(rng)
                }
                else -> when (rng.nextInt(2)) {
                    0 -> buildMirrorAnalogy(rng)
                    else -> buildPositionAndFillAnalogy(rng)
                }
            }
            val options = buildVerifiedFiguralOptions(built.target, built.distractors, json, rng) ?: return@repeat
            val prompt = FiguralPrompt.Analogy(built.a, built.b, built.c)

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.FIGURAL_ANALOGI,
                difficulty = diff,
                stem = "Perhatikan hubungan gambar pertama terhadap gambar kedua (A : B). Terapkan aturan yang sama pada gambar ketiga (C : ?) untuk menentukan gambar keempat.",
                figurePromptJson = json.encodeToString(FiguralPrompt.serializer(), prompt),
                options = options,
                explanation = built.explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class BuiltAnalogy(
        val a: Figure,
        val b: Figure,
        val c: Figure,
        val target: Figure,
        val distractors: List<Figure>,
        val explanation: String,
    )

    private fun buildRotateAndFillAnalogy(rng: Random): BuiltAnalogy {
        val shapes = ORIENTED_SHAPES.shuffled(rng)
        val rotStep = listOf(90, 180, 270)[rng.nextInt(3)]
        val fillStep = listOf(1, 2)[rng.nextInt(2)]
        val a = Figure(listOf(FigureElement(shapes[0], size = FigureSize.LARGE, rotationDeg = listOf(0, 90)[rng.nextInt(2)], fill = FillPattern.EMPTY)))
        val b = FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(a, rotStep), fillStep)
        val c = Figure(listOf(FigureElement(shapes[1], size = FigureSize.LARGE, rotationDeg = listOf(90, 180)[rng.nextInt(2)], fill = FillPattern.STRIPED)))
        val d = FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(c, rotStep), fillStep)
        val distractors = listOf(
            FigureTransforms.rotateFigureCw(d, 90),
            FigureTransforms.rotateFigureCw(d, 180),
            FigureTransforms.cycleFill(d, 1),
            FigureTransforms.cycleFill(d, 2),
            FigureTransforms.rotateFigureCw(c, rotStep),
        )
        return BuiltAnalogy(a, b, c, d, distractors, "Transformasi dari A ke B memutar bentuk ${rotStep}° searah jarum jam dan menggeser pola isian $fillStep tingkat. Aturan yang sama diterapkan pada C.")
    }

    private fun buildMirrorAnalogy(rng: Random): BuiltAnalogy {
        val rot1 = listOf(0, 90, 180)[rng.nextInt(3)]
        val rot2 = (rot1 + 90) % 360
        val slot1 = listOf(GridSlot.TOP_LEFT, GridSlot.BOTTOM_LEFT)[rng.nextInt(2)]
        val slot2 = if (slot1 == GridSlot.TOP_LEFT) GridSlot.BOTTOM_LEFT else GridSlot.TOP_LEFT
        val a = Figure(listOf(FigureElement(ShapeType.L_SHAPE, slot = slot1, size = FigureSize.MEDIUM, rotationDeg = rot1, fill = FillPattern.SOLID)))
        val b = FigureTransforms.mirrorHorizontal(a)
        val c = Figure(listOf(FigureElement(ShapeType.L_SHAPE, slot = slot2, size = FigureSize.MEDIUM, rotationDeg = rot2, fill = FillPattern.STRIPED)))
        val d = FigureTransforms.mirrorHorizontal(c)
        val distractors = listOf(
            FigureTransforms.rotateFigureCw(c, 90),
            FigureTransforms.rotateFigureCw(c, 180),
            FigureTransforms.rotateFigureCw(d, 90),
            FigureTransforms.cycleFill(d, 1),
            c.copy(elements = c.elements.map { it.copy(slot = it.slot.mirrorHorizontal()) }), // moved without mirroring shape
        )
        return BuiltAnalogy(a, b, c, d, distractors, "Gambar B adalah pencerminan horizontal (kiri↔kanan) dari A beserta posisi sudutnya. Menerapkan pencerminan horizontal pada C menghasilkan jawaban yang tepat.")
    }

    private fun buildCountAndInvertAnalogy(rng: Random): BuiltAnalogy {
        val shapes = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PLUS).shuffled(rng)
        val n1 = rng.nextInt(1, 3)
        val n2 = rng.nextInt(2, 4)
        val a = Figure(listOf(FigureElement(shapes[0], count = n1, size = FigureSize.MEDIUM, fill = FillPattern.EMPTY)))
        val b = Figure(listOf(FigureElement(shapes[0], count = n1 + 2, size = FigureSize.MEDIUM, fill = FillPattern.SOLID)))
        val c = Figure(listOf(FigureElement(shapes[1], count = n2, size = FigureSize.MEDIUM, fill = FillPattern.EMPTY)))
        val d = Figure(listOf(FigureElement(shapes[1], count = n2 + 2, size = FigureSize.MEDIUM, fill = FillPattern.SOLID)))
        val distractors = listOf(
            Figure(listOf(FigureElement(shapes[1], count = n2 + 1, size = FigureSize.MEDIUM, fill = FillPattern.SOLID))),
            Figure(listOf(FigureElement(shapes[1], count = n2 + 2, size = FigureSize.MEDIUM, fill = FillPattern.EMPTY))),
            Figure(listOf(FigureElement(shapes[1], count = n2 + 2, size = FigureSize.MEDIUM, fill = FillPattern.STRIPED))),
            Figure(listOf(FigureElement(shapes[1], count = n2 + 3, size = FigureSize.MEDIUM, fill = FillPattern.SOLID))),
            Figure(listOf(FigureElement(shapes[0], count = n2 + 2, size = FigureSize.MEDIUM, fill = FillPattern.SOLID))),
        )
        return BuiltAnalogy(a, b, c, d, distractors, "Dari A ke B, jumlah elemen bertambah +2 dan isiannya berubah dari kosong menjadi penuh gelap.")
    }

    private fun buildPositionAndFillAnalogy(rng: Random): BuiltAnalogy {
        val shapes = ALL_SHAPES.shuffled(rng)
        val slotA = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
        val slotC = slotA.movePerimeterCw(2)
        val a = Figure(listOf(FigureElement(shapes[0], slot = slotA, size = FigureSize.SMALL, fill = FillPattern.DOTTED)))
        val b = FigureTransforms.cycleFill(FigureTransforms.movePerimeterCw(a, 4), 1)
        val c = Figure(listOf(FigureElement(shapes[1], slot = slotC, size = FigureSize.SMALL, fill = FillPattern.EMPTY)))
        val d = FigureTransforms.cycleFill(FigureTransforms.movePerimeterCw(c, 4), 1)
        val distractors = listOf(
            FigureTransforms.movePerimeterCw(d, 2),
            FigureTransforms.movePerimeterCw(d, -2),
            FigureTransforms.cycleFill(d, 1),
            FigureTransforms.cycleFill(d, 2),
            FigureTransforms.movePerimeterCw(c, 4),
        )
        return BuiltAnalogy(a, b, c, d, distractors, "Dari A ke B, posisi elemen berpindah ke sisi berseberangan (4 langkah keliling) dan pola isian bergeser satu tingkat.")
    }
}

class FiguralMatrixGenerator(
    private val randomProvider: RandomProvider,
    private val json: Json,
) : QuestionGenerator {
    override val name: String = "figural.matrix"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        repeat(60) {
            val built = when (diff) {
                1 -> buildRowRotationAndFillMatrix(rng)
                2 -> when (rng.nextInt(2)) {
                    0 -> buildLatinSquareMatrix(rng)
                    else -> buildRowRotationAndFillMatrix(rng)
                }
                else -> when (rng.nextInt(2)) {
                    0 -> buildElementUnionMatrix(rng)
                    else -> buildLatinSquareMatrix(rng)
                }
            }
            val options = buildVerifiedFiguralOptions(built.target, built.distractors, json, rng) ?: return@repeat
            val prompt = FiguralPrompt.Matrix(built.cells)

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.FIGURAL_MATRIKS,
                difficulty = diff,
                stem = "Perhatikan matriks 3×3 berikut. Tentukan gambar yang tepat untuk mengisi kotak kosong (?) berdasarkan aturan baris dan kolom.",
                figurePromptJson = json.encodeToString(FiguralPrompt.serializer(), prompt),
                options = options,
                explanation = built.explanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private data class BuiltMatrix(
        val cells: List<Figure?>,
        val target: Figure,
        val distractors: List<Figure>,
        val explanation: String,
    )

    private fun buildLatinSquareMatrix(rng: Random): BuiltMatrix {
        val shapes = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PLUS, ShapeType.ARROW)
            .shuffled(rng).take(3)
        val fills = FillPattern.entries.shuffled(rng).take(3)

        val full = MutableList(9) { idx ->
            val r = idx / 3
            val c = idx % 3
            val shape = shapes[(r + c) % 3]
            val fill = fills[(r + 2 * c) % 3]
            Figure(listOf(FigureElement(shape = shape, size = FigureSize.LARGE, fill = fill)))
        }
        val target = full[8]
        val cells: List<Figure?> = full.take(8) + listOf(null)
        val distractors = listOf(
            Figure(listOf(FigureElement(shapes[0], size = FigureSize.LARGE, fill = target.elements[0].fill))),
            Figure(listOf(FigureElement(shapes[1], size = FigureSize.LARGE, fill = target.elements[0].fill))),
            Figure(listOf(FigureElement(shapes[2], size = FigureSize.LARGE, fill = fills[0]))),
            Figure(listOf(FigureElement(shapes[2], size = FigureSize.LARGE, fill = fills[1]))),
            Figure(listOf(FigureElement(shapes[2], size = FigureSize.LARGE, fill = fills[2]))),
            Figure(listOf(FigureElement(shapes[0], size = FigureSize.LARGE, fill = fills[0]))),
        )
        return BuiltMatrix(
            cells = cells,
            target = target,
            distractors = distractors,
            explanation = "Setiap baris dan kolom memuat tepat satu kali ketiga bentuk (${shapes.joinToString { it.labelId }}) dan tepat satu kali ketiga pola isian. Elemen yang belum muncul di baris dan kolom ke-3 adalah ${FigureCanonicalizer.describeFigure(target)}.",
        )
    }

    private fun buildRowRotationAndFillMatrix(rng: Random): BuiltMatrix {
        val rowShapes = ORIENTED_SHAPES.shuffled(rng).take(3)
        val rowFills = FillPattern.entries.shuffled(rng).take(3)
        val baseRots = listOf(0, 90, 180).shuffled(rng)

        val full = MutableList(9) { idx ->
            val r = idx / 3
            val c = idx % 3
            Figure(
                listOf(
                    FigureElement(
                        shape = rowShapes[r],
                        size = FigureSize.LARGE,
                        rotationDeg = (baseRots[r] + c * 90) % 360,
                        fill = rowFills[c],
                    ),
                ),
            )
        }
        val target = full[8]
        val cells: List<Figure?> = full.take(8) + listOf(null)
        val distractors = listOf(
            FigureTransforms.rotateFigureCw(target, 90),
            FigureTransforms.rotateFigureCw(target, 180),
            FigureTransforms.rotateFigureCw(target, 270),
            FigureTransforms.cycleFill(target, 1),
            FigureTransforms.cycleFill(target, 2),
        )
        return BuiltMatrix(
            cells = cells,
            target = target,
            distractors = distractors,
            explanation = "Setiap baris memakai bentuk yang sama yang berputar +90° searah jarum jam ke kanan, sedangkan setiap kolom memakai pola isian yang seragam.",
        )
    }

    private fun buildElementUnionMatrix(rng: Random): BuiltMatrix {
        val s1 = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.PLUS).shuffled(rng)
        val slots = listOf(
            GridSlot.TOP_LEFT to GridSlot.BOTTOM_RIGHT,
            GridSlot.TOP_RIGHT to GridSlot.BOTTOM_LEFT,
            GridSlot.TOP_CENTER to GridSlot.BOTTOM_CENTER,
        ).shuffled(rng)
        val fills = FillPattern.entries.shuffled(rng)

        val full = mutableListOf<Figure>()
        for (r in 0 until 3) {
            val (slA, slB) = slots[r]
            val fA = Figure(listOf(FigureElement(s1[r], slot = slA, size = FigureSize.SMALL, fill = fills[r])))
            val fB = Figure(listOf(FigureElement(s1[(r + 1) % 3], slot = slB, size = FigureSize.SMALL, fill = fills[(r + 1) % fills.size])))
            val fC = FigureTransforms.union(fA, fB)
            full.add(fA)
            full.add(fB)
            full.add(fC)
        }
        val target = full[8]
        val cells: List<Figure?> = full.take(8) + listOf(null)
        val e0 = target.elements[0]
        val e1 = target.elements[1]
        val distractors = listOf(
            Figure(listOf(e0)),
            Figure(listOf(e1)),
            Figure(listOf(e0.copy(slot = e0.slot.mirrorHorizontal()), e1)),
            Figure(listOf(e0, e1.copy(slot = e1.slot.mirrorVertical()))),
            Figure(listOf(e0.copy(fill = FillPattern.EMPTY), e1.copy(fill = FillPattern.EMPTY))),
            Figure(listOf(e0.copy(slot = GridSlot.CENTER), e1)),
        )
        return BuiltMatrix(
            cells = cells,
            target = target,
            distractors = distractors,
            explanation = "Pada setiap baris, kotak kolom ke-3 merupakan gabungan (superposisi) elemen dari kotak kolom ke-1 dan kolom ke-2.",
        )
    }
}
