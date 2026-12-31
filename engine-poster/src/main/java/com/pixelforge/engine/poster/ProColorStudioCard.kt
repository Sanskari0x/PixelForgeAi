package com.pixelforge.engine.poster

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.sqrt

/** Filled HSV color picker intended for a dark floating studio tool card. */
@Composable
fun ProColorStudioCard(
    color: Color,
    onColorChange: (Color) -> Unit,
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
    opacity: Float,
    onOpacityChange: (Float) -> Unit,
    mode: String = "Solid",
    onModeChange: (String) -> Unit = {},
    startColor: Color = color,
    endColor: Color = Color.White,
    onGradientStopChange: (Boolean) -> Unit = {},
    onEyedropper: () -> Unit = {},
    palette: List<Color> = emptyList(),
    onDone: () -> Unit
) {
    val stops = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF18181D)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Solid", "Gradient", "Palette").forEach { item ->
                Surface(
                    color = if (mode == item) Color(0xFFB8A9FF) else Color(0xFF292930),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable { onModeChange(item) }
                ) {
                    Text(item, color = if (mode == item) Color(0xFF17151F) else Color.White,
                        fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Text("#%02X%02X%02X".format((color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt()),
                color = Color.White, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Canvas(Modifier.size(116.dp).pointerInput(Unit) {
                fun pick(point: Offset) {
                    val dx = point.x - size.width / 2f
                    val dy = point.y - size.height / 2f
                    val radius = minOf(size.width, size.height) / 2f
                    val sat = (sqrt(dx * dx + dy * dy) / radius).coerceIn(0f, 1f)
                    val hue = ((atan2(dy, dx) * 180f / Math.PI.toFloat()) + 360f) % 360f
                    onColorChange(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, brightness.coerceIn(0f, 1f)))))
                }
                detectTapGestures { pick(it) }
            }.pointerInput(brightness) {
                detectDragGestures { change, _ -> change.consume(); val p = change.position
                    val dx = p.x - size.width / 2f; val dy = p.y - size.height / 2f
                    val sat = (sqrt(dx * dx + dy * dy) / (minOf(size.width, size.height) / 2f)).coerceIn(0f, 1f)
                    val hue = ((atan2(dy, dx) * 180f / Math.PI.toFloat()) + 360f) % 360f
                    onColorChange(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, brightness.coerceIn(0f, 1f)))))
                }
            }) {
                drawCircle(Brush.sweepGradient(stops))
                drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent)))
                drawCircle(Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 1f)))
                drawCircle(Color.White, 5.dp.toPx(), Offset(size.width / 2f, size.height / 2f))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mode == "Gradient") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = startColor, shape = CircleShape, modifier = Modifier.size(30.dp).clickable { onGradientStopChange(true) }) {}
                        Surface(color = endColor, shape = CircleShape, modifier = Modifier.size(30.dp).clickable { onGradientStopChange(false) }) {}
                        Text("Start / End", color = Color.White, fontSize = 11.sp)
                    }
                }
                if (mode == "Palette" && palette.isNotEmpty()) {
                    palette.take(10).chunked(5).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            group.forEach { swatch ->
                                Box(Modifier.size(25.dp).clip(CircleShape).background(swatch).clickable { onColorChange(swatch) })
                            }
                        }
                    }
                }
                OutlinedButton(onClick = onEyedropper, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("Eyedropper", fontSize = 11.sp)
                }
                Text("Brightness", color = Color(0xFFB7B7C2), fontSize = 11.sp)
                Slider(value = brightness, onValueChange = onBrightnessChange, valueRange = 0f..1f)
                Text("Opacity", color = Color(0xFFB7B7C2), fontSize = 11.sp)
                Slider(value = opacity, onValueChange = onOpacityChange, valueRange = 0f..1f)
            }
        }
        Button(onClick = onDone, modifier = Modifier.align(Alignment.End),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8A9FF), contentColor = Color(0xFF17151F))) {
            Text("Done")
        }
    }
}
