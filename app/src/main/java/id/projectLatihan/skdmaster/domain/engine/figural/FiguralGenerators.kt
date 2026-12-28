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
    prompt: FiguralPrompt? = null,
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
    val ok = if (prompt != null) {
        FiguralVerifier.verifyUnambiguousPrompt(prompt, expected, figs, scores)
    } else {
        FiguralVerifier.verifyOptions(expected, figs, scores)
    }
    if (!ok) return null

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
        repeat(60) { attemptIdx ->
            fun pickIdx(size: Int): Int =
                if (attemptIdx == 0 && context.preferredPatternIndex != null) {
                    Math.floorMod(context.preferredPatternIndex, size)
                } else {
                    rng.nextInt(size)
                }
            val built = when (diff) {
                1 -> when (pickIdx(4)) {
                    0 -> buildRotateAndFillSeries(rng)
                    1 -> buildCountAndFillSeries(rng)
                    2 -> FiguralExtraBuilders.buildSerialExtra(1, rng).let { BuiltSerial(it.seq, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildSerialExtra(2, rng).let { BuiltSerial(it.seq, it.target, it.distractors, it.explanation) }
                }
                2 -> when (pickIdx(5)) {
                    0 -> buildRotateAndFillSeries(rng)
                    1 -> buildPerimeterOrbitSeries(rng)
                    2 -> buildCountAndFillSeries(rng)
                    3 -> FiguralExtraBuilders.buildSerialExtra(0, rng).let { BuiltSerial(it.seq, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildSerialExtra(1, rng).let { BuiltSerial(it.seq, it.target, it.distractors, it.explanation) }
                }
                else -> when (pickIdx(5)) {
                    0 -> buildDualElementSeries(rng)
                    1 -> buildPerimeterOrbitSeries(rng)
                    2 -> FiguralExtraBuilders.buildSerialExtra(0, rng).let { BuiltSerial(it.seq, it.target, it.distractors, it.explanation) }
                    3 -> FiguralExtraBuilders.buildSerialExtra(2, rng).let { BuiltSerial(it.seq, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildSerialExtra(3, rng).let { BuiltSerial(it.seq, it.target, it.distractors, it.explanation) }
                }
            }
            val prompt = FiguralPrompt.Serial(built.sequence)
            val options = buildVerifiedFiguralOptions(built.target, built.distractors, json, rng, prompt) ?: return@repeat

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.FIGURAL_SERIAL,
                difficulty = diff,
                stem = "Perhatikan urutan 4 gambar berikut. Manakah gambar ke-5 yang tepat melanjutkan pola?",
                figurePromptJson = json.encodeToString(FiguralPrompt.serializer(), prompt),
                options = options,
                explanation = "${built.explanation} Cara cepat: lacak satu atribut (arah/isi/posisi/jumlah) dari gambar 1 ke 4 untuk menyingkirkan opsi yang salah.",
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
        val fillStep = listOf(1, 2, 3)[rng.nextInt(3)]
        val size = listOf(FigureSize.MEDIUM, FigureSize.LARGE)[rng.nextInt(2)]
        val slot = listOf(GridSlot.CENTER, GridSlot.TOP_CENTER, GridSlot.BOTTOM_CENTER)[rng.nextInt(3)]
        val fills = FillPattern.entries

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = shape,
                    slot = slot,
                    size = size,
                    rotationDeg = ((startRot + i * stepDeg) % 360 + 360) % 360,
                    fill = fills[(startFill + i * fillStep) % fills.size],
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        // Orthogonal 2x2+1 distractors (fixes C1 majority-attribute bias):
        // wrong rotation (reversed step or half-turn) x wrong fill (stale fill), plus 1 distinct corner
        val wrongRot = FigureTransforms.rotateFigureCw(target, 90)
        val wrongFill = FigureTransforms.cycleFill(target, 1)
        val bothWrong = FigureTransforms.cycleFill(wrongRot, 1)
        val extra = FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(target, 180), 2)
        val distractors = listOf(wrongRot, wrongFill, bothWrong, extra)
        val dirWord = if (stepDeg > 0) "searah jarum jam 90°" else "berlawanan arah jarum jam 90°"
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Setiap langkah, ${shape.labelId} berputar $dirWord sekaligus menggeser pola isian $fillStep tingkat (kosong → arsir → titik → penuh).",
        )
    }

    private fun buildPerimeterOrbitSeries(rng: Random): BuiltSerial {
        val shape = ORIENTED_SHAPES[rng.nextInt(ORIENTED_SHAPES.size)]
        val startSlot = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
        val moveStep = listOf(1, 2, -1, -2)[rng.nextInt(4)]
        val startRot = listOf(0, 90, 180, 270)[rng.nextInt(4)]
        val rotStep = if (rng.nextBoolean()) 90 else -90
        val fill = FillPattern.entries[rng.nextInt(FillPattern.entries.size)]

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = shape,
                    slot = startSlot.movePerimeterCw(i * moveStep),
                    size = FigureSize.SMALL,
                    rotationDeg = ((startRot + i * rotStep) % 360 + 360) % 360,
                    fill = fill,
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        // Orthogonal 2x2+1: (wrong slot) x (wrong rotation) + distinct pair
        val wrongSlot = FigureTransforms.movePerimeterCw(target, 1)
        val wrongRot = FigureTransforms.rotateFigureCw(target, 90)
        val bothWrong = FigureTransforms.movePerimeterCw(wrongRot, 1)
        val extra = FigureTransforms.movePerimeterCw(FigureTransforms.rotateFigureCw(target, 180), -1)
        val distractors = listOf(wrongSlot, wrongRot, bothWrong, extra)
        val dirPos = if (moveStep > 0) "${moveStep} posisi searah jarum jam" else "${-moveStep} posisi berlawanan arah jarum jam"
        val dirRot = if (rotStep > 0) "90° searah jarum jam" else "90° berlawanan arah jarum jam"
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Elemen berpindah $dirPos di tepi kotak sambil berputar $dirRot setiap langkah.",
        )
    }

    private fun buildCountAndFillSeries(rng: Random): BuiltSerial {
        val shape = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PLUS, ShapeType.RECTANGLE)[rng.nextInt(5)]
        val startCount = 1 // keeps target=5 so addCount(target, +1)=6 never clamps and leaks count frequency
        val startFill = rng.nextInt(FillPattern.entries.size)
        val fillStep = listOf(1, 2, 3)[rng.nextInt(3)]
        val size = listOf(FigureSize.SMALL, FigureSize.MEDIUM)[rng.nextInt(2)]
        val slot = listOf(GridSlot.CENTER, GridSlot.TOP_CENTER, GridSlot.BOTTOM_CENTER)[rng.nextInt(3)]
        val fills = FillPattern.entries

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = shape,
                    count = startCount + i,
                    slot = slot,
                    size = size,
                    fill = fills[(startFill + i * fillStep) % fills.size],
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        // Orthogonal 2x2+1: (wrong count) x (wrong fill) + distinct pair
        val wrongCount = FigureTransforms.addCount(target, -1)
        val wrongFill = FigureTransforms.cycleFill(target, 1)
        val bothWrong = FigureTransforms.cycleFill(wrongCount, 1)
        val extra = FigureTransforms.cycleFill(FigureTransforms.addCount(target, 1), 2)
        val distractors = listOf(wrongCount, wrongFill, bothWrong, extra)
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Jumlah ${shape.labelId} bertambah +1 setiap gambar ($startCount → ${startCount + 4}) dan pola isiannya bergeser $fillStep tingkat per langkah.",
        )
    }

    private fun buildDualElementSeries(rng: Random): BuiltSerial {
        val orbitSlot = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
        val orbitShape = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PLUS)[rng.nextInt(4)]
        val orbitStep = listOf(1, 2, -1, -2)[rng.nextInt(4)]
        val centerShape = ORIENTED_SHAPES[rng.nextInt(ORIENTED_SHAPES.size)]
        val startRot = listOf(0, 90, 180, 270)[rng.nextInt(4)]
        val startFill = rng.nextInt(FillPattern.entries.size)
        val orbitFill = FillPattern.entries[rng.nextInt(FillPattern.entries.size)]
        val fills = FillPattern.entries

        fun atStep(i: Int): Figure = Figure(
            listOf(
                FigureElement(
                    shape = centerShape,
                    slot = GridSlot.CENTER,
                    size = FigureSize.MEDIUM,
                    rotationDeg = (startRot + i * 90) % 360,
                    fill = fills[(startFill + i) % fills.size],
                ),
                FigureElement(
                    shape = orbitShape,
                    slot = orbitSlot.movePerimeterCw(i * orbitStep),
                    size = FigureSize.SMALL,
                    fill = orbitFill,
                ),
            ),
        )

        val seq = List(4) { atStep(it) }
        val target = atStep(4)
        val cEl = target.elements[0]
        val oEl = target.elements[1]
        // Orthogonal 2x2+1 across center element & orbit element
        val wrongCenter = FigureTransforms.rotateElementCw(cEl, 90)
        val wrongOrbit = oEl.copy(slot = oEl.slot.movePerimeterCw(if (orbitStep == 1) 2 else 1))
        val altCenter = FigureTransforms.rotateElementCw(cEl, 180).copy(fill = fills[(cEl.fill.ordinal + 2) % fills.size])
        val altOrbit = oEl.copy(slot = oEl.slot.movePerimeterCw(-2))
        val distractors = listOf(
            Figure(listOf(wrongCenter, oEl)),
            Figure(listOf(cEl, wrongOrbit)),
            Figure(listOf(wrongCenter, wrongOrbit)),
            Figure(listOf(altCenter, altOrbit)),
        )
        return BuiltSerial(
            sequence = seq,
            target = target,
            distractors = distractors,
            explanation = "Bentuk tengah berputar 90° searah jarum jam dan mengganti pola isian tiap langkah, sementara ${orbitShape.labelId} kecil bergerak ${kotlin.math.abs(orbitStep)} langkah ${if (orbitStep > 0) "searah" else "berlawanan"} jarum jam.",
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
                1 -> when (rng.nextInt(4)) {
                    0 -> buildRotateAndFillAnalogy(rng)
                    1 -> buildCountAndInvertAnalogy(rng)
                    2 -> FiguralExtraBuilders.buildAnalogyExtra(0, rng).let { BuiltAnalogy(it.a, it.b, it.c, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildAnalogyExtra(2, rng).let { BuiltAnalogy(it.a, it.b, it.c, it.target, it.distractors, it.explanation) }
                }
                2 -> when (rng.nextInt(5)) {
                    0 -> buildRotateAndFillAnalogy(rng)
                    1 -> buildCountAndInvertAnalogy(rng)
                    2 -> buildPositionAndFillAnalogy(rng)
                    3 -> FiguralExtraBuilders.buildAnalogyExtra(0, rng).let { BuiltAnalogy(it.a, it.b, it.c, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildAnalogyExtra(3, rng).let { BuiltAnalogy(it.a, it.b, it.c, it.target, it.distractors, it.explanation) }
                }
                else -> when (rng.nextInt(4)) {
                    0 -> buildMirrorAnalogy(rng)
                    1 -> buildPositionAndFillAnalogy(rng)
                    2 -> FiguralExtraBuilders.buildAnalogyExtra(1, rng).let { BuiltAnalogy(it.a, it.b, it.c, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildAnalogyExtra(3, rng).let { BuiltAnalogy(it.a, it.b, it.c, it.target, it.distractors, it.explanation) }
                }
            }
            val prompt = FiguralPrompt.Analogy(built.a, built.b, built.c)
            val options = buildVerifiedFiguralOptions(built.target, built.distractors, json, rng, prompt) ?: return@repeat

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.FIGURAL_ANALOGI,
                difficulty = diff,
                stem = "Perhatikan hubungan gambar pertama terhadap gambar kedua (A : B). Terapkan aturan yang sama pada gambar ketiga (C : ?) untuk menentukan gambar keempat.",
                figurePromptJson = json.encodeToString(FiguralPrompt.serializer(), prompt),
                options = options,
                explanation = "${built.explanation} Cara cepat: catat perubahan tepat dari gambar pertama ke kedua (putar/cermin/isi/jumlah), lalu terapkan pada gambar ketiga.",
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
        val fillStep = listOf(1, 2, 3)[rng.nextInt(3)]
        val rots = listOf(0, 90, 180, 270)
        val fills = FillPattern.entries
        val sizeA = listOf(FigureSize.MEDIUM, FigureSize.LARGE)[rng.nextInt(2)]
        val sizeC = listOf(FigureSize.MEDIUM, FigureSize.LARGE)[rng.nextInt(2)]
        val a = Figure(listOf(FigureElement(shape = shapes[0], size = sizeA, rotationDeg = rots[rng.nextInt(4)], fill = fills[rng.nextInt(4)])))
        val b = FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(a, rotStep), fillStep)
        val c = Figure(listOf(FigureElement(shape = shapes[1], size = sizeC, rotationDeg = rots[rng.nextInt(4)], fill = fills[rng.nextInt(4)])))
        val d = FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(c, rotStep), fillStep)
        // Orthogonal 2x2+1: (wrong rotation) x (wrong fill) + distinct corner
        val wRot = FigureTransforms.rotateFigureCw(d, 90)
        val wFill = FigureTransforms.cycleFill(d, 1)
        val bothW = FigureTransforms.cycleFill(wRot, 1)
        val extra = FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(d, 180), 2)
        val distractors = listOf(wRot, wFill, bothW, extra)
        return BuiltAnalogy(a, b, c, d, distractors, "Transformasi dari A ke B memutar bentuk ${rotStep}° searah jarum jam dan menggeser pola isian $fillStep tingkat. Aturan yang sama diterapkan pada C.")
    }

    private fun buildMirrorAnalogy(rng: Random): BuiltAnalogy {
        val rots = listOf(0, 90, 180, 270)
        val rot1 = rots[rng.nextInt(4)]
        val rot2 = rots[rng.nextInt(4)]
        val sideSlots = listOf(GridSlot.TOP_LEFT, GridSlot.MID_LEFT, GridSlot.BOTTOM_LEFT, GridSlot.TOP_RIGHT, GridSlot.MID_RIGHT, GridSlot.BOTTOM_RIGHT)
        val slot1 = sideSlots[rng.nextInt(sideSlots.size)]
        val slot2 = sideSlots.filter { it != slot1 }[rng.nextInt(sideSlots.size - 1)]
        val fills = FillPattern.entries
        val a = Figure(listOf(FigureElement(shape = ShapeType.L_SHAPE, slot = slot1, size = FigureSize.MEDIUM, rotationDeg = rot1, fill = fills[rng.nextInt(4)])))
        val b = FigureTransforms.mirrorHorizontal(a)
        val c = Figure(listOf(FigureElement(shape = ShapeType.L_SHAPE, slot = slot2, size = FigureSize.MEDIUM, rotationDeg = rot2, fill = fills[rng.nextInt(4)])))
        val d = FigureTransforms.mirrorHorizontal(c)
        // Orthogonal 2x2+1: (wrong mirror/rot) x (wrong fill) + distinct slot/rot
        val wOrient = FigureTransforms.rotateFigureCw(d, 90)
        val wFill = FigureTransforms.cycleFill(d, 1)
        val bothW = FigureTransforms.cycleFill(wOrient, 1)
        val extra = FigureTransforms.cycleFill(d.copy(elements = d.elements.map { it.copy(slot = it.slot.mirrorVertical(), rotationDeg = (it.rotationDeg + 180) % 360) }), 2)
        val distractors = listOf(wOrient, wFill, bothW, extra)
        return BuiltAnalogy(a, b, c, d, distractors, "Gambar B adalah pencerminan horizontal (kiri↔kanan) dari A beserta posisi sudutnya. Menerapkan pencerminan horizontal pada C menghasilkan jawaban yang tepat.")
    }

    private fun buildCountAndInvertAnalogy(rng: Random): BuiltAnalogy {
        val shapes = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PLUS, ShapeType.RECTANGLE).shuffled(rng)
        val n1 = rng.nextInt(1, 4)
        val n2 = rng.nextInt(1, 4)
        val delta = listOf(1, 2)[rng.nextInt(2)]
        val fillA = FillPattern.entries[rng.nextInt(4)]
        val fillB = FillPattern.entries[(fillA.ordinal + 2) % 4]
        val fillC = FillPattern.entries[rng.nextInt(4)]
        val fillD = FillPattern.entries[(fillC.ordinal + 2) % 4]
        val a = Figure(listOf(FigureElement(shape = shapes[0], count = n1, size = FigureSize.MEDIUM, fill = fillA)))
        val b = Figure(listOf(FigureElement(shape = shapes[0], count = n1 + delta, size = FigureSize.MEDIUM, fill = fillB)))
        val c = Figure(listOf(FigureElement(shape = shapes[1], count = n2, size = FigureSize.MEDIUM, fill = fillC)))
        val d = Figure(listOf(FigureElement(shape = shapes[1], count = n2 + delta, size = FigureSize.MEDIUM, fill = fillD)))
        // Orthogonal 2x2+1: (wrong count) x (wrong fill) + distinct pair
        val wCount = n2 + if (delta == 2) 1 else 2
        val distractors = listOf(
            Figure(listOf(FigureElement(shape = shapes[1], count = wCount, size = FigureSize.MEDIUM, fill = fillD))),
            Figure(listOf(FigureElement(shape = shapes[1], count = n2 + delta, size = FigureSize.MEDIUM, fill = fillC))),
            Figure(listOf(FigureElement(shape = shapes[1], count = wCount, size = FigureSize.MEDIUM, fill = fillC))),
            Figure(listOf(FigureElement(shape = shapes[1], count = (n2 + delta + 1).coerceAtMost(6), size = FigureSize.MEDIUM, fill = FillPattern.entries[(fillD.ordinal + 1) % 4]))),
        )
        return BuiltAnalogy(a, b, c, d, distractors, "Dari A ke B, jumlah elemen bertambah +$delta dan isiannya bergeser 2 tingkat.")
    }

    private fun buildPositionAndFillAnalogy(rng: Random): BuiltAnalogy {
        val shapes = ALL_SHAPES.shuffled(rng)
        val slotA = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
        val slotC = GridSlot.PERIMETER_RING.filter { it != slotA }[rng.nextInt(GridSlot.PERIMETER_RING.size - 1)]
        val moveStep = listOf(2, 3, 4, 5)[rng.nextInt(4)]
        val fillStep = listOf(1, 2, 3)[rng.nextInt(3)]
        val fills = FillPattern.entries
        val a = Figure(listOf(FigureElement(shape = shapes[0], slot = slotA, size = FigureSize.SMALL, fill = fills[rng.nextInt(4)])))
        val b = FigureTransforms.cycleFill(FigureTransforms.movePerimeterCw(a, moveStep), fillStep)
        val c = Figure(listOf(FigureElement(shape = shapes[1], slot = slotC, size = FigureSize.SMALL, fill = fills[rng.nextInt(4)])))
        val d = FigureTransforms.cycleFill(FigureTransforms.movePerimeterCw(c, moveStep), fillStep)
        // Orthogonal 2x2+1: (wrong slot) x (wrong fill) + distinct pair
        val wSlot = FigureTransforms.movePerimeterCw(d, 2)
        val wFill = FigureTransforms.cycleFill(d, 1)
        val bothW = FigureTransforms.cycleFill(wSlot, 1)
        val extra = FigureTransforms.cycleFill(FigureTransforms.movePerimeterCw(d, -2), 2)
        val distractors = listOf(wSlot, wFill, bothW, extra)
        return BuiltAnalogy(a, b, c, d, distractors, "Dari A ke B, posisi elemen berpindah $moveStep langkah searah jarum jam di tepi kotak dan pola isian bergeser $fillStep tingkat.")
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
                1 -> when (rng.nextInt(3)) {
                    0 -> buildRowRotationAndFillMatrix(rng)
                    1 -> FiguralExtraBuilders.buildMatrixExtra(0, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildMatrixExtra(4, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                }
                2 -> when (rng.nextInt(6)) {
                    0 -> buildLatinSquareMatrix(rng)
                    1 -> buildRowRotationAndFillMatrix(rng)
                    2 -> FiguralExtraBuilders.buildMatrixExtra(1, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                    3 -> FiguralExtraBuilders.buildMatrixExtra(2, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                    4 -> FiguralExtraBuilders.buildMatrixExtra(4, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildMatrixExtra(5, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                }
                else -> when (rng.nextInt(6)) {
                    0 -> buildElementUnionMatrix(rng)
                    1 -> buildLatinSquareMatrix(rng)
                    2 -> FiguralExtraBuilders.buildMatrixExtra(2, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                    3 -> FiguralExtraBuilders.buildMatrixExtra(3, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                    4 -> FiguralExtraBuilders.buildMatrixExtra(5, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                    else -> FiguralExtraBuilders.buildMatrixExtra(6, rng).let { BuiltMatrix(it.cells, it.target, it.distractors, it.explanation) }
                }
            }
            val prompt = FiguralPrompt.Matrix(built.cells)
            val options = buildVerifiedFiguralOptions(built.target, built.distractors, json, rng, prompt) ?: return@repeat

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.FIGURAL_MATRIKS,
                difficulty = diff,
                stem = "Perhatikan matriks 3×3 berikut. Tentukan gambar yang tepat untuk mengisi kotak kosong (?) berdasarkan aturan baris dan kolom.",
                figurePromptJson = json.encodeToString(FiguralPrompt.serializer(), prompt),
                options = options,
                explanation = "${built.explanation} Cara cepat: cocokkan aturan pada baris 1 dan baris 2 lebih dulu, lalu cek silang per kolom sebelum memilih.",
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
        val tShape = target.elements[0].shape
        val tFill = target.elements[0].fill
        val otherShapes = shapes.filter { it != tShape }
        val otherFills = fills.filter { it != tFill }
        val cells: List<Figure?> = full.take(8) + listOf(null)
        // Balanced orthogonal 2x2+1 grid (eliminates C1 shapes[2] bias!)
        val distractors = listOf(
            Figure(listOf(FigureElement(otherShapes[0], size = FigureSize.LARGE, fill = tFill))),
            Figure(listOf(FigureElement(tShape, size = FigureSize.LARGE, fill = otherFills[0]))),
            Figure(listOf(FigureElement(otherShapes[0], size = FigureSize.LARGE, fill = otherFills[0]))),
            Figure(listOf(FigureElement(otherShapes[1], size = FigureSize.LARGE, fill = otherFills[1]))),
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
        val wRot = FigureTransforms.rotateFigureCw(target, 90)
        val wFill = FigureTransforms.cycleFill(target, 1)
        val bothW = FigureTransforms.cycleFill(wRot, 1)
        val extra = FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(target, 180), 2)
        val distractors = listOf(wRot, wFill, bothW, extra)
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
        val altFill0 = FillPattern.entries[(FillPattern.entries.indexOf(e0.fill) + 1) % FillPattern.entries.size]
        val altFill1 = FillPattern.entries[(FillPattern.entries.indexOf(e1.fill) + 1) % FillPattern.entries.size]
        val altFill0b = FillPattern.entries[(FillPattern.entries.indexOf(e0.fill) + 2) % FillPattern.entries.size]
        val altFill1b = FillPattern.entries[(FillPattern.entries.indexOf(e1.fill) + 2) % FillPattern.entries.size]
        val altSlot0 = e0.slot.mirrorHorizontal().takeIf { it != e0.slot && it != e1.slot }
            ?: e0.slot.movePerimeterCw(2)
        val altSlot1 = e1.slot.mirrorVertical().takeIf { it != e1.slot && it != e0.slot && it != altSlot0 }
            ?: e1.slot.movePerimeterCw(2)
        val altSlot0b = e0.slot.mirrorVertical().takeIf { it != e0.slot && it != e1.slot && it != altSlot0 }
            ?: e0.slot.movePerimeterCw(-2)
        val altSlot1b = e1.slot.mirrorHorizontal().takeIf { it != e1.slot && it != e0.slot && it != altSlot1 }
            ?: e1.slot.movePerimeterCw(-2)
        // Orthogonal 2x2+1 grid of 2-element figures so no attribute piles up on target
        val w0 = e0.copy(slot = altSlot0, fill = altFill0)
        val w1 = e1.copy(slot = altSlot1, fill = altFill1)
        val w0b = e0.copy(slot = altSlot0b, fill = altFill0b)
        val w1b = e1.copy(slot = altSlot1b, fill = altFill1b)
        val distractors = listOf(
            Figure(listOf(w0, e1)),
            Figure(listOf(e0, w1)),
            Figure(listOf(w0, w1)),
            Figure(listOf(w0b, w1b)),
        )
        return BuiltMatrix(
            cells = cells,
            target = target,
            distractors = distractors,
            explanation = "Pada setiap baris, kotak kolom ke-3 merupakan gabungan (superposisi) elemen dari kotak kolom ke-1 dan kolom ke-2.",
        )
    }
}
