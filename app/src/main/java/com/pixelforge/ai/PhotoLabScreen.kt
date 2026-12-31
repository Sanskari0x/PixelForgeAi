package com.pixelforge.ai

import kotlin.math.roundToInt

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.net.Uri
import android.graphics.Paint
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.statusBarsPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LabInk = Color(0xFF101114)
private val LabPanel = Color(0xFF1A1C21)
private val LabAccent = Color(0xFFB7A2FF)
private val LabMuted = Color(0xFF969AA5)

/**
 * A local-first Lightroom-style editor. Original pixels are kept untouched
 * until the user exports; all controls are non-destructive preview settings.
 */
@Composable
fun PhotoLabScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("pixel_forge_photo_lab", 0) }
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var sourceUri by remember { mutableStateOf(prefs.getString("sourceUri", null)?.let(Uri::parse)) }
    var brightness by remember { mutableFloatStateOf(prefs.getFloat("brightness", 0f)) }
    var contrast by remember { mutableFloatStateOf(prefs.getFloat("contrast", 1f)) }
    var saturation by remember { mutableFloatStateOf(prefs.getFloat("saturation", 1f)) }
    var warmth by remember { mutableFloatStateOf(prefs.getFloat("warmth", 0f)) }
    var tint by remember { mutableFloatStateOf(prefs.getFloat("tint", 0f)) }
    var highlights by remember { mutableFloatStateOf(prefs.getFloat("highlights", 0f)) }
    var shadows by remember { mutableFloatStateOf(prefs.getFloat("shadows", 0f)) }
    var blur by remember { mutableFloatStateOf(prefs.getFloat("blur", 0f)) }
    var hue by remember { mutableFloatStateOf(prefs.getFloat("hue", 0f)) }
    var hslSaturation by remember { mutableFloatStateOf(prefs.getFloat("hslSaturation", 1f)) }
    var luminance by remember { mutableFloatStateOf(prefs.getFloat("luminance", 0f)) }
    var shadowGrade by remember { mutableFloatStateOf(prefs.getFloat("shadowGrade", 0f)) }
    var midtoneGrade by remember { mutableFloatStateOf(prefs.getFloat("midtoneGrade", 0f)) }
    var highlightGrade by remember { mutableFloatStateOf(prefs.getFloat("highlightGrade", 0f)) }
    var shadowWheel by remember { mutableStateOf(Color(0xFF526BFF.toInt())) }
    var midtoneWheel by remember { mutableStateOf(Color(0xFF8B70C8.toInt())) }
    var highlightWheel by remember { mutableStateOf(Color(0xFFFFC66D.toInt())) }
    val hslChannels = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f) }
    var filterName by remember { mutableStateOf(prefs.getString("filterName", "Original") ?: "Original") }
    var filterIntensity by remember { mutableFloatStateOf(prefs.getFloat("filterIntensity", 0.65f)) }
    var rotation by remember { mutableIntStateOf(prefs.getInt("rotation", 0)) }
    var flipped by remember { mutableStateOf(prefs.getBoolean("flipped", false)) }
    var squareCrop by remember { mutableStateOf(prefs.getBoolean("squareCrop", false)) }
    var status by remember { mutableStateOf("Choose a photo to start editing") }
    var saving by remember { mutableStateOf(false) }


    // Reopen the last selected image and restore all non-destructive edit settings.
    LaunchedEffect(sourceUri) {
        val uri = sourceUri ?: return@LaunchedEffect
        if (source == null) {
            source = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
            status = if (source != null) "Restored previous edit" else "Could not reopen previous photo"
        }
    }
    LaunchedEffect(sourceUri, brightness, contrast, saturation, warmth, tint, highlights, shadows, blur, hue, hslSaturation, luminance, shadowGrade, midtoneGrade, highlightGrade, filterName, filterIntensity, rotation, flipped, squareCrop) {
        prefs.edit()
            .putString("sourceUri", sourceUri?.toString())
            .putFloat("brightness", brightness).putFloat("contrast", contrast)
            .putFloat("saturation", saturation).putFloat("warmth", warmth)
            .putFloat("tint", tint).putFloat("highlights", highlights)
            .putFloat("shadows", shadows).putFloat("blur", blur)
.putFloat("hue", hue).putFloat("hslSaturation", hslSaturation).putFloat("luminance", luminance)
            .putFloat("shadowGrade", shadowGrade).putFloat("midtoneGrade", midtoneGrade).putFloat("highlightGrade", highlightGrade)
            .putString("filterName", filterName).putFloat("filterIntensity", filterIntensity)
            .putInt("rotation", rotation).putBoolean("flipped", flipped)
            .putBoolean("squareCrop", squareCrop).apply()
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }
            sourceUri = uri
            scope.launch {
                source = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
                resetLab(
                    onBrightness = { brightness = it },
                    onContrast = { contrast = it },
                    onSaturation = { saturation = it },
                    onWarmth = { warmth = it },
                    onRotation = { rotation = it },
                    onFlip = { flipped = it },
                    onCrop = { squareCrop = it }
                )
                status = if (source != null) "Ready · original image preserved" else "Could not open this image"
            }
        }
    }

    val previewMatrix = remember(brightness, contrast, saturation, warmth, tint, highlights, shadows, hue, hslSaturation, luminance, shadowGrade, midtoneGrade, highlightGrade, shadowWheel, midtoneWheel, highlightWheel, hslChannels.toList(), filterName, filterIntensity) {
        val c = contrast
        val s = saturation * hslSaturation
        val b = brightness * 255f + luminance * 100f
        val w = warmth * 24f + tint * 12f
        val grade = shadowGrade * 0.28f + midtoneGrade * 0.48f + highlightGrade * 0.24f
        val preset = when(filterName) { "Vivid" -> 1.22f; "Matte" -> .82f; "Fade" -> .92f; "Mono" -> 0f; "Cool" -> 1f; "Golden" -> 1.08f; else -> 1f }
        val cc = c * (1f + (preset - 1f) * filterIntensity)
        val mono = filterName == "Mono"
        val channelR = (hslChannels[0] + hslChannels[1] * .7f + hslChannels[2] * .3f + hslChannels[7] * .4f) * 22f
        val channelG = (hslChannels[2] * .3f + hslChannels[3] + hslChannels[4] * .5f) * 22f
        val channelB = (hslChannels[4] * .5f + hslChannels[5] + hslChannels[6] * .7f + hslChannels[7] * .4f) * 22f
        val gradeR = shadowWheel.red * shadowGrade * 28f + midtoneWheel.red * midtoneGrade * 28f + highlightWheel.red * highlightGrade * 28f
        val gradeG = shadowWheel.green * shadowGrade * 28f + midtoneWheel.green * midtoneGrade * 28f + highlightWheel.green * highlightGrade * 28f
        val gradeB = shadowWheel.blue * shadowGrade * 28f + midtoneWheel.blue * midtoneGrade * 28f + highlightWheel.blue * highlightGrade * 28f
        val base = AndroidColorMatrix(floatArrayOf(
            if (mono) cc * .213f else cc * (0.213f + 0.787f * s), if (mono) cc * .715f else cc * (0.715f - 0.715f * s), if (mono) cc * .072f else cc * (0.072f - 0.072f * s), 0f, b + w + highlights * 18f + grade * 18f + channelR + gradeR,
            if (mono) cc * .213f else cc * (0.213f - 0.213f * s), if (mono) cc * .715f else cc * (0.715f + 0.285f * s), if (mono) cc * .072f else cc * (0.072f - 0.072f * s), 0f, b + shadows * 18f + grade * 5f + channelG + gradeG,
            if (mono) cc * .213f else cc * (0.213f - 0.213f * s), if (mono) cc * .715f else cc * (0.715f - 0.715f * s), if (mono) cc * .072f else cc * (0.072f + 0.928f * s), 0f, b - w - grade * 18f + channelB + gradeB,
            0f, 0f, 0f, 1f, 0f
        ))
        val hueMatrix = AndroidColorMatrix().apply { setRotate(0, hue) }
        base.postConcat(hueMatrix)
        base.array
    }

    var activeTool by remember { mutableStateOf("Looks") }
    var intensityVisible by remember { mutableStateOf(true) }

    Column(modifier.fillMaxSize().background(LabInk)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().background(LabPanel).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("PIXELFORGE  /  PHOTO LAB", color = LabMuted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                Text("Edit photo", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { picker.launch(arrayOf("image/*")) }) {
                Icon(Icons.Default.AddPhotoAlternate, "Choose photo", tint = LabAccent)
            }
            IconButton(onClick = {
                resetLab(
                    onBrightness = { brightness = it }, onContrast = { contrast = it },
                    onSaturation = { saturation = it }, onWarmth = { warmth = it },
                    onRotation = { rotation = it }, onFlip = { flipped = it },
                    onCrop = { squareCrop = it }
                )
                filterName = "Original"; filterIntensity = .65f
                tint = 0f; highlights = 0f; shadows = 0f; blur = 0f; hue = 0f; hslSaturation = 1f; luminance = 0f; shadowGrade = 0f; midtoneGrade = 0f; highlightGrade = 0f
                status = "Edits reset"
            }, enabled = source != null) {
                Icon(Icons.Default.RestartAlt, "Reset edits", tint = Color.White)
            }
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
                .background(Color(0xFF08090B), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (source == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AddPhotoAlternate, null, tint = LabAccent, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Choose a photo to begin", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Your image stays on this device", color = LabMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { picker.launch(arrayOf("image/*")) }) { Text("Choose photo") }
                }
            } else {
                androidx.compose.foundation.Image(
                    bitmap = source!!.asImageBitmap(),
                    contentDescription = "Photo preview",
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(previewMatrix)),
                    modifier = Modifier.fillMaxSize().padding(8.dp).graphicsLayer {
                        rotationZ = rotation.toFloat()
                        scaleX = if (flipped) -1f else 1f
                        if (blur > 0f && Build.VERSION.SDK_INT >= 31)
                            renderEffect = android.graphics.RenderEffect.createBlurEffect(blur, blur, android.graphics.Shader.TileMode.CLAMP).asComposeRenderEffect()
                    }
                )
            }
            if (saving) CircularProgressIndicator(Modifier.align(Alignment.TopEnd).padding(12.dp).size(22.dp), strokeWidth = 2.dp)
        }

        Row(
            Modifier.fillMaxWidth().background(LabPanel).horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                Triple("Looks", Icons.Default.AutoAwesome, "Looks"),
                Triple("Light", Icons.Default.Brightness6, "Light"),
                Triple("Color", Icons.Default.Palette, "Color"),
                Triple("Transform", Icons.Default.Tune, "Transform")
            ).forEach { (label, icon, key) ->
                Column(
                    Modifier.width(78.dp).clickable { activeTool = key }.padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, null, tint = if (activeTool == key) LabAccent else LabMuted)
                    Text(label, color = if (activeTool == key) LabAccent else Color.LightGray, fontSize = 11.sp)
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 100.dp)
                .background(LabPanel).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            when (activeTool) {
                "Looks" -> {
                    Text("FILTER PRESETS", color = LabMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("Original", "Vivid", "Matte", "Fade", "Mono", "Cool", "Golden").forEach { preset ->
                            FilterChip(selected = filterName == preset, onClick = { filterName = preset }, label = { Text(preset, fontSize = 11.sp) })
                        }
                    }
                    LabSlider("Strength", filterIntensity, 0f..1f, { filterIntensity = it })
                }
                "Light" -> {
                    LabSlider("Exposure", brightness, -1f..1f, { brightness = it }, " EV")
                    LabSlider("Contrast", contrast, 0f..2f, { contrast = it })
                    LabSlider("Highlights", highlights, -1f..1f, { highlights = it })
                    LabSlider("Shadows", shadows, -1f..1f, { shadows = it })
                }
                "Color" -> {
                    Text("BASIC COLOR", color = LabMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    LabSlider("Saturation", saturation, 0f..2f, { saturation = it })
                    LabSlider("Temperature", warmth, -1f..1f, { warmth = it })
                    LabSlider("Tint", tint, -1f..1f, { tint = it })
                    Divider(color = LabMuted.copy(alpha = .25f))
                    Text("HSL MIXER · 8 CHANNELS", color = LabMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    LabSlider("Master hue", hue, -180f..180f, { hue = it }, " deg")
                    LabSlider("Master saturation", hslSaturation, 0f..2f, { hslSaturation = it })
                    LabSlider("Master luminance", luminance, -1f..1f, { luminance = it })
                    listOf("Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Purple", "Magenta").forEachIndexed { index, channel ->
                        LabSlider(channel, hslChannels[index], -1f..1f, { hslChannels[index] = it })
                    }
                    Divider(color = LabMuted.copy(alpha = .25f))
                    Text("3-WAY COLOR GRADING", color = LabMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        LabGradeWheel("Shadows", shadowWheel, Modifier.weight(1f)) { shadowWheel = it }
                        LabGradeWheel("Midtones", midtoneWheel, Modifier.weight(1f)) { midtoneWheel = it }
                        LabGradeWheel("Highlights", highlightWheel, Modifier.weight(1f)) { highlightWheel = it }
                    }
                    LabSlider("Shadows balance", shadowGrade, -1f..1f, { shadowGrade = it })
                    LabSlider("Midtones balance", midtoneGrade, -1f..1f, { midtoneGrade = it })
                    LabSlider("Highlights balance", highlightGrade, -1f..1f, { highlightGrade = it })
                    LabSlider("Blur preview", blur, 0f..18f, { blur = it }, " px")
                }
                else -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabAction("Rotate", Icons.Default.RotateRight, source != null, Modifier.weight(1f)) { rotation = (rotation + 90) % 360 }
                        LabAction("Flip", Icons.Default.Flip, source != null, Modifier.weight(1f)) { flipped = !flipped }
                        LabAction(if (squareCrop) "Square on" else "Square crop", Icons.Default.Crop, source != null, Modifier.weight(1f)) { squareCrop = !squareCrop }
                    }
                    Text("Rotate, flip or export a centered square crop.", color = LabMuted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(status, color = LabMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = {
                        val input = source
                        if (input != null && !saving) {
                            saving = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { exportPhoto(context, input, previewMatrix, rotation, flipped, squareCrop) }
                                saving = false
                                status = result ?: "Export failed. Please try again."
                            }
                        }
                    },
                    enabled = source != null && !saving,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Export", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun LabGradeWheel(label: String, selected: Color, modifier: Modifier = Modifier, onColor: (Color) -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(72.dp).pointerInput(Unit) {
            detectDragGestures(onDragStart = { p ->
                val dx = p.x - size.width / 2f
                val dy = p.y - size.height / 2f
                val angle = ((kotlin.math.atan2(dy, dx) * 180.0 / Math.PI + 360.0) % 360.0).toFloat()
                onColor(Color(android.graphics.Color.HSVToColor(floatArrayOf(angle, 0.8f, 1f))))
            }, onDrag = { change, _ ->
                val dx = change.position.x - size.width / 2f
                val dy = change.position.y - size.height / 2f
                val angle = ((kotlin.math.atan2(dy, dx) * 180.0 / Math.PI + 360.0) % 360.0).toFloat()
                onColor(Color(android.graphics.Color.HSVToColor(floatArrayOf(angle, 0.8f, 1f))))
            })
        }) {
            val ring = size.minDimension * .88f
            for (degree in 0 until 360 step 3) {
                drawArc(Color(android.graphics.Color.HSVToColor(floatArrayOf(degree.toFloat(), .85f, 1f))), degree.toFloat(), 4f, false, topLeft = Offset((size.width-ring)/2f, (size.height-ring)/2f), size = Size(ring, ring), style = Stroke(width = 9.dp.toPx()))
            }
            drawCircle(selected, radius = size.minDimension * .22f)
        }
        Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun LabAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, modifier: Modifier = Modifier, action: () -> Unit) {
    OutlinedButton(onClick = action, enabled = enabled, modifier = modifier, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, modifier = Modifier.size(19.dp))
            Text(label, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun LabSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit, suffix: String = "") {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    var lastTick by remember(label) { mutableIntStateOf(Int.MIN_VALUE) }
    val reset = when {
        range.start <= 0f && range.endInclusive >= 0f -> 0f
        range.start <= 1f && range.endInclusive >= 1f -> 1f
        else -> (range.start + range.endInclusive) / 2f
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 12.sp)
            Text(String.format("%.2f", value) + suffix, color = LabMuted, fontSize = 11.sp)
        }
        Box(Modifier.fillMaxWidth().height(34.dp).pointerInput(range) {
            detectTapGestures(onDoubleTap = {
                onValue(reset)
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            })
        }) {
            Canvas(Modifier.fillMaxWidth().height(18.dp).align(Alignment.Center)) {
                for (i in 0 until 41) {
                    val x = size.width * i / 40f
                    val major = i % 5 == 0
                    drawLine(LabMuted.copy(alpha = if (major) .75f else .3f),
                        Offset(x, if (major) 1.dp.toPx() else 5.dp.toPx()),
                        Offset(x, if (major) 13.dp.toPx() else 9.dp.toPx()),
                        if (major) 1.2.dp.toPx() else .7.dp.toPx())
                }
            }
            Slider(value = value, onValueChange = { next ->
                val tick = (next * 20f).roundToInt()
                if (tick != lastTick) {
                    lastTick = tick
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                }
                onValue(next)
            }, valueRange = range, modifier = Modifier.fillMaxWidth().align(Alignment.Center))
        }
    }
}

