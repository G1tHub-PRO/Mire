package fr.celian.mire.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.celian.mire.ai.AdvisorException
import fr.celian.mire.ai.FramingAdvisor
import fr.celian.mire.ai.FramingSuggestion
import fr.celian.mire.guide.Anchor
import fr.celian.mire.guide.Hint
import fr.celian.mire.guide.Lens
import fr.celian.mire.guide.boxFromDrag
import fr.celian.mire.guide.guide
import fr.celian.mire.guide.project
import fr.celian.mire.guide.rollDegrees
import fr.celian.mire.settings.AppSettings
import fr.celian.mire.storage.PhotoStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

@Composable
fun CameraScreen(
    settings: AppSettings,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onPhotoTaken: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setResolutionSelector(ratio43())
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var lens by remember { mutableStateOf(Lens.DEFAULT) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }

    val tracker = remember { OrientationTracker(context) }
    DisposableEffect(tracker) {
        tracker.start()
        onDispose { tracker.stop() }
    }
    val rotation by tracker.rotation.collectAsStateWithLifecycle()

    var anchor by remember { mutableStateOf<Anchor?>(null) }
    var suggestion by remember { mutableStateOf<FramingSuggestion?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var drawMode by remember { mutableStateOf(false) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    var flash by remember { mutableStateOf(false) }

    LaunchedEffect(lifecycleOwner) {
        val cameraProvider = context.cameraProvider()
        provider = cameraProvider
        val preview = Preview.Builder().setResolutionSelector(ratio43()).build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        cameraProvider.unbindAll()
        try {
            val bound = cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            camera = bound
            lens = readLens(bound)
        } catch (e: Exception) {
            message = "Caméra indisponible : ${e.message}"
        }
    }
    // Release the camera when leaving this screen, not only when the app closes.
    DisposableEffect(Unit) {
        onDispose { provider?.unbindAll() }
    }

    DisposableEffect(camera, lifecycleOwner) {
        val cam = camera
        val observer = Observer<ZoomState> {
            zoom = it.zoomRatio
            minZoom = it.minZoomRatio
            maxZoom = it.maxZoomRatio
        }
        cam?.cameraInfo?.zoomState?.observe(lifecycleOwner, observer)
        onDispose { cam?.cameraInfo?.zoomState?.removeObserver(observer) }
    }

    val roll = rollDegrees(rotation)
    val box = anchor?.let { project(it, rotation, zoom, lens) }
    val state = anchor?.let { guide(box, zoom, it.targetZoom, maxZoom, roll) }

    LaunchedEffect(state?.aligned) {
        if (state?.aligned == true) {
            val effect = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
            view.performHapticFeedback(effect)
        }
    }
    LaunchedEffect(flash) {
        if (flash) { delay(120); flash = false }
    }

    val currentZoom by rememberUpdatedState(zoom)
    val zoomRange by rememberUpdatedState(minZoom..maxZoom)
    val currentCamera by rememberUpdatedState(camera)
    val currentRotation by rememberUpdatedState(rotation)

    fun scan() {
        val bitmap = previewView.bitmap
        if (bitmap == null) {
            message = "Le viseur n'est pas prêt, réessaie."
            return
        }
        val rotationAtScan = rotation.copyOf()
        val zoomAtScan = zoom
        scanning = true
        message = null
        scope.launch {
            try {
                val result = FramingAdvisor(settings.apiKey, settings.model).suggest(bitmap)
                suggestion = result
                anchor = Anchor(result.box, rotationAtScan, zoomAtScan)
            } catch (e: AdvisorException) {
                message = e.message
            } catch (e: Exception) {
                message = "Scan impossible : ${e.message}"
            } finally {
                scanning = false
            }
        }
    }

    fun shoot() {
        if (capturing) return
        capturing = true
        flash = true
        val options = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            PhotoStore.newPhotoValues("Mire"),
        ).build()
        imageCapture.takePicture(options, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                capturing = false
                output.savedUri?.let(onPhotoTaken) ?: run { message = "Photo enregistrée dans la galerie." }
            }

            override fun onError(exception: ImageCaptureException) {
                capturing = false
                message = "Photo ratée : ${exception.message}"
            }
        })
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenGallery) { Icon(Icons.Outlined.PhotoLibrary, "Galerie", tint = Color.White) }
            Text(
                "Mire",
                Modifier.weight(1f),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, "Réglages", tint = Color.White) }
        }

        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            val draft = dragStart?.let { s -> dragEnd?.let { e -> s to e } }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(drawMode) {
                        if (drawMode) {
                            detectDragGestures(
                                onDragStart = { dragStart = it; dragEnd = it },
                                onDrag = { change, _ -> dragEnd = change.position },
                                onDragEnd = {
                                    val s = dragStart
                                    val e = dragEnd
                                    if (s != null && e != null) {
                                        val frame = boxFromDrag(
                                            s.x / size.width, s.y / size.height,
                                            e.x / size.width, e.y / size.height,
                                        )
                                        suggestion = null
                                        anchor = Anchor(frame, currentRotation.copyOf(), currentZoom)
                                        message = "Ton cadre est posé : suis les indications."
                                    }
                                    dragStart = null
                                    dragEnd = null
                                    drawMode = false
                                },
                                onDragCancel = { dragStart = null; dragEnd = null },
                            )
                        } else {
                            detectTransformGestures { _, _, zoomChange, _ ->
                                val range = zoomRange
                                currentCamera?.cameraControl?.setZoomRatio(
                                    (currentZoom * zoomChange).coerceIn(range.start, range.endInclusive)
                                )
                            }
                        }
                    }
            ) {
                val draftBox = draft?.let { (s, e) ->
                    boxFromDrag(s.x / size.width, s.y / size.height, e.x / size.width, e.y / size.height)
                }
                drawGuides(box, state, roll, draftBox)
            }
            if (flash) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.7f)))
            Text(
                "×" + String.format(Locale.FRANCE, "%.1f", zoom),
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable { camera?.cameraControl?.setZoomRatio(1f.coerceIn(minZoom, maxZoom)) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = Color.White,
                fontSize = 13.sp,
            )
            if (drawMode) {
                Text(
                    "Dessine ton cadre au doigt",
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Amber)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    color = Color.Black,
                    fontSize = 13.sp,
                )
            }
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (state != null) {
                    Text(
                        hintText(state.hint, state.zoomGoal),
                        color = if (state.aligned) ReadyGreen else Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
                suggestion?.let { s ->
                    val header = listOfNotNull(
                        s.subject.takeIf { it.isNotBlank() },
                        s.score?.let { "cadrage actuel $it/10" },
                    ).joinToString(" · ")
                    if (header.isNotEmpty()) Text(header, color = Amber, fontSize = 13.sp, textAlign = TextAlign.Center)
                    if (s.tip.isNotBlank()) Text(s.tip, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                message?.let {
                    Text(it, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                if (anchor != null && !tracker.available) {
                    Text("Pas de capteur de mouvement : le cadre ne suit pas tes gestes.", color = Amber, fontSize = 12.sp)
                }
            }

            if (anchor != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val goal = state?.zoomGoal ?: 1f
                    AssistChip(
                        onClick = { camera?.cameraControl?.setZoomRatio(goal.coerceIn(minZoom, maxZoom)) },
                        label = { Text("Zoom auto ×" + String.format(Locale.FRANCE, "%.1f", goal)) },
                    )
                    AssistChip(
                        onClick = { anchor = null; suggestion = null; message = null },
                        label = { Text("Effacer") },
                        leadingIcon = { Icon(Icons.Filled.Close, null, Modifier.size(16.dp)) },
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = { drawMode = !drawMode },
                    modifier = Modifier.size(56.dp),
                    colors = if (drawMode) IconButtonDefaults.filledTonalIconButtonColors(containerColor = Amber) else IconButtonDefaults.filledTonalIconButtonColors(),
                ) { Icon(Icons.Filled.Crop, "Dessiner un cadre") }

                Box(
                    Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(if (state?.aligned == true) ReadyGreen else Color.White)
                        .clickable(enabled = !capturing) { shoot() }
                )

                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    if (scanning) {
                        CircularProgressIndicator(Modifier.size(40.dp), color = Amber)
                    } else {
                        FilledTonalIconButton(onClick = { scan() }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Filled.AutoAwesome, "Scanner la scène")
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Text("Dessiner", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.width(72.dp), textAlign = TextAlign.Center)
                Spacer(Modifier.width(78.dp))
                Text("Scan", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.width(72.dp), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun hintText(hint: Hint, zoomGoal: Float): String {
    val z = String.format(Locale.FRANCE, "%.1f", zoomGoal)
    return when (hint) {
        Hint.LOST -> "Reviens vers la scène scannée"
        Hint.TURN_LEFT -> "← Tourne-toi vers la gauche"
        Hint.TURN_RIGHT -> "Tourne-toi vers la droite →"
        Hint.TILT_UP -> "↑ Lève un peu le téléphone"
        Hint.TILT_DOWN -> "↓ Baisse un peu le téléphone"
        Hint.ZOOM_IN -> "Zoome jusqu'à ×$z"
        Hint.ZOOM_OUT -> "Dézoome jusqu'à ×$z"
        Hint.GET_CLOSER -> "Rapproche-toi du sujet"
        Hint.LEVEL -> "Redresse le téléphone"
        Hint.READY -> "Parfait, déclenche !"
    }
}

private fun ratio43(): ResolutionSelector = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
    .build()

private suspend fun Context.cameraProvider(): ProcessCameraProvider = suspendCancellableCoroutine { cont ->
    val future = ProcessCameraProvider.getInstance(this)
    future.addListener({ cont.resume(future.get()) }, ContextCompat.getMainExecutor(this))
}

@OptIn(ExperimentalCamera2Interop::class)
private fun readLens(camera: Camera): Lens = try {
    val info = Camera2CameraInfo.from(camera.cameraInfo)
    val sensor = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
    val focal = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
    if (sensor != null && focal != null) Lens.fromSensor(sensor.width, sensor.height, focal) else Lens.DEFAULT
} catch (e: Exception) {
    Lens.DEFAULT
}
