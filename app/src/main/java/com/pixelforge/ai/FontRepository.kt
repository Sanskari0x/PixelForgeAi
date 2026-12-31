package com.pixelforge.ai

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Curated Google Fonts downloaded once into private app storage for offline reuse. */
object FontRepository {
    data class CatalogFont(val id: String, val displayName: String, val relativePath: String)

    val catalog: List<CatalogFont> = listOf(
        CatalogFont("playfair", "Playfair Display", "playfairdisplay/PlayfairDisplay[wght].ttf"),
        CatalogFont("bebas", "Bebas Neue", "bebasneue/BebasNeue-Regular.ttf"),
        CatalogFont("montserrat", "Montserrat", "montserrat/Montserrat[wght].ttf"),
        CatalogFont("cinzel", "Cinzel", "cinzel/Cinzel[wght].ttf"),
        CatalogFont("oswald", "Oswald", "oswald/Oswald[wght].ttf"),
        CatalogFont("pacifico", "Pacifico", "pacifico/Pacifico-Regular.ttf"),
        CatalogFont("spacegrotesk", "Space Grotesk", "spacegrotesk/SpaceGrotesk[wght].ttf"),
        CatalogFont("syne", "Syne", "syne/Syne[wght].ttf"),
        CatalogFont("abril", "Abril Fatface", "abrilfatface/AbrilFatface-Regular.ttf"),
        CatalogFont("cormorant", "Cormorant Garamond", "cormorantgaramond/CormorantGaramond[wght].ttf"),
        CatalogFont("lobster", "Lobster", "lobster/Lobster-Regular.ttf"),
        CatalogFont("poppins", "Poppins", "poppins/Poppins-Regular.ttf"),
        CatalogFont("robotoslab", "Roboto Slab", "robotoslab/RobotoSlab[wght].ttf"),
        CatalogFont("anton", "Anton", "anton/Anton-Regular.ttf"),
        CatalogFont("dancing", "Dancing Script", "dancingscript/DancingScript[wght].ttf"),
        CatalogFont("raleway", "Raleway", "raleway/Raleway[wght].ttf"),
        CatalogFont("nunito", "Nunito", "nunito/Nunito[wght].ttf"),
        CatalogFont("lato", "Lato", "lato/Lato-Regular.ttf"),
        CatalogFont("ubuntu", "Ubuntu", "ubuntu/Ubuntu-Regular.ttf"),
        CatalogFont("josefin", "Josefin Sans", "josefinsans/JosefinSans[wght].ttf"),
        CatalogFont("merriweather", "Merriweather", "merriweather/Merriweather[wght].ttf"),
        CatalogFont("archivo", "Archivo", "archivo/Archivo[wght].ttf"),
        CatalogFont("barlow", "Barlow", "barlow/Barlow-Regular.ttf"),
        CatalogFont("comfortaa", "Comfortaa", "comfortaa/Comfortaa[wght].ttf"),
        CatalogFont("inconsolata", "Inconsolata", "inconsolata/Inconsolata[wght].ttf"),
        CatalogFont("karla", "Karla", "karla/Karla[wght].ttf"),
        CatalogFont("manrope", "Manrope", "manrope/Manrope[wght].ttf"),
        CatalogFont("outfit", "Outfit", "outfit/Outfit[wght].ttf"),
        CatalogFont("rubik", "Rubik", "rubik/Rubik[wght].ttf"),
        CatalogFont("work", "Work Sans", "worksans/WorkSans[wght].ttf"),
        CatalogFont("dmserif", "DM Serif Display", "dmserifdisplay/DMSerifDisplay-Regular.ttf"),
        CatalogFont("greatvibes", "Great Vibes", "greatvibes/GreatVibes-Regular.ttf"),
        CatalogFont("spacemono", "Space Mono", "spacemono/SpaceMono-Regular.ttf"),
        CatalogFont("urbanist", "Urbanist", "urbanist/Urbanist[wght].ttf"),
        CatalogFont("archivoblack", "Archivo Black", "archivoblack/ArchivoBlack-Regular.ttf")
    )

    fun installedFonts(context: Context): List<File> =
        fontsDirectory(context).listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in setOf("ttf", "otf") }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()

    suspend fun download(context: Context, font: CatalogFont): File = withContext(Dispatchers.IO) {
        val directory = fontsDirectory(context)
        if (!directory.exists()) directory.mkdirs()
        val safeName = font.id.replace(Regex("[^A-Za-z0-9_-]"), "") + ".ttf"
        val destination = File(directory, safeName)
        if (destination.exists() && destination.length() > 1024L) return@withContext destination
        val url = URL("https://raw.githubusercontent.com/google/fonts/main/ofl/${font.relativePath}")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "PixelForge-Android")
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) { "Font download failed (${connection.responseCode})" }
            val temporary = File(directory, "$safeName.part")
            connection.inputStream.use { input -> temporary.outputStream().use { output -> input.copyTo(output) } }
            check(temporary.length() > 1024L) { "Downloaded font file is invalid" }
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                temporary.delete()
            }
            destination
        } finally {
            connection.disconnect()
        }
    }

    private fun fontsDirectory(context: Context): File = File(context.filesDir, "fonts")
}
