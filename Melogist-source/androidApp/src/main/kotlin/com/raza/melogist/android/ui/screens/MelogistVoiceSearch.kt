/* Melogist voice search UI. GPL-3.0-or-later. */
package com.raza.melogist.android.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.ui.icons.MelogistIcons

@Composable
internal fun MelogistVoiceSearch(onDismiss: () -> Unit, onResult: (String) -> Unit) {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Tap the microphone and say a song or artist") }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    val latestResult by rememberUpdatedState(onResult)
    fun start() {
        if (listening) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            message = "Voice recognition is not available on this device."
            return
        }
        try {
            val engine = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
            engine.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { listening = true; message = "Listening…" }
                override fun onBeginningOfSpeech() { listening = true }
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() { listening = false; message = "Finding your words…" }
                override fun onError(error: Int) {
                    listening = false
                    message = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap to try again."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network unavailable. Tap to try again."
                        else -> "Voice search couldn't start. Tap to try again."
                    }
                }
                override fun onResults(results: Bundle?) {
                    listening = false
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) latestResult(text) else message = "Didn't catch that. Tap to try again."
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            listening = true
            message = "Getting ready…"
            engine.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        } catch (_: Exception) { listening = false; message = "Voice search couldn't start. Tap to try again." }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else message = "Allow microphone access to use voice search."
    }
    DisposableEffect(Unit) { onDispose { recognizer?.cancel(); recognizer?.destroy(); recognizer = null } }
    val pulse = if (listening && !Settings.shared.performanceMode) voicePulse() else 0.12f
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(32.dp), color = scheme.surfaceContainerHigh, tonalElevation = 6.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("MELOGIST", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Voice search", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                Box(Modifier.size(146.dp).background(scheme.primary.copy(alpha = pulse), CircleShape), contentAlignment = Alignment.Center) {
                    FilledIconButton(onClick = {
                        if (!listening) {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
                            else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }, modifier = Modifier.size(92.dp), enabled = !listening) {
                        Icon(MelogistIcons.Rounded.Mic, contentDescription = "Start voice search", modifier = Modifier.size(38.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun voicePulse(): Float {
    val transition = rememberInfiniteTransition(label = "voice pulse")
    val pulse by transition.animateFloat(0.14f, 0.3f, infiniteRepeatable(tween(1250), RepeatMode.Reverse), label = "pulse")
    return pulse
}
