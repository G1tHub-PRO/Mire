package fr.celian.mire

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import fr.celian.mire.camera.CameraScreen
import fr.celian.mire.edit.EditorScreen
import fr.celian.mire.gallery.GalleryScreen
import fr.celian.mire.settings.AppSettings
import fr.celian.mire.settings.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = AppSettings(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFF2C14E),
                    onPrimary = Color.Black,
                    secondaryContainer = Color(0xFF2B2A30),
                    onSecondaryContainer = Color.White,
                    background = Color.Black,
                    surface = Color(0xFF121214),
                ),
            ) {
                MireApp(settings)
            }
        }
    }
}

private sealed interface Screen {
    data object Camera : Screen
    data object Gallery : Screen
    data object Settings : Screen
    data class Editor(val uri: Uri, val back: Screen) : Screen
}

@Composable
private fun MireApp(settings: AppSettings) {
    val context = LocalContext.current
    var screen by remember { mutableStateOf<Screen>(Screen.Camera) }
    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraAllowed = it }
    LaunchedEffect(Unit) {
        if (!cameraAllowed) askCamera.launch(Manifest.permission.CAMERA)
    }

    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        when (val current = screen) {
            Screen.Camera -> if (cameraAllowed) {
                CameraScreen(
                    settings = settings,
                    onOpenGallery = { screen = Screen.Gallery },
                    onOpenSettings = { screen = Screen.Settings },
                    onPhotoTaken = { screen = Screen.Editor(it, Screen.Camera) },
                )
            } else {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Mire a besoin de la caméra pour te guider.", color = Color.White, textAlign = TextAlign.Center)
                    Button(onClick = { askCamera.launch(Manifest.permission.CAMERA) }) { Text("Autoriser la caméra") }
                }
            }

            Screen.Gallery -> {
                BackHandler { screen = Screen.Camera }
                GalleryScreen(onBack = { screen = Screen.Camera }, onOpen = { screen = Screen.Editor(it, Screen.Gallery) })
            }

            Screen.Settings -> {
                BackHandler { screen = Screen.Camera }
                SettingsScreen(settings, onBack = { screen = Screen.Camera })
            }

            is Screen.Editor -> {
                BackHandler { screen = current.back }
                EditorScreen(current.uri, onBack = { screen = current.back })
            }
        }
    }
}
