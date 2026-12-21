package id.projectLatihan.skdmaster.domain.engine.figural

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ShapeType(
    val rotationalPeriodDeg: Int,
    val hasVerticalAxisSymmetry: Boolean,
    val labelId: String,
) {
    CIRCLE(rotationalPeriodDeg = 1, hasVerticalAxisSymmetry = true, labelId = "lingkaran"),
    SQUARE(rotationalPeriodDeg = 90, hasVerticalAxisSymmetry = true, labelId = "persegi"),
    PLUS(rotationalPeriodDeg = 90, hasVerticalAxisSymmetry = true, labelId = "tanda tambah"),
    RECTANGLE(rotationalPeriodDeg = 180, hasVerticalAxisSymmetry = true, labelId = "persegi panjang"),
    TRIANGLE(rotationalPeriodDeg = 360, hasVerticalAxisSymmetry = true, labelId = "segitiga runcing"),
    ARROW(rotationalPeriodDeg = 360, hasVerticalAxisSymmetry = true, labelId = "panah"),
    SEMICIRCLE(rotationalPeriodDeg = 360, hasVerticalAxisSymmetry = true, labelId = "setengah lingkaran"),
    L_SHAPE(rotationalPeriodDeg = 360, hasVerticalAxisSymmetry = false, labelId = "bentuk L"),
}

@Serializable
enum class FillPattern(val labelId: String) {
    EMPTY("kosong"),
    STRIPED("arsir garis"),
    DOTTED("titik-titik"),
    SOLID("penuh gelap"),
}

@Serializable
enum class FigureSize(val scaleFactor: Float, val labelId: String) {
    SMALL(0.45f, "kecil"),
    MEDIUM(0.72f, "sedang"),
    LARGE(0.95f, "besar"),
}

@Serializable
enum class GridSlot(val col: Int, val row: Int, val labelId: String) {
    TOP_LEFT(0, 0, "kiri atas"),
    TOP_CENTER(1, 0, "tengah atas"),
    TOP_RIGHT(2, 0, "kanan atas"),
    MID_LEFT(0, 1, "kiri tengah"),
    CENTER(1, 1, "tengah"),
    MID_RIGHT(2, 1, "kanan tengah"),
    BOTTOM_LEFT(0, 2, "kiri bawah"),
    BOTTOM_CENTER(1, 2, "tengah bawah"),
    BOTTOM_RIGHT(2, 2, "kanan bawah");

    fun mirrorHorizontal(): GridSlot = fromCoords(2 - col, row)
    fun mirrorVertical(): GridSlot = fromCoords(col, 2 - row)

    fun rotateCw90(): GridSlot = fromCoords(2 - row, col)

    fun movePerimeterCw(steps: Int): GridSlot {
        val idx = PERIMETER_RING.indexOf(this)
        if (idx < 0) return this
        val next = ((idx + steps) % PERIMETER_RING.size + PERIMETER_RING.size) % PERIMETER_RING.size
        return PERIMETER_RING[next]
    }

    companion object {
        val PERIMETER_RING: List<GridSlot> = listOf(
            TOP_LEFT, TOP_CENTER, TOP_RIGHT, MID_RIGHT,
            BOTTOM_RIGHT, BOTTOM_CENTER, BOTTOM_LEFT, MID_LEFT,
        )

        fun fromCoords(col: Int, row: Int): GridSlot =
            entries.first { it.col == col && it.row == row }
    }
}

@Serializable
data class FigureElement(
    val shape: ShapeType,
    val count: Int = 1,
    val slot: GridSlot = GridSlot.CENTER,
    val size: FigureSize = FigureSize.MEDIUM,
    val rotationDeg: Int = 0,
    val mirrored: Boolean = false,
    val fill: FillPattern = FillPattern.EMPTY,
)

@Serializable
data class Figure(
    val elements: List<FigureElement>,
)

@Serializable
sealed interface FiguralPrompt {
    @Serializable
    @SerialName("serial")
    data class Serial(val sequence: List<Figure>) : FiguralPrompt

    @Serializable
    @SerialName("analogy")
    data class Analogy(val a: Figure, val b: Figure, val c: Figure) : FiguralPrompt

    @Serializable
    @SerialName("matrix")
    data class Matrix(val cells: List<Figure?>) : FiguralPrompt
}
