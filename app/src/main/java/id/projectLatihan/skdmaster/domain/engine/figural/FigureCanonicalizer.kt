package id.projectLatihan.skdmaster.domain.engine.figural

/**
 * Computes symmetry-aware canonical visual representations of [Figure]s so that two
 * visually indistinguishable shapes (e.g. a square rotated 90°, a circle rotated by any angle,
 * or a horizontally mirrored up-pointing arrow) always produce the EXACT same canonical key.
 */
object FigureCanonicalizer {

    fun canonicalKey(figure: Figure): String {
        val normalized = figure.elements
            .map { normalizeElement(it) }
            .distinct()
            .sorted()
        return normalized.joinToString("|")
    }

    fun areVisuallyIdentical(a: Figure, b: Figure): Boolean =
        canonicalKey(a) == canonicalKey(b)

    fun allVisuallyDistinct(figures: List<Figure>): Boolean =
        figures.map { canonicalKey(it) }.toSet().size == figures.size

    fun normalizeElement(el: FigureElement): String {
        var rot = ((el.rotationDeg % 360) + 360) % 360
        var mirrored = el.mirrored

        if (el.shape.hasVerticalAxisSymmetry && mirrored) {
            // Under draw(rot, mirrored) = R(rot) * H^mirrored(shape),
            // H(shape) == shape for vertically symmetric shapes.
            mirrored = false
        }

        val period = el.shape.rotationalPeriodDeg
        rot = if (period <= 1) 0 else rot % period

        return "${el.shape.name}:${el.count}:${el.slot.name}:${el.size.name}:$rot:$mirrored:${el.fill.name}"
    }

    fun describeFigure(figure: Figure): String {
        if (figure.elements.isEmpty()) return "Kotak kosong"
        return figure.elements.joinToString("; ") { el ->
            val countPrefix = if (el.count > 1) "${el.count} buah " else ""
            val dir = when (((el.rotationDeg % 360) + 360) % 360) {
                0 -> "menghadap atas"
                90 -> "menghadap kanan"
                180 -> "menghadap bawah"
                270 -> "menghadap kiri"
                else -> "rotasi ${el.rotationDeg}°"
            }
            val orientText = if (el.shape.rotationalPeriodDeg >= 180) ", $dir" else ""
            val mirrorText = if (el.mirrored && !el.shape.hasVerticalAxisSymmetry) ", dicerminkan" else ""
            "$countPrefix${el.shape.labelId} ${el.size.labelId} isi ${el.fill.labelId}$orientText$mirrorText di ${el.slot.labelId}"
        }
    }
}

object FigureTransforms {

    fun rotateElementCw(el: FigureElement, deg: Int): FigureElement =
        el.copy(rotationDeg = ((el.rotationDeg + deg) % 360 + 360) % 360)

    fun rotateFigureCw(fig: Figure, deg: Int, rotateSlots: Boolean = false): Figure {
        val steps90 = (((deg / 90) % 4) + 4) % 4
        return Figure(
            fig.elements.map { el ->
                var slot = el.slot
                if (rotateSlots) {
                    repeat(steps90) { slot = slot.rotateCw90() }
                }
                rotateElementCw(el.copy(slot = slot), deg)
            },
        )
    }

    fun mirrorHorizontal(fig: Figure): Figure = Figure(
        fig.elements.map { el ->
            val newSlot = el.slot.mirrorHorizontal()
            val normRot = ((el.rotationDeg % 360) + 360) % 360
            if (el.shape.hasVerticalAxisSymmetry) {
                el.copy(
                    slot = newSlot,
                    rotationDeg = (360 - normRot) % 360,
                )
            } else {
                el.copy(
                    slot = newSlot,
                    rotationDeg = (360 - normRot) % 360,
                    mirrored = !el.mirrored,
                )
            }
        },
    )

    fun mirrorVertical(fig: Figure): Figure = Figure(
        fig.elements.map { el ->
            val newSlot = el.slot.mirrorVertical()
            val normRot = ((el.rotationDeg % 360) + 360) % 360
            if (el.shape.hasVerticalAxisSymmetry) {
                el.copy(
                    slot = newSlot,
                    rotationDeg = (180 - normRot + 360) % 360,
                )
            } else {
                el.copy(
                    slot = newSlot,
                    rotationDeg = (180 - normRot + 360) % 360,
                    mirrored = !el.mirrored,
                )
            }
        },
    )

