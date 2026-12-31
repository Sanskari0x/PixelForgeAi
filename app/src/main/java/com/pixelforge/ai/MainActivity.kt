
package com.pixelforge.ai

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Ink = Color(0xFF101114)
private val Panel = Color(0xFF1A1C21)
private val Panel2 = Color(0xFF252830)
private val Accent = Color(0xFFB7A2FF)
private val Muted = Color(0xFF969AA5)

data class EditorLayer(
    val id: Int,
    val name: String,
    val type: String,
    val text: String = "",
    val color: Color = Color(0xFF292929),
    val imageUri: Uri? = null,
    val visible: Boolean = true
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PixelForgeApp() }
    }
}

@Composable
fun PixelForgeApp() {
    var selected by remember { mutableStateOf("Home") }
    var posterSourceUri by remember { mutableStateOf<Uri?>(null) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Accent
        )
    ) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                // Editor screens own their compact tool dock; keep app navigation on browsing screens.
                if (selected != "Create" && selected != "Photo Lab") NavigationBar(containerColor = Panel) {
                    val destinations = listOf(
                        Triple("Home", Icons.Default.Home, "Home"),
                        Triple("Create", Icons.Default.AddCircleOutline, "Create"),
                        Triple("Projects", Icons.Default.FolderOpen, "Projects"),
                        Triple("AI Studio", Icons.Default.AutoAwesome, "AI Studio"),
                        Triple("Photo Lab", Icons.Default.Tune, "Photo Lab")
                    )

                    destinations.forEach { (label, icon, route) ->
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
                "Create" -> DesignWorkspaceScreen(
                    Modifier.fillMaxSize(),
                    onBack = { selected = "Home" },
                    initialImageUri = posterSourceUri,
                    onInitialImageConsumed = { posterSourceUri = null }
                )

                "Projects" -> PlaceholderScreen(
                    "Your projects",
                    "Your saved projects will appear here.",
                    Modifier.padding(padding)
                )

                "AI Studio" -> PlaceholderScreen(
                    "AI Studio",
                    "AI editing tools will be added here.",
                    Modifier.padding(padding)
                )

                "Photo Lab" -> PhotoLabScreen(
                    Modifier.fillMaxSize(),
                    onBack = { selected = "Home" },
                    onSendToPoster = { uri -> posterSourceUri = uri; selected = "Create" }
                )

                else -> HomeScreen(
                    Modifier.padding(padding),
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
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Spacer(Modifier.height(22.dp))

        Text("PIXELFORGE", color = Muted, fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

        Text("Create something\nremarkable.",
            fontSize = 30.sp, lineHeight = 35.sp,
            fontWeight = FontWeight.SemiBold)

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = onCreate,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent)
        ) {
            Icon(Icons.Default.Add, null, tint = Ink)
            Spacer(Modifier.width(8.dp))
            Text("Create a design", color = Ink)
        }

        Spacer(Modifier.height(25.dp))
        Text("Start creating", fontSize = 19.sp, fontWeight = FontWeight.Bold)

        listOf("Poster", "Social media", "Invitation", "Print design").forEach {
            Card(
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Row(
                    Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Dashboard, null, tint = Accent)
                    Spacer(Modifier.width(14.dp))
                    Text(it, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.ArrowForward, null, tint = Muted)
                }
            }
        }
    }
}

