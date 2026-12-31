package com.pixelforge.ai

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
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

    // x, y, u, v. Rebuilt to aspect-fit the original image in the current viewport.
    private var quad: FloatBuffer = makeQuad(1f, 1f)

    fun setBitmap(bitmap: Bitmap?) {
        sourceBitmap = bitmap
        readyReported = false
        if (bitmap != null && texture != 0) uploadBitmap(bitmap)
    }

    fun setAdjustments(values: FloatArray) {
        adjustments = FloatArray(13) { index -> values.getOrElse(index) { if (index == 1 || index == 6) 1f else 0f } }
    }

    fun setCropAspectRatio(ratio: Float) {
        cropAspectRatio = if (ratio > 0f) ratio else 0f
        rebuildAspectFitQuad()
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
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(position)
        GLES30.glDisableVertexAttribArray(texCoord)
        if (!readyReported) {
            readyReported = true
            onFrameReady?.invoke()
        }
    }

    private fun uploadBitmap(bitmap: Bitmap) {
        if (bitmap.isRecycled) return
        imageWidth = bitmap.width
        imageHeight = bitmap.height
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4)
        // GLUtils safely uploads software ARGB_8888 as an 8-bit RGBA texture.
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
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
                vec3 c = src.rgb;
                c *= exp2(uExposure);
                float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
                c = mix(vec3(l), c, uSaturation);
                c = (c - 0.5) * uContrast + 0.5;
                c += uTemperature * vec3(0.08, 0.0, -0.08) + uTint * vec3(0.0, 0.06, 0.0);
                c += uHighlights * max(l - 0.5, 0.0) * 0.35;
                float shadowWeight = 1.0 - smoothstep(0.05, 0.55, l);
                float highlightWeight = smoothstep(0.45, 0.95, l);
                float midtoneWeight = max(0.0, 1.0 - shadowWeight - highlightWeight);
                c += uShadows * shadowWeight * 0.35;
                c += uShadowGrade * shadowWeight * 0.35;
                c += uMidtoneGrade * midtoneWeight * 0.35;
                c += uHighlightGrade * highlightWeight * 0.35;
                vec2 p = vUv - 0.5;
                float edge = smoothstep(0.15, 0.72, dot(p, p) * 2.0);
                c *= 1.0 - edge * uVignette * 0.65;
                vec3 detailSample = texture(uTexture, vUv + vec2(0.002, 0.0)).rgb;
                c += (c - detailSample) * uSharpen * 0.7;
                c = mix(c, c + (c - vec3(l)) * uClarity * 0.35, uClarity);
                vec3 hsv = rgb2hsv(clamp(c, 0.0, 1.0));
                hsv.x = fract(hsv.x + uHue / 360.0);
                float channelCenter = 0.0;
                if (uHslChannel < 0.5) channelCenter = 0.0;
                else if (uHslChannel < 1.5) channelCenter = 0.0833;
                else if (uHslChannel < 2.5) channelCenter = 0.1667;
                else if (uHslChannel < 3.5) channelCenter = 0.3333;
                else if (uHslChannel < 4.5) channelCenter = 0.5;
                else if (uHslChannel < 5.5) channelCenter = 0.5833;
                else if (uHslChannel < 6.5) channelCenter = 0.75;
                else channelCenter = 0.9167;
                float hueDistance = abs(hsv.x - channelCenter);
                hueDistance = min(hueDistance, 1.0 - hueDistance);
                float channelMask = 1.0 - smoothstep(0.045, 0.12, hueDistance);
                hsv.y *= mix(1.0, uHsl, channelMask);
                c = hsv2rgb(hsv);
                fragColor = vec4(clamp(c, 0.0, 1.0), src.a);
            }
        """
    }
}
