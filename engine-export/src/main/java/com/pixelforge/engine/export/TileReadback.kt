package com.pixelforge.engine.export
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
/** RGBA readback for one tile. Call with the export EGL context current and the tile FBO bound. */
object TileReadback{
 fun readRgba(width:Int,height:Int):ByteBuffer{require(width>0&&height>0)
  return ByteBuffer.allocateDirect(width*height*4).order(ByteOrder.nativeOrder()).also{
   GLES30.glReadPixels(0,0,width,height,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,it);it.position(0)
  }}
}
