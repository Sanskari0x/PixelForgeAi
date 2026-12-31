package com.pixelforge.engine.shader
import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Dirty-mode surface: call invalidateRender after each edit rather than rendering continuously. */
class ShaderSurfaceView @JvmOverloads constructor(c:Context,a:AttributeSet?=null):GLSurfaceView(c,a){
 private val rendererImpl=ShaderRenderer()
 init{setEGLContextClientVersion(3);setRenderer(rendererImpl);renderMode=RENDERMODE_WHEN_DIRTY}
 fun invalidateRender(){requestRender()}
 fun updateSourceTexture(id:Int){queueEvent{rendererImpl.source=id};requestRender()}
 private class ShaderRenderer:Renderer{
  private val manager=ShaderManager();@Volatile var source=0
  override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){manager.initialize()}
  override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){manager.resize(w.coerceAtLeast(1),h.coerceAtLeast(1))}
  override fun onDrawFrame(gl:GL10?){manager.setSourceTexture(source)
   manager.draw(floatArrayOf(.5f,.5f,1f,0f),floatArrayOf(.5f,.5f,.05f,.8f),floatArrayOf(0f,0f,0f,1f))}
 }
}
