package com.pixelforge.ai

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
                onClick = { status = "Export is available from the photo export workflow" },
                enabled = currentBitmap != null,
                colors = ButtonDefaults.buttonColors(containerColor = PhotoAccent, contentColor = Color(0xFF17151F)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
            ) { Text("Export", fontWeight = FontWeight.Bold) }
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
                var gpuView by remember { mutableStateOf<GLSurfaceView?>(null) }
                var gpuRenderer by remember { mutableStateOf<PhotoLabRenderer?>(null) }
                var glReady by remember(currentBitmap) { mutableStateOf(false) }
                currentBitmap?.let { bitmap ->
                    Image(bitmap.asImageBitmap(), "Photo preview fallback", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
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
                    LaunchedEffect(gpuView, bitmap) {
                        gpuView?.let { view ->
                            view.queueEvent { gpuRenderer?.setBitmap(bitmap) }
                            view.requestRender()
                        }
                    }
                    LaunchedEffect(gpuView, exposure, contrast, highlights, shadows, temperature, tint, saturation, hue, hsl, detail, clarity, sharpen, vignette, before) {
                        gpuView?.let { view ->
                            view.queueEvent {
                                gpuRenderer?.setAdjustments(floatArrayOf(
                                    if (before) 0f else exposure, if (before) 1f else contrast,
                                    if (before) 0f else highlights, if (before) 0f else shadows,
                                    if (before) 0f else temperature, if (before) 0f else tint,
                                    if (before) 1f else saturation, if (before) 0f else hue,
                                    if (before) 1f else hsl, if (before) 0f else clarity,
                                    if (before) 0f else sharpen, if (before) 0f else vignette, 0f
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
                    Modifier.fillMaxWidth().heightIn(min = 0.dp, max = 184.dp)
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
                        }
                        "Color" -> {
                            PhotoRuler("Temperature", temperature, -1f..1f) { captureUndo(); temperature = it }
                            PhotoRuler("Tint", tint, -1f..1f) { captureUndo(); tint = it }
                            PhotoRuler("Saturation", saturation, 0f..2f) { captureUndo(); saturation = it }
                            PhotoRuler("Hue", hue, -180f..180f) { captureUndo(); hue = it }
                            PhotoRuler("HSL", hsl, 0f..2f) { captureUndo(); hsl = it }
                        }
                        "Detail" -> {
                            PhotoRuler("Clarity", clarity, 0f..1f) { captureUndo(); clarity = it }
                            PhotoRuler("Sharpen", sharpen, 0f..1f) { captureUndo(); sharpen = it }
                            PhotoRuler("Vignette", vignette, 0f..1f) { captureUndo(); vignette = it }
                        }
                        "Masking" -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf("AI Subject", "Linear", "Radial").forEach { label ->
                                AssistChip(onClick = { status = "$label mask selected" }, label = { Text(label) })
                            }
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
                listOf("Looks", "Light", "Color", "Detail", "Masking", "Crop").forEach { name ->
                    Column(
                        Modifier.width(57.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (activeTab == name) Color(0xFF302B3C) else Color.Transparent)
                            .clickable { activeTab = name }.padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(when (name) {
                            "Looks" -> Icons.Default.AutoAwesome
                            "Light" -> Icons.Default.Brightness6
                            "Color" -> Icons.Default.Palette
                            "Detail" -> Icons.Default.Details
                            "Masking" -> Icons.Default.Layers
                            else -> Icons.Default.Crop
                        }, null, tint = if (activeTab == name) PhotoAccent else PhotoMuted)
                        Text(name, color = if (activeTab == name) PhotoAccent else PhotoMuted, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoRuler(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var previousTick by remember(label) { mutableIntStateOf(Int.MIN_VALUE) }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 12.sp)
            Text(String.format("%.2f", value), color = PhotoMuted, fontSize = 10.sp)
        }
        Slider(value = value, onValueChange = {
            val tick = (it * 20).toInt()
            if (tick != previousTick) { previousTick = tick; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
            onChange(it)
        }, valueRange = range, modifier = Modifier.height(28.dp))
    }
}

/** GLES 3 shader bridge. All GL calls are confined to the GLSurfaceView thread. */
private class PhotoShaderRenderer : Renderer {
    private var program = 0
    private var texture = 0
    private var bitmap: Bitmap? = null
    private var width = 1
    private var height = 1
    private var values = floatArrayOf(0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f)
    private val vertices = floatBuffer(floatArrayOf(-1f,-1f, 0f,1f, 1f,-1f, 1f,1f, -1f,1f, 0f,0f, 1f,1f, 1f,0f))

    fun setBitmap(value: Bitmap?) { bitmap = value; if (value != null && texture != 0) upload(value) }
    fun setParameters(vararg parameters: Float) { values = parameters.copyOf(10) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(.035f, .035f, .04f, 1f)
        program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0); texture = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        bitmap?.let(::upload)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { width = w; height = h; GLES30.glViewport(0, 0, w, h) }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        if (texture == 0) return
        GLES30.glUseProgram(program)
        val buffer = vertices.duplicate()
        buffer.position(0)
        val pos = GLES30.glGetAttribLocation(program, "aPosition")
        val uv = GLES30.glGetAttribLocation(program, "aTexCoord")
        buffer.position(0); GLES30.glEnableVertexAttribArray(pos); GLES30.glVertexAttribPointer(pos, 2, GLES30.GL_FLOAT, false, 16, buffer)
        buffer.position(2); GLES30.glEnableVertexAttribArray(uv); GLES30.glVertexAttribPointer(uv, 2, GLES30.GL_FLOAT, false, 16, buffer)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uTexture"), 0)
        val names = arrayOf("uExposure","uContrast","uHighlights","uShadows","uTemperature","uTint","uSaturation","uDetail","uHue","uHsl")
        names.forEachIndexed { index, name -> GLES30.glUniform1f(GLES30.glGetUniformLocation(program, name), values[index]) }
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(pos); GLES30.glDisableVertexAttribArray(uv)
    }

    private fun upload(source: Bitmap) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        val pixels = IntArray(source.width * source.height)
        source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        val bytes = ByteBuffer.allocateDirect(pixels.size * 4).order(ByteOrder.nativeOrder())
        pixels.forEach { pixel ->
            bytes.put(((pixel shr 16) and 0xFF).toByte())
            bytes.put(((pixel shr 8) and 0xFF).toByte())
            bytes.put((pixel and 0xFF).toByte())
            bytes.put(((pixel ushr 24) and 0xFF).toByte())
        }
        bytes.position(0)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA16F, source.width, source.height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bytes)
    }

    private fun floatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data); position(0) }

    private fun linkProgram(vertex: String, fragment: String): Int {
        fun compile(type: Int, source: String): Int {
            val shader = GLES30.glCreateShader(type); GLES30.glShaderSource(shader, source); GLES30.glCompileShader(shader)
            val ok = IntArray(1); GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { GLES30.glGetShaderInfoLog(shader) }
            return shader
        }
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertex)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragment)
        val linked = GLES30.glCreateProgram()
        GLES30.glAttachShader(linked, vs); GLES30.glAttachShader(linked, fs); GLES30.glLinkProgram(linked)
        val ok = IntArray(1); GLES30.glGetProgramiv(linked, GLES30.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { GLES30.glGetProgramInfoLog(linked) }
        GLES30.glDeleteShader(vs); GLES30.glDeleteShader(fs)
        return linked
    }

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
            in vec2 aPosition; in vec2 aTexCoord; out vec2 vUv;
            void main(){ gl_Position=vec4(aPosition,0.0,1.0); vUv=aTexCoord; }"""
        private const val FRAGMENT_SHADER = """#version 300 es
            precision highp float; in vec2 vUv; out vec4 fragColor; uniform sampler2D uTexture;
            uniform float uExposure,uContrast,uHighlights,uShadows,uTemperature,uTint,uSaturation,uDetail,uHue,uHsl;
            vec3 rgb2hsv(vec3 c){ vec4 K=vec4(0.,-1./3.,2./3.,-1.); vec4 p=mix(vec4(c.bg,K.wz),vec4(c.gb,K.xy),step(c.b,c.g)); vec4 q=mix(vec4(p.xyw,c.r),vec4(c.r,p.yzx),step(p.x,c.r)); float d=q.x-min(q.w,q.y); return vec3(abs(q.z+(q.w-q.y)/(6.*d+1e-10)),d/(q.x+1e-10),q.x); }
            vec3 hsv2rgb(vec3 c){ vec3 p=abs(fract(c.xxx+vec3(0.,2./3.,1./3.))*6.-3.); return c.z*mix(vec3(1.),clamp(p-1.,0.,1.),c.y); }
            void main(){ vec4 src=texture(uTexture,vUv); vec3 c=src.rgb; c*=exp2(uExposure); float l=dot(c,vec3(.2126,.7152,.0722)); c=mix(vec3(l),c,uSaturation*uHsl); c=(c-.5)*uContrast+.5; c+=uTemperature*vec3(.08,0.,-.08)+uTint*vec3(.0,.06,0.); c+=uHighlights*max(l-.5,0.)*.35+uShadows*(1.-smoothstep(0.,.65,l))*.35; vec3 hsv=rgb2hsv(clamp(c,0.,1.)); hsv.x=fract(hsv.x+uHue/360.); c=hsv2rgb(hsv); c=mix(c,clamp(c*1.12,0.,1.),uDetail*.25); fragColor=vec4(clamp(c,0.,1.),src.a); }"""
    }
}
