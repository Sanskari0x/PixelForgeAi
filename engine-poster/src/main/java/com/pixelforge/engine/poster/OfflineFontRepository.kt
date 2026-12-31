package com.pixelforge.engine.poster
import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
object OfflineFontRepository {
 data class Entry(val id:String,val name:String,val path:String)
 val catalog=listOf(
 Entry("playfair","Playfair Display","playfairdisplay/PlayfairDisplay[wght].ttf"),Entry("bebas","Bebas Neue","bebasneue/BebasNeue-Regular.ttf"),Entry("montserrat","Montserrat","montserrat/Montserrat[wght].ttf"),Entry("cinzel","Cinzel","cinzel/Cinzel[wght].ttf"),Entry("oswald","Oswald","oswald/Oswald[wght].ttf"),Entry("pacifico","Pacifico","pacifico/Pacifico-Regular.ttf"),Entry("space-grotesk","Space Grotesk","spacegrotesk/SpaceGrotesk[wght].ttf"),Entry("syne","Syne","syne/Syne[wght].ttf"),
 Entry("abril","Abril Fatface","abrilfatface/AbrilFatface-Regular.ttf"),Entry("cormorant","Cormorant Garamond","cormorantgaramond/CormorantGaramond[wght].ttf"),Entry("lobster","Lobster","lobster/Lobster-Regular.ttf"),Entry("poppins","Poppins","poppins/Poppins-Regular.ttf"),Entry("roboto-slab","Roboto Slab","robotoslab/RobotoSlab[wght].ttf"),Entry("anton","Anton","anton/Anton-Regular.ttf"),Entry("dancing","Dancing Script","dancingscript/DancingScript[wght].ttf"),Entry("raleway","Raleway","raleway/Raleway[wght].ttf"),
 Entry("nunito","Nunito","nunito/Nunito[wght].ttf"),Entry("lato","Lato","lato/Lato-Regular.ttf"),Entry("ubuntu","Ubuntu","ubuntu/Ubuntu-Regular.ttf"),Entry("josefin","Josefin Sans","josefinsans/JosefinSans[wght].ttf"),Entry("merriweather","Merriweather","merriweather/Merriweather[wght].ttf"),Entry("archivo","Archivo","archivo/Archivo[wght].ttf"),Entry("barlow","Barlow","barlow/Barlow-Regular.ttf"),Entry("comfortaa","Comfortaa","comfortaa/Comfortaa[wght].ttf"),
 Entry("inconsolata","Inconsolata","inconsolata/Inconsolata[wght].ttf"),Entry("karla","Karla","karla/Karla[wght].ttf"),Entry("manrope","Manrope","manrope/Manrope[wght].ttf"),Entry("outfit","Outfit","outfit/Outfit[wght].ttf"),Entry("rubik","Rubik","rubik/Rubik[wght].ttf"),Entry("work-sans","Work Sans","worksans/WorkSans[wght].ttf"),Entry("dm-serif","DM Serif Display","dmserifdisplay/DMSerifDisplay-Regular.ttf"),Entry("great-vibes","Great Vibes","greatvibes/GreatVibes-Regular.ttf"),Entry("space-mono","Space Mono","spacemono/SpaceMono-Regular.ttf"),Entry("urbanist","Urbanist","urbanist/Urbanist[wght].ttf"),Entry("archivo-black","Archivo Black","archivoblack/ArchivoBlack-Regular.ttf"))
 fun directory(c:Context)=File(c.filesDir,"fonts").apply{mkdirs()}
 fun installed(c:Context)=directory(c).listFiles()?.filter{it.extension.lowercase() in setOf("ttf","otf")}.orEmpty()
 suspend fun download(c:Context,e:Entry):File=withContext(Dispatchers.IO){val target=File(directory(c),e.id+".ttf");if(target.exists()&&target.length()>1024)return@withContext target
  val con=(URL("https://raw.githubusercontent.com/google/fonts/main/ofl/"+e.path).openConnection() as HttpURLConnection).apply{connectTimeout=15000;readTimeout=25000}
  try{check(con.responseCode in 200..299){"Font HTTP "+con.responseCode};val temp=File(target.parentFile,target.name+".part");con.inputStream.use{i->temp.outputStream().use{i.copyTo(it)}};check(temp.length()>1024);if(!temp.renameTo(target)){temp.copyTo(target,true);temp.delete()};target}finally{con.disconnect()}}
 fun import(c:Context,input:java.io.InputStream,name:String):File{val safe=name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"),"_");require(safe.endsWith(".ttf",true)||safe.endsWith(".otf",true));return File(directory(c),safe).also{f->input.use{i->f.outputStream().use(i::copyTo)}}}
 fun composeFamily(file:File)=FontFamily(Font(file))
 fun typeface(file:File)=Typeface.createFromFile(file)
}