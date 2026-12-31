package com.pixelforge.engine.shader
import android.opengl.GLES30
/** GL_R8 offscreen framebuffer for editable brush masks. All methods run on GL thread. */
class BrushMaskFbo {
 var textureId=0;private set
 private var fbo=0;private var w=0;private var h=0
 fun create(width:Int,height:Int){require(width>0&&height>0);release();w=width;h=height
  textureId=IntArray(1).also{GLES30.glGenTextures(1,it,0)}[0];GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,textureId)
  GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR)
  GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_R8,w,h,0,GLES30.GL_RED,GLES30.GL_UNSIGNED_BYTE,null)
  fbo=IntArray(1).also{GLES30.glGenFramebuffers(1,it,0)}[0];GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,fbo);GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_TEXTURE_2D,textureId,0)
  check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)==GLES30.GL_FRAMEBUFFER_COMPLETE){"GL_R8 mask framebuffer incomplete"};GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);clear()
 }
 fun clear(){check(fbo!=0);GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,fbo);GLES30.glViewport(0,0,w,h);GLES30.glClearColor(0f,0f,0f,0f);GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0)}
 /** Scissored soft-ish brush stamp; normalized image coordinates and radius fraction. */
 fun stamp(x:Float,y:Float,radius:Float,erase:Boolean=false){check(fbo!=0);val r=(radius.coerceIn(.001f,.5f)*minOf(w,h)).toInt().coerceAtLeast(1);val cx=(x.coerceIn(0f,1f)*w).toInt();val cy=((1-y.coerceIn(0f,1f))*h).toInt()
  GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,fbo);GLES30.glViewport(0,0,w,h);GLES30.glEnable(GLES30.GL_SCISSOR_TEST);GLES30.glScissor((cx-r).coerceAtLeast(0),(cy-r).coerceAtLeast(0),(2*r).coerceAtMost(w),(2*r).coerceAtMost(h))
  if(erase){GLES30.glClearColor(0f,0f,0f,0f)}else{GLES30.glClearColor(1f,1f,1f,1f)};GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);GLES30.glDisable(GLES30.GL_SCISSOR_TEST);GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0)}
 fun release(){if(fbo!=0)GLES30.glDeleteFramebuffers(1,intArrayOf(fbo),0);if(textureId!=0)GLES30.glDeleteTextures(1,intArrayOf(textureId),0);fbo=0;textureId=0}
}