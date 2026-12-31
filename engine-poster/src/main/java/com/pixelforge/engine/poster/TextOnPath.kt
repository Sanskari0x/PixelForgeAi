package com.pixelforge.engine.poster
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
enum class TextCurve { NONE, ARC, CIRCLE, WAVE }
/** Native Android text-on-path rendering for curved typography. */
fun DrawScope.drawCurvedText(text:String,paint:Paint,curve:TextCurve,amount:Float=1f){if(text.isEmpty())return
 val w=size.width;val h=size.height;val p=Path()
 if(curve==TextCurve.NONE){drawIntoCanvas{it.nativeCanvas.drawText(text,0f,h/2f,paint)};return}
 when(curve){TextCurve.ARC->p.addArc(RectF(w*.08f,h*.08f,w*.92f,h*.92f),200f,140f)
 TextCurve.CIRCLE->p.addCircle(w/2f,h/2f,minOf(w,h)*.34f,Path.Direction.CW)
 TextCurve.WAVE->{val a=h*.12f*amount.coerceIn(0f,2f);p.moveTo(w*.05f,h/2);p.cubicTo(w*.3f,h/2-a,w*.3f,h/2-a,w*.5f,h/2);p.cubicTo(w*.7f,h/2+a,w*.7f,h/2+a,w*.95f,h/2)}
 TextCurve.NONE->return};drawIntoCanvas{it.nativeCanvas.drawTextOnPath(text,p,0f,0f,paint)}}
