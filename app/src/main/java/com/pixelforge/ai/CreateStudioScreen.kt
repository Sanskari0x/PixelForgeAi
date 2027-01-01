package com.pixelforge.ai

import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.palette.graphics.Palette
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.PI

private val StudioInk = Color(0xFF101114.toInt())
private val StudioPanel = Color(0xFF1A1C21.toInt())
private val StudioAccent = Color(0xFFB7A2FF.toInt())

private data class StudioLayer(
    val id: Int,
    val kind: String,
    val text: String = "",
    val shape: String = "Rectangle",
    val color: Color = Color(0xFFB7A2FF.toInt()),
    val uri: Uri? = null,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val size: Float = 30f,
    val weight: Int = 700,
    val font: String = "Sans Serif",
    val letter: Float = 0f,
    val wordSpacing: Float = 0f,
    val textEffect: String = "None",
    val effectStrength: Float = 3f,
    val line: Float = 1.15f,
    val align: String = "Center",
    val textGradient: Boolean = false,
    val curveMode: String = "None",
    val curveAmount: Float = 0f,
    val imageOpacity: Float = 1f,
    val imageBrightness: Float = 1f,
    val imageContrast: Float = 1f,
    val imageSaturation: Float = 1f,
    val imageFilter: String = "Original",
    val imageCrop: String = "Fit",
    val imageMask: String = "None",
    val imageCropZoom: Float = 1f,
    val shapeWidth: Float = 120f,
    val shapeHeight: Float = 88f,
    val shapeCorner: Float = 8f,
    val shapeStroke: Float = 0f,
    val shapeOpacity: Float = 1f,
    val shapeGlass: Boolean = false
)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun CreateStudioScreen(modifier: Modifier = Modifier, onBack: () -> Unit, initialImageUri: Uri? = null, onInitialImageConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val fontDownloadScope = rememberCoroutineScope()
    val subjectMasker = remember { SubjectMasker() }
    DisposableEffect(subjectMasker) { onDispose { subjectMasker.close() } }
    var fontDownloadStatus by remember { mutableStateOf("") }
    val prefs = remember { context.getSharedPreferences("pixel_forge_studio", 0) }
    val restored = remember {
        runCatching {
            val raw = prefs.getString("draft", null) ?: return@runCatching emptyList()
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                StudioLayer(
                    id = o.optInt("id"), kind = o.optString("kind"),
                    text = o.optString("text"), shape = o.optString("shape", "Rectangle"),
                    color = Color(o.optLong("color", 0xFFB7A2FF).toInt()),
                    uri = o.optString("uri").takeIf { it.isNotBlank() }?.let(Uri::parse),
                    x = o.optDouble("x").toFloat(), y = o.optDouble("y").toFloat(),
                    scale = o.optDouble("scale", 1.0).toFloat(),
                    rotation = o.optDouble("rotation").toFloat(),
                    size = o.optDouble("size", 30.0).toFloat(),
                    weight = o.optInt("weight", 700), font = o.optString("font", "Sans Serif"),
                    letter = o.optDouble("letter").toFloat(), wordSpacing = o.optDouble("wordSpacing").toFloat(),
                    textEffect = o.optString("textEffect", "None"), effectStrength = o.optDouble("effectStrength", 3.0).toFloat(),
                    line = o.optDouble("line", 1.15).toFloat(),
                    align = o.optString("align", "Center"), textGradient = o.optBoolean("textGradient", false),
                    curveMode = o.optString("curveMode", "None"), curveAmount = o.optDouble("curveAmount").toFloat(),
                    imageOpacity = o.optDouble("imageOpacity", 1.0).toFloat(), imageBrightness = o.optDouble("imageBrightness", 1.0).toFloat(),
                    imageContrast = o.optDouble("imageContrast", 1.0).toFloat(), imageSaturation = o.optDouble("imageSaturation", 1.0).toFloat(),
                    imageFilter = o.optString("imageFilter", "Original"), imageCrop = o.optString("imageCrop", "Fit"),
                    imageMask = o.optString("imageMask", "None"), imageCropZoom = o.optDouble("imageCropZoom", 1.0).toFloat(),
                    shapeWidth = o.optDouble("shapeWidth", 120.0).toFloat(), shapeHeight = o.optDouble("shapeHeight", 88.0).toFloat(),
                    shapeCorner = o.optDouble("shapeCorner", 8.0).toFloat(), shapeStroke = o.optDouble("shapeStroke", 0.0).toFloat(), shapeOpacity = o.optDouble("shapeOpacity", 1.0).toFloat(), shapeGlass = o.optBoolean("shapeGlass", false)
                )
            }
        }.getOrDefault(emptyList())
    }
    val layers = remember { mutableStateListOf<StudioLayer>().apply { addAll(restored) } }
    var nextId by remember { mutableIntStateOf((restored.maxOfOrNull { it.id } ?: 0) + 1) }
    var selectedId by remember { mutableIntStateOf(restored.firstOrNull()?.id ?: -1) }
    var tab by remember { mutableStateOf("Add") }
    var activeTool by remember { mutableStateOf<String?>(null) }
    val undoStack = remember { mutableStateListOf<List<StudioLayer>>() }
    val redoStack = remember { mutableStateListOf<List<StudioLayer>>() }
    fun saveHistory() {
        undoStack.add(layers.toList())
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }
    fun undoEdit() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(layers.toList())
            val previous = undoStack.removeAt(undoStack.lastIndex)
            layers.clear(); layers.addAll(previous)
            selectedId = previous.firstOrNull()?.id ?: -1
        }
    }
    fun redoEdit() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(layers.toList())
            val next = redoStack.removeAt(redoStack.lastIndex)
            layers.clear(); layers.addAll(next)
            selectedId = next.firstOrNull()?.id ?: -1
        }
    }
    var canvasPreset by remember { mutableStateOf(prefs.getString("canvasPreset", "Portrait 4:5") ?: "Portrait 4:5") }
    var showCanvasMenu by remember { mutableStateOf(false) }
    val canvasRatio = when (canvasPreset) { "Square 1:1" -> 1f; "Story 9:16" -> 9f / 16f; "Landscape 16:9" -> 16f / 9f; "A4 Print" -> 0.707f; else -> 4f / 5f }
    var background by remember { mutableStateOf(Color(prefs.getLong("background", 0xFF20232B).toInt())) }
    var gradient by remember { mutableStateOf(prefs.getBoolean("gradient", false)) }
    var gradientMode by remember { mutableStateOf(prefs.getString("gradientMode", "Linear") ?: "Linear") }
    var gradientText by remember { mutableStateOf(false) }
    var pickedColor by remember { mutableStateOf(StudioAccent) }
    var gradientStart by remember { mutableStateOf(Color(prefs.getLong("gradientStart", 0xFFB7A2FF).toInt())) }
    var gradientEnd by remember { mutableStateOf(Color(prefs.getLong("gradientEnd", 0xFF36D8C5).toInt())) }
    var gradientStop by remember { mutableStateOf("Start") }
    var gradientTarget by remember { mutableStateOf("Background") }
    var brightness by remember { mutableFloatStateOf(1f) }
    var opacity by remember { mutableFloatStateOf(1f) }
    var smartPalette by remember { mutableStateOf(emptyList<Color>()) }
    var hexDraft by remember { mutableStateOf("#B7A2FF") }
    var fontRefresh by remember { mutableIntStateOf(0) }
    val fontsDir = remember { java.io.File(context.filesDir, "fonts").apply { mkdirs() } }
    val installedFonts = remember(fontRefresh) { fontsDir.listFiles()?.filter { it.isFile && it.extension.lowercase() in listOf("ttf", "otf") }?.sortedBy { it.name.lowercase() } ?: emptyList() }

    var textDraft by remember { mutableStateOf("Your headline") }
    var showTextDialog by remember { mutableStateOf(false) }
    val active = layers.firstOrNull { it.id == selectedId }
    LaunchedEffect(selectedId) { activeTool = null }

    LaunchedEffect(active?.uri) {
        val imageUri = active?.uri
        smartPalette = if (imageUri == null) emptyList() else withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.let { bitmap ->
                        val colors = Palette.from(bitmap).maximumColorCount(8).generate().swatches.map { Color(it.rgb) }
                        bitmap.recycle()
                        colors
                    } ?: emptyList()
                } ?: emptyList()
            }.getOrDefault(emptyList())
        }
    }

    fun addLayer(layer: StudioLayer) {
        saveHistory()
        layers.add(layer)
        selectedId = layer.id
        nextId = maxOf(nextId, layer.id + 1)
    }
    fun updateLayer(id: Int, transform: (StudioLayer) -> StudioLayer) {
        val index = layers.indexOfFirst { it.id == id }
        if (index >= 0) {
            val changed = transform(layers[index])
            if (changed != layers[index]) { saveHistory(); layers[index] = changed }
        }
    }
    fun moveLayerBy(id: Int, dx: Float, dy: Float): Pair<Boolean, Boolean> {
        val index = layers.indexOfFirst { it.id == id }
        if (index < 0) return false to false
        val old = layers[index]
        val nextX = (old.x + dx).coerceIn(-2.5f, 2.5f)
        val nextY = (old.y + dy).coerceIn(-2.5f, 2.5f)
        val snapX = abs(nextX) < .014f
        val snapY = abs(nextY) < .014f
        layers[index] = old.copy(x = if (snapX) 0f else nextX, y = if (snapY) 0f else nextY)
        return snapX to snapY
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val name = (context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur -> if (cur.moveToFirst()) cur.getString(0) else null } ?: "CustomFont.ttf").replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = java.io.File(fontsDir, name)
            context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            fontRefresh++
            if (target.exists()) layersFontApply@ run { val id = selectedId; if (id >= 0) updateLayer(id) { it.copy(font = target.absolutePath) } }
        }
    }

    var replaceImageLayerId by remember { mutableIntStateOf(-1) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val targetId = replaceImageLayerId
            if (targetId >= 0 && layers.any { it.id == targetId && it.kind in listOf("Image", "Shape") }) {
                saveHistory()
                // Replace only the source image. Keep the selected layer's position,
                // size, rotation, crop, opacity, filters and other edit settings.
                val index = layers.indexOfFirst { it.id == targetId }
                if (index >= 0) layers[index] = layers[index].copy(kind = "Image", uri = uri)
                selectedId = targetId
                tab = "Grade"
            } else {
                addLayer(StudioLayer(nextId, "Image", uri = uri))
            }
        }
        replaceImageLayerId = -1
    }

    LaunchedEffect(initialImageUri) {
        initialImageUri?.let { uri ->
            addLayer(StudioLayer(nextId, "Image", uri = uri))
            onInitialImageConsumed()
        }
    }

    // Keep the current design in a small local draft cache. It is restored when the editor is reopened.
    LaunchedEffect(layers.toList(), background, gradient, gradientStart, gradientEnd, gradientMode, canvasPreset) {
        val array = JSONArray()
        layers.forEach { layer ->
            array.put(JSONObject().apply {
                put("id", layer.id); put("kind", layer.kind); put("text", layer.text)
                put("shape", layer.shape); put("color", layer.color.toArgb().toLong())
                put("uri", layer.uri?.toString() ?: "")
                put("x", layer.x.toDouble()); put("y", layer.y.toDouble())
                put("scale", layer.scale.toDouble()); put("rotation", layer.rotation.toDouble())
                put("size", layer.size.toDouble()); put("weight", layer.weight); put("font", layer.font)
                put("letter", layer.letter.toDouble()); put("wordSpacing", layer.wordSpacing.toDouble())
                put("textEffect", layer.textEffect); put("effectStrength", layer.effectStrength.toDouble())
                put("line", layer.line.toDouble()); put("align", layer.align); put("textGradient", layer.textGradient)
                put("curveMode", layer.curveMode); put("curveAmount", layer.curveAmount.toDouble())
                put("imageOpacity", layer.imageOpacity.toDouble()); put("imageBrightness", layer.imageBrightness.toDouble())
                put("imageContrast", layer.imageContrast.toDouble()); put("imageSaturation", layer.imageSaturation.toDouble())
                put("imageFilter", layer.imageFilter); put("imageCrop", layer.imageCrop); put("imageMask", layer.imageMask); put("imageCropZoom", layer.imageCropZoom.toDouble())
                put("shapeWidth", layer.shapeWidth.toDouble()); put("shapeHeight", layer.shapeHeight.toDouble()); put("shapeCorner", layer.shapeCorner.toDouble()); put("shapeStroke", layer.shapeStroke.toDouble()); put("shapeOpacity", layer.shapeOpacity.toDouble()); put("shapeGlass", layer.shapeGlass)
            })
        }
        prefs.edit().putString("draft", array.toString())
            .putLong("background", background.toArgb().toLong()).putLong("gradientStart", gradientStart.toArgb().toLong()).putLong("gradientEnd", gradientEnd.toArgb().toLong()).putBoolean("gradient", gradient).putString("gradientMode", gradientMode).putString("canvasPreset", canvasPreset).apply()
    }

    Column(modifier.fillMaxSize().background(StudioInk)) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).background(StudioPanel).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text("CREATE STUDIO", color = Color.Gray, fontSize = 10.sp, letterSpacing = 2.sp)
                Text("Workspace", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            IconButton(onClick = { undoEdit() }, enabled = undoStack.isNotEmpty()) { Icon(Icons.Default.Undo, "Undo", tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray) }
            IconButton(onClick = { redoEdit() }, enabled = redoStack.isNotEmpty()) { Icon(Icons.Default.Redo, "Redo", tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray) }
            Box {
                IconButton(onClick = { showCanvasMenu = true }) { Icon(Icons.Default.FitScreen, "Zoom to fit", tint = StudioAccent) }
                DropdownMenu(expanded = showCanvasMenu, onDismissRequest = { showCanvasMenu = false }) {
                    listOf("Square 1:1", "Portrait 4:5", "Story 9:16", "Landscape 16:9", "A4 Print").forEach { preset ->
                        DropdownMenuItem(text = { Text(preset) }, onClick = { canvasPreset = preset; showCanvasMenu = false })
                    }
                }
            }
            Button(onClick = { tab = "Export"; activeTool = "Export" }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8A9FF.toInt()), contentColor = Color(0xFF17151F.toInt())), contentPadding = PaddingValues(horizontal = 15.dp, vertical = 7.dp)) { Text("Export", fontWeight = FontWeight.Bold) }
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color(0xFF0E0E10.toInt())).padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val safeRatio = canvasRatio.coerceAtLeast(0.1f)
                val artboardWidth = if (maxWidth.value / maxHeight.value > safeRatio) maxHeight * safeRatio else maxWidth
                val artboardHeight = artboardWidth / safeRatio
                Box(
                    Modifier.width(artboardWidth).height(artboardHeight)
                        .shadow(18.dp, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp))
                        .background(when { !gradient -> Brush.linearGradient(listOf(background, background)); gradientMode == "Radial" -> Brush.radialGradient(listOf(gradientStart, gradientEnd)); else -> Brush.linearGradient(listOf(gradientStart, gradientEnd)) })
                        .clickable(interactionSource = null, indication = null) { selectedId = -1; activeTool = null }
                ) {
                if (layers.isEmpty()) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cell = 18.dp.toPx()
                        val rows = (size.height / cell).toInt() + 1
                        val cols = (size.width / cell).toInt() + 1
                        for (row in 0..rows) for (col in 0..cols) {
                            drawRect(if ((row + col) % 2 == 0) Color(0xFF232329.toInt()) else Color(0xFF18181C.toInt()), androidx.compose.ui.geometry.Offset(col * cell, row * cell), androidx.compose.ui.geometry.Size(cell, cell))
                        }
                    }
                }
                val canvasWidth = artboardWidth
                val canvasHeight = artboardHeight
                val density = LocalDensity.current.density
                val hapticFeedback = androidx.compose.ui.platform.LocalHapticFeedback.current
                layers.filter { it.kind != "Image" || it.uri != null }.forEach { layer ->
                    key(layer.id) {
                        val layerZ = layers.indexOfFirst { it.id == layer.id }.toFloat()
                        Box(
                            Modifier.align(Alignment.Center).zIndex(layerZ)
                                .offset(x = canvasWidth * layer.x, y = canvasHeight * layer.y)
                                .graphicsLayer { rotationZ = layer.rotation; scaleX = layer.scale; scaleY = layer.scale }
                                .pointerInput(layer.id, canvasWidth, canvasHeight) {
                                    var snappedX = false
                                    var snappedY = false
                                    detectDragGestures(
                                        onDragStart = { saveHistory(); selectedId = layer.id },
                                        onDrag = { change, drag ->
                                            change.consume()
                                            val (snapX, snapY) = moveLayerBy(
                                                layer.id,
                                                drag.x / density / canvasWidth.value,
                                                drag.y / density / canvasHeight.value
                                            )
                                            if ((snapX && !snappedX) || (snapY && !snappedY)) {
                                                hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            }
                                            snappedX = snapX
                                            snappedY = snapY
                                        }
                                    )
                                }
                                .clickable { selectedId = layer.id }
                                .then(if (selectedId == layer.id) Modifier
                                    .border(1.dp, StudioAccent, RoundedCornerShape(4.dp))
                                    .drawBehind {
                                        val r = 4.dp.toPx()
                                        val points = listOf(Offset(0f, 0f), Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height))
                                        points.forEach { drawCircle(StudioAccent, r, it) }
                                        val handle = Offset(size.width / 2f, size.height + 17.dp.toPx())
                                        drawLine(StudioAccent, Offset(size.width / 2f, size.height), handle, 1.dp.toPx())
                                        drawCircle(StudioAccent, 4.dp.toPx(), handle)
                                    } else Modifier)
                                .padding(5.dp)
                        ) {
                            when (layer.kind) {
                                "Text" -> {
                                    if (layer.curveMode == "None") {
                                        Text(
                                            layer.text.replace(" ", " " + "\u200A".repeat((layer.wordSpacing / 2f).roundToInt().coerceIn(0, 20))), fontSize = layer.size.sp,
                                            style = TextStyle(
                                                brush = if (layer.textGradient) Brush.linearGradient(listOf(gradientStart, gradientEnd)) else SolidColor(layer.color),
                                                shadow = if (layer.textEffect == "Shadow" || layer.textEffect == "Glow") androidx.compose.ui.graphics.Shadow(
                                                    color = if (layer.textEffect == "Glow") layer.color.copy(alpha = .85f) else Color.Black.copy(alpha = .8f),
                                                    offset = Offset(0f, if (layer.textEffect == "Glow") 0f else layer.effectStrength),
                                                    blurRadius = layer.effectStrength.coerceAtLeast(0f)
                                                ) else null,
                                                drawStyle = if (layer.textEffect == "Outline") androidx.compose.ui.graphics.drawscope.Stroke(width = layer.effectStrength.coerceIn(1f, 12f)) else androidx.compose.ui.graphics.drawscope.Fill
                                            ),
                                            fontWeight = FontWeight(layer.weight),
                                            fontFamily = when {
                                                layer.font.startsWith("/") -> runCatching { FontFamily(Typeface.createFromFile(layer.font)) }.getOrDefault(FontFamily.SansSerif)
                                                layer.font == "Serif" -> FontFamily.Serif
                                                layer.font == "Monospace" -> FontFamily.Monospace
                                                layer.font == "Cursive" -> FontFamily.Cursive
                                                else -> FontFamily.SansSerif
                                            },
                                            letterSpacing = layer.letter.sp,
                                            lineHeight = (layer.size * layer.line).sp,
                                            textAlign = when (layer.align) { "Left" -> TextAlign.Start; "Right" -> TextAlign.End; else -> TextAlign.Center }
                                        )
                                    } else {
                                        Canvas(Modifier.width(240.dp).height(112.dp)) {
                                            drawIntoCanvas { composeCanvas ->
                                                val path = AndroidPath()
                                                val w = size.width
                                                val h = size.height
                                                when (layer.curveMode) {
                                                    "Arc" -> {
                                                        val bend = layer.curveAmount.coerceIn(-180f, 180f) / 180f
                                                        val rect = RectF(w * .08f, h * (.05f + (1f - bend) * .18f), w * .92f, h * (.9f + (1f - bend) * .18f))
                                                        path.addArc(rect, 200f - bend * 55f, 140f + bend * 20f)
                                                    }
                                                    "Circle" -> path.addCircle(w / 2f, h / 2f, minOf(w, h) * .38f, AndroidPath.Direction.CW)
                                                    else -> {
                                                        path.moveTo(w * .04f, h * .55f)
                                                        val wave = layer.curveAmount.coerceIn(-1f, 1f) * h * .38f
                                                        path.quadTo(w * .25f, h * .55f - wave, w * .5f, h * .55f)
                                                        path.quadTo(w * .75f, h * .55f + wave, w * .96f, h * .55f)
                                                    }
                                                }
                                                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                                    color = layer.color.toArgb()
                                                    textSize = layer.size * density
                                                    typeface = if (layer.font.startsWith("/")) runCatching { Typeface.createFromFile(layer.font) }.getOrNull() else Typeface.DEFAULT
                                                    textAlign = android.graphics.Paint.Align.LEFT
                                                    style = if (layer.textEffect == "Outline") android.graphics.Paint.Style.STROKE else android.graphics.Paint.Style.FILL
                                                    strokeWidth = layer.effectStrength.coerceIn(1f, 12f) * density
                                                    letterSpacing = layer.letter / maxOf(layer.size, 1f)
                                                    wordSpacing = layer.wordSpacing * density
                                                    if (layer.textEffect == "Shadow") setShadowLayer(layer.effectStrength * density, 0f, layer.effectStrength * density, android.graphics.Color.BLACK)
                                                    if (layer.textEffect == "Glow") setShadowLayer(layer.effectStrength * 2f * density, 0f, 0f, layer.color.toArgb())
                                                }
                                                composeCanvas.nativeCanvas.drawTextOnPath(layer.text, path, 0f, 0f, paint)
                                            }
                                        }
                                    }
                                }
                                "Shape" -> Canvas(Modifier.size(layer.shapeWidth.coerceIn(12f, 500f).dp, layer.shapeHeight.coerceIn(12f, 500f).dp).graphicsLayer { alpha = layer.shapeOpacity.coerceIn(0f, 1f) }) {
                                    val w = size.width; val h = size.height
                                    val path = androidx.compose.ui.graphics.Path()
                                    when (layer.shape) {
                                        "Circle", "Oval" -> path.addOval(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
                                        "Diamond" -> { path.moveTo(w/2f, 0f); path.lineTo(w, h/2f); path.lineTo(w/2f, h); path.lineTo(0f, h/2f); path.close() }
                                        "Star" -> { for (i in 0 until 10) { val a = -Math.PI/2 + i * Math.PI/5; val r = if (i % 2 == 0) .48f else .22f; val x = w/2f + kotlin.math.cos(a).toFloat()*w*r; val y = h/2f + kotlin.math.sin(a).toFloat()*h*r; if (i == 0) path.moveTo(x,y) else path.lineTo(x,y) }; path.close() }
                                        "Line" -> { path.moveTo(0f,h/2f); path.lineTo(w,h/2f) }
                                        else -> path.addRoundRect(androidx.compose.ui.geometry.RoundRect(0f,0f,w,h, androidx.compose.ui.geometry.CornerRadius(layer.shapeCorner.dp.toPx())))
                                    }
                                    if (layer.shape != "Line") {
                                        val fill = if (layer.shapeGlass) layer.color.copy(alpha = (layer.shapeOpacity * .34f).coerceIn(0f, 1f)) else layer.color
                                        drawPath(path, fill)
                                        if (layer.shapeGlass) drawPath(path, Brush.linearGradient(listOf(Color.White.copy(alpha = .72f), Color.White.copy(alpha = .12f))), style = androidx.compose.ui.graphics.drawscope.Stroke(maxOf(1.2f, layer.shapeStroke).dp.toPx()))
                                    }
                                    if (layer.shapeStroke > 0f) drawPath(path, Color.White.copy(alpha = if (layer.shapeGlass) .85f else 1f), style = androidx.compose.ui.graphics.drawscope.Stroke(layer.shapeStroke.dp.toPx()))
                                }
                                "Image" -> StudioImage(layer.uri, layer.imageOpacity, layer.imageBrightness, layer.imageContrast, layer.imageSaturation, layer.imageFilter, layer.imageCrop, layer.imageMask, layer.imageCropZoom)
                            }
                        }
                    }
                }
                val focusedLayer = layers.firstOrNull { it.id == selectedId }
                if (focusedLayer != null && (abs(focusedLayer.x) < .0001f || abs(focusedLayer.y) < .0001f)) {
                    Canvas(Modifier.fillMaxSize()) {
                        if (abs(focusedLayer.x) < .0001f) drawLine(Color(0xFF4DA3FF), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.dp.toPx())
                        if (abs(focusedLayer.y) < .0001f) drawLine(Color(0xFF4DA3FF), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.dp.toPx())
                    }
                }
                if (layers.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.AddPhotoAlternate, null, tint = StudioAccent, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Your canvas starts here", color = Color(0xFFF1EDFF.toInt()), fontWeight = FontWeight.SemiBold)
                        Text("Add an image or start with text", color = Color(0xFFB8B5C2.toInt()), fontSize = 11.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) { Text("+ Add image") }
                            OutlinedButton(onClick = { textDraft = "Your headline"; showTextDialog = true }) { Text("Add text") }
                        }
                    }
                }
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().heightIn(min = 0.dp, max = 230.dp).padding(horizontal = 9.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(20.dp)).background(Color(0xFF1C1C22.toInt()))
                .verticalScroll(rememberScrollState()).padding(12.dp)
        ) {
            if (activeTool != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(activeTool!!, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { activeTool = null }) { Text("Done", color = StudioAccent) }
                }
                Divider(color = Color(0xFF32323C.toInt()))
            }
            when (tab) {
                "Add" -> {
                    Text("ADD TO CANVAS", color = Color.Gray, fontSize = 10.sp, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { textDraft = "Your headline"; showTextDialog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Text")
                        }
                        OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(4.dp)); Text("Image")
                        }
                    }
                    Text("SHAPES", color = Color.Gray, fontSize = 10.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                        items(listOf("Rectangle", "Circle", "Pill", "Diamond", "Star", "Line")) { shape ->
                            val shapeIcon = when (shape) {
                                "Circle" -> Icons.Default.Circle
                                "Pill" -> Icons.Default.Crop169
                                "Diamond" -> Icons.Default.Diamond
                                "Star" -> Icons.Default.Star
                                "Line" -> Icons.Default.Remove
                                else -> Icons.Default.CropSquare
                            }
                            FilledTonalButton(onClick = { addLayer(StudioLayer(nextId, "Shape", shape = shape)) }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)) {
                                Icon(shapeIcon, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(shape, fontSize = 10.sp)
                            }
                        }
                    }
                }
                "Text" -> {
                    if (active?.kind == "Text") {
                        OutlinedTextField(active.text, { value -> updateLayer(active.id) { it.copy(text = value) } }, label = { Text("Text content") }, modifier = Modifier.fillMaxWidth())
                        Text("FONT FAMILY", color = Color.Gray, fontSize = 10.sp)
                        var fontExpanded by remember { mutableStateOf(false) }
                        val selectedFontLabel = FontRepository.catalog.firstOrNull { active.font == "catalog:${it.id}" }?.displayName
                            ?: if (active.font.startsWith("/")) java.io.File(active.font).nameWithoutExtension else active.font
                        ExposedDropdownMenuBox(expanded = fontExpanded, onExpandedChange = { fontExpanded = !fontExpanded }) {
                            OutlinedTextField(selectedFontLabel, {}, readOnly = true, label = { Text("Choose from all fonts") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(fontExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = fontExpanded, onDismissRequest = { fontExpanded = false }) {
                                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                                    listOf("Sans Serif", "Serif", "Monospace", "Cursive").forEach { family ->
                                        DropdownMenuItem(text = { Text(family) }, onClick = { updateLayer(active.id) { it.copy(font = family) }; fontExpanded = false })
                                    }
                                    FontRepository.catalog.forEach { font ->
                                        val ready = installedFonts.any { it.nameWithoutExtension.equals(font.id, true) }
                                        DropdownMenuItem(
                                            text = { Text(font.displayName, maxLines = 1) },
                                            trailingIcon = { Icon(if (ready) Icons.Default.Check else Icons.Default.Download, null, tint = StudioAccent) },
                                            onClick = {
                                                fontExpanded = false
                                                val existing = installedFonts.firstOrNull { it.nameWithoutExtension.equals(font.id, true) }
                                                if (existing != null) updateLayer(active.id) { it.copy(font = existing.absolutePath) }
                                                else {
                                                    fontDownloadStatus = "Downloading ${font.displayName}…"
                                                    fontDownloadScope.launch {
                                                        runCatching { FontRepository.download(context, font) }
                                                            .onSuccess { file -> fontRefresh++; updateLayer(active.id) { it.copy(font = file.absolutePath) }; fontDownloadStatus = "${font.displayName} ready offline" }
                                                            .onFailure { error -> fontDownloadStatus = "Download failed: ${error.message ?: "network error"}" }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    if (installedFonts.isNotEmpty()) {
                                        HorizontalDivider()
                                        Text("IMPORTED FONTS", color = Color.Gray, fontSize = 10.sp, modifier = Modifier.padding(12.dp))
                                        installedFonts.forEach { file ->
                                            DropdownMenuItem(text = { Text(file.nameWithoutExtension, maxLines = 1) },
                                                onClick = { updateLayer(active.id) { it.copy(font = file.absolutePath) }; fontExpanded = false })
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(onClick = { fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(6.dp)); Text("Import .TTF / .OTF") }
                        if (fontDownloadStatus.isNotBlank()) Text(fontDownloadStatus, color = StudioAccent, fontSize = 10.sp)
                        Text("${installedFonts.size} custom fonts installed · available offline", color = Color.Gray, fontSize = 11.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("Gradient text fill", Modifier.weight(1f), color = Color.White); Switch(checked = active.textGradient, onCheckedChange = { v -> updateLayer(active.id) { it.copy(textGradient = v) } }) }
                        Text("FONT WEIGHT", color = Color.Gray, fontSize = 10.sp)
                        var weightExpanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = weightExpanded, onExpandedChange = { weightExpanded = !weightExpanded }) {
                            OutlinedTextField(active.weight.toString(), {}, readOnly = true, label = { Text("Choose weight") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(weightExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = weightExpanded, onDismissRequest = { weightExpanded = false }) {
                                listOf(400, 500, 600, 700, 800, 900).forEach { weight ->
                                    DropdownMenuItem(text = { Text(if (weight == 400) "Regular" else if (weight == 700) "Bold" else weight.toString()) }, onClick = { updateLayer(active.id) { it.copy(weight = weight) }; weightExpanded = false })
                                }
                            }
                        }
                        Text("TEXT APPEARANCE", color = Color.Gray, fontSize = 10.sp, letterSpacing = .7.sp)
                        EditSlider("Font size", active.size, 10f..90f) { v -> updateLayer(active.id) { it.copy(size = v) } }
                        EditSlider("Text opacity", active.color.alpha, 0f..1f) { v -> updateLayer(active.id) { it.copy(color = it.color.copy(alpha = v)) } }
                        EditSlider("Letter spacing", active.letter, -2f..12f) { v -> updateLayer(active.id) { it.copy(letter = v) } }
                        EditSlider("Word spacing", active.wordSpacing, 0f..20f) { v -> updateLayer(active.id) { it.copy(wordSpacing = v) } }
                        Divider(color = Color(0xFF32323C.toInt()))
                        Text("POSITION & TRANSFORM", color = Color.Gray, fontSize = 10.sp, letterSpacing = .7.sp)
                        EditSlider("Scale", active.scale, 0.25f..3f) { v -> updateLayer(active.id) { it.copy(scale = v) } }
                        EditSlider("Rotation", active.rotation, -180f..180f) { v -> updateLayer(active.id) { it.copy(rotation = v) } }
                        Text("TEXT EFFECTS", color = Color.Gray, fontSize = 10.sp, letterSpacing = .7.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("None", "Shadow", "Outline", "Glow").forEach { effect ->
                                FilterChip(selected = active.textEffect == effect, onClick = { updateLayer(active.id) { it.copy(textEffect = effect) } }, label = { Text(effect) })
                            }
                        }
                        if (active.textEffect != "None") EditSlider("Effect strength", active.effectStrength, 1f..16f) { v -> updateLayer(active.id) { it.copy(effectStrength = v) } }
                        Text("TEXT ON PATH", color = Color.Gray, fontSize = 10.sp, letterSpacing = .7.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("None", "Arc", "Circle", "Wave").forEach { mode ->
                                FilterChip(selected = active.curveMode == mode, onClick = { updateLayer(active.id) { it.copy(curveMode = mode) } }, label = { Text(mode) })
                            }
                        }
                        if (active.curveMode == "Arc" || active.curveMode == "Wave") {
                            EditSlider(if (active.curveMode == "Arc") "Arc angle" else "Wave amplitude", active.curveAmount,
                                if (active.curveMode == "Arc") -180f..180f else -1f..1f) { v -> updateLayer(active.id) { it.copy(curveAmount = v) } }
                        }
                        Row { listOf("Left", "Center", "Right").forEach { alignment -> TextButton(onClick = { updateLayer(active.id) { it.copy(align = alignment) } }) { Text(alignment) } } }
                    } else Text("Tap a text item on the canvas or in Layers to edit its font and content.", color = Color.LightGray)
                }
                "Canvas" -> {
                    Text("CANVAS SIZE", color = Color.Gray, fontSize = 10.sp)
                    listOf("Square 1:1", "Portrait 4:5", "Story 9:16", "Landscape 16:9", "A4 Print").forEach { preset ->
                        TextButton(onClick = { canvasPreset = preset }) { Text(preset, color = if (canvasPreset == preset) StudioAccent else Color.White) }
                    }
                }
                "Grade" -> {
                    if (active != null && active.kind == "Image") {
                        Text("IMAGE TOOLS", color = Color.Gray, fontSize = 10.sp)
                        when (activeTool) {
                            "Adjust" -> {
                                Text("IMAGE SHAPE", color = Color.Gray, fontSize = 10.sp, letterSpacing = .7.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Rectangle", "Circle", "Rounded", "Oval").forEach { preset ->
                                        FilterChip(selected = active.imageMask == preset, onClick = { updateLayer(active.id) { it.copy(imageMask = preset) } }, label = { Text(preset, fontSize = 10.sp) })
                                    }
                                }
                                EditSlider("Brightness", active.imageBrightness, 0f..2f) { v -> updateLayer(active.id) { it.copy(imageBrightness = v) } }
                                EditSlider("Contrast", active.imageContrast, 0f..2f) { v -> updateLayer(active.id) { it.copy(imageContrast = v) } }
                                EditSlider("Saturation", active.imageSaturation, 0f..2f) { v -> updateLayer(active.id) { it.copy(imageSaturation = v) } }
                                OutlinedButton(onClick = { updateLayer(active.id) { it.copy(imageBrightness = 1f, imageContrast = 1f, imageSaturation = 1f) } }) { Text("Reset adjustments") }
                            }
                            "AI Cutout" -> {
                                Text(fontDownloadStatus.ifBlank { "Create a transparent subject cutout." }, color = Color.LightGray, fontSize = 12.sp)
                                Button(onClick = {
                                    val id = active.id
                                    val sourceUri = active.uri
                                    if (sourceUri != null) fontDownloadScope.launch {
                                        fontDownloadStatus = "Creating AI cutout..."
                                        val cutout = runCatching {
                                            val source = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it) } } ?: error("Unable to open image")
                                            subjectMasker.foregroundBitmap(source)
                                        }.getOrNull()
                                        if (cutout != null) {
                                            val saved = withContext(Dispatchers.IO) {
                                                val file = java.io.File(context.cacheDir, "pixelforge_cutout_" + id + ".png")
                                                file.outputStream().use { out -> cutout.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
                                                Uri.fromFile(file)
                                            }
                                            updateLayer(id) { it.copy(uri = saved) }
                                            fontDownloadStatus = "AI cutout ready"
                                        } else fontDownloadStatus = "AI cutout failed. Check model availability."
                                    }
                                }) { Text("Run AI Cutout") }
                            }
                            "Masking" -> {
                                Text("Quick image masks", color = Color.LightGray, fontSize = 12.sp)
                                listOf("Rectangle", "Circle", "Rounded", "Oval").forEach { preset -> FilterChip(selected = active.imageMask == preset, onClick = { updateLayer(active.id) { it.copy(imageMask = preset) } }, label = { Text(preset) }) }
                                Text("These masks clip the selected image layer. Brush masking is not available in this poster editor.", color = Color.Gray, fontSize = 10.sp)
                            }
                            "Filters" -> listOf("Original", "B&W", "Sepia", "Warm", "Cool", "Vintage").forEach { preset -> FilterChip(selected = active.imageFilter == preset, onClick = { updateLayer(active.id) { it.copy(imageFilter = preset) } }, label = { Text(preset) }) }
                            "Crop" -> {
                                listOf("Fit", "Square", "Portrait", "Landscape").forEach { preset -> FilterChip(selected = active.imageCrop == preset, onClick = { updateLayer(active.id) { it.copy(imageCrop = preset) } }, label = { Text(preset) }) }
                                EditSlider("Crop zoom", active.imageCropZoom, 1f..3f) { v -> updateLayer(active.id) { it.copy(imageCropZoom = v) } }
                                OutlinedButton(onClick = { updateLayer(active.id) { it.copy(imageCrop = "Fit", imageCropZoom = 1f) } }) { Text("Reset crop") }
                            }
                            "Opacity" -> EditSlider("Layer opacity", active.imageOpacity, 0f..1f) { v -> updateLayer(active.id) { it.copy(imageOpacity = v) } }
                            else -> Text("Choose an image tool from the tool strip.", color = Color.LightGray, fontSize = 12.sp)
                        }
                    } else {
                        Text("PHOTO ADJUSTMENTS", color = Color.Gray, fontSize = 10.sp)
                        Text("Select an image layer, then choose an image tool.", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
                "Export" -> {
                    Text("EXPORT DESIGN", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Export controls are available from the export workflow.", color = Color.LightGray, fontSize = 12.sp)
                }
                "Arrange" -> {
                    if (active != null) {
                        Text("POSITION", color = Color.Gray, fontSize = 10.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { updateLayer(active.id) { it.copy(x = 0f, y = 0f) } }) { Text("Center") }
                            OutlinedButton(onClick = { updateLayer(active.id) { it.copy(x = 0f, y = 0f, scale = 1f, rotation = 0f) } }) { Text("Reset") }
                        }
                        Text("X / Y position (canvas centre = 0). Z order is controlled in Layers.", color = Color.LightGray, fontSize = 12.sp)
                        EditSlider("X · Horizontal", active.x, -1.5f..1.5f) { v -> updateLayer(active.id) { it.copy(x = v) } }
                        EditSlider("Y · Vertical", active.y, -1.5f..1.5f) { v -> updateLayer(active.id) { it.copy(y = v) } }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { updateLayer(active.id) { it.copy(x = 0f) } }) { Text("Centre X") }
                            OutlinedButton(onClick = { updateLayer(active.id) { it.copy(y = 0f) } }) { Text("Centre Y") }
                        }
                        EditSlider("Scale", active.scale, .1f..5f) { v -> updateLayer(active.id) { it.copy(scale = v) } }
                        EditSlider("Rotation", active.rotation, -180f..180f) { v -> updateLayer(active.id) { it.copy(rotation = v) } }
                    } else Text("Select an item first.", color = Color.LightGray)
                }
                "Style" -> {
                    if (active?.kind == "Shape") {
                        Text("SHAPE EDITOR", color = StudioAccent, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text("Shape type: ${active.shape}", color = Color.White, fontSize = 12.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("Rectangle", "Circle", "Oval", "Pill", "Diamond", "Star", "Line").forEach { type -> FilterChip(selected = active.shape == type, onClick = { updateLayer(active.id) { it.copy(shape = type) } }, label = { Text(type, fontSize = 10.sp) }) }
                        }
                        EditSlider("Width", active.shapeWidth, 12f..500f) { v -> updateLayer(active.id) { it.copy(shapeWidth = v) } }
                        EditSlider("Height", active.shapeHeight, 12f..500f) { v -> updateLayer(active.id) { it.copy(shapeHeight = v) } }
                        if (active.shape == "Rectangle" || active.shape == "Pill") {
                            EditSlider("Corner radius", active.shapeCorner, 0f..100f) { v -> updateLayer(active.id) { it.copy(shapeCorner = v) } }
                            OutlinedTextField(
                                value = active.shapeCorner.toInt().toString(),
                                onValueChange = { raw -> raw.toFloatOrNull()?.let { value -> updateLayer(active.id) { it.copy(shapeCorner = value.coerceIn(0f, 100f)) } } },
                                label = { Text("Corner radius (dp)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        EditSlider("Stroke width", active.shapeStroke, 0f..20f) { v -> updateLayer(active.id) { it.copy(shapeStroke = v) } }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Glass effect", color = Color.White, fontSize = 13.sp)
                                Text("Translucent fill with a bright edge", color = Color.Gray, fontSize = 10.sp)
                            }
                            Switch(checked = active.shapeGlass, onCheckedChange = { enabled -> updateLayer(active.id) { it.copy(shapeGlass = enabled) } })
                        }
                        EditSlider("Shape opacity", active.shapeOpacity, 0f..1f) { v -> updateLayer(active.id) { it.copy(shapeOpacity = v) } }
                        Text("Change the fill using the colour picker below.", color = Color.LightGray, fontSize = 11.sp)
                    }
                    Text("COLOUR & GRADIENT", color = Color.Gray, fontSize = 10.sp, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Layer", "Background").forEach { target -> FilterChip(selected = gradientTarget == target, onClick = { gradientTarget = target }, label = { Text(target) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Solid", "Linear", "Radial").forEach { mode ->
                            FilterChip(selected = if (mode == "Solid") !gradient else gradient && gradientMode == mode,
                                onClick = { gradient = mode != "Solid"; gradientMode = if (mode == "Solid") gradientMode else mode },
                                label = { Text(mode, fontSize = 10.sp) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Use gradient", color = Color.White, modifier = Modifier.weight(1f))
                        Switch(checked = if (gradientTarget == "Background") gradient else (active?.textGradient == true), onCheckedChange = { enabled ->
                            if (gradientTarget == "Background") gradient = enabled
                            else if (active?.kind == "Text") updateLayer(active.id) { it.copy(textGradient = enabled) }
                        })
                    }
                    Text("Select a gradient stop, then choose its colour.", color = Color.Gray, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Start", "End").forEach { stop ->
                            val swatch = if (stop == "Start") gradientStart else gradientEnd
                            FilterChip(selected = gradientStop == stop, onClick = { gradientStop = stop; pickedColor = swatch; hexDraft = "#%06X".format(0xFFFFFF and swatch.toArgb()) }, label = { Text(stop) }, leadingIcon = { Box(Modifier.size(14.dp).clip(CircleShape).background(swatch)) })
                        }
                    }
                    ColorWheel(brightness = brightness) { color ->
                        val chosen = color.copy(alpha = opacity)
                        pickedColor = chosen
                        hexDraft = "#%06X".format(0xFFFFFF and chosen.toArgb())
                        if (gradientTarget == "Background") {
                            if (gradientStop == "Start") gradientStart = chosen else gradientEnd = chosen
                            if (!gradient) background = chosen
                        } else if (active != null && active.kind == "Text" && active.textGradient) {
                            if (gradientStop == "Start") gradientStart = chosen else gradientEnd = chosen
                        } else if (active != null) updateLayer(active.id) { it.copy(color = chosen) }
                        else background = chosen
                    }
                    Text("Brightness", color = Color.White, fontSize = 12.sp)
                    Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0.15f..1f)
                    Text("Opacity", color = Color.White, fontSize = 12.sp)
                    Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.05f..1f)
                    if (smartPalette.isNotEmpty()) {
                        Text("SMART PALETTE · FROM SELECTED IMAGE", color = Color.Gray, fontSize = 10.sp, letterSpacing = .7.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            smartPalette.forEach { swatch ->
                                Box(Modifier.size(32.dp).clip(CircleShape).background(swatch).border(1.dp, Color.White.copy(alpha = .35f), CircleShape).clickable {
                                    pickedColor = swatch.copy(alpha = opacity)
                                    hexDraft = "#%06X".format(0xFFFFFF and swatch.toArgb())
                                    if (gradientTarget == "Background") { if (gradientStop == "Start") gradientStart = pickedColor else gradientEnd = pickedColor }
                                    else if (active != null && active.kind == "Text" && active.textGradient) { if (gradientStop == "Start") gradientStart = pickedColor else gradientEnd = pickedColor }
                                    else if (active != null) updateLayer(active.id) { it.copy(color = pickedColor) } else background = pickedColor
                                })
                            }
                        }
                    } else Text("Select an image layer to extract its smart palette.", color = Color.Gray, fontSize = 10.sp)
                    OutlinedTextField(value = hexDraft, onValueChange = { value ->
                        hexDraft = value
                        val raw = value.removePrefix("#")
                        if (raw.length == 6) raw.toLongOrNull(16)?.let { number ->
                            val color = Color((0xFF000000L or number).toInt())
                            pickedColor = color
                            if (gradientTarget == "Background") { if (gradientStop == "Start") gradientStart = color else gradientEnd = color }
                            else if (active != null && active.kind == "Text" && active.textGradient) { if (gradientStop == "Start") gradientStart = color else gradientEnd = color }
                            else if (active != null) updateLayer(active.id) { it.copy(color = color) } else background = color
                        }
                    }, label = { Text("HEX colour") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(28.dp).clip(CircleShape).background(pickedColor)); Spacer(Modifier.width(8.dp)); Text("#%06X".format(0xFFFFFF and pickedColor.toArgb()), color = Color.White, fontSize = 12.sp) }
                    Text("PRESET COLOURS", color = Color.Gray, fontSize = 10.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(Color.White, Color.Black, StudioAccent, Color(0xFFFF8B8B.toInt()), Color(0xFF80CFA9.toInt()), Color(0xFF80B9FF.toInt()), Color(0xFFFFD166.toInt())).forEach { color ->
                            Box(Modifier.padding(5.dp).size(34.dp).clip(CircleShape).background(color).border(if (pickedColor == color) 2.dp else 0.dp, Color.White, CircleShape).clickable {
                                pickedColor = color
                                hexDraft = "#%06X".format(0xFFFFFF and color.toArgb())
                                if (gradientTarget == "Background") { if (gradientStop == "Start") gradientStart = color else gradientEnd = color; if (!gradient) background = color }
                                else if (active != null && active.kind == "Text" && active.textGradient) { if (gradientStop == "Start") gradientStart = color else gradientEnd = color }
                                else if (active != null) updateLayer(active.id) { it.copy(color = color) } else background = color
                            })
                        }
                    }
                }
                else -> {
                    if (layers.isEmpty()) Text("No layers yet. Add text, an image or a shape.", color = Color.LightGray)
                    Text("TOP OF STACK = FRONT · BOTTOM = BACK", color = Color.Gray, fontSize = 10.sp, letterSpacing = 1.sp)
                    layers.toList().asReversed().forEach { layer ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                .background(if (selectedId == layer.id) Color(0xFF30313A.toInt()) else Color(0xFF22242A.toInt()), RoundedCornerShape(8.dp))
                                .clickable { selectedId = layer.id }.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#${layers.indexOfFirst { it.id == layer.id } + 1}", color = StudioAccent, fontSize = 11.sp, modifier = Modifier.width(26.dp))
                            Icon(when (layer.kind) { "Text" -> Icons.Default.TextFields; "Image" -> Icons.Default.Image; else -> Icons.Default.Category }, null, tint = StudioAccent)
                            Text(if (layer.kind == "Text") layer.text.take(18) else "${layer.kind} ${layer.id}", color = Color.White, modifier = Modifier.weight(1f), fontSize = 12.sp)
                            IconButton(onClick = { val i = layers.indexOfFirst { it.id == layer.id }; if (i < layers.lastIndex) { saveHistory(); val item = layers.removeAt(i); layers.add(i + 1, item) } }) { Icon(Icons.Default.KeyboardArrowUp, "Bring to front") }
                            IconButton(onClick = { val i = layers.indexOfFirst { it.id == layer.id }; if (i > 0) { saveHistory(); val item = layers.removeAt(i); layers.add(i - 1, item) } }) { Icon(Icons.Default.KeyboardArrowDown, "Send to back") }
                            IconButton(onClick = { layers.removeAll { it.id == layer.id }; if (selectedId == layer.id) selectedId = -1 }) { Icon(Icons.Default.Delete, "Delete layer") }
                        }
                    }
                }
            }
        }

        if (active != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)
                .clip(RoundedCornerShape(18.dp)).background(Color(0xFF222229.toInt()))
                .border(1.dp, Color(0xFF32323C.toInt()), RoundedCornerShape(18.dp))
                .horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val actions = when (active.kind) {
                    "Image" -> listOf("Replace", "Adjust", "AI Cutout", "Masking", "Filters", "Crop", "Opacity", "Duplicate", "Delete")
                    "Text" -> listOf("Edit Text", "Font", "Opacity", "Transform", "Curve", "Color", "Spacing", "Shadow", "Align", "Duplicate", "Delete")
                    else -> listOf("Edit Shape", "Replace with Image", "Fill Color", "Gradient", "Border", "Radius", "Opacity", "Duplicate", "Delete")
                }
                actions.forEach { action ->
                    TextButton(onClick = {
                        activeTool = action
                        when (action) {
                            "Replace", "Replace with Image" -> {
                                replaceImageLayerId = active.id
                                imagePicker.launch(arrayOf("image/*"))
                            }
                            "AI Cutout" -> {
                                val sourceUri = active.uri
                                if (sourceUri != null) fontDownloadScope.launch {
                                    fontDownloadStatus = "Creating AI cutout…"
                                    val cutout = runCatching {
                                        val source = withContext(Dispatchers.IO) {
                                            context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it) }
                                        } ?: error("Unable to open image")
                                        subjectMasker.foregroundBitmap(source)
                                    }.getOrNull()
                                    if (cutout != null) {
                                        val saved = withContext(Dispatchers.IO) {
                                            val file = java.io.File(context.cacheDir, "pixelforge_cutout_${active.id}.png")
                                            file.outputStream().use { out -> cutout.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
                                            Uri.fromFile(file)
                                        }
                                        updateLayer(active.id) { it.copy(uri = saved) }
                                        fontDownloadStatus = "AI cutout ready"
                                    } else fontDownloadStatus = "AI cutout failed. Check model availability and try again."
                                }
                            }
                            "Edit Text", "Font", "Transform", "Curve", "Spacing", "Shadow", "Align" -> tab = "Text"
                            "Opacity" -> {
                                tab = when (active.kind) {
                                    "Text" -> "Text"
                                    "Image" -> "Grade"
                                    else -> "Style"
                                }
                                if (active.kind == "Shape") gradientTarget = "Layer"
                            }
                            "Color", "Fill Color", "Gradient", "Border", "Radius", "Edit Shape" -> { tab = "Style"; gradientTarget = "Layer" }
                            "Adjust", "AI Cutout", "Masking", "Filters", "Crop" -> tab = "Grade"
                            "Duplicate" -> {
                                saveHistory()
                                val copy = active.copy(id = nextId, x = (active.x + .06f).coerceIn(-2.5f, 2.5f), y = (active.y + .06f).coerceIn(-2.5f, 2.5f))
                                layers.add(copy)
                                selectedId = nextId
                                nextId++
                            }
                            "Delete" -> { saveHistory(); layers.removeAll { it.id == active.id }; selectedId = -1; activeTool = null }
                        }
                    }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)) {
                        Text(action, color = if (action == "Delete") Color(0xFFFF8585.toInt()) else StudioAccent, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(StudioPanel).navigationBarsPadding()
                .horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Add", "Text", "Canvas", "Grade", "Layers").forEach { name ->
                val icon = when (name) {
                    "Add" -> Icons.Default.AddCircleOutline
                    "Text" -> Icons.Default.TextFields
                    "Canvas" -> Icons.Default.CropFree
                    "Grade" -> Icons.Default.Tune
                    else -> Icons.Default.Layers
                }
                val label = when (name) {
                    "Add" -> "Elements"
                    "Text" -> "Typography"
                    "Canvas" -> "Page"
                    "Grade" -> "Adjust"
                    else -> "Layers"
                }
                val selected = tab == name
                Column(
                    Modifier.width(70.dp).clip(RoundedCornerShape(13.dp))
                        .background(if (selected) Color(0xFF34313F.toInt()) else Color.Transparent)
                        .clickable {
                            tab = name
                            activeTool = null
                            if (name == "Canvas") showCanvasMenu = true
                        }.padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, null, tint = if (selected) StudioAccent else Color(0xFFB9B8C2.toInt()), modifier = Modifier.size(21.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(label, color = if (selected) StudioAccent else Color(0xFFB9B8C2.toInt()),
                        fontSize = 10.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1)
                }
            }
        }

    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add text layer") },
            text = { OutlinedTextField(textDraft, { textDraft = it }, label = { Text("Your text") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (textDraft.isNotBlank()) addLayer(StudioLayer(nextId, "Text", text = textDraft))
                    showTextDialog = false
                    tab = "Text"
                }) { Text("Add to canvas") }
            },
            dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EditSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    var lastTick by remember(label) { mutableIntStateOf(Int.MIN_VALUE) }
    val resetValue = if (range.start <= 0f && range.endInclusive >= 0f) 0f else range.start
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 12.sp)
            Text(String.format("%.1f", value), color = Color.Gray, fontSize = 11.sp)
        }
        Box(Modifier.fillMaxWidth().height(34.dp).pointerInput(range) {
            detectTapGestures(onDoubleTap = { onValue(resetValue); haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) })
        }) {
            Canvas(Modifier.fillMaxWidth().height(18.dp).align(Alignment.Center)) {
                val count = 31
                for (i in 0 until count) {
                    val x = size.width * i / (count - 1)
                    val major = i % 5 == 0
                    drawLine(Color(0xFF777783.toInt()).copy(alpha = if (major) .75f else .35f),
                        Offset(x, if (major) 1.dp.toPx() else 5.dp.toPx()),
                        Offset(x, if (major) 13.dp.toPx() else 9.dp.toPx()), if (major) 1.2.dp.toPx() else .7.dp.toPx())
                }
            }
            Slider(value = value, onValueChange = { next ->
                val tick = (next * 10f).roundToInt()
                if (tick != lastTick) {
                    lastTick = tick
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                }
                onValue(next)
            }, valueRange = range, modifier = Modifier.fillMaxWidth().align(Alignment.Center))
        }
    }
}

@Composable
private fun StudioImage(uri: Uri?, opacity: Float = 1f, brightness: Float = 1f, contrast: Float = 1f, saturation: Float = 1f, filter: String = "Original", crop: String = "Fit", mask: String = "None", zoom: Float = 1f) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(uri) {
        bitmap = if (uri == null) null else withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
    }
    val matrix = remember(brightness, contrast, saturation, filter) {
        val base = when (filter) {
            "B&W" -> floatArrayOf(.213f,.715f,.072f,0f,0f, .213f,.715f,.072f,0f,0f, .213f,.715f,.072f,0f,0f, 0f,0f,0f,1f,0f)
            "Sepia" -> floatArrayOf(.393f,.769f,.189f,0f,0f, .349f,.686f,.168f,0f,0f, .272f,.534f,.131f,0f,0f, 0f,0f,0f,1f,0f)
            "Warm" -> floatArrayOf(1.08f,0f,0f,0f,8f, 0f,1f,0f,0f,1f, 0f,0f,.9f,0f,-5f, 0f,0f,0f,1f,0f)
            "Cool" -> floatArrayOf(.92f,0f,0f,0f,-4f, 0f,1f,0f,0f,1f, 0f,0f,1.1f,0f,7f, 0f,0f,0f,1f,0f)
            "Vintage" -> floatArrayOf(.9f,.1f,0f,0f,10f, .05f,.9f,.05f,0f,4f, 0f,.1f,.8f,0f,-5f, 0f,0f,0f,1f,0f)
            else -> floatArrayOf(1f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f)
        }
        val k = (contrast - 1f) * 128f
        val b = (brightness - 1f) * 255f
        ColorMatrix(floatArrayOf(base[0]*contrast*saturation,base[1]*contrast*saturation,base[2]*contrast*saturation,0f,base[4]+b+k, base[5]*contrast*saturation,base[6]*contrast*saturation,base[7]*contrast*saturation,0f,base[9]+b+k, base[10]*contrast*saturation,base[11]*contrast*saturation,base[12]*contrast*saturation,0f,base[14]+b+k, 0f,0f,0f,1f,0f))
    }
    if (bitmap != null) {
        val shape = when (mask) { "Circle" -> CircleShape; "Rounded" -> RoundedCornerShape(18.dp); "Oval" -> RoundedCornerShape(50); "Rectangle", "Square", "None" -> RectangleShape; else -> RectangleShape }
        Image(bitmap!!.asImageBitmap(), "Image layer", Modifier.width(180.dp).heightIn(max = 220.dp).clip(shape).graphicsLayer { alpha = opacity.coerceIn(0f,1f); scaleX = zoom.coerceIn(1f,3f); scaleY = zoom.coerceIn(1f,3f) }, contentScale = if (crop == "Fit") ContentScale.Fit else ContentScale.Crop, colorFilter = ColorFilter.colorMatrix(matrix))
    }
}


@Composable
private fun ColorWheel(brightness: Float, onColorSelected: (Color) -> Unit) {
    var wheelHue by remember { mutableFloatStateOf(270f) }
    var wheelSaturation by remember { mutableFloatStateOf(.8f) }
    fun pick(point: Offset, width: Float, height: Float) {
        val dx = point.x - width / 2f
        val dy = point.y - height / 2f
        val hue = ((atan2(dy, dx) * 180.0 / PI + 360.0) % 360.0).toFloat()
        val saturation = (kotlin.math.sqrt(dx * dx + dy * dy) / (minOf(width, height) * .5f)).coerceIn(0f, 1f)
        wheelHue = hue
        wheelSaturation = saturation
        onColorSelected(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness.coerceIn(0f, 1f)))))
    }
    Canvas(Modifier.size(116.dp)
        .pointerInput(brightness) {
            detectTapGestures { pick(it, size.width.toFloat(), size.height.toFloat()) }
        }
        .pointerInput(brightness) {
            detectDragGestures(onDragStart = { pick(it, size.width.toFloat(), size.height.toFloat()) },
                onDrag = { change, _ -> change.consume(); pick(change.position, size.width.toFloat(), size.height.toFloat()) })
        }) {
        val diameter = minOf(size.width, size.height) * .96f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)), radius = diameter / 2f, center = center)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center = center, radius = diameter / 2f), radius = diameter / 2f, center = center)
        drawCircle(Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 1f)), radius = diameter / 2f, center = center)
        val reticleRadius = diameter * .48f * wheelSaturation
        val reticleAngle = wheelHue * PI / 180.0
        val reticle = Offset(center.x + kotlin.math.cos(reticleAngle).toFloat() * reticleRadius,
            center.y + kotlin.math.sin(reticleAngle).toFloat() * reticleRadius)
        drawCircle(Color.White, radius = 7.dp.toPx(), center = reticle, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
        drawCircle(Color.Black, radius = 2.5.dp.toPx(), center = reticle)
    }
}
