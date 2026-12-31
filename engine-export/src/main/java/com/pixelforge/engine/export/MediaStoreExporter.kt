package com.pixelforge.engine.export
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException
enum class ExportFormat { JPEG, PNG }
/** Saves the entire supplied bitmap to Pictures/PixelForge without cropping or resizing. */
object MediaStoreExporter {
 @Throws(IOException::class)
 fun save(context:Context,bitmap:Bitmap,format:ExportFormat,name:String?=null):android.net.Uri{
  require(!bitmap.isRecycled);val jpeg=format==ExportFormat.JPEG;val ext=if(jpeg)".jpg" else ".png";val mime=if(jpeg)"image/jpeg" else "image/png"
  val base=(name?:("PixelForge_"+System.currentTimeMillis())).substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]"),"_")
  val values=ContentValues().apply{put(MediaStore.Images.Media.DISPLAY_NAME,base+ext);put(MediaStore.Images.Media.MIME_TYPE,mime);if(Build.VERSION.SDK_INT>=29){put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/PixelForge");put(MediaStore.Images.Media.IS_PENDING,1)}}
  val uri=context.contentResolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),values)?:throw IOException("MediaStore insert failed")
  try{context.contentResolver.openOutputStream(uri,"w")?.use{out->if(!bitmap.compress(if(jpeg)Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG,if(jpeg)98 else 100,out))throw IOException("Bitmap compression failed")}?:throw IOException("Cannot open output")
   if(Build.VERSION.SDK_INT>=29)context.contentResolver.update(uri,ContentValues().apply{put(MediaStore.Images.Media.IS_PENDING,0)},null,null);return uri
  }catch(t:Throwable){context.contentResolver.delete(uri,null,null);throw t}
 }
}