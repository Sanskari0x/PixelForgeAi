package com.pixelforge.engine.shader

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Soft circular GL_R8 brush mask. Every method must be called on the current GL thread. */
class BrushMaskFbo {
    var textureId = 0
        private set
    private var fbo = 0
    private var width = 0
    private var height = 0
    private var program = 0
    private var quad: FloatBuffer? = null

    fun create(width: Int, height: Int) {
        require(width > 0 && height > 0)
        release()
        this.width = width
        this.height = height
        textureId = IntArray(1).also { GLES30.glGenTextures(1, it, 0) }[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R8, width, height, 0, GLES30.GL_RED, GLES30.GL_UNSIGNED_BYTE, null)
        fbo = IntArray(1).also { GLES30.glGenFramebuffers(1, it, 0) }[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, textureId, 0)
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "GL_R8 mask framebuffer incomplete" }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        program = linkProgram()
        quad = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        clear()
    }

    fun clear() {
        check(fbo != 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    /** Paint a soft circle at normalized image coordinates; hardness 0 = soft, 1 = hard. */
    fun stamp(x: Float, y: Float, radius: Float, erase: Boolean = false, hardness: Float = .35f) {
        check(fbo != 0 && program != 0)
        val cx = x.coerceIn(0f, 1f) * 2f - 1f
        val cy = (1f - y.coerceIn(0f, 1f)) * 2f - 1f
        val rPixels = radius.coerceIn(.001f, .5f) * minOf(width, height)
        val rx = (rPixels / width) * 2f
        val ry = (rPixels / height) * 2f
        val data = floatArrayOf(
            cx-rx,cy-ry,0f,0f, cx+rx,cy-ry,1f,0f,
            cx-rx,cy+ry,0f,1f, cx+rx,cy+ry,1f,1f
        )
        val vertices = quad!!.apply { clear(); put(data); position(0) }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glUseProgram(program)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uHardness"), hardness.coerceIn(0f, 1f))
        val pos = GLES30.glGetAttribLocation(program, "aPosition")
        val uv = GLES30.glGetAttribLocation(program, "aUv")
        GLES30.glEnableVertexAttribArray(pos)
        GLES30.glEnableVertexAttribArray(uv)
        GLES30.glVertexAttribPointer(pos, 2, GLES30.GL_FLOAT, false, 16, vertices)
        vertices.position(2)
        GLES30.glVertexAttribPointer(uv, 2, GLES30.GL_FLOAT, false, 16, vertices)
        GLES30.glEnable(GLES30.GL_BLEND)
        if (erase) GLES30.glBlendFunc(GLES30.GL_ZERO, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        else GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisableVertexAttribArray(pos)
        GLES30.glDisableVertexAttribArray(uv)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    fun release() {
        if (program != 0) GLES30.glDeleteProgram(program)
        if (fbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
        if (textureId != 0) GLES30.glDeleteTextures(1, intArrayOf(textureId), 0)
        program = 0; fbo = 0; textureId = 0; quad = null
    }

    private fun linkProgram(): Int {
        fun compile(type: Int, source: String): Int {
            val id = GLES30.glCreateShader(type)
            GLES30.glShaderSource(id, source)
            GLES30.glCompileShader(id)
            val status = IntArray(1)
            GLES30.glGetShaderiv(id, GLES30.GL_COMPILE_STATUS, status, 0)
            check(status[0] == GLES30.GL_TRUE) { GLES30.glGetShaderInfoLog(id) }
            return id
        }
        val vs = compile(GLES30.GL_VERTEX_SHADER, VERTEX)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, FRAGMENT)
        val id = GLES30.glCreateProgram()
        GLES30.glAttachShader(id, vs); GLES30.glAttachShader(id, fs); GLES30.glLinkProgram(id)
        val status = IntArray(1)
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { GLES30.glGetProgramInfoLog(id) }
        GLES30.glDeleteShader(vs); GLES30.glDeleteShader(fs)
        return id
    }

    private companion object {
        const val VERTEX = """#version 300 es
            in vec2 aPosition; in vec2 aUv; out vec2 vUv;
            void main(){ vUv=aUv; gl_Position=vec4(aPosition,0.0,1.0); }
        """
        const val FRAGMENT = """#version 300 es
            precision highp float; in vec2 vUv; out vec4 fragColor; uniform float uHardness;
            void main(){
                float d=length((vUv-vec2(0.5))*2.0);
                float edge=mix(0.72,0.98,uHardness);
                float coverage=1.0-smoothstep(edge,1.0,d);
                fragColor=vec4(coverage,0.0,0.0,coverage);
            }
        """
    }
}
