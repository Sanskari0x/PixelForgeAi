package com.pixelforge.ai

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.content.ContentValues
import android.provider.MediaStore
import android.net.Uri
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import android.opengl.GLSurfaceView.Renderer
import kotlin.math.max
import kotlin.math.min
import android.os.Handler
import android.os.Looper
import com.pixelforge.engine.shader.ToneCurve5Point
import com.pixelforge.engine.shader.ToneCurvePoint

private val PhotoInk = Color(0xFF101114)
private val PhotoPanel = Color(0xFF18181D)
private val PhotoAccent = Color(0xFFB8A9FF)
private val PhotoMuted = Color(0xFF9A9AA5)

/** Photo editor with a real GLES 3 preview. All controls are shader uniforms. */
@Composable
fun PhotoLabScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onSendToPoster: (Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var gpuView by remember { mutableStateOf<GLSurfaceView?>(null) }
    var gpuRenderer by remember { mutableStateOf<PhotoLabRenderer?>(null) }
    val subjectMasker = remember { SubjectMasker() }
    DisposableEffect(subjectMasker) { onDispose { subjectMasker.close() } }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var currentUri by remember { mutableStateOf<Uri?>(null) }
    var loading by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf("Looks") }
    var before by remember { mutableStateOf(false) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var highlights by remember { mutableFloatStateOf(0f) }
    var shadows by remember { mutableFloatStateOf(0f) }
    var temperature by remember { mutableFloatStateOf(0f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var detail by remember { mutableFloatStateOf(0f) }
    var clarity by remember { mutableFloatStateOf(0f) }
    var sharpen by remember { mutableFloatStateOf(0f) }
    var vignette by remember { mutableFloatStateOf(0f) }
    var hue by remember { mutableFloatStateOf(0f) }
    var hsl by remember { mutableFloatStateOf(1f) }
    var hslChannel by remember { mutableStateOf("Red") }
    var hslHueShift by remember { mutableFloatStateOf(0f) }
    var hslSaturationShift by remember { mutableFloatStateOf(0f) }
    var hslLuminanceShift by remember { mutableFloatStateOf(0f) }
    var whites by remember { mutableFloatStateOf(0f) }
    var blacks by remember { mutableFloatStateOf(0f) }
    var vibrance by remember { mutableFloatStateOf(0f) }
    var denoise by remember { mutableFloatStateOf(0f) }
    var vignetteFeather by remember { mutableFloatStateOf(.5f) }
    var activeMask by remember { mutableStateOf(AdjustmentMaskLayer(1L, AdjustmentMaskLayer.Kind.LINEAR)) }
    var maskEnabled by remember { mutableStateOf(false) }
    var localExposure by remember { mutableFloatStateOf(0f) }
    var localContrast by remember { mutableFloatStateOf(0f) }
    var localHighlights by remember { mutableFloatStateOf(0f) }
    var localShadows by remember { mutableFloatStateOf(0f) }
    var localTemperature by remember { mutableFloatStateOf(0f) }
    var localTint by remember { mutableFloatStateOf(0f) }
    var localSaturation by remember { mutableFloatStateOf(0f) }
    var curvePoints by remember { mutableStateOf(ToneCurve5Point.identity()) }
    var shadowGrade by remember { mutableStateOf(Color(0xFF808080)) }
    var midtoneGrade by remember { mutableStateOf(Color(0xFF808080)) }
    var highlightGrade by remember { mutableStateOf(Color(0xFF808080)) }
    var cropRatio by remember { mutableStateOf("Free") }
    var cropRotation by remember { mutableIntStateOf(0) }
    var cropFlip by remember { mutableStateOf(false) }
    var undoValues by remember { mutableStateOf<List<Float>?>(null) }
    fun captureUndo() {
        undoValues = listOf(exposure, contrast, highlights, shadows, temperature, tint, saturation, detail, hue, hsl, clarity, sharpen, vignette)
    }
    fun performUndo() {
        undoValues?.let { values ->
            exposure = values[0]; contrast = values[1]; highlights = values[2]; shadows = values[3]
            temperature = values[4]; tint = values[5]; saturation = values[6]; detail = values[7]
            hue = values[8]; hsl = values[9]
            clarity = values.getOrElse(10) { 0f }; sharpen = values.getOrElse(11) { 0f }; vignette = values.getOrElse(12) { 0f }
            undoValues = null
        }
    }
    var status by remember { mutableStateOf("Choose a photo to begin") }

    fun exportEditedPhoto() {
        val view = gpuView
        val renderer = gpuRenderer
        if (currentBitmap == null || view == null || renderer == null) {
            status = "Photo preview is not ready yet"
            return
        }
        if (loading) return
        loading = true
        status = "Rendering edited photo…"
        renderer.requestCapture { frame ->
            Handler(Looper.getMainLooper()).post {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching {
                            val bitmap = frame ?: error("GPU capture failed")
                            val name = "PixelForge_${System.currentTimeMillis()}.jpg"
                            val values = ContentValues().apply {
                                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PixelForge AI")
                                put(MediaStore.Images.Media.IS_PENDING, 1)
                            }
                            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                                ?: error("Could not create output file")
                            try {
                                val wrote = context.contentResolver.openOutputStream(uri)?.use {
                                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)
                                } ?: false
                                if (!wrote) error("Could not write edited photo")
                                context.contentResolver.update(uri, ContentValues().apply {
                                    put(MediaStore.Images.Media.IS_PENDING, 0)
                                }, null, null)
                                uri
                            } catch (error: Throwable) {
                                context.contentResolver.delete(uri, null, null)
                                throw error
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                    loading = false
                    saved.onSuccess {
                        status = "Edited photo saved to Pictures/PixelForge AI"
                    }.onFailure { error ->
                        status = "Export failed: ${error.message ?: "unknown error"}"
                    }
                }
            }
        }
        view.requestRender()
    }

    fun decodePhoto(uri: Uri) {
        scope.launch {
            loading = true
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                        val width = info.size.width.coerceAtLeast(1)
                        val height = info.size.height.coerceAtLeast(1)
                        val scale = min(2048f / width, 2048f / height).coerceAtMost(1f)
                        decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
                    }.copy(Bitmap.Config.ARGB_8888, true)
                }.getOrNull()
            }
            currentUri = uri
            currentBitmap = decoded
            loading = false
            status = if (decoded == null) "Unable to decode this image" else "Photo ready · uploading to GPU"
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) decodePhoto(uri) }

    Column(modifier.fillMaxSize().background(PhotoInk)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().background(PhotoPanel).padding(horizontal = 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) }
            Text(if (currentBitmap == null) "Photo Lab" else "Edit", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            IconButton(onClick = { performUndo() }, enabled = undoValues != null) {
                Icon(Icons.Default.Undo, "Undo last adjustment", tint = if (undoValues != null) Color.White else PhotoMuted)
            }
            Box(
                Modifier.size(44.dp).pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        before = true
                        tryAwaitRelease()
                        before = false
                    })
                },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Compare, "Hold for before", tint = if (before) PhotoAccent else Color.White) }
            TextButton(onClick = { currentUri?.let(onSendToPoster) }, enabled = currentUri != null) {
                Text("+ Poster", color = PhotoAccent, maxLines = 1)
            }
            Button(
                onClick = { exportEditedPhoto() },
                enabled = currentBitmap != null && !loading,
                colors = ButtonDefaults.buttonColors(containerColor = PhotoAccent, contentColor = Color(0xFF17151F)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
            ) { Text(if (loading) "Saving…" else "Export", fontWeight = FontWeight.Bold) }
            IconButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Default.AddPhotoAlternate, "Add photo", tint = PhotoAccent)
            }
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color(0xFF09090B)),
            contentAlignment = Alignment.Center
        ) {
            if (currentBitmap == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AddPhotoAlternate, null, tint = PhotoAccent, modifier = Modifier.size(46.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Choose photo", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Your original image stays unchanged", color = PhotoMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = PhotoAccent, contentColor = Color(0xFF17151F))
                    ) { Text("Choose photo") }
                    if (loading) CircularProgressIndicator(Modifier.padding(top = 12.dp), color = PhotoAccent)
                }
            } else {
                var glReady by remember(currentBitmap) { mutableStateOf(false) }
                currentBitmap?.let { bitmap ->
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(3)
                                preserveEGLContextOnPause = true
                                val shaderRenderer = PhotoLabRenderer {
                                    Handler(Looper.getMainLooper()).post { glReady = true }
                                }
                                gpuRenderer = shaderRenderer
                                setRenderer(shaderRenderer)
                                renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                                gpuView = this
                                queueEvent { shaderRenderer.setBitmap(bitmap) }
                            }
                        },
                        update = { view -> gpuView = view }
                    )
                    if (activeTab == "Masking" && maskEnabled) {
                        MaskingCanvasOverlay(
                            modifier = Modifier.fillMaxSize(),
                            mask = activeMask,
                            onMaskChange = { activeMask = it },
                            onBrushStroke = { points, radius, erase ->
                                points.lastOrNull()?.let { point ->
                                    gpuView?.let { view ->
                                        view.queueEvent { gpuRenderer?.stampBrush(point.x, point.y, radius, erase) }
                                        view.requestRender()
                                    }
                                }
                            }
                        )
                    }
                    LaunchedEffect(gpuView, bitmap) {
                        gpuView?.let { view ->
                            view.queueEvent { gpuRenderer?.setBitmap(bitmap) }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, cropRotation, cropFlip) {
                        gpuView?.let { view ->
                            view.queueEvent { gpuRenderer?.setTransform(cropRotation, cropFlip) }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, whites, blacks, vibrance, denoise, vignetteFeather, activeMask, maskEnabled) {
                        gpuView?.let { view ->
                            view.queueEvent {
                                gpuRenderer?.setProControls(floatArrayOf(whites, blacks, vibrance, denoise, vignetteFeather, activeMask.feather,
                                    if (!maskEnabled) 0f else when (activeMask.kind) { AdjustmentMaskLayer.Kind.LINEAR -> 1f; AdjustmentMaskLayer.Kind.RADIAL -> 2f; AdjustmentMaskLayer.Kind.BRUSH, AdjustmentMaskLayer.Kind.AI_SUBJECT, AdjustmentMaskLayer.Kind.AI_BACKGROUND -> 3f; else -> 0f },
                                    if (activeMask.invert) 1f else 0f, 1f, 0f, 0f))
                                gpuRenderer?.setMaskGeometry(
                                    if (!maskEnabled) 0 else when (activeMask.kind) { AdjustmentMaskLayer.Kind.LINEAR -> 1; AdjustmentMaskLayer.Kind.RADIAL -> 2; AdjustmentMaskLayer.Kind.BRUSH, AdjustmentMaskLayer.Kind.AI_SUBJECT, AdjustmentMaskLayer.Kind.AI_BACKGROUND -> 3; else -> 0 },
                                    activeMask.start.x, activeMask.start.y, activeMask.end.x, activeMask.end.y, activeMask.feather, activeMask.invert
                                )
                            }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, localExposure, localContrast, localHighlights, localShadows, localTemperature, localTint, localSaturation) {
                        gpuView?.let { view ->
                            view.queueEvent {
                                gpuRenderer?.setLocalAdjustments(floatArrayOf(localExposure, localContrast, localHighlights, localShadows, localTemperature, localTint, localSaturation))
                            }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, hslChannel, hslHueShift, hslSaturationShift, hslLuminanceShift) {
                        gpuView?.let { view ->
                            val channel = when (hslChannel) {
                                "Orange" -> 1; "Yellow" -> 2; "Green" -> 3; "Cyan" -> 4
                                "Blue" -> 5; "Purple" -> 6; "Magenta" -> 7; else -> 0
                            }
                            val values = FloatArray(24)
                            values[channel * 3] = hslHueShift
                            values[channel * 3 + 1] = hslSaturationShift
                            values[channel * 3 + 2] = hslLuminanceShift
                            view.queueEvent { gpuRenderer?.setHslChannels(values) }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, curvePoints) {
                        gpuView?.let { view ->
                            val lut = ToneCurve5Point.rgbLut(curvePoints)
                            view.queueEvent { gpuRenderer?.setToneCurve(lut) }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, cropRatio) {
                        val ratio = when (cropRatio) {
                            "1:1" -> 1f
                            "4:5" -> 4f / 5f
                            "9:16" -> 9f / 16f
                            "16:9" -> 16f / 9f
                            else -> 0f
                        }
                        gpuView?.let { view ->
                            view.queueEvent { gpuRenderer?.setCropAspectRatio(ratio) }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, shadowGrade, midtoneGrade, highlightGrade, before) {
                        gpuView?.let { view ->
                            view.queueEvent {
                                fun channel(value: Color, component: (Color) -> Float): Float = if (before) 0f else component(value) - .5f
                                gpuRenderer?.setColorGrades(floatArrayOf(
                                    channel(shadowGrade) { it.red }, channel(shadowGrade) { it.green }, channel(shadowGrade) { it.blue },
                                    channel(midtoneGrade) { it.red }, channel(midtoneGrade) { it.green }, channel(midtoneGrade) { it.blue },
                                    channel(highlightGrade) { it.red }, channel(highlightGrade) { it.green }, channel(highlightGrade) { it.blue }
                                ))
                            }
                            view.requestRender()
                        }
                    }
                    if (!glReady) {
                        Image(bitmap.asImageBitmap(), "Photo preview fallback", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                    }
                    LaunchedEffect(gpuView, exposure, contrast, highlights, shadows, temperature, tint, saturation, hue, hsl, hslChannel, detail, clarity, sharpen, vignette, before) {
                        gpuView?.let { view ->
                            view.queueEvent {
                                gpuRenderer?.setAdjustments(floatArrayOf(
                                    if (before) 0f else exposure, if (before) 1f else contrast,
                                    if (before) 0f else highlights, if (before) 0f else shadows,
                                    if (before) 0f else temperature, if (before) 0f else tint,
                                    if (before) 1f else saturation, if (before) 0f else hue,
                                    if (before) 1f else hsl, if (before) 0f else clarity,
                                    if (before) 0f else sharpen, if (before) 0f else vignette,
                                    when (hslChannel) { "Orange" -> 1f; "Yellow" -> 2f; "Green" -> 3f; "Cyan" -> 4f; "Blue" -> 5f; "Purple" -> 6f; "Magenta" -> 7f; else -> 0f }
                                ))
                            }
                            view.requestRender()
                        }
                    }
                    if (!glReady || loading) CircularProgressIndicator(Modifier.align(Alignment.TopEnd).padding(12.dp), color = PhotoAccent)
                }
            }
        }

        if (currentBitmap != null) {
            Column(Modifier.fillMaxWidth().background(PhotoPanel).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 0.dp, max = 224.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                        .background(PhotoInk).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    when (activeTab) {
                        "Looks" -> {
                            Text("PHOTO LOOKS", color = PhotoMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf("Natural", "Warm Film", "Moody", "B&W Contrast", "Vivid", "Matte").forEach { preset ->
                                    AssistChip(onClick = {
                                        captureUndo()
                                        when (preset) {
                                            "Natural" -> { exposure = 0f; contrast = 1f; temperature = 0f; saturation = 1f }
                                            "Warm Film" -> { exposure = .25f; contrast = .92f; temperature = .55f; saturation = .9f }
                                            "Moody" -> { exposure = -.2f; contrast = 1.28f; temperature = -.12f; saturation = .82f }
                                            "B&W Contrast" -> { saturation = 0f; contrast = 1.35f; exposure = .05f }
                                            "Vivid" -> { saturation = 1.45f; contrast = 1.18f; exposure = .1f }
                                            "Matte" -> { saturation = .85f; contrast = .82f; shadows = .25f; highlights = -.15f }
                                        }
                                        status = "$preset look applied"
                                    }, label = { Text(preset, fontSize = 10.sp) })
                                }
                            }
                        }
                        "Light" -> {
                            PhotoRuler("Exposure", exposure, -2f..2f) { captureUndo(); exposure = it }
                            PhotoRuler("Contrast", contrast, .5f..1.5f) { captureUndo(); contrast = it }
                            PhotoRuler("Highlights", highlights, -1f..1f) { captureUndo(); highlights = it }
                            PhotoRuler("Shadows", shadows, -1f..1f) { captureUndo(); shadows = it }
                            PhotoRuler("Whites", whites, -1f..1f) { whites = it }
                            PhotoRuler("Blacks", blacks, -1f..1f) { blacks = it }
                        }
                        "Color" -> {
                            PhotoRuler("Temperature", temperature, -.4f.. .4f) { captureUndo(); temperature = it }
                            PhotoRuler("Tint", tint, -.4f.. .4f) { captureUndo(); tint = it }
                            PhotoRuler("Vibrance", vibrance, -1f..1f) { vibrance = it }
                            PhotoRuler("Saturation", saturation, 0f..2f) { captureUndo(); saturation = it }
                            PhotoRuler("Hue", hue, -180f..180f) { captureUndo(); hue = it }
                            PhotoRuler("HSL", hsl, 0f..2f) { captureUndo(); hsl = it }
                            Text("3-WAY COLOR GRADING", color = PhotoMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                PhotoGradeWheel("Shadows", shadowGrade) { shadowGrade = it }
                                PhotoGradeWheel("Midtones", midtoneGrade) { midtoneGrade = it }
                                PhotoGradeWheel("Highlights", highlightGrade) { highlightGrade = it }
                            }
                            Text("8-CHANNEL HSL MIXER · $hslChannel", color = PhotoMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                listOf(
                                    "Red" to Color(0xFFE45B62), "Orange" to Color(0xFFE69A52),
                                    "Yellow" to Color(0xFFE5D35A), "Green" to Color(0xFF65B978),
                                    "Cyan" to Color(0xFF58C7C5), "Blue" to Color(0xFF5C8FE6),
                                    "Purple" to Color(0xFF9B73D8), "Magenta" to Color(0xFFD86FAE)
                                ).forEach { (name, swatch) ->
                                    Box(Modifier.size(25.dp).clip(RoundedCornerShape(50)).background(swatch)
                                        .then(if (hslChannel == name) Modifier.padding(2.dp).border(2.dp, Color.White, RoundedCornerShape(50)) else Modifier)
                                        .clickable { hslChannel = name })
                                }
                            }
                            PhotoRuler("Channel hue", hslHueShift, -180f..180f) { hslHueShift = it }
                            PhotoRuler("Channel saturation", hslSaturationShift, -1f..1f) { hslSaturationShift = it }
                            PhotoRuler("Channel luminance", hslLuminanceShift, -1f..1f) { hslLuminanceShift = it }
                        }
                        "Curve" -> {
                            Text("RGB TONE CURVE", color = PhotoMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            ToneCurveEditor(curvePoints) { curvePoints = it }
                            Text("Drag the five control points to reshape highlights, midtones and shadows.", color = PhotoMuted, fontSize = 11.sp)
                        }
                        "Detail" -> {
                            PhotoRuler("Clarity", clarity, 0f..1f) { captureUndo(); clarity = it }
                            PhotoRuler("Sharpen", sharpen, 0f..1f) { captureUndo(); sharpen = it }
                            PhotoRuler("Vignette", vignette, 0f..1f) { captureUndo(); vignette = it }
                            PhotoRuler("Vignette feather", vignetteFeather, 0f..1f) { vignetteFeather = it }
                            PhotoRuler("Denoise", denoise, 0f..1f) { denoise = it }
                        }
                        "Masking" -> Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Linear", "Radial", "Brush", "AI Subject", "AI Background").forEach { label ->
                                    AssistChip(onClick = {
                                        val kind = when (label) {
                                            "Radial" -> AdjustmentMaskLayer.Kind.RADIAL
                                            "Brush" -> AdjustmentMaskLayer.Kind.BRUSH
                                            "AI Subject" -> AdjustmentMaskLayer.Kind.AI_SUBJECT
                                            "AI Background" -> AdjustmentMaskLayer.Kind.AI_BACKGROUND
                                            else -> AdjustmentMaskLayer.Kind.LINEAR
                                        }
                                        activeMask = activeMask.copy(kind = kind, invert = label == "AI Background")
                                        maskEnabled = true
                                        if (label == "AI Subject" || label == "AI Background") {
                                            val source = currentBitmap
                                            if (source != null) scope.launch {
                                                status = "Generating $label mask…"
                                                val mask = runCatching { withContext(Dispatchers.Default) { subjectMasker.foregroundMask(source) } }.getOrNull()
                                                if (mask != null) {
                                                    val feather = activeMask.feather
                                                    gpuView?.let { view ->
                                                        view.queueEvent {
                                                            gpuRenderer?.setMaskBitmap(mask)
                                                            gpuRenderer?.setMaskGeometry(3, .25f, .5f, .75f, .5f, feather, label == "AI Background")
                                                        }
                                                        view.requestRender()
                                                    }
                                                    status = "$label mask ready"
                                                } else status = "AI mask unavailable. Check the on-device model download."
                                            }
                                        } else {
                                            if (label == "Brush") gpuView?.let { view -> view.queueEvent { gpuRenderer?.clearBrushMask() }; view.requestRender() }
                                            status = "$label mask selected"
                                        }
                                    }, label = { Text(label) })
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Enable local mask", color = Color.White, modifier = Modifier.weight(1f))
                                Switch(checked = maskEnabled, onCheckedChange = { maskEnabled = it })
                            }
                            Text("LOCAL ADJUSTMENTS", color = PhotoMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            PhotoRuler("Local exposure", localExposure, -2f..2f) { localExposure = it }
                            PhotoRuler("Local contrast", localContrast, -1f..1f) { localContrast = it }
                            PhotoRuler("Local highlights", localHighlights, -1f..1f) { localHighlights = it }
                            PhotoRuler("Local shadows", localShadows, -1f..1f) { localShadows = it }
                            PhotoRuler("Local temperature", localTemperature, -.4f.. .4f) { localTemperature = it }
                            PhotoRuler("Local tint", localTint, -.4f.. .4f) { localTint = it }
                            PhotoRuler("Local saturation", localSaturation, -1f..1f) { localSaturation = it }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Mask invert", color = Color.White, modifier = Modifier.weight(1f))
                                Switch(checked = activeMask.invert, onCheckedChange = { activeMask = activeMask.copy(invert = it) })
                            }
                            PhotoRuler("Mask feather", activeMask.feather, .01f..1f) { activeMask = activeMask.copy(feather = it) }
                            Text("Drag the mask handles over the photo to position the gradient.", color = PhotoMuted, fontSize = 10.sp)
                        }
                        "Crop" -> {
                            Text("ASPECT RATIO", color = PhotoMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("Free", "1:1", "4:5", "9:16", "16:9").forEach { ratio ->
                                    FilterChip(selected = cropRatio == ratio, onClick = { cropRatio = ratio; status = "Crop ratio: $ratio" }, label = { Text(ratio) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { cropRotation = (cropRotation + 90) % 360; status = "Rotate: $cropRotation°" }) { Text("Rotate 90°") }
                                OutlinedButton(onClick = { cropFlip = !cropFlip; status = if (cropFlip) "Flip enabled" else "Flip disabled" }) { Text(if (cropFlip) "Unflip" else "Flip") }
                            }
                        }
                    }
                }
                Text(status, color = PhotoMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Row(
                Modifier.fillMaxWidth().background(PhotoPanel).navigationBarsPadding()
                    .horizontalScroll(rememberScrollState()).padding(horizontal = 7.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("Looks", "Light", "Color", "Curve", "Detail", "Masking", "Crop").forEach { name ->
                    Column(
                        Modifier.width(62.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (activeTab == name) Color(0xFF302B3C) else Color.Transparent)
                            .clickable { activeTab = name }.padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(when (name) {
                            "Looks" -> Icons.Default.AutoAwesome
                            "Light" -> Icons.Default.Brightness6
                            "Color" -> Icons.Default.Palette
                            "Curve" -> Icons.Default.ShowChart
                            "Detail" -> Icons.Default.Details
                            "Masking" -> Icons.Default.Layers
                            "Crop" -> Icons.Default.Crop
                            else -> Icons.Default.Tune
                        }, null, tint = if (activeTab == name) PhotoAccent else PhotoMuted)
                        Text(name, color = if (activeTab == name) PhotoAccent else PhotoMuted, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoGradeWheel(label: String, color: Color, onColorChange: (Color) -> Unit) {
    fun pick(point: Offset, width: Float, height: Float): Color {
        val dx = point.x - width / 2f
        val dy = point.y - height / 2f
        val hue = ((kotlin.math.atan2(dy, dx) * 180.0 / Math.PI + 360.0) % 360.0).toFloat()
        val radius = min(width, height) * .46f
        val saturation = (kotlin.math.sqrt(dx * dx + dy * dy) / radius).coerceIn(0f, 1f)
        return Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, 1f)))
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(76.dp).pointerInput(Unit) {
            detectTapGestures { point -> onColorChange(pick(point, size.width.toFloat(), size.height.toFloat())) }
        }.pointerInput(Unit) {
            detectDragGestures { change, _ ->
                change.consume()
                onColorChange(pick(change.position, size.width.toFloat(), size.height.toFloat()))
            }
        }) {
            val diameter = min(size.width, size.height) * .92f
            val left = (size.width - diameter) / 2f
            val top = (size.height - diameter) / 2f
            for (degree in 0 until 360 step 3) {
                drawArc(Color(android.graphics.Color.HSVToColor(floatArrayOf(degree.toFloat(), 1f, 1f))),
                    degree.toFloat(), 4f, true, Offset(left, top), androidx.compose.ui.geometry.Size(diameter, diameter))
            }
            drawCircle(Color(0xFF25252C), diameter * .28f)
            drawCircle(color, diameter * .20f)
        }
        Text(label, color = Color.White, fontSize = 10.sp)
    }
}

@Composable
private fun PhotoRuler(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var previousTick by remember(label) { mutableIntStateOf(Int.MIN_VALUE) }
    fun valueAt(x: Float, width: Float): Float =
        (range.start + (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f) * (range.endInclusive - range.start))
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 12.sp)
            Text(String.format("%.2f", value), color = PhotoMuted, fontSize = 10.sp)
        }
        Canvas(Modifier.fillMaxWidth().height(34.dp)
            .pointerInput(range) {
                detectTapGestures(
                    onTap = { point -> onChange(valueAt(point.x, size.width.toFloat())) },
                    onDoubleTap = { onChange(if (range.start <= 0f && range.endInclusive >= 0f) 0f else 1f.coerceIn(range)) }
                )
            }
            .pointerInput(range) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val next = valueAt(change.position.x, size.width.toFloat())
                    val tick = (next * 40f).toInt()
                    if (tick != previousTick) {
                        previousTick = tick
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    }
                    onChange(next)
                }
            }) {
            val centerY = size.height * .55f
            val count = 41
            for (i in 0 until count) {
                val x = size.width * i / (count - 1f)
                val major = i % 5 == 0
                drawLine(Color(0xFF666674), Offset(x, centerY - if (major) 10f else 5f),
                    Offset(x, centerY + if (major) 2f else 0f), strokeWidth = if (major) 1.4f else 1f)
            }
            val fraction = ((value - range.start) / (range.endInclusive - range.start).coerceAtLeast(.0001f)).coerceIn(0f, 1f)
            val x = fraction * size.width
            drawLine(PhotoAccent, Offset(x, 1f), Offset(x, size.height), strokeWidth = 2.5f)
            drawCircle(PhotoAccent, 4.dp.toPx(), Offset(x, centerY))
        }
    }
}


@Composable
private fun ToneCurveEditor(points: List<ToneCurvePoint>, onChange: (List<ToneCurvePoint>) -> Unit) {
    var activeIndex by remember { mutableIntStateOf(2) }
    Canvas(Modifier.fillMaxWidth().height(166.dp)
        .clip(RoundedCornerShape(12.dp)).background(Color(0xFF111116))
        .pointerInput(points) {
            detectDragGestures(onDragStart = { p ->
                activeIndex = points.indices.minByOrNull { i ->
                    val px = points[i].input * size.width
                    val py = (1f - points[i].output) * size.height
                    (px - p.x) * (px - p.x) + (py - p.y) * (py - p.y)
                } ?: 2
            }, onDrag = { change, _ ->
                change.consume()
                if (activeIndex in 1..3) {
                    val updated = points.toMutableList()
                    updated[activeIndex] = updated[activeIndex].copy(
                        output = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                    )
                    onChange(updated)
                }
            })
        }) {
        for (i in 1..3) {
            val x = size.width * i / 4f
            val y = size.height * i / 4f
            drawLine(Color(0xFF353540), Offset(x, 0f), Offset(x, size.height), 1f)
            drawLine(Color(0xFF353540), Offset(0f, y), Offset(size.width, y), 1f)
        }
        for (i in 0 until points.lastIndex) {
            val a = points[i]; val b = points[i + 1]
            drawLine(PhotoAccent, Offset(a.input * size.width, (1f - a.output) * size.height),
                Offset(b.input * size.width, (1f - b.output) * size.height), 2.5f)
        }
        points.forEachIndexed { index, point ->
            drawCircle(if (index == activeIndex) Color.White else PhotoAccent, 6.dp.toPx(),
                Offset(point.input * size.width, (1f - point.output) * size.height))
        }
    }
}
