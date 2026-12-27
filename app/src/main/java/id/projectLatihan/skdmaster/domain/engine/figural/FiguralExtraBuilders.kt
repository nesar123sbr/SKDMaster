package id.projectLatihan.skdmaster.domain.engine.figural

import kotlin.random.Random

/**
 * Additional Figural builders meeting TUGAS V4 Section 10 minimums:
 * - FIGURAL_SERIAL >= 8 types (4 core + 4 extra = 8)
 * - FIGURAL_ANALOGI >= 8 types (4 core + 4 extra = 8)
 * - FIGURAL_MATRIKS >= 10 combinable rules (3 core + 7 extra = 10)
 * Every distractor uses an orthogonal 2x2+1 grid to prevent majority-attribute leaks (C1).
 */
internal object FiguralExtraBuilders {

    private val ORIENTED = listOf(ShapeType.ARROW, ShapeType.TRIANGLE, ShapeType.SEMICIRCLE, ShapeType.L_SHAPE)
    private val SIMPLE = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PLUS)

    private fun cycleFill(f: FillPattern, step: Int): FillPattern {
        val entries = FillPattern.entries
        return entries[((entries.indexOf(f) + step) % entries.size + entries.size) % entries.size]
    }

    // ===== SERIAL EXTRA (4 types: alternating rot, size+fill, count-dec, alt-mirror) =====
    data class SerialSpec(
        val seq: List<Figure>,
        val target: Figure,
        val distractors: List<Figure>,
        val explanation: String,
    )

    fun buildSerialExtra(idx: Int, rng: Random): SerialSpec = when (idx) {
        0 -> { // Alternating +90° and +180° rotation + fill cycle
            val shape = ORIENTED[rng.nextInt(ORIENTED.size)]
            val startRot = listOf(0, 90, 180, 270)[rng.nextInt(4)]
            val startFill = rng.nextInt(FillPattern.entries.size)
            val fillStep = listOf(1, 2, 3)[rng.nextInt(3)]
            val slot = listOf(GridSlot.CENTER, GridSlot.TOP_CENTER, GridSlot.BOTTOM_CENTER)[rng.nextInt(3)]
            var rot = startRot
            val all = List(5) { i ->
                val fig = Figure(
                    listOf(
                        FigureElement(
                            shape = shape,
                            slot = slot,
                            size = FigureSize.LARGE,
                            rotationDeg = rot % 360,
                            fill = cycleFill(FillPattern.entries[startFill], i * fillStep),
                        ),
                    ),
                )
                rot += if (i % 2 == 0) 90 else 180
                fig
            }
            val t = all[4]
            val wr = FigureTransforms.rotateFigureCw(t, 90)
            val wf = FigureTransforms.cycleFill(t, 1)
            SerialSpec(
                all.take(4),
                t,
                listOf(wr, wf, FigureTransforms.cycleFill(wr, 1), FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(t, 180), 2)),
                "Rotasi bergantian +90° lalu +180° searah jarum jam dan isian bergeser $fillStep tingkat per langkah.",
            )
        }
        1 -> { // Size oscillation (SMALL->MEDIUM->LARGE->MEDIUM->SMALL) + perimeter step
            val shape = SIMPLE[rng.nextInt(SIMPLE.size)]
            val sizes = listOf(FigureSize.SMALL, FigureSize.MEDIUM, FigureSize.LARGE, FigureSize.MEDIUM, FigureSize.SMALL)
            val startSlot = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
            val moveStep = listOf(1, 2, -1, -2)[rng.nextInt(4)]
            val fill = FillPattern.entries[rng.nextInt(FillPattern.entries.size)]
            val all = List(5) { i ->
                Figure(
                    listOf(
                        FigureElement(
                            shape = shape,
                            slot = startSlot.movePerimeterCw(i * moveStep),
                            size = sizes[i],
                            fill = fill,
                        ),
                    ),
                )
            }
            val t = all[4]
            val e = t.elements[0]
            val wSlot = e.slot.movePerimeterCw(1)
            val wSize = FigureSize.LARGE
            SerialSpec(
                all.take(4),
                t,
                listOf(
                    Figure(listOf(e.copy(slot = wSlot))),
                    Figure(listOf(e.copy(size = wSize))),
                    Figure(listOf(e.copy(slot = wSlot, size = wSize))),
                    Figure(listOf(e.copy(slot = e.slot.movePerimeterCw(2), size = FigureSize.MEDIUM))),
                ),
                "Ukuran membesar (kecil → sedang → besar) lalu mengecil kembali, sambil bergeser ${kotlin.math.abs(moveStep)} langkah keliling.",
            )
        }
        2 -> { // Count decrement + fill cycle
            val shape = listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PLUS, ShapeType.RECTANGLE)[rng.nextInt(5)]
            val startCount = listOf(5, 6)[rng.nextInt(2)]
            val startFill = rng.nextInt(FillPattern.entries.size)
            val fillStep = listOf(1, 2, 3)[rng.nextInt(3)]
            val slot = listOf(GridSlot.CENTER, GridSlot.TOP_CENTER, GridSlot.BOTTOM_CENTER)[rng.nextInt(3)]
            val all = List(5) { i ->
                Figure(
                    listOf(
                        FigureElement(
                            shape = shape,
                            count = startCount - i,
                            slot = slot,
                            size = FigureSize.MEDIUM,
                            fill = cycleFill(FillPattern.entries[startFill], -i * fillStep),
                        ),
                    ),
                )
            }
            val t = all[4]
            val wc = FigureTransforms.addCount(t, 1)
            val wf = FigureTransforms.cycleFill(t, 1)
            SerialSpec(
                all.take(4),
                t,
                listOf(wc, wf, FigureTransforms.cycleFill(wc, 1), FigureTransforms.cycleFill(FigureTransforms.addCount(t, 2), 2)),
                "Jumlah elemen berkurang 1 per langkah ($startCount→${startCount - 4}) sementara isian mundur $fillStep tingkat.",
            )
        }
        else -> { // Alternating mirror horizontal on L_SHAPE + fill step
            val startRot = listOf(0, 90, 180, 270)[rng.nextInt(4)]
            val startFill = rng.nextInt(FillPattern.entries.size)
            val fillStep = listOf(1, 2, 3)[rng.nextInt(3)]
            val sideSlots = listOf(GridSlot.TOP_LEFT, GridSlot.MID_LEFT, GridSlot.BOTTOM_LEFT, GridSlot.TOP_RIGHT, GridSlot.MID_RIGHT, GridSlot.BOTTOM_RIGHT)
            val slot = sideSlots[rng.nextInt(sideSlots.size)]
            val base = Figure(
                listOf(
                    FigureElement(
                        shape = ShapeType.L_SHAPE,
                        slot = slot,
                        size = FigureSize.MEDIUM,
                        rotationDeg = startRot,
                        fill = FillPattern.entries[startFill],
                    ),
                ),
            )
            val all = List(5) { i ->
                val mirrored = if (i % 2 == 1) FigureTransforms.mirrorHorizontal(base) else base
                FigureTransforms.cycleFill(mirrored, i * fillStep)
            }
            val t = all[4]
            val wm = FigureTransforms.mirrorHorizontal(t)
            val wf = FigureTransforms.cycleFill(t, 1)
            SerialSpec(
                all.take(4),
                t,
                listOf(wm, wf, FigureTransforms.cycleFill(wm, 1), FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(t, 180), 2)),
                "Bentuk L dicerminkan kiri↔kanan secara bergantian setiap langkah sambil menggeser pola isian $fillStep tingkat.",
            )
        }
    }

    // ===== ANALOGY EXTRA (4 types: size+fill, mirrorV+fill, count+diag, rot180+fill) =====
    data class AnalogySpec(
        val a: Figure,
        val b: Figure,
        val c: Figure,
        val target: Figure,
        val distractors: List<Figure>,
        val explanation: String,
    )

    fun buildAnalogyExtra(idx: Int, rng: Random): AnalogySpec = when (idx) {
        0 -> { // Size SMALL->LARGE + fill +2
            val shapes = SIMPLE.shuffled(rng)
            val fills = FillPattern.entries
            val fA = fills[rng.nextInt(4)]
            val fC = fills[rng.nextInt(4)]
            val a = Figure(listOf(FigureElement(shape = shapes[0], size = FigureSize.SMALL, fill = fA)))
            val b = Figure(listOf(FigureElement(shape = shapes[0], size = FigureSize.LARGE, fill = cycleFill(fA, 2))))
            val c = Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.SMALL, fill = fC)))
            val d = Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.LARGE, fill = cycleFill(fC, 2))))
            AnalogySpec(
                a, b, c, d,
                listOf(
                    Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.MEDIUM, fill = cycleFill(fC, 2)))),
                    Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.LARGE, fill = fC))),
                    Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.MEDIUM, fill = fC))),
                    Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.SMALL, fill = cycleFill(fC, 1)))),
                ),
                "Ukuran membesar dari kecil menjadi besar dan pola isian maju 2 tingkat.",
            )
        }
        1 -> { // Vertical mirror + fill +1
            val rots = listOf(0, 90, 180, 270)
            val rot1 = rots[rng.nextInt(4)]
            val rot2 = rots[rng.nextInt(4)]
            val topBotSlots = listOf(GridSlot.TOP_LEFT, GridSlot.TOP_CENTER, GridSlot.TOP_RIGHT, GridSlot.BOTTOM_LEFT, GridSlot.BOTTOM_CENTER, GridSlot.BOTTOM_RIGHT)
            val slot1 = topBotSlots[rng.nextInt(topBotSlots.size)]
            val slot2 = topBotSlots.filter { it != slot1 }[rng.nextInt(topBotSlots.size - 1)]
            val fills = FillPattern.entries
            val f1 = fills[rng.nextInt(4)]
            val f2 = fills[rng.nextInt(4)]
            val a = Figure(listOf(FigureElement(shape = ShapeType.L_SHAPE, slot = slot1, size = FigureSize.MEDIUM, rotationDeg = rot1, fill = f1)))
            val b = FigureTransforms.cycleFill(FigureTransforms.mirrorVertical(a), 1)
            val c = Figure(listOf(FigureElement(shape = ShapeType.L_SHAPE, slot = slot2, size = FigureSize.MEDIUM, rotationDeg = rot2, fill = f2)))
            val d = FigureTransforms.cycleFill(FigureTransforms.mirrorVertical(c), 1)
            val wr = FigureTransforms.rotateFigureCw(d, 90)
            val wf = FigureTransforms.cycleFill(d, 1)
            AnalogySpec(
                a, b, c, d,
                listOf(wr, wf, FigureTransforms.cycleFill(wr, 1), FigureTransforms.cycleFill(FigureTransforms.mirrorHorizontal(d), 2)),
                "Transformasi A→B mencerminkan secara vertikal (atas↔bawah) dan menggeser isian 1 tingkat.",
            )
        }
        2 -> { // Count +1 and move corner diagonally (4 steps)
            val shapes = SIMPLE.shuffled(rng)
            val s1 = GridSlot.PERIMETER_RING[rng.nextInt(GridSlot.PERIMETER_RING.size)]
            val s2 = GridSlot.PERIMETER_RING.filter { it != s1 }[rng.nextInt(GridSlot.PERIMETER_RING.size - 1)]
            val f1 = FillPattern.entries[rng.nextInt(4)]
            val f2 = FillPattern.entries[rng.nextInt(4)]
            val n1 = rng.nextInt(1, 4)
            val n2 = rng.nextInt(1, 4)
            val a = Figure(listOf(FigureElement(shape = shapes[0], count = n1, slot = s1, size = FigureSize.SMALL, fill = f1)))
            val b = Figure(listOf(FigureElement(shape = shapes[0], count = n1 + 1, slot = s1.movePerimeterCw(4), size = FigureSize.SMALL, fill = f1)))
            val c = Figure(listOf(FigureElement(shape = shapes[1], count = n2, slot = s2, size = FigureSize.SMALL, fill = f2)))
            val d = Figure(listOf(FigureElement(shape = shapes[1], count = n2 + 1, slot = s2.movePerimeterCw(4), size = FigureSize.SMALL, fill = f2)))
            val ws = FigureTransforms.movePerimeterCw(d, 2)
            val wc = FigureTransforms.addCount(d, 1)
            AnalogySpec(
                a, b, c, d,
                listOf(ws, wc, FigureTransforms.addCount(ws, 1), FigureTransforms.movePerimeterCw(FigureTransforms.addCount(d, -1), -2)),
                "Elemen berpindah ke sudut berseberangan (4 langkah keliling) dan jumlahnya bertambah +1.",
            )
        }
        else -> { // Rotate 180 + shift fill by step
            val shapes = ORIENTED.shuffled(rng)
            val rots = listOf(0, 90, 180, 270)
            val r1 = rots[rng.nextInt(4)]
            val r2 = rots[rng.nextInt(4)]
            val f1 = FillPattern.entries[rng.nextInt(4)]
            val f2 = FillPattern.entries[rng.nextInt(4)]
            val fStep = listOf(1, 2, 3)[rng.nextInt(3)]
            val a = Figure(listOf(FigureElement(shape = shapes[0], size = FigureSize.LARGE, rotationDeg = r1, fill = f1)))
            val b = Figure(listOf(FigureElement(shape = shapes[0], size = FigureSize.LARGE, rotationDeg = (r1 + 180) % 360, fill = cycleFill(f1, fStep))))
            val c = Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.LARGE, rotationDeg = r2, fill = f2)))
            val d = Figure(listOf(FigureElement(shape = shapes[1], size = FigureSize.LARGE, rotationDeg = (r2 + 180) % 360, fill = cycleFill(f2, fStep))))
            val wr = FigureTransforms.rotateFigureCw(d, 90)
            val wf = FigureTransforms.cycleFill(d, 1)
            AnalogySpec(
                a, b, c, d,
                listOf(wr, wf, FigureTransforms.cycleFill(wr, 1), FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(d, 180), 2)),
                "Dari A ke B, bentuk berputar 180° dan isian bergeser $fStep tingkat.",
            )
        }
    }

    // ===== MATRIX EXTRA (7 combinable rules: 3 core + 7 = 10 rules!) =====
    data class MatrixSpec(
        val cells: List<Figure?>,
        val target: Figure,
        val distractors: List<Figure>,
        val explanation: String,
    )

    fun buildMatrixExtra(idx: Int, rng: Random): MatrixSpec = when (idx) {
        0 -> buildRowCountAddMatrix(rng)
        1 -> buildRowSizeStepMatrix(rng)
        2 -> buildColShiftRotMatrix(rng)
        3 -> buildDiagonalFillLatinMatrix(rng)
        4 -> buildRowShapeColCountMatrix(rng)
        5 -> buildPerimeterWalkMatrix(rng)
        else -> buildTwoRuleRotAndSizeMatrix(rng)
    }

    private fun buildRowCountAddMatrix(rng: Random): MatrixSpec {
        val shapes = SIMPLE.shuffled(rng).take(3)
        val fills = FillPattern.entries.shuffled(rng).take(3)
        val full = MutableList(9) { i ->
            val r = i / 3; val c = i % 3
            val count = when (c) { 0 -> r + 1; 1 -> 1; else -> r + 2 }
            Figure(listOf(FigureElement(shape = shapes[r], count = count, size = FigureSize.MEDIUM, fill = fills[r])))
        }
        val t = full[8]
        val wc = FigureTransforms.addCount(t, -1)
        val wf = FigureTransforms.cycleFill(t, 1)
        return MatrixSpec(
            full.take(8) + null,
            t,
            listOf(wc, wf, FigureTransforms.cycleFill(wc, 1), FigureTransforms.cycleFill(FigureTransforms.addCount(t, 1), 2)),
            "Pada setiap baris, jumlah elemen kolom ke-3 adalah penjumlahan kolom ke-1 dan kolom ke-2.",
        )
    }

    private fun buildRowSizeStepMatrix(rng: Random): MatrixSpec {
        val shapes = SIMPLE.shuffled(rng).take(3)
        val sizes = listOf(FigureSize.SMALL, FigureSize.MEDIUM, FigureSize.LARGE)
        val fills = FillPattern.entries.shuffled(rng).take(3)
        val full = MutableList(9) { i ->
            val r = i / 3; val c = i % 3
            Figure(listOf(FigureElement(shape = shapes[r], size = sizes[c], fill = fills[(r + c) % 3])))
        }
        val t = full[8]
        val e = t.elements[0]
        val wSize = FigureSize.SMALL
        val wFill = cycleFill(e.fill, 1)
        return MatrixSpec(
            full.take(8) + null,
            t,
            listOf(
                Figure(listOf(e.copy(size = wSize))),
                Figure(listOf(e.copy(fill = wFill))),
                Figure(listOf(e.copy(size = wSize, fill = wFill))),
                Figure(listOf(e.copy(size = FigureSize.MEDIUM, fill = cycleFill(e.fill, 2)))),
            ),
            "Setiap baris membesar dari kecil → sedang → besar, sedangkan isian bergeser 1 tingkat ke kanan.",
        )
    }

    private fun buildColShiftRotMatrix(rng: Random): MatrixSpec {
        val shapes = ORIENTED.shuffled(rng).take(3)
        val fills = FillPattern.entries.shuffled(rng).take(3)
        val full = MutableList(9) { i ->
            val r = i / 3; val c = i % 3
            Figure(
                listOf(
                    FigureElement(
                        shape = shapes[c],
                        size = FigureSize.LARGE,
                        rotationDeg = (r * 90 + c * 90) % 360,
                        fill = fills[r],
                    ),
                ),
            )
        }
        val t = full[8]
        val wr = FigureTransforms.rotateFigureCw(t, 90)
        val wf = FigureTransforms.cycleFill(t, 1)
        return MatrixSpec(
            full.take(8) + null,
            t,
            listOf(wr, wf, FigureTransforms.cycleFill(wr, 1), FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(t, 180), 2)),
            "Setiap kolom memiliki bentuk yang sama dan berputar +90° per baris; setiap baris memiliki isian seragam.",
        )
    }

    private fun buildDiagonalFillLatinMatrix(rng: Random): MatrixSpec {
        val shapes = ORIENTED.shuffled(rng).take(3)
        val fills = FillPattern.entries.shuffled(rng).take(3)
        val rots = listOf(0, 90, 180)
        val full = MutableList(9) { i ->
            val r = i / 3; val c = i % 3
            Figure(
                listOf(
                    FigureElement(
                        shape = shapes[r],
                        size = FigureSize.LARGE,
                        rotationDeg = rots[(r + c) % 3],
                        fill = fills[(r + c) % 3],
                    ),
                ),
            )
        }
        val t = full[8]
        val wr = FigureTransforms.rotateFigureCw(t, 90)
        val wf = FigureTransforms.cycleFill(t, 1)
        return MatrixSpec(
            full.take(8) + null,
            t,
            listOf(wr, wf, FigureTransforms.cycleFill(wr, 1), FigureTransforms.cycleFill(FigureTransforms.rotateFigureCw(t, 180), 2)),
            "Pola isian dan sudut rotasi mengikuti pergeseran diagonal Latin (setiap baris/kolom memuat ketiganya).",
        )
    }

    private fun buildRowShapeColCountMatrix(rng: Random): MatrixSpec {
        val shapes = SIMPLE.shuffled(rng).take(3)
        val fills = FillPattern.entries.shuffled(rng).take(3)
        val full = MutableList(9) { i ->
            val r = i / 3; val c = i % 3
            Figure(listOf(FigureElement(shape = shapes[r], count = c + 1, size = FigureSize.MEDIUM, fill = fills[(r + c) % 3])))
        }
        val t = full[8]
        val wc = FigureTransforms.addCount(t, -1)
        val wf = FigureTransforms.cycleFill(t, 1)
        return MatrixSpec(
            full.take(8) + null,
            t,
            listOf(wc, wf, FigureTransforms.cycleFill(wc, 1), FigureTransforms.cycleFill(FigureTransforms.addCount(t, -2), 2)),
            "Kolom 1–3 selalu berisi 1, 2, dan 3 elemen dengan bentuk tetap per baris dan isian bergeser tiap langkah.",
        )
    }

    private fun buildPerimeterWalkMatrix(rng: Random): MatrixSpec {
        val shapes = SIMPLE.shuffled(rng).take(3)
        val fills = FillPattern.entries.shuffled(rng).take(3)
        val baseSlots = listOf(GridSlot.TOP_LEFT, GridSlot.TOP_RIGHT, GridSlot.BOTTOM_RIGHT)
        val full = MutableList(9) { i ->
            val r = i / 3; val c = i % 3
            Figure(
                listOf(
                    FigureElement(
                        shape = shapes[r],
                        slot = baseSlots[r].movePerimeterCw(c * 2),
                        size = FigureSize.SMALL,
                        fill = fills[c],
                    ),
                ),
            )
        }
        val t = full[8]
        val ws = FigureTransforms.movePerimeterCw(t, 2)
        val wf = FigureTransforms.cycleFill(t, 1)
        return MatrixSpec(
            full.take(8) + null,
            t,
            listOf(ws, wf, FigureTransforms.cycleFill(ws, 1), FigureTransforms.cycleFill(FigureTransforms.movePerimeterCw(t, -2), 2)),
            "Elemen di setiap baris bergerak 2 langkah searah jarum jam di tepi kotak, sementara kolom memiliki isian seragam.",
        )
    }

    private fun buildTwoRuleRotAndSizeMatrix(rng: Random): MatrixSpec {
        val shapes = ORIENTED.shuffled(rng).take(3)
        val sizes = listOf(FigureSize.SMALL, FigureSize.MEDIUM, FigureSize.LARGE)
        val fills = FillPattern.entries.shuffled(rng).take(3)
        val full = MutableList(9) { i ->
            val r = i / 3; val c = i % 3
            Figure(
                listOf(
                    FigureElement(
                        shape = shapes[r],
                        size = sizes[c],
                        rotationDeg = (c * 90 + r * 90) % 360,
                        fill = fills[r],
                    ),
                ),
            )
        }
        val t = full[8]
        val wr = FigureTransforms.rotateFigureCw(t, 90)
        val ws = Figure(listOf(t.elements[0].copy(size = FigureSize.SMALL)))
        return MatrixSpec(
            full.take(8) + null,
            t,
            listOf(
                wr,
                ws,
                Figure(listOf(wr.elements[0].copy(size = FigureSize.SMALL))),
                Figure(listOf(t.elements[0].copy(rotationDeg = (t.elements[0].rotationDeg + 180) % 360, size = FigureSize.MEDIUM))),
            ),
            "Gabungan dua aturan: ke kanan ukuran membesar (kecil → sedang → besar) dan arah berputar +90° searah jarum jam.",
        )
    }
}
