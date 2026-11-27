package com.example.soundbutton

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.rememberAsyncImagePainter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                SoundButtonApp()
            }
        }
    }
}

@Composable
fun SoundButtonApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sound_button_prefs", Context.MODE_PRIVATE) }

    var buttonText by remember { mutableStateOf(prefs.getString("button_text", "▶ ИГРАТЬ") ?: "▶ ИГРАТЬ") }
    var audioUri by remember { mutableStateOf(prefs.getString("audio_uri", null)?.let(Uri::parse)) }
    var backgroundUri by remember { mutableStateOf(prefs.getString("bg_uri", null)?.let(Uri::parse)) }
    var isPlaying by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf(buttonText) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    // Освобождаем плеер при закрытии экрана
    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    fun persist(uri: Uri): Uri {
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        return uri
    }

    // OpenDocument умеет выдавать постоянный доступ к файлу, GetContent — нет
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val saved = persist(it)
            audioUri = saved
            prefs.edit().putString("audio_uri", saved.toString()).apply()
            mediaPlayer?.release()
            mediaPlayer = null
            isPlaying = false
        }
    }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val saved = persist(it)
            backgroundUri = saved
            prefs.edit().putString("bg_uri", saved.toString()).apply()
        }
    }

    fun togglePlay() {
        val uri = audioUri ?: return
        if (isPlaying) {
            mediaPlayer?.pause()
            isPlaying = false
            return
        }
        try {
            val player = mediaPlayer ?: MediaPlayer().apply {
                setDataSource(context, uri)
                prepare()
                setOnCompletionListener { isPlaying = false }
            }.also { mediaPlayer = it }
            player.start()
            isPlaying = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (backgroundUri != null) {
            Image(
                painter = rememberAsyncImagePainter(backgroundUri),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.fillMaxSize().background(Color(0xFF121212)))
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }) { Text("Выбрать трек") }
                Button(onClick = { bgPicker.launch(arrayOf("image/*")) }) { Text("Сменить фон") }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(220.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) Color(0xFFE53935) else Color(0xFF1DB954))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { togglePlay() },
                            onLongPress = {
                                tempName = buttonText
                                showRenameDialog = true
                            }
                        )
                    }
            ) {
                Text(
                    text = if (isPlaying) "⏸ ПАУЗА" else buttonText,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = if (audioUri == null) "Сначала выбери трек" else "Долгое нажатие — переименовать",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp
            )
        }
    }

    if (showRenameDialog) {
        Dialog(onDismissRequest = { showRenameDialog = false }) {
            Card {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Название кнопки", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = tempName,
                        onValueChange = { tempName = it },
                        singleLine = true
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showRenameDialog = false }) { Text("Отмена") }
                        Button(onClick = {
                            buttonText = tempName.ifBlank { "▶ ИГРАТЬ" }
                            prefs.edit().putString("button_text", buttonText).apply()
                            showRenameDialog = false
                        }) { Text("Сохранить") }
                    }
                }
            }
        }
    }
}
