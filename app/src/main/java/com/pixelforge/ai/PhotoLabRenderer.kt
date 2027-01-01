package com.pixelforge.ai

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import com.pixelforge.engine.shader.BrushMaskFbo
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * GLES 3 preview renderer. Call setBitmap/setAdjustments only from GLSurfaceView.queueEvent.
 * The source Bitmap must be software-backed and ARGB_8888.
 */
class PhotoLabRenderer(
    private val onFrameReady: (() -> Unit)? = null
) : GLSurfaceView.Renderer {
    private var program = 0
    private var texture = 0
    private var imageWidth = 0
    private var imageHeight = 0
    private var viewWidth = 1
    private var viewHeight = 1
    private var sourceBitmap: Bitmap? = null
    private var rotationDegrees = 0
    private var flipHorizontal = false
    private var cropAspectRatio = 0f
    private var adjustments = FloatArray(13) { index -> if (index == 1 || index == 6) 1f else 0f }
    private var colorGrades = FloatArray(9)
    private var readyReported = false
    // Extended controls: whites, blacks, vibrance, denoise, vignette feather, mask type/invert/feather.
    private var pro = FloatArray(11)
    private var maskTexture = 0
    private var brushMask: BrushMaskFbo? = null
    private var curveTexture = 0
    private var maskGeometry = floatArrayOf(.25f, .5f, .75f, .5f)
    private var maskType = 0
    private var maskInvert = false
    private var hslChannels = FloatArray(24)
    private var localAdjustments = FloatArray(7)
    @Volatile private var pendingCapture: ((Bitmap?) -> Unit)? = null

    /** Capture the next fully rendered shader frame on the GL thread. */
    fun requestCapture(callback: (Bitmap?) -> Unit) { pendingCapture = callback }

    // x, y, u, v. Rebuilt to aspect-fit the original image in the current viewport.
    private var quad: FloatBuffer = makeQuad(1f, 1f)

    fun setBitmap(bitmap: Bitmap?) {
        // ImageDecoder can return wide-gamut or other configs on some devices.
        // Keep an owned, software ARGB_8888 copy for reliable GLES uploads.
        val safeBitmap = bitmap?.let { source ->
            runCatching { source.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        }
        sourceBitmap?.takeIf { it !== safeBitmap && !it.isRecycled }?.recycle()
        sourceBitmap = safeBitmap
        readyReported = false
        imageWidth = 0
        imageHeight = 0
        if (safeBitmap != null && texture != 0) uploadBitmap(safeBitmap)
    }

    fun setAdjustments(values: FloatArray) {
        adjustments = FloatArray(13) { index -> values.getOrElse(index) { if (index == 1 || index == 6) 1f else 0f } }
    }

    fun setCropAspectRatio(ratio: Float) {
        cropAspectRatio = if (ratio > 0f) ratio else 0f
        rebuildAspectFitQuad()
    }

    /** Values: whites, blacks, vibrance, denoise, vignette feather, mask feather, mask type, invert, brush strength, reserved, reserved. */
    fun setProControls(values: FloatArray) {
        pro = FloatArray(11) { values.getOrElse(it) { 0f } }
        maskType = pro[6].toInt().coerceIn(0, 3)
        maskInvert = pro[7] > .5f
    }

    /** Eight channel triples: hue degrees, saturation multiplier, luminance offset. */
    fun setHslChannels(values: FloatArray) {
        hslChannels = FloatArray(24) { values.getOrElse(it) { 0f } }
    }

    /** Upload a 256-byte grayscale tone curve. Must be called on the GL thread. */
    fun setToneCurve(lut: ByteArray) {
        if (curveTexture == 0) {
            val ids = IntArray(1); GLES30.glGenTextures(1, ids, 0); curveTexture = ids[0]
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, curveTexture)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        require(lut.size == 768) { "RGB tone curve must contain 256 RGB entries (768 bytes)" }
        val buffer = ByteBuffer.allocateDirect(lut.size).put(lut).apply { position(0) }
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGB8, 256, 1, 0, GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, buffer)
    }

    /** Local masked grade: exposure, contrast, highlights, shadows, temperature, tint, saturation. */
    fun setLocalAdjustments(values: FloatArray) {
        localAdjustments = FloatArray(7) { values.getOrElse(it) { 0f } }
    }

    /** Add one soft brush stamp to the GL_R8 offscreen mask. Call from queueEvent. */
    fun stampBrush(x: Float, y: Float, radius: Float, erase: Boolean = false) {
        val brush = brushMask ?: return
        brush.stamp(x, y, radius, erase)
        maskTexture = brush.textureId
        maskType = 3
    }

    fun clearBrushMask() {
        brushMask?.clear()
        maskTexture = brushMask?.textureId ?: 0
    }

    /** Upload a grayscale mask generated by segmentation or a brush FBO. */
    fun setMaskBitmap(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled) return
        val safeBitmap = runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        if (maskTexture == 0) { val ids = IntArray(1); GLES30.glGenTextures(1, ids, 0); maskTexture = ids[0] }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, maskTexture)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, safeBitmap, 0)
        safeBitmap.recycle()
    }

    fun setMaskGeometry(type: Int, x0: Float, y0: Float, x1: Float, y1: Float, feather: Float, invert: Boolean) {
        maskType = type.coerceIn(0, 3); maskGeometry = floatArrayOf(x0, y0, x1, y1)
        pro[5] = feather.coerceIn(.001f, 1f); maskInvert = invert
    }

    fun setColorGrades(values: FloatArray) {
        colorGrades = FloatArray(9) { values.getOrElse(it) { 0f } }
    }

    fun setTransform(rotation: Int, flip: Boolean) {
        rotationDegrees = ((rotation % 360) + 360) % 360
        flipHorizontal = flip
        rebuildAspectFitQuad()
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.055f, 0.055f, 0.065f, 1f)
        program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        texture = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        brushMask = BrushMaskFbo().also { it.create(1024, 1024) }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        sourceBitmap?.let(::uploadBitmap)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewWidth, viewHeight)
        rebuildAspectFitQuad()
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        if (program == 0 || texture == 0 || imageWidth == 0 || imageHeight == 0) return
        GLES30.glUseProgram(program)
        val vertices = quad.duplicate().apply { position(0) }
        val position = GLES30.glGetAttribLocation(program, "aPosition")
        val texCoord = GLES30.glGetAttribLocation(program, "aTexCoord")
        GLES30.glEnableVertexAttribArray(position)
        GLES30.glVertexAttribPointer(position, 2, GLES30.GL_FLOAT, false, 16, vertices)
        vertices.position(2)
        GLES30.glEnableVertexAttribArray(texCoord)
        GLES30.glVertexAttribPointer(texCoord, 2, GLES30.GL_FLOAT, false, 16, vertices)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uTexture"), 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uRotation"), rotationDegrees.toFloat())
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uFlip"), if (flipHorizontal) 1f else 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uCropRatio"), cropAspectRatio)
        val sourceAspect = if (imageWidth > 0 && imageHeight > 0) imageWidth.toFloat() / imageHeight.toFloat() else 1f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uImageAspect"), if (rotationDegrees % 180 == 90) 1f / sourceAspect else sourceAspect)
        val names = arrayOf(
            "uExposure", "uContrast", "uHighlights", "uShadows", "uTemperature",
            "uTint", "uSaturation", "uHue", "uHsl", "uClarity", "uSharpen",
            "uVignette", "uHslChannel"
        )
        names.forEachIndexed { index, name ->
            GLES30.glUniform1f(GLES30.glGetUniformLocation(program, name), adjustments[index])
        }
        GLES30.glUniform3f(GLES30.glGetUniformLocation(program, "uShadowGrade"), colorGrades[0], colorGrades[1], colorGrades[2])
        GLES30.glUniform3f(GLES30.glGetUniformLocation(program, "uMidtoneGrade"), colorGrades[3], colorGrades[4], colorGrades[5])
        GLES30.glUniform3f(GLES30.glGetUniformLocation(program, "uHighlightGrade"), colorGrades[6], colorGrades[7], colorGrades[8])
        val proNames = arrayOf("uWhites", "uBlacks", "uVibrance", "uDenoise", "uVignetteFeather")
        proNames.forEachIndexed { i, name -> GLES30.glUniform1f(GLES30.glGetUniformLocation(program, name), pro[i]) }
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uMaskType"), maskType)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uMaskInvert"), if (maskInvert) 1 else 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(program, "uMaskGeometry"), maskGeometry[0], maskGeometry[1], maskGeometry[2], maskGeometry[3])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uMaskFeather"), pro[5].coerceAtLeast(.001f))
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, maskTexture)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uMaskTexture"), 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, curveTexture)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uCurveTexture"), 2)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uHasCurve"), if (curveTexture != 0) 1 else 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uHasMaskTexture"), if (maskTexture != 0) 1 else 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(program, "uHslChannels[0]"), 8, hslChannels, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLocalExposure"), localAdjustments[0])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLocalContrast"), localAdjustments[1])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLocalHighlights"), localAdjustments[2])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLocalShadows"), localAdjustments[3])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLocalTemperature"), localAdjustments[4])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLocalTint"), localAdjustments[5])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLocalSaturation"), localAdjustments[6])
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(position)
        GLES30.glDisableVertexAttribArray(texCoord)
        pendingCapture?.let { callback ->
            pendingCapture = null
            val width = viewWidth.coerceAtLeast(1)
            val height = viewHeight.coerceAtLeast(1)
            val pixelsBuffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
            GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixelsBuffer)
            val rgba = ByteArray(width * height * 4)
            pixelsBuffer.position(0)
            pixelsBuffer.get(rgba)
            val pixels = IntArray(width * height)
            for (y in 0 until height) for (x in 0 until width) {
                val source = (y * width + x) * 4
                val red = rgba[source].toInt() and 0xff
                val green = rgba[source + 1].toInt() and 0xff
                val blue = rgba[source + 2].toInt() and 0xff
                val alpha = rgba[source + 3].toInt() and 0xff
                pixels[(height - 1 - y) * width + x] = android.graphics.Color.argb(alpha, red, green, blue)
            }
            callback(runCatching { Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888) }.getOrNull())
        }
        if (!readyReported) {
            readyReported = true
            onFrameReady?.invoke()
        }
    }

    private fun uploadBitmap(bitmap: Bitmap) {
        if (bitmap.isRecycled || bitmap.config != Bitmap.Config.ARGB_8888) return
        imageWidth = bitmap.width
        imageHeight = bitmap.height
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4)
        // GLUtils bitmap uploads require a bitmap-compatible format. RGBA16F is
        // not a valid GLUtils destination for Android Bitmap data.
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, bitmap, 0)
        rebuildAspectFitQuad()
    }

    private fun rebuildAspectFitQuad() {
        if (imageWidth <= 0 || imageHeight <= 0) return
        val sourceAspect = if (rotationDegrees % 180 == 90) imageHeight.toFloat() / imageWidth.toFloat() else imageWidth.toFloat() / imageHeight.toFloat()
        val imageAspect = if (cropAspectRatio > 0f) cropAspectRatio else sourceAspect
        val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
        val xScale: Float
        val yScale: Float
        if (imageAspect > viewAspect) {
            xScale = 1f
            yScale = viewAspect / imageAspect
        } else {
            xScale = imageAspect / viewAspect
            yScale = 1f
        }
        quad = makeQuad(xScale, yScale)
    }

    private fun makeQuad(x: Float, y: Float): FloatBuffer {
        val data = floatArrayOf(
            -x, -y, 0f, 1f,
             x, -y, 1f, 1f,
            -x,  y, 0f, 0f,
             x,  y, 1f, 0f
        )
        return ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(data); position(0) }
    }

    private fun linkProgram(vertex: String, fragment: String): Int {
        fun compile(type: Int, source: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, source)
            GLES30.glCompileShader(shader)
            val status = IntArray(1)
            GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
            check(status[0] != 0) { "Shader compile failed: ${GLES30.glGetShaderInfoLog(shader)}" }
            return shader
        }
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertex)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragment)
        val result = GLES30.glCreateProgram()
        GLES30.glAttachShader(result, vs)
        GLES30.glAttachShader(result, fs)
        GLES30.glLinkProgram(result)
        val status = IntArray(1)
        GLES30.glGetProgramiv(result, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] != 0) { "Program link failed: ${GLES30.glGetProgramInfoLog(result)}" }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return result
    }

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
            in vec2 aPosition;
            in vec2 aTexCoord;
            out vec2 vUv;
            void main() { gl_Position = vec4(aPosition, 0.0, 1.0); vUv = aTexCoord; }
        """
        private const val FRAGMENT_SHADER = """#version 300 es
            precision highp float;
            in vec2 vUv;
            out vec4 fragColor;
            uniform sampler2D uTexture;
            uniform sampler2D uMaskTexture, uCurveTexture;
            uniform vec3 uHslChannels[8];
            uniform int uMaskType, uMaskInvert, uHasCurve, uHasMaskTexture;
            uniform vec4 uMaskGeometry;
            uniform float uMaskFeather, uWhites, uBlacks, uVibrance, uDenoise, uVignetteFeather;
            uniform float uLocalExposure, uLocalContrast, uLocalHighlights, uLocalShadows, uLocalTemperature, uLocalTint, uLocalSaturation;
            uniform float uRotation, uFlip, uCropRatio, uImageAspect;
            uniform vec3 uShadowGrade, uMidtoneGrade, uHighlightGrade;
            uniform float uExposure, uContrast, uHighlights, uShadows, uTemperature;
            uniform float uTint, uSaturation, uHue, uHsl, uClarity, uSharpen, uVignette, uHslChannel;
            vec3 rgb2hsv(vec3 c) {
                vec4 K = vec4(0.0, -1.0/3.0, 2.0/3.0, -1.0);
                vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
                vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
                float d = q.x - min(q.w, q.y);
                return vec3(abs(q.z + (q.w-q.y)/(6.0*d+1e-10)), d/(q.x+1e-10), q.x);
            }
            vec3 hsv2rgb(vec3 c) {
                vec3 p = abs(fract(c.xxx + vec3(0.0, 2.0/3.0, 1.0/3.0))*6.0-3.0);
                return c.z * mix(vec3(1.0), clamp(p-1.0, 0.0, 1.0), c.y);
            }
            void main() {
                vec2 displayUv = vUv;
                if (uCropRatio > 0.0) {
                    if (uCropRatio > uImageAspect) {
                        float visibleY = uImageAspect / uCropRatio;
                        displayUv.y = (1.0 - visibleY) * 0.5 + displayUv.y * visibleY;
                    } else {
                        float visibleX = uCropRatio / uImageAspect;
                        displayUv.x = (1.0 - visibleX) * 0.5 + displayUv.x * visibleX;
                    }
                }
                vec2 sampleUv = displayUv - 0.5;
                if (uFlip > 0.5) sampleUv.x = -sampleUv.x;
                if (uRotation > 45.0 && uRotation < 135.0) sampleUv = vec2(sampleUv.y, -sampleUv.x);
                else if (uRotation > 135.0 && uRotation < 225.0) sampleUv = -sampleUv;
                else if (uRotation > 225.0 && uRotation < 315.0) sampleUv = vec2(-sampleUv.y, sampleUv.x);
                vec4 src = texture(uTexture, sampleUv + 0.5);
                vec3 c = pow(max(src.rgb, vec3(0.0)), vec3(2.2));
                c *= exp2(uExposure);
                float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
                c = mix(vec3(l), c, uSaturation);
                c = (c - 0.5) * uContrast + 0.5;
                c += uTemperature * vec3(0.08, 0.0, -0.08) + uTint * vec3(0.0, 0.06, 0.0);
                c += uWhites * smoothstep(0.65, 1.0, l) * 0.25;
                c += uBlacks * (1.0 - smoothstep(0.0, 0.35, l)) * 0.25;
                float satNow = max(max(c.r, c.g), c.b) - min(min(c.r, c.g), c.b);
                c += (c - vec3(l)) * uVibrance * (1.0 - satNow) * 0.65;
                if (uHasCurve == 1) c = texture(uCurveTexture, vec2(clamp(l, 0.0, 1.0), 0.5)).rgb;
                c += uHighlights * max(l - 0.5, 0.0) * 0.35;
                float shadowWeight = 1.0 - smoothstep(0.05, 0.55, l);
                float highlightWeight = smoothstep(0.45, 0.95, l);
                float midtoneWeight = max(0.0, 1.0 - shadowWeight - highlightWeight);
                c += uShadows * shadowWeight * 0.35;
                c += uShadowGrade * shadowWeight * 0.35;
                c += uMidtoneGrade * midtoneWeight * 0.35;
                c += uHighlightGrade * highlightWeight * 0.35;
                vec2 p = vUv - 0.5;
                float edge = smoothstep(0.15, mix(0.72, 1.1, clamp(uVignetteFeather, 0.0, 1.0)), dot(p, p) * 2.0);
                c *= 1.0 - edge * uVignette * 0.65;
                vec3 detailSample = texture(uTexture, vUv + vec2(0.002, 0.0)).rgb;
                c += (c - detailSample) * uSharpen * 0.7;
                c = mix(c, c + (c - vec3(l)) * uClarity * 0.35, uClarity);
                if (uDenoise > 0.001) {
                    vec3 n1 = texture(uTexture, vUv + vec2(0.0015, 0.0)).rgb;
                    vec3 n2 = texture(uTexture, vUv - vec2(0.0015, 0.0)).rgb;
                    c = mix(c, (c + n1 + n2) / 3.0, clamp(uDenoise, 0.0, 1.0) * 0.65);
                }
                float maskAlpha = 0.0;
                if (uMaskType == 1) {
                    vec2 axis = uMaskGeometry.zw - uMaskGeometry.xy;
                    vec2 normal = normalize(vec2(-axis.y, axis.x) + vec2(1e-6));
                    float signedDistance = dot(vUv - uMaskGeometry.xy, normal);
                    maskAlpha = smoothstep(-uMaskFeather, uMaskFeather, signedDistance);
                }
                else if (uMaskType == 2) {
                    vec2 radius = max(abs(uMaskGeometry.zw - uMaskGeometry.xy), vec2(0.001));
                    float d = length((vUv - uMaskGeometry.xy) / radius);
                    maskAlpha = 1.0 - smoothstep(1.0 - uMaskFeather, 1.0, d);
                } else if (uMaskType == 3 && uHasMaskTexture == 1) maskAlpha = texture(uMaskTexture, vUv).r;
                if (uMaskInvert == 1) maskAlpha = 1.0 - maskAlpha;
                vec3 local = c * exp2(uLocalExposure);
                local = (local - 0.5) * (1.0 + uLocalContrast) + 0.5;
                float localLuma = dot(local, vec3(0.2126, 0.7152, 0.0722));
                local += uLocalHighlights * max(localLuma - 0.5, 0.0) * 0.35;
                local += uLocalShadows * (1.0 - smoothstep(0.05, 0.55, localLuma)) * 0.35;
                local += uLocalTemperature * vec3(0.08, 0.0, -0.08) + uLocalTint * vec3(0.0, 0.06, 0.0);
                local = mix(vec3(localLuma), local, 1.0 + uLocalSaturation);
                c = mix(c, local, clamp(maskAlpha, 0.0, 1.0));
                vec3 hsv = rgb2hsv(clamp(c, 0.0, 1.0));
                hsv.x = fract(hsv.x + uHue / 360.0);
                const float centers[8] = float[8](0.0, 0.0833, 0.1667, 0.3333, 0.5, 0.5833, 0.75, 0.9167);
                for (int i = 0; i < 8; ++i) {
                    float hueDistance = abs(hsv.x - centers[i]);
                    hueDistance = min(hueDistance, 1.0 - hueDistance);
                    float channelMask = 1.0 - smoothstep(0.045, 0.12, hueDistance);
                    hsv.x = fract(hsv.x + (uHslChannels[i].x / 360.0) * channelMask);
                    hsv.y = clamp(hsv.y + uHslChannels[i].y * channelMask, 0.0, 1.0);
                    hsv.z = clamp(hsv.z + uHslChannels[i].z * channelMask, 0.0, 1.0);
                }
                c = hsv2rgb(hsv);
                fragColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)), src.a);
            }
        """
    }
}
