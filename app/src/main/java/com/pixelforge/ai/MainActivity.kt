
package com.pixelforge.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF101114)
private val Panel = Color(0xFF1A1C21)
private val Panel2 = Color(0xFF252830)
private val Accent = Color(0xFFB7A2FF)
private val Muted = Color(0xFF969AA5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PixelForgeApp()
        }
    }
}

@Composable
fun PixelForgeApp() {
    var selected by remember { mutableStateOf("Home") }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Accent,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(
                    containerColor = Panel,
                    contentColor = Color.White
                ) {
                    listOf(
                        Triple("Home", Icons.Default.Home, "Home"),
                        Triple("Create", Icons.Default.AddCircleOutline, "Create"),
                        Triple("Projects", Icons.Default.FolderOpen, "Projects"),
                        Triple("AI Studio", Icons.Default.AutoAwesome, "AI Studio")
                    ).forEach { (label, icon, route) ->
                        NavigationBarItem(
                            selected = selected == route,
                            onClick = { selected = route },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selected) {
                "Create" -> EditorScreen(Modifier.padding(padding))

                "Projects" -> PlaceholderScreen(
                    "Your projects",
                    "Saved editable designs will appear here.",
                    Modifier.padding(padding)
                )

                "AI Studio" -> PlaceholderScreen(
                    "AI Studio",
                    "On-device background removal and enhancement models will be connected here.",
                    Modifier.padding(padding)
                )

                else -> HomeScreen(
                    modifier = Modifier.padding(padding),
                    onCreate = { selected = "Create" }
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onCreate: () -> Unit
) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(22.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "PIXELFORGE",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Text(
                    "Create something\nremarkable.",
                    fontSize = 30.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                Modifier
                    .size(44.dp)
                    .background(Panel2, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AccountCircle,
                    contentDescription = "Account",
                    tint = Color.White
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        Surface(
            onClick = onCreate,
            color = Accent,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, null, tint = Ink)
                Spacer(Modifier.width(10.dp))

                Text(
                    "Create a design",
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.ArrowForward, null, tint = Ink)
            }
        }

        Spacer(Modifier.height(28.dp))

        Text(
            "Start with a format",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(12.dp))

        val formats = listOf(
            "Poster" to "A3 · A4 · Custom",
            "Social" to "Post · Story · Cover",
            "Invitation" to "Birthday · Events",
            "Print" to "Flyer · Card · Brochure"
        )

        formats.chunked(2).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                row.forEach { (name, detail) ->
                    Surface(
                        color = Panel,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 10.dp)
                    ) {
                        Column(Modifier.padding(15.dp)) {
                            Icon(
                                formatIcon(name),
                                contentDescription = name,
                                tint = Accent,
                                modifier = Modifier.size(22.dp)
                            )

                            Spacer(Modifier.height(14.dp))
                            Text(name, fontWeight = FontWeight.SemiBold)
                            Text(detail, color = Muted, fontSize = 11.sp)
                        }
                    }
                }

                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            "Design tools",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(12.dp))

        val tools = listOf(
            "Layers",
            "Typography",
            "Color",
            "Images",
            "Elements",
            "AI"
        )

        val icons = listOf(
            Icons.Default.Layers,
            Icons.Default.TextFields,
            Icons.Default.Palette,
            Icons.Default.Image,
            Icons.Default.Category,
            Icons.Default.AutoAwesome
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            items(tools.size) { i ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(66.dp)
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .background(
                                Panel2,
                                RoundedCornerShape(15.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icons[i],
                            contentDescription = tools[i],
                            tint = Color.White
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        tools[i],
                        color = Muted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

private fun formatIcon(name: String): ImageVector =
    when (name) {
        "Poster" -> Icons.Default.CropPortrait
        "Social" -> Icons.Default.GridView
        "Invitation" -> Icons.Default.Celebration
        else -> Icons.Default.Print
    }

@Composable
fun EditorScreen(modifier: Modifier = Modifier) {
    var tab by remember { mutableStateOf("Design") }

    Column(modifier.fillMaxSize()) {

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ArrowBack, null, tint = Color.White)

            Spacer(Modifier.width(14.dp))

            Column(Modifier.weight(1f)) {
                Text("Untitled design", fontWeight = FontWeight.SemiBold)
                Text("1080 × 1350 px", color = Muted, fontSize = 11.sp)
            }

            Icon(Icons.Default.Undo, null, tint = Color.White)
            Spacer(Modifier.width(16.dp))
            Icon(Icons.Default.Redo, null, tint = Color.White)
            Spacer(Modifier.width(16.dp))
            Icon(Icons.Default.IosShare, null, tint = Accent)
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0B0C0E))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 5f)
                    .background(
                        Color(0xFFE9E2D6),
                        RoundedCornerShape(2.dp)
                    )
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "YOUR DESIGN",
                        color = Color(0xFF252525),
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Add photos, text and elements",
                        color = Color(0xFF555555),
                        fontSize = 10.sp
                    )
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                "Design",
                "Text",
                "Images",
                "Elements",
                "Layers"
            ).forEach { item ->

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { tab = item }
                        .padding(5.dp)
                ) {
                    Icon(
                        when (item) {
                            "Design" -> Icons.Default.Dashboard
                            "Text" -> Icons.Default.TextFields
                            "Images" -> Icons.Default.Image
                            "Elements" -> Icons.Default.Category
                            else -> Icons.Default.Layers
                        },
                        contentDescription = item,
                        tint = if (tab == item) Accent else Muted
                    )

                    Text(
                        item,
                        color = if (tab == item) Accent else Muted,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Surface(
            color = Panel,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(tab, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))

                when (tab) {
                    "Text" -> Text(
                        "Add heading · Add subheading · Add body text",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    "Images" -> Text(
                        "Import from device · Search online images",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    "Elements" -> Text(
                        "Shapes · Lines · Stickers · Frames",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    "Layers" -> Text(
                        "Layer stack · Reorder · Hide · Lock",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    else -> Text(
                        "Templates · Canvas size · Background",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun PlaceholderScreen(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxSize()
            .padding(22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))
        Text(description, color = Muted)
    }
}
