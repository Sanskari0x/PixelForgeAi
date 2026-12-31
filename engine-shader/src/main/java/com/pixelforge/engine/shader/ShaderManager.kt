package com.pixelforge.engine.shader
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Linear-light RGBA16F shader graph. Invoke every method on the current GL thread. */
class ShaderManager {
 private var program=0; private var vertices:FloatBuffer?=null; private var outputFbo=0; private var outputTexture=0
 private var width=0; private var height=0; private var sourceTexture=0
 fun initialize(){
  val vs=compile(GLES30.GL_VERTEX_SHADER,VERTEX); val fs=compile(GLES30.GL_FRAGMENT_SHADER,FRAGMENT)
  program=GLES30.glCreateProgram().also{GLES30.glAttachShader(it,vs);GLES30.glAttachShader(it,fs);GLES30.glLinkProgram(it)
   val s=IntArray(1);GLES30.glGetProgramiv(it,GLES30.GL_LINK_STATUS,s,0);check(s[0]==GLES30.GL_TRUE){GLES30.glGetProgramInfoLog(it)}}
  GLES30.glDeleteShader(vs);GLES30.glDeleteShader(fs)
  val q=floatArrayOf(-1f,-1f,1f,-1f,-1f,1f,1f,1f)
  vertices=ByteBuffer.allocateDirect(q.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{put(q);position(0)}
 }
 fun resize(w:Int,h:Int){
  require(w>0&&h>0);width=w;height=h
  if(outputTexture!=0)GLES30.glDeleteTextures(1,intArrayOf(outputTexture),0)
  if(outputFbo!=0)GLES30.glDeleteFramebuffers(1,intArrayOf(outputFbo),0)
  outputTexture=IntArray(1).also{GLES30.glGenTextures(1,it,0)}[0]
  GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,outputTexture)
  GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGBA16F,w,h,0,GLES30.GL_RGBA,GLES30.GL_HALF_FLOAT,null)
  outputFbo=IntArray(1).also{GLES30.glGenFramebuffers(1,it,0)}[0]
  GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,outputFbo)
  GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_TEXTURE_2D,outputTexture,0)
  check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)==GLES30.GL_FRAMEBUFFER_COMPLETE){"RGBA16F framebuffer unsupported: ${w}x${h}"}
  GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0)
 }
 fun setSourceTexture(id:Int){sourceTexture=id}
 /** linear=(origin.xy,direction.xy); radial=(center.xy,innerRadius,outerRadius); brush=(linear,radial,mask,strength). */
 fun draw(linear:FloatArray,radial:FloatArray,brush:FloatArray,maskTexture:Int=0){
  check(program!=0&&outputFbo!=0)
  GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,outputFbo);GLES30.glViewport(0,0,width,height);GLES30.glUseProgram(program)
  GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,sourceTexture)
  GLES30.glUniform1i(GLES30.glGetUniformLocation(program,"uPhoto"),0)
  GLES30.glActiveTexture(GLES30.GL_TEXTURE1);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,maskTexture)
  GLES30.glUniform1i(GLES30.glGetUniformLocation(program,"uMask"),1)
  GLES30.glUniform4fv(GLES30.glGetUniformLocation(program,"uLinear"),1,linear,0)
  GLES30.glUniform4fv(GLES30.glGetUniformLocation(program,"uRadial"),1,radial,0)
  GLES30.glUniform4fv(GLES30.glGetUniformLocation(program,"uBrush"),1,brush,0)
  val p=GLES30.glGetAttribLocation(program,"aPosition");GLES30.glEnableVertexAttribArray(p)
  GLES30.glVertexAttribPointer(p,2,GLES30.GL_FLOAT,false,0,vertices);GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP,0,4)
  GLES30.glDisableVertexAttribArray(p);GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0)
 }
 fun outputTextureId()=outputTexture
 fun release(){if(program!=0)GLES30.glDeleteProgram(program);if(outputTexture!=0)GLES30.glDeleteTextures(1,intArrayOf(outputTexture),0)
  if(outputFbo!=0)GLES30.glDeleteFramebuffers(1,intArrayOf(outputFbo),0);program=0;outputTexture=0;outputFbo=0}
 private fun compile(type:Int,src:String):Int{val id=GLES30.glCreateShader(type);GLES30.glShaderSource(id,src);GLES30.glCompileShader(id)
  val s=IntArray(1);GLES30.glGetShaderiv(id,GLES30.GL_COMPILE_STATUS,s,0);check(s[0]==GLES30.GL_TRUE){GLES30.glGetShaderInfoLog(id)};return id}
 private companion object {
  const val VERTEX="#version 300 es\nin vec2 aPosition; out vec2 vUv; void main(){vUv=aPosition*.5+.5;gl_Position=vec4(aPosition,0.,1.);}"
  const val FRAGMENT="""#version 300 es
precision highp float; in vec2 vUv; out vec4 fragColor;
uniform sampler2D uPhoto; uniform sampler2D uMask; uniform vec4 uLinear; uniform vec4 uRadial; uniform vec4 uBrush;
vec3 lin(vec3 c){return pow(max(c,vec3(0.)),vec3(2.2));}
vec3 srgb(vec3 c){return pow(max(c,vec3(0.)),vec3(1./2.2));}
void main(){vec4 base=texture(uPhoto,vUv);vec3 c=lin(base.rgb);
float l=1.-smoothstep(0.,max(uLinear.w,.001),abs(dot(vUv-uLinear.xy,uLinear.zw)));
float r=1.-smoothstep(uRadial.z,uRadial.w,length(vUv-uRadial.xy));float m=texture(uMask,vUv).r;
float a=clamp(l*uBrush.x+r*uBrush.y+m*uBrush.z,0.,1.);c=mix(c,c*uBrush.www,a);fragColor=vec4(srgb(c),base.a);}"""
 }
}
