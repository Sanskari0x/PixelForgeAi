package com.pixelforge.engine.shader
import android.graphics.Bitmap
import android.util.LruCache
import java.nio.ByteBuffer

/** Three separately budgeted LRU tiers: decoded CPU images, GPU-ready pixels, and masks. */
class RenderCache(cpuBytes:Int=24*1024*1024, gpuBytes:Int=48*1024*1024, maskBytes:Int=12*1024*1024) {
 private val cpu=object:LruCache<String,Bitmap>(cpuBytes/1024){ override fun sizeOf(k:String,v:Bitmap)=v.byteCount/1024 }
 private val gpu=object:LruCache<String,ByteBuffer>(gpuBytes/1024){ override fun sizeOf(k:String,v:ByteBuffer)=v.capacity()/1024 }
 private val masks=object:LruCache<String,ByteArray>(maskBytes/1024){ override fun sizeOf(k:String,v:ByteArray)=v.size/1024 }
 fun bitmap(k:String)=cpu.get(k)
 fun putBitmap(k:String,v:Bitmap){cpu.put(k,v)}
 fun pixels(k:String)=gpu.get(k)?.asReadOnlyBuffer()
 fun putPixels(k:String,v:ByteBuffer){gpu.put(k,v.asReadOnlyBuffer())}
 fun mask(k:String)=masks.get(k)?.copyOf()
 fun putMask(k:String,v:ByteArray){masks.put(k,v.copyOf())}
 fun clear(){cpu.evictAll();gpu.evictAll();masks.evictAll()}
}