private fun resetLab(
    onBrightness: (Float) -> Unit, onContrast: (Float) -> Unit,
    onSaturation: (Float) -> Unit, onWarmth: (Float) -> Unit,
    onRotation: (Int) -> Unit, onFlip: (Boolean) -> Unit, onCrop: (Boolean) -> Unit
) {
    onBrightness(0f); onContrast(1f); onSaturation(1f); onWarmth(0f)
    onRotation(0); onFlip(false); onCrop(false)
}

private fun exportPhoto(
    context: android.content.Context, source: Bitmap, values: FloatArray,
    rotation: Int, flipped: Boolean, squareCrop: Boolean
): String? {
    return try {
        val filtered = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(filtered)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(AndroidColorMatrix(values))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        val matrix = Matrix().apply {
            if (flipped) postScale(-1f, 1f, filtered.width / 2f, filtered.height / 2f)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        var output = Bitmap.createBitmap(filtered, 0, 0, filtered.width, filtered.height, matrix, true)
        if (squareCrop) {
            val edge = minOf(output.width, output.height)
            val left = (output.width - edge) / 2
            val top = (output.height - edge) / 2
            output = Bitmap.createBitmap(output, left, top, edge, edge)
        }

        val filename = "PixelForge_${System.currentTimeMillis()}.jpg"
        val valuesOut = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PixelForge")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, valuesOut)
            ?: return "Could not create export file"
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, 95, stream)
        } ?: return "Could not write export file"
        "Saved to Pictures/PixelForge"
    } catch (e: Exception) {
        "Export error: ${e.localizedMessage ?: "unknown error"}"
    }
}
