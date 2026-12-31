package com.pixelforge.ai

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.max

/** UI-side mask authoring surface. Coordinates are normalized to [0,1] and can be
 * forwarded to PhotoLabRenderer from GLSurfaceView.queueEvent. */
data class AdjustmentMaskLayer(
    val id: Long,
    val kind: Kind,
    val start: Offset = Offset(.25f, .5f),
    val end: Offset = Offset(.75f, .5f),
    val feather: Float = .18f,
    val invert: Boolean = false,
    val brushSize: Float = .04f,
    val brushPoints: List<Offset> = emptyList()
) {
    enum class Kind { LINEAR, RADIAL, BRUSH, AI_SUBJECT, AI_BACKGROUND }
}

@Composable
fun MaskingCanvasOverlay(
    modifier: Modifier = Modifier,
    mask: AdjustmentMaskLayer,
    onMaskChange: (AdjustmentMaskLayer) -> Unit,
    onBrushStroke: (List<Offset>, Float, Boolean) -> Unit = { _, _, _ -> },
    eraser: Boolean = false
) {
    varPointsCanvas(modifier, mask, onMaskChange, onBrushStroke, eraser)
}

@Composable
private fun varPointsCanvas(
    modifier: Modifier,
    mask: AdjustmentMaskLayer,
    onMaskChange: (AdjustmentMaskLayer) -> Unit,
    onBrushStroke: (List<Offset>, Float, Boolean) -> Unit,
    eraser: Boolean
) {
    val points = remember(mask.id) { mutableStateListOf<Offset>() }
    Canvas(modifier.pointerInput(mask.id, mask.kind, eraser) {
        detectTapGestures { p ->
            val n = Offset((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
            if (mask.kind == AdjustmentMaskLayer.Kind.BRUSH) {
                points.clear(); points.add(n); onBrushStroke(points.toList(), mask.brushSize, eraser)
            } else onMaskChange(mask.copy(start = n))
        }
    }.pointerInput(mask.id, mask.kind, eraser) {
        detectDragGestures(
            onDragStart = { p ->
                points.clear()
                points.add(Offset((p.x / size.width).coerceIn(0f,1f), (p.y / size.height).coerceIn(0f,1f)))
            },
            onDrag = { change, _ ->
                val n = Offset((change.position.x / size.width).coerceIn(0f,1f), (change.position.y / size.height).coerceIn(0f,1f))
                if (mask.kind == AdjustmentMaskLayer.Kind.BRUSH) {
                    points.add(n); onBrushStroke(points.toList(), mask.brushSize, eraser)
                } else onMaskChange(mask.copy(end = n))
                change.consume()
            }
        )
    }) {
        val s = Offset(mask.start.x * size.width, mask.start.y * size.height)
        val e = Offset(mask.end.x * size.width, mask.end.y * size.height)
        val stroke = Stroke(width = 2.dp.toPx())
        when (mask.kind) {
            AdjustmentMaskLayer.Kind.LINEAR -> {
                drawLine(Color(0xFFFFD66B), s, e, 2.dp.toPx())
                drawCircle(Color.White, 7.dp.toPx(), s); drawCircle(Color.White, 7.dp.toPx(), e)
                drawLine(Color.White.copy(alpha=.25f), Offset(s.x + (e.y-s.y)*.15f, s.y - (e.x-s.x)*.15f), Offset(e.x + (e.y-s.y)*.15f, e.y - (e.x-s.x)*.15f), 1.dp.toPx())
            }
            AdjustmentMaskLayer.Kind.RADIAL -> {
                val rx = max(10f, kotlin.math.abs(e.x-s.x)); val ry = max(10f, kotlin.math.abs(e.y-s.y))
                drawOval(Color(0xFFFFD66B), androidx.compose.ui.geometry.Offset(s.x-rx,s.y-ry), androidx.compose.ui.geometry.Size(rx*2,ry*2), style=stroke)
                drawCircle(Color.White, 7.dp.toPx(), s); drawCircle(Color.White, 7.dp.toPx(), e)
            }
            AdjustmentMaskLayer.Kind.BRUSH -> points.forEach { drawCircle(Color(0xFFFF6B79), mask.brushSize * size.minDimension, Offset(it.x*size.width,it.y*size.height), style=stroke) }
            else -> drawRect(Color(0xFFFF5268).copy(alpha=.18f))
        }
    }
}
