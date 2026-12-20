package fr.celian.mire.edit

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.celian.mire.storage.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private val Accent = Color(0xFFF2C14E)
private const val PREVIEW_SIDE = 1600
private const val EXPORT_SIDE = 3200

@Composable
fun EditorScreen(uri: Uri, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var rendered by remember { mutableStateOf<Bitmap?>(null) }
    var thumbnails by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var params by remember { mutableStateOf(EditParams()) }
    var tab by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var savedUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uri) {
        try {
            val photo = withContext(Dispatchers.IO) { PhotoStore.load(context, uri, PREVIEW_SIDE) }
            source = photo
            thumbnails = withContext(Dispatchers.Default) {
                val small = scaleDown(photo, 220)
                LOOKS.indices.map { Renderer.render(small, EditParams(look = it)) }
            }
        } catch (e: Exception) {
            error = "Impossible d'ouvrir la photo : ${e.message}"
        }
    }

    LaunchedEffect(source, params) {
        val photo = source ?: return@LaunchedEffect
        delay(40) // let sliders settle before redrawing
        rendered = withContext(Dispatchers.Default) { Renderer.render(photo, params) }
        savedUri = null
    }

    fun save() {
        saving = true
        scope.launch {
            try {
                val uriOut = withContext(Dispatchers.Default) {
                    val full = PhotoStore.load(context, uri, EXPORT_SIDE)
                    val out = Renderer.render(full, params)
                    PhotoStore.saveJpeg(context, out, "Mire_edit")
                }
                savedUri = uriOut
                Toast.makeText(context, "Enregistrée dans Galerie › Mire", Toast.LENGTH_SHORT).show()
            } catch (e: Throwable) {
                Toast.makeText(context, "Échec de l'enregistrement : ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                saving = false
            }
        }
    }

    fun share(target: Uri) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, target)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Partager"))
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", tint = Color.White) }
            Text("Retouche", Modifier.weight(1f), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            savedUri?.let { saved ->
                IconButton(onClick = { share(saved) }) { Icon(Icons.Filled.Share, "Partager", tint = Color.White) }
            }
            if (saving) {
                CircularProgressIndicator(Modifier.size(28.dp).padding(end = 8.dp), color = Accent)
            } else {
                TextButton(onClick = { save() }, enabled = rendered != null) {
                    Text(if (savedUri != null) "Enregistrée ✓" else "Enregistrer", color = Accent)
                }
            }
        }

        Box(Modifier.fillMaxWidth().weight(1f).padding(12.dp), contentAlignment = Alignment.Center) {
            val image = rendered
            when {
                error != null -> Text(error.orEmpty(), color = Color.White)
                image != null -> Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "Photo retouchée",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
                else -> CircularProgressIndicator(color = Accent)
            }
        }

        TabRow(selectedTabIndex = tab, containerColor = Color.Black, contentColor = Accent) {
            listOf("Films", "Réglages", "Cadres").forEachIndexed { i, title ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
            }
        }

        Box(Modifier.fillMaxWidth().height(190.dp)) {
            when (tab) {
                0 -> LooksTab(thumbnails, params) { params = it }
                1 -> AdjustTab(params) { params = it }
                else -> FramesTab(params) { params = it }
            }
        }
    }
}

@Composable
private fun LooksTab(thumbnails: List<Bitmap>, params: EditParams, onChange: (EditParams) -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(LOOKS) { i, look ->
                val selected = params.look == i
                Column(
                    Modifier.width(68.dp).clickable { onChange(params.copy(look = i)) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        Modifier
                            .size(68.dp, 88.dp)
                            .clip(shape)
                            .background(Color.DarkGray)
                            .border(if (selected) 2.dp else 0.dp, if (selected) Accent else Color.Transparent, shape)
                    ) {
                        thumbnails.getOrNull(i)?.let {
                            Image(it.asImageBitmap(), look.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    Text(look.name, color = if (selected) Accent else Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        if (params.look != 0) {
            LabeledSlider("Intensité", params.intensity, 0f..1f) { onChange(params.copy(intensity = it)) }
        }
    }
}

@Composable
private fun AdjustTab(params: EditParams, onChange: (EditParams) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
        LabeledSlider("Lumière", params.exposure, -1f..1f) { onChange(params.copy(exposure = it)) }
        LabeledSlider("Contraste", params.contrast, 0.6f..1.4f) { onChange(params.copy(contrast = it)) }
        LabeledSlider("Saturation", params.saturation, 0f..2f) { onChange(params.copy(saturation = it)) }
        LabeledSlider("Chaleur", params.warmth, -1f..1f) { onChange(params.copy(warmth = it)) }
        TextButton(
            onClick = { onChange(params.copy(exposure = 0f, contrast = 1f, saturation = 1f, warmth = 0f)) },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text("Réinitialiser", color = Accent) }
    }
}

@Composable
private fun FramesTab(params: EditParams, onChange: (EditParams) -> Unit) {
    LazyRow(
        Modifier.padding(top = 16.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(FrameStyle.entries.toList()) { _, style ->
            FilterChip(
                selected = params.frame == style,
                onClick = { onChange(params.copy(frame = style)) },
                label = { Text(style.label) },
            )
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.width(84.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}

private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
    val scale = maxSide.toFloat() / max(bitmap.width, bitmap.height)
    if (scale >= 1f) return bitmap
    return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
}
