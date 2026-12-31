package com.pixelforge.engine.poster
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.roundToInt

sealed interface PosterLayer{val id:String;val x:Float;val y:Float;val scale:Float;val rotation:Float}
data class PhotoCutoutLayer(override val id:String,override val x:Float,override val y:Float,override val scale:Float=1f,
 override val rotation:Float=0f,val tint:Color=Color.White):PosterLayer
data class TypographyLayer(override val id:String,override val x:Float,override val y:Float,override val scale:Float=1f,
 override val rotation:Float=0f,val text:String,val font:FontFamily=FontFamily.Default,val weight:FontWeight=FontWeight.Bold,
 val sizeSp:Float=32f,val color:Color=Color.Black):PosterLayer
data class VectorShapeLayer(override val id:String,override val x:Float,override val y:Float,override val scale:Float=1f,
 override val rotation:Float=0f,val color:Color=Color.Black,val radius:Float=36f):PosterLayer

/** Snapshot-backed layer canvas with pan/zoom/rotate gestures and grid-snapped transform callbacks. */
@Composable fun PosterCanvas(layers:SnapshotStateList<PosterLayer>,modifier:Modifier=Modifier,snapGridPx:Float=16f,
 onLayerTransform:(String,Float,Float,Float,Float)->Unit={_,_,_,_,_->}){
 Box(modifier.fillMaxSize().pointerInput(layers,snapGridPx){detectTransformGestures{centroid,pan,zoom,rotation->
  val item=layers.lastOrNull()?:return@detectTransformGestures
  val x=((item.x+pan.x+centroid.x)/snapGridPx).roundToInt()*snapGridPx
  val y=((item.y+pan.y+centroid.y)/snapGridPx).roundToInt()*snapGridPx
  onLayerTransform(item.id,x,y,item.scale*zoom,item.rotation+rotation)
 }}){Canvas(Modifier.fillMaxSize()){layers.forEach{layer->val p=Offset(layer.x,layer.y)
  when(layer){is VectorShapeLayer->drawCircle(layer.color,layer.radius*layer.scale,p)
   is PhotoCutoutLayer->drawCircle(layer.tint,42f*layer.scale,p,style=Stroke(2f))
   is TypographyLayer->drawCircle(layer.color,5f,p)}
 }}}
}
object PaletteExtractor{
 fun dominantColors(pixels:IntArray,limit:Int=5):List<Color> = pixels.asSequence()
  .filter{android.graphics.Color.alpha(it)>180}.groupingBy{it and 0x00F8F8F8}.eachCount()
  .entries.sortedByDescending{it.value}.take(limit).map{Color(0xFF000000.toInt() or it.key)}
}
