package com.pixelforge.engine.shader
import android.opengl.GLES30
import java.nio.ByteBuffer
/** Eight HSL hue ranges; each channel stores hue degrees, saturation delta, luminance delta. */
class HslToneCurve {
 val channels=FloatArray(24)
 fun set(index:Int,hue:Float,saturation:Float,luminance:Float){require(index in 0..7);channels[index*3]=hue.coerceIn(-180f,180f);channels[index*3+1]=saturation.coerceIn(-1f,1f);channels[index*3+2]=luminance.coerceIn(-1f,1f)}
 /** Upload a 256x1 RGB tone-curve lookup texture (768 bytes). */
 fun uploadRgbLut(data:ByteArray,existing:Int=0):Int{require(data.size==768);val id=if(existing!=0)existing else IntArray(1).also{GLES30.glGenTextures(1,it,0)}[0];GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,id)
 GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE)
 val b=ByteBuffer.allocateDirect(768).put(data).apply{position(0)};GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGB8,256,1,0,GLES30.GL_RGB,GLES30.GL_UNSIGNED_BYTE,b);return id}
 companion object{fun identityRgbLut()=ByteArray(768).also{for(i in 0..255)for(c in 0..2)it[i*3+c]=i.toByte()}}
}