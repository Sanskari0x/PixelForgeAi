package com.pixelforge.ai
import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
/** On-device ML Kit subject confidence-mask adapter. Close when the editor is disposed. */
class SubjectMasker:AutoCloseable {
 private val segmenter:SubjectSegmenter=SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().enableForegroundBitmap().build())
 suspend fun foregroundMask(source:Bitmap):Bitmap=suspendCancellableCoroutine{c->
  segmenter.process(InputImage.fromBitmap(source,0)).addOnSuccessListener{result->try{
   val mask=result.foregroundConfidenceMask ?: throw IllegalStateException("ML Kit did not return a confidence mask")
   mask.rewind()
   val pixels=IntArray(source.width*source.height)
   for(i in pixels.indices){val alpha=(mask.get().coerceIn(0f,1f)*255f).toInt();pixels[i]=Color.argb(alpha,255,255,255)}
   if(c.isActive)c.resume(Bitmap.createBitmap(pixels,source.width,source.height,Bitmap.Config.ARGB_8888))
  }catch(t:Throwable){if(c.isActive)c.resumeWithException(t)}}.addOnFailureListener{if(c.isActive)c.resumeWithException(it)}
 }
 suspend fun foregroundBitmap(source:Bitmap):Bitmap=suspendCancellableCoroutine{c->
  segmenter.process(InputImage.fromBitmap(source,0)).addOnSuccessListener{r->val b=r.foregroundBitmap;if(b!=null&&c.isActive)c.resume(b)else if(c.isActive)c.resumeWithException(IllegalStateException("No foreground bitmap"))}.addOnFailureListener{if(c.isActive)c.resumeWithException(it)}
 }
 override fun close(){segmenter.close()}
}