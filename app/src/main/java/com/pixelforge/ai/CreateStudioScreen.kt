package com.pixelforge.ai

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class StudioLayer(val id:Int,val kind:String,val text:String="",val shape:String="Rectangle",val color:Color=Color(0xFFB7A2FF),val uri:Uri?=null,val x:Float=0f,val y:Float=0f,val scale:Float=1f,val rotation:Float=0f,val size:Float=28f,val weight:Int=700,val letter:Float=0f,val line:Float=1.15f,val align:String="Center")

@Composable
fun CreateStudioScreen(modifier:Modifier=Modifier,onBack:()->Unit) {
 val context= LocalContext.current
 val layers= remember { mutableStateListOf<StudioLayer>() }
 var id by remember { mutableIntStateOf(1) }; var selected by remember { mutableIntStateOf(-1) }
 var tab by remember { mutableStateOf("Add") }; var bg by remember { mutableStateOf(Color(0xFF20232B)) }
 var gradient by remember { mutableStateOf(false) }; var draft by remember { mutableStateOf("Your headline") }; var dialog by remember { mutableStateOf(false) }
 val active=layers.find{it.id==selected}
 val picker= rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ uri->if(uri!=null){layers.add(StudioLayer(id,"Image",uri=uri));selected=id;id++} }
 fun shape(s:String){layers.add(StudioLayer(id,"Shape",shape=s));selected=id;id++}
 Column(modifier.fillMaxSize().background(Color(0xFF101114))) {
  Row(Modifier.fillMaxWidth().background(Color(0xFF1A1C21)).padding(8.dp),verticalAlignment=Alignment.CenterVertically){
   IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,"Back")}
   Column(Modifier.weight(1f)){Text("CREATE STUDIO",color=Color.Gray,fontSize=10.sp,letterSpacing=2.sp);Text("Untitled design",color=Color.White,fontWeight=FontWeight.Bold)}
   IconButton(onClick={layers.clear();selected=-1}){Icon(Icons.Default.DeleteSweep,"Clear")}
  }
  Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF08090B)).padding(14.dp),contentAlignment=Alignment.Center){
   BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(4f/5f).clip(RoundedCornerShape(5.dp)).background(if(gradient) Brush.linearGradient(listOf(bg,Color(0xFF6654A5),Color(0xFF151B2B))) else Brush.linearGradient(listOf(bg,bg)))){
    val w=maxWidth; val h=maxHeight
    layers.forEach { layer -> key(layer.id) {
     Box(Modifier.offset(x=w*(.5f+layer.x)-80.dp,y=h*(.5f+layer.y)-35.dp).graphicsLayer{rotationZ=layer.rotation;scaleX=layer.scale;scaleY=layer.scale}
      .pointerInput(layer.id){detectDragGestures{c,d->c.consume();val i=layers.indexOfFirst{it.id==layer.id};if(i>=0)layers[i]=layers[i].copy(x=layer.x+d.x/size.width,y=layer.y+d.y/size.height)}}
      .clickable{selected=layer.id}.border(if(selected==layer.id)1.dp else 0.dp,Color(0xFFB7A2FF)).padding(5.dp)){
      when(layer.kind){
       "Text"->Text(layer.text,color=layer.color,fontSize=layer.size.sp,fontWeight=FontWeight(layer.weight),letterSpacing=layer.letter.sp,lineHeight=(layer.size*layer.line).sp,textAlign=when(layer.align){"Left"->TextAlign.Start;"Right"->TextAlign.End;else->TextAlign.Center})
       "Shape"->Box(Modifier.size(90.dp).clip(when(layer.shape){"Circle"->CircleShape;"Pill"->RoundedCornerShape(50);"Triangle"->CutCornerShape(45.dp);"Diamond"->CutCornerShape(18.dp);"Star"->RoundedCornerShape(10.dp);else->RoundedCornerShape(7.dp)}).background(layer.color))
       "Image"->StudioImage(layer.uri)
      }
     }
    }}
    if(layers.isEmpty())Text("Tap Add to start designing",color=Color.White.copy(alpha=.7f))
   }
  }
  Row(Modifier.fillMaxWidth().background(Color(0xFF1A1C21)).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.SpaceEvenly){listOf("Add","Typography","Transform","Style","Layers").forEach{TextButton(onClick={tab=it}){Text(it,color=if(tab==it)Color(0xFFB7A2FF) else Color.LightGray,fontSize=11.sp)}}}
  Column(Modifier.fillMaxWidth().heightIn(min=190.dp,max=280.dp).background(Color(0xFF1A1C21)).verticalScroll(rememberScrollState()).padding(12.dp)){
   when(tab){
    "Add"->{Row{Button(onClick={draft="Your headline";dialog=true},modifier=Modifier.weight(1f)){Icon(Icons.Default.TextFields,null);Text("Text")};Spacer(Modifier.width(8.dp));OutlinedButton(onClick={picker.launch("image/*")},modifier=Modifier.weight(1f)){Icon(Icons.Default.Image,null);Text("Image")}}
     Text("SHAPES",color=Color.Gray,fontSize=10.sp);Row(Modifier.horizontalScroll(rememberScrollState())){listOf("Rectangle","Circle","Pill","Triangle","Diamond","Star").forEach{OutlinedButton(onClick={shape(it)},modifier=Modifier.padding(end=4.dp)){Text(it,fontSize=10.sp)}}}}
    "Typography"->{if(active?.kind=="Text"){
     OutlinedTextField(active.text,{v->edit(layers,selected){it.copy(text=v)}},label={Text("Text content")},modifier=Modifier.fillMaxWidth())
     EditSlider("Font size",active.size,10f..90f){v->edit(layers,selected){it.copy(size=v)}}
     EditSlider("Weight",active.weight.toFloat(),100f..900f){v->edit(layers,selected){it.copy(weight=(v/100).toInt()*100)}}
     EditSlider("Letter spacing",active.letter,-2f..12f){v->edit(layers,selected){it.copy(letter=v)}}
     EditSlider("Line spacing",active.line,.8f..2.2f){v->edit(layers,selected){it.copy(line=v)}}
     Row{listOf("Left","Center","Right").forEach{TextButton(onClick={edit(layers,selected){it.copy(align=it@forEach)}}){Text(it)}}}
    }else Text("Select a text layer to edit typography.",color=Color.LightGray)}
    "Transform"->{if(active!=null){EditSlider("Scale",active.scale,.3f..3f){v->edit(layers,selected){it.copy(scale=v)}};EditSlider("Rotation",active.rotation,-180f..180f){v->edit(layers,selected){it.copy(rotation=v)}};Text("Drag a layer on the canvas to reposition it.",color=Color.Gray,fontSize=12.sp);TextButton(onClick={edit(layers,selected){it.copy(x=0f,y=0f,scale=1f,rotation=0f)}}){Text("Reset transform")}}else Text("Select a layer first.",color=Color.LightGray)}
    "Style"->{Row(verticalAlignment=Alignment.CenterVertically){Text("Gradient background",color=Color.White,modifier=Modifier.weight(1f));Switch(gradient,{gradient=it})};Text("Color selected layer or background",color=Color.Gray,fontSize=11.sp);Row(Modifier.horizontalScroll(rememberScrollState())){listOf(Color.White,Color.Black,Color(0xFFB7A2FF),Color(0xFFFF8B8B),Color(0xFF80CFA9),Color(0xFF80B9FF),Color(0xFFFFD166)).forEach{c->Box(Modifier.padding(5.dp).size(32.dp).clip(CircleShape).background(c).clickable{if(active!=null)edit(layers,selected){it.copy(color=c)}else bg=c})}}}
    else->layers.forEach{layer->Row(Modifier.fillMaxWidth().clickable{selected=layer.id}.padding(5.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.Layers,null,tint=Color(0xFFB7A2FF));Text(layer.kind+" "+layer.id,color=Color.White,modifier=Modifier.weight(1f));IconButton(onClick={layers.removeAll{it.id==layer.id};if(selected==layer.id)selected=-1}){Icon(Icons.Default.Delete,null)}}}
   }
  }
 }
 if(dialog)AlertDialog(onDismissRequest={dialog=false},title={Text("Add text")},text={OutlinedTextField(draft,{draft=it},label={Text("Text")})},confirmButton={TextButton(onClick={if(draft.isNotBlank()){layers.add(StudioLayer(id,"Text",text=draft));selected=id;id++};dialog=false}){Text("Add")}})
}
private fun edit(ls:MutableList<StudioLayer>,id:Int,f:(StudioLayer)->StudioLayer){val i=ls.indexOfFirst{it.id==id};if(i>=0)ls[i]=f(ls[i])}
@Composable private fun EditSlider(label:String,v:Float,range:ClosedFloatingPointRange<Float>,on:(Float)->Unit){Column{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label,color=Color.White,fontSize=12.sp);Text(String.format("%.1f",v),color=Color.Gray,fontSize=11.sp)};Slider(v,on,valueRange=range)}}
@Composable private fun StudioImage(uri:Uri?){val ctx=LocalContext.current;var bmp by remember(uri){mutableStateOf<android.graphics.Bitmap?>(null)};LaunchedEffect(uri){if(uri!=null)bmp=withContext(Dispatchers.IO){ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it)}}};if(bmp!=null)Image(bmp!!.asImageBitmap(),null,Modifier.width(170.dp).heightIn(max=180.dp),contentScale=ContentScale.Fit)}
