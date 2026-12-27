package id.projectLatihan.skdmaster.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralPrompt
import id.projectLatihan.skdmaster.domain.engine.figural.Figure
import id.projectLatihan.skdmaster.domain.engine.figural.FigureCanonicalizer
import id.projectLatihan.skdmaster.domain.engine.figural.FigureElement
import id.projectLatihan.skdmaster.domain.engine.figural.FillPattern
import id.projectLatihan.skdmaster.domain.engine.figural.GridSlot
import id.projectLatihan.skdmaster.domain.engine.figural.ShapeType
import kotlinx.serialization.json.Json

private val FiguralJson = Json { ignoreUnknownKeys = true }

@Composable
fun FiguralPromptView(
    promptJson: String,
    modifier: Modifier = Modifier,
) {
    val prompt = remember(promptJson) {
        runCatching { FiguralJson.decodeFromString(FiguralPrompt.serializer(), promptJson) }.getOrNull()
    } ?: return

    when (prompt) {
        is FiguralPrompt.Serial -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                prompt.sequence.forEach { fig ->
                    FigureTile(
                        figure = fig,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                    )
                }
                QuestionMarkTile(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                )
            }
        }
        is FiguralPrompt.Analogy -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FigureTile(
                    figure = prompt.a,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                )
                Text(":", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FigureTile(
                    figure = prompt.b,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                )
                Text("=", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FigureTile(
                    figure = prompt.c,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                )
                Text(":", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                QuestionMarkTile(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                )
            }
        }
        is FiguralPrompt.Matrix -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (row in 0 until 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(0.88f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (col in 0 until 3) {
                            val cell = prompt.cells.getOrNull(row * 3 + col)
                            if (cell != null) {
                                FigureTile(
                                    figure = cell,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f),
                                )
                            } else {
                                QuestionMarkTile(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FigureFromJsonTile(
    figureJson: String,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    accessibilityDescription: String? = null,
) {
    val figure = remember(figureJson) {
        runCatching { FiguralJson.decodeFromString(Figure.serializer(), figureJson) }.getOrNull()
    } ?: return
    FigureTile(
        figure = figure,
        modifier = modifier.size(size),
        accessibilityDescription = accessibilityDescription,
    )
}

@Composable
fun FigureTile(
    figure: Figure,
    modifier: Modifier = Modifier,
    tileBackground: Color = MaterialTheme.colorScheme.surface,
    inkColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    accessibilityDescription: String? = null,
) {
    val description = remember(figure, accessibilityDescription) {
        accessibilityDescription?.takeIf { it.isNotBlank() } ?: FigureCanonicalizer.describeFigure(figure)
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(tileBackground)
            .border(BorderStroke(1.5.dp, borderColor), shape)
            .padding(4.dp)
            .semantics { contentDescription = description },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (el in figure.elements) {
                drawFigureElement(el, inkColor)
            }
        }
    }
}

@Composable
private fun QuestionMarkTile(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun DrawScope.drawFigureElement(el: FigureElement, inkColor: Color) {
    val minDim = size.minDimension
    val strokePx = (minDim * 0.045f).coerceIn(2f, 5f)
    val usesSubGrid = el.slot != GridSlot.CENTER
    val cellCenter = if (usesSubGrid) {
        Offset(
            x = size.width * (el.slot.col + 0.5f) / 3f,
            y = size.height * (el.slot.row + 0.5f) / 3f,
        )
    } else {
        Offset(size.width / 2f, size.height / 2f)
    }

    val baseRadius = if (usesSubGrid) {
        minDim * 0.14f * (el.size.scaleFactor / 0.45f).coerceIn(0.8f, 1.3f)
    } else {
        minDim * 0.36f * el.size.scaleFactor
    }

    if (el.count <= 1) {
        drawSingleShape(el.shape, cellCenter, baseRadius, el.rotationDeg, el.mirrored, el.fill, inkColor, strokePx)
        return
    }

    val offsets = countOffsets(el.count, baseRadius * 0.85f)
    val itemRadius = (baseRadius * if (el.count <= 3) 0.42f else 0.34f).coerceAtLeast(minDim * 0.06f)
    for (off in offsets) {
        drawSingleShape(
            shape = el.shape,
            center = cellCenter + off,
            radius = itemRadius,
            rotationDeg = el.rotationDeg,
            mirrored = el.mirrored,
            fill = el.fill,
            inkColor = inkColor,
            strokePx = (strokePx * 0.8f).coerceAtLeast(1.8f),
        )
    }
}

private fun countOffsets(count: Int, spread: Float): List<Offset> = when (count) {
    2 -> listOf(Offset(-spread * 0.7f, 0f), Offset(spread * 0.7f, 0f))
    3 -> listOf(
        Offset(0f, -spread * 0.65f),
        Offset(-spread * 0.7f, spread * 0.55f),
        Offset(spread * 0.7f, spread * 0.55f),
    )
    4 -> listOf(
        Offset(-spread * 0.65f, -spread * 0.65f),
        Offset(spread * 0.65f, -spread * 0.65f),
        Offset(-spread * 0.65f, spread * 0.65f),
        Offset(spread * 0.65f, spread * 0.65f),
    )
    5 -> listOf(
        Offset(-spread * 0.75f, -spread * 0.75f),
        Offset(spread * 0.75f, -spread * 0.75f),
        Offset(0f, 0f),
        Offset(-spread * 0.75f, spread * 0.75f),
        Offset(spread * 0.75f, spread * 0.75f),
    )
    else -> listOf(
        Offset(-spread * 0.75f, -spread * 0.55f),
        Offset(0f, -spread * 0.55f),
        Offset(spread * 0.75f, -spread * 0.55f),
        Offset(-spread * 0.75f, spread * 0.55f),
        Offset(0f, spread * 0.55f),
        Offset(spread * 0.75f, spread * 0.55f),
    )
}

private fun DrawScope.drawSingleShape(
    shape: ShapeType,
    center: Offset,
    radius: Float,
    rotationDeg: Int,
    mirrored: Boolean,
    fill: FillPattern,
    inkColor: Color,
    strokePx: Float,
) {
    val path = buildShapePath(shape, center, radius)
    val effectiveMirror = if (shape.hasVerticalAxisSymmetry) false else mirrored
    val normRot = ((rotationDeg % 360) + 360) % 360
    val effectiveRot = if (shape.rotationalPeriodDeg <= 1) 0 else normRot % shape.rotationalPeriodDeg
    withTransform({
        if (effectiveRot != 0) {
            rotate(degrees = effectiveRot.toFloat(), pivot = center)
        }
        if (effectiveMirror) {
            scale(scaleX = -1f, scaleY = 1f, pivot = center)
        }
    }) {
        when (fill) {
            FillPattern.EMPTY -> Unit
            FillPattern.SOLID -> drawPath(path = path, color = inkColor)
            FillPattern.STRIPED -> {
                clipPath(path) {
                    val step = (radius * 0.34f).coerceAtLeast(4f)
                    val span = radius * 2.4f
                    var d = -span
                    while (d <= span) {
                        drawLine(
                            color = inkColor,
                            start = Offset(center.x + d - radius, center.y - radius),
                            end = Offset(center.x + d + radius, center.y + radius),
                            strokeWidth = (strokePx * 0.65f).coerceAtLeast(1.5f),
                        )
                        d += step
                    }
                }
            }
            FillPattern.DOTTED -> {
                clipPath(path) {
                    val step = (radius * 0.42f).coerceAtLeast(5f)
                    val dotR = (strokePx * 0.65f).coerceAtLeast(1.6f)
                    var x = center.x - radius
                    while (x <= center.x + radius) {
                        var y = center.y - radius
                        while (y <= center.y + radius) {
                            drawCircle(color = inkColor, radius = dotR, center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }
        }
        drawPath(path = path, color = inkColor, style = Stroke(width = strokePx))
    }
}

private fun buildShapePath(shape: ShapeType, c: Offset, r: Float): Path = Path().apply {
    when (shape) {
        ShapeType.CIRCLE -> addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r))
        ShapeType.SQUARE -> addRect(Rect(c.x - r * 0.85f, c.y - r * 0.85f, c.x + r * 0.85f, c.y + r * 0.85f))
        ShapeType.RECTANGLE -> addRect(Rect(c.x - r, c.y - r * 0.5f, c.x + r, c.y + r * 0.5f))
        ShapeType.TRIANGLE -> {
            // Distinct tall isosceles triangle pointing UP at 0°
            moveTo(c.x, c.y - r)
            lineTo(c.x + r * 0.8f, c.y + r * 0.85f)
            lineTo(c.x - r * 0.8f, c.y + r * 0.85f)
            close()
        }
        ShapeType.ARROW -> {
            // Arrow pointing UP at 0°
            moveTo(c.x, c.y - r)
            lineTo(c.x + r * 0.85f, c.y - r * 0.05f)
            lineTo(c.x + r * 0.34f, c.y - r * 0.05f)
            lineTo(c.x + r * 0.34f, c.y + r * 0.92f)
            lineTo(c.x - r * 0.34f, c.y + r * 0.92f)
            lineTo(c.x - r * 0.34f, c.y - r * 0.05f)
            lineTo(c.x - r * 0.85f, c.y - r * 0.05f)
            close()
        }
        ShapeType.SEMICIRCLE -> {
            // Dome facing UP at 0°, flat horizontal bottom
            arcTo(
                rect = Rect(c.x - r, c.y - r * 0.55f, c.x + r, c.y + r * 1.45f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = true,
            )
            close()
        }
        ShapeType.L_SHAPE -> {
            // Chiral L with distinct ~2:1 arm ratio (vertical stem 1.90r vs horizontal foot 0.95r)
            val t = r * 0.40f
            val xLeft = c.x - r * 0.48f
            val xRight = c.x + r * 0.47f
            val yTop = c.y - r * 0.95f
            val yBottom = c.y + r * 0.95f
            moveTo(xLeft, yTop)
            lineTo(xLeft + t, yTop)
            lineTo(xLeft + t, yBottom - t)
            lineTo(xRight, yBottom - t)
            lineTo(xRight, yBottom)
            lineTo(xLeft, yBottom)
            close()
        }
        ShapeType.PLUS -> {
            val a = r * 0.32f
            val b = r * 0.92f
            moveTo(c.x - a, c.y - b)
            lineTo(c.x + a, c.y - b)
            lineTo(c.x + a, c.y - a)
            lineTo(c.x + b, c.y - a)
            lineTo(c.x + b, c.y + a)
            lineTo(c.x + a, c.y + a)
            lineTo(c.x + a, c.y + b)
            lineTo(c.x - a, c.y + b)
            lineTo(c.x - a, c.y + a)
            lineTo(c.x - b, c.y + a)
            lineTo(c.x - b, c.y - a)
            lineTo(c.x - a, c.y - a)
            close()
        }
    }
}