    fun cycleFill(fig: Figure, step: Int = 1): Figure {
        val fills = FillPattern.entries
        return Figure(
            fig.elements.map { el ->
                val next = fills[((el.fill.ordinal + step) % fills.size + fills.size) % fills.size]
                el.copy(fill = next)
            },
        )
    }

    fun movePerimeterCw(fig: Figure, steps: Int): Figure = Figure(
        fig.elements.map { el -> el.copy(slot = el.slot.movePerimeterCw(steps)) },
    )

    fun addCount(fig: Figure, delta: Int): Figure = Figure(
        fig.elements.map { el -> el.copy(count = (el.count + delta).coerceIn(1, 6)) },
    )

    fun union(a: Figure, b: Figure): Figure = Figure(a.elements + b.elements)
}

object FiguralVerifier {

    /**
     * Independent visual uniqueness & target match verifier:
     * 1) All 5 options must have strictly distinct canonical visual keys (no visual duplicates!).
     * 2) Exactly one option matches the independently expected target figure's canonical key.
     * 3) That matching option is the single score-5 option.
     */
    fun verifyOptions(
        expectedTarget: Figure,
        optionFigures: List<Figure>,
        scores: List<Int>,
    ): Boolean {
        if (optionFigures.size != 5 || scores.size != 5) return false
        if (!FigureCanonicalizer.allVisuallyDistinct(optionFigures)) return false
        val targetKey = FigureCanonicalizer.canonicalKey(expectedTarget)
        val matchingIndices = optionFigures.indices.filter { idx ->
            FigureCanonicalizer.canonicalKey(optionFigures[idx]) == targetKey
        }
        if (matchingIndices.size != 1) return false
        val winner = matchingIndices.first()
        return scores[winner] == 5 && scores.count { it == 5 } == 1 && scores.count { it == 0 } == 4
    }

    /**
     * Checks that no alternative simple single-rule transform matches all visible prompt steps
     * while predicting a distractor option (TUGAS V4 Section 9).
     */
    fun verifyUnambiguousPrompt(
        prompt: FiguralPrompt,
        expectedTarget: Figure,
        optionFigures: List<Figure>,
        scores: List<Int>,
    ): Boolean {
        if (!verifyOptions(expectedTarget, optionFigures, scores)) return false
        val simpleRules: List<(Figure) -> Figure> = listOf(
            { FigureTransforms.rotateFigureCw(it, 90) },
            { FigureTransforms.rotateFigureCw(it, 180) },
            { FigureTransforms.rotateFigureCw(it, 270) },
            { FigureTransforms.mirrorHorizontal(it) },
            { FigureTransforms.mirrorVertical(it) },
            { FigureTransforms.cycleFill(it, 1) },
            { FigureTransforms.cycleFill(it, 2) },
            { FigureTransforms.movePerimeterCw(it, 1) },
            { FigureTransforms.movePerimeterCw(it, 2) },
            { FigureTransforms.addCount(it, 1) },
            { FigureTransforms.addCount(it, -1) },
        )
        val targetKey = FigureCanonicalizer.canonicalKey(expectedTarget)
        val distractorKeys = optionFigures.indices
            .filter { scores[it] == 0 }
            .map { FigureCanonicalizer.canonicalKey(optionFigures[it]) }
            .toSet()

        when (prompt) {
            is FiguralPrompt.Serial -> {
                if (prompt.sequence.size < 2) return true
                for (rule in simpleRules) {
                    val fitsAll = prompt.sequence.zipWithNext().all { (a, b) ->
                        FigureCanonicalizer.areVisuallyIdentical(rule(a), b)
                    }
                    if (fitsAll) {
                        val predKey = FigureCanonicalizer.canonicalKey(rule(prompt.sequence.last()))
                        if (predKey != targetKey && predKey in distractorKeys) return false
                    }
                }
            }
            is FiguralPrompt.Analogy -> {
                for (rule in simpleRules) {
                    if (FigureCanonicalizer.areVisuallyIdentical(rule(prompt.a), prompt.b)) {
                        val predKey = FigureCanonicalizer.canonicalKey(rule(prompt.c))
                        if (predKey != targetKey && predKey in distractorKeys) return false
                    }
                }
            }
            is FiguralPrompt.Matrix -> Unit
        }
        return true
    }
}