@Composable
fun EditorScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val layers = remember {
        mutableStateListOf<EditorLayer>()
    }

    val undoStack = remember {
        mutableStateListOf<List<EditorLayer>>()
    }

    val redoStack = remember {
        mutableStateListOf<List<EditorLayer>>()
    }

    var nextId by remember { mutableIntStateOf(1) }
    var selectedId by remember { mutableIntStateOf(-1) }
    var tab by remember { mutableStateOf("Design") }
    var background by remember { mutableStateOf(Color(0xFFE9E2D6)) }
    var showTextDialog by remember { mutableStateOf(false) }
    var showSizeDialog by remember { mutableStateOf(false) }
    var textValue by remember { mutableStateOf("") }
    var canvasSize by remember { mutableStateOf("1080 × 1350 px") }

    val selectedLayer = layers.find { it.id == selectedId }

    fun saveHistory() {
        undoStack.add(layers.toList())
        if (undoStack.size > 30) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun addLayer(layer: EditorLayer) {
        saveHistory()
        layers.add(layer)
        selectedId = layer.id
        nextId++
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(layers.toList())
            val previous = undoStack.removeAt(undoStack.lastIndex)
            layers.clear()
            layers.addAll(previous)
            selectedId = layers.lastOrNull()?.id ?: -1
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(layers.toList())
            val next = redoStack.removeAt(redoStack.lastIndex)
            layers.clear()
            layers.addAll(next)
            selectedId = layers.lastOrNull()?.id ?: -1
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            addLayer(
                EditorLayer(
                    id = nextId,
                    name = "Image $nextId",
                    type = "Image",
                    imageUri = uri
                )
            )
        }
    }

    Column(modifier.fillMaxSize()) {

        // EDITOR HEADER

        Row(
            Modifier.fillMaxWidth().background(Panel).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, "Back")
            }

            Column(Modifier.weight(1f)) {
                Text("Untitled design", fontWeight = FontWeight.Bold)
                Text(canvasSize, color = Muted, fontSize = 11.sp)
            }

            IconButton(onClick = { undo() }) {
                Icon(Icons.Default.Undo, "Undo")
            }

            IconButton(onClick = { redo() }) {
                Icon(Icons.Default.Redo, "Redo")
            }

            IconButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "PixelForge AI project: Untitled design"
                    )
                }
                context.startActivity(
                    Intent.createChooser(intent, "Share project")
                )
            }) {
                Icon(Icons.Default.IosShare, "Share", tint = Accent)
            }
        }

        // CANVAS

        Box(
            Modifier.weight(1f).fillMaxWidth()
                .background(Color(0xFF0B0C0E))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                Modifier.fillMaxWidth()
                    .aspectRatio(
                        if (canvasSize.startsWith("1080 × 1080")) 1f
                        else if (canvasSize.startsWith("1920 × 1080")) 16f / 9f
                        else 4f / 5f
                    )
                    .background(background, RoundedCornerShape(3.dp))
            ) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        layers.filter { it.visible }.forEach { layer ->
                            when (layer.type) {
                                "Text" -> Text(
                                    layer.text,
                                    color = layer.color,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .clickable { selectedId = layer.id }
                                        .padding(4.dp)
                                )

                                "Shape" -> Box(
                                    Modifier
                                        .size(75.dp)
                                        .background(
                                            layer.color,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            selectedId = layer.id
                                        }
                                )

                                "Image" -> {
                                    ImageLayerPreview(
                                        uri = layer.imageUri,
                                        onClick = {
                                            selectedId = layer.id
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        if (layers.none { it.visible }) {
                            Text(
                                "YOUR DESIGN",
                                color = Color.DarkGray,
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                "Add photos, text and elements",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // TOOL NAVIGATION

        Row(
            Modifier.fillMaxWidth().background(Panel)
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                "Design", "Text", "Images", "Elements", "Layers"
            ).forEach { item ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(70.dp)
                        .clickable { tab = item }
                        .padding(7.dp)
                ) {
                    Icon(
                        when (item) {
                            "Design" -> Icons.Default.Dashboard
                            "Text" -> Icons.Default.TextFields
                            "Images" -> Icons.Default.Image
                            "Elements" -> Icons.Default.Category
                            else -> Icons.Default.Layers
                        },
                        null,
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

        // TOOL PANEL

        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 150.dp, max = 250.dp)
                .background(Panel)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(tab, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(12.dp))

            when (tab) {

                "Design" -> {
                    Button(
                        onClick = { showSizeDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Panel2
                        )
                    ) {
                        Icon(Icons.Default.AspectRatio, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Canvas size")
                    }

                    Text("Background color", color = Muted)
                    Spacer(Modifier.height(8.dp))

                    ColorOptions { color ->
                        background = color
                    }
                }

                "Text" -> {
                    Button(
                        onClick = {
                            textValue = ""
                            showTextDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent
                        )
                    ) {
                        Icon(Icons.Default.Add, null, tint = Ink)
                        Text("Add text", color = Ink)
                    }

                    if (selectedLayer?.type == "Text") {
                        Button(
                            onClick = {
                                textValue = selectedLayer.text
                                showTextDialog = true
                            }
                        ) {
                            Text("Edit selected text")
                        }
                    }

                    Text(
                        "Select a text layer to edit it.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }

                "Images" -> {
                    Button(
                        onClick = { imagePicker.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent
                        )
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, tint = Ink)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose image", color = Ink)
                    }

                    Text(
                        "Select a photo from your device gallery.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }

                "Elements" -> {
                    Button(
                        onClick = {
                            addLayer(
                                EditorLayer(
                                    id = nextId,
                                    name = "Rectangle $nextId",
                                    type = "Shape",
                                    color = Accent
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Default.CropSquare, null)
                        Text("Add rectangle")
                    }

                    Text("Shape color", color = Muted)
                    ColorOptions { color ->
                        val index = layers.indexOfFirst {
                            it.id == selectedId
                        }
                        if (index >= 0 && layers[index].type == "Shape") {
                            saveHistory()
                            layers[index] = layers[index].copy(color = color)
                        }
                    }
                }

                "Layers" -> {
                    if (layers.isEmpty()) {
                        Text("No layers yet. Add text, images or shapes.",
                            color = Muted)
                    }

                    layers.forEach { layer ->
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(
                                    if (selectedId == layer.id)
                                        Panel2 else Ink,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedId = layer.id }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                when (layer.type) {
                                    "Text" -> Icons.Default.TextFields
                                    "Image" -> Icons.Default.Image
                                    else -> Icons.Default.CropSquare
                                },
                                null,
                                tint = Accent
                            )

                            Spacer(Modifier.width(8.dp))
                            Text(layer.name, modifier = Modifier.weight(1f),
                                fontSize = 12.sp)

                            IconButton(onClick = {
                                val i = layers.indexOfFirst {
                                    it.id == layer.id
                                }
                                if (i >= 0) {
                                    saveHistory()
                                    layers[i] = layers[i].copy(
                                        visible = !layers[i].visible
                                    )
                                }
                            }) {
                                Icon(
                                    if (layer.visible)
                                        Icons.Default.Visibility
                                    else Icons.Default.VisibilityOff,
                                    "Toggle visibility"
                                )
                            }

                            IconButton(onClick = {
                                val i = layers.indexOfFirst {
                                    it.id == layer.id
                                }
                                if (i > 0) {
                                    saveHistory()
                                    val current = layers.removeAt(i)
                                    layers.add(i - 1, current)
                                }
                            }) {
                                Icon(Icons.Default.ArrowUpward, "Move up")
                            }

                            IconButton(onClick = {
                                val i = layers.indexOfFirst {
                                    it.id == layer.id
                                }
                                if (i >= 0) {
                                    saveHistory()
                                    layers.removeAt(i)
                                    if (selectedId == layer.id) {
                                        selectedId = -1
                                    }
                                }
                            }) {
                                Icon(Icons.Default.Delete, "Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    // TEXT EDITOR DIALOG

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Text editor") },
            text = {
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    label = { Text("Enter your text") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (textValue.isNotBlank()) {
                        val existing = layers.indexOfFirst {
                            it.id == selectedId && it.type == "Text"
                        }

                        if (existing >= 0 && tab == "Text") {
                            saveHistory()
                            layers[existing] =
                                layers[existing].copy(text = textValue)
                        } else {
                            addLayer(
                                EditorLayer(
                                    id = nextId,
                                    name = "Text $nextId",
                                    type = "Text",
                                    text = textValue
                                )
                            )
                        }
                    }
                    showTextDialog = false
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTextDialog = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    // CANVAS SIZE DIALOG

    if (showSizeDialog) {
        AlertDialog(
            onDismissRequest = { showSizeDialog = false },
            title = { Text("Canvas size") },
            text = {
                Column {
                    listOf(
                        "1080 × 1350 px",
                        "1080 × 1080 px",
                        "1920 × 1080 px",
                        "720 × 1280 px"
                    ).forEach { size ->
                        TextButton(
                            onClick = {
                                canvasSize = size
                                showSizeDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(size)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSizeDialog = false
                }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
fun ColorOptions(onSelect: (Color) -> Unit) {
    val colors = listOf(
        Color.White,
        Color.Black,
        Color(0xFFB7A2FF),
        Color(0xFFFF8B8B),
        Color(0xFF80CFA9),
        Color(0xFF80B9FF),
        Color(0xFFFFD166),
        Color(0xFFE9E2D6)
    )

    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        colors.forEach { color ->
            Box(
                Modifier.size(34.dp)
                    .background(color, CircleShape)
                    .border(1.dp, Muted, CircleShape)
                    .clickable { onSelect(color) }
            )
        }
    }
}

@Composable
fun ImageLayerPreview(
    uri: Uri?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var bitmap by remember(uri) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }

    LaunchedEffect(uri) {
        if (uri != null) {
            bitmap = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Imported image",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .heightIn(max = 220.dp)
                .clickable { onClick() }
        )
    } else {
        Text("Loading image...", color = Color.Gray)
    }
}

@Composable
fun PlaceholderScreen(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().padding(22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(description, color = Muted)
    }
}
