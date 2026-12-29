package com.divyateja.jimvro.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlipCameraAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.content.ContextCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.divyateja.jimvro.data.reviewForm
import com.divyateja.jimvro.domain.Joint
import com.divyateja.jimvro.domain.Movement
import com.divyateja.jimvro.domain.SetMetrics
import com.divyateja.jimvro.domain.TrackingState
import kotlinx.coroutines.*

@Composable
internal fun FormCheckDialog(
    movement: Movement,
    apiKey: String,
    onGeminiKey: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOn),
    ) {
        Surface(Modifier.fillMaxSize()) {
            val context = LocalContext.current
            fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            var allowed by remember { mutableStateOf(granted()) }
            var denied by remember { mutableStateOf(false) }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                allowed = it
                denied = !it
            }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = granted() }
            if (allowed) {
                FormCamera(movement, apiKey, onGeminiKey, onDismiss)
            } else {
                Column(
                    Modifier.safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    Text("Form check", style = MaterialTheme.typography.headlineMedium)
                    Text("Allow camera access for on-device tracking. Camera images stay on this phone.")
                    Button(onClick = {
                        if (denied) {
                            context.startActivity(Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:${context.packageName}".toUri(),
                            ))
                        } else permission.launch(Manifest.permission.CAMERA)
                    }) { Text(if (denied) "Open app settings" else "Allow camera") }
                    TextButton(onClick = onDismiss) { Text("Back to workout") }
                }
            }
        }
    }
}

@Composable
private fun FormCamera(movement: Movement, apiKey: String, onGeminiKey: () -> Unit, onDismiss: () -> Unit) {
    var result by remember { mutableStateOf<SetMetrics?>(null) }
    var front by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(true) }
    Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close form check") }
            Text(movement.label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Text(if (result == null) "On device" else "Form check", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
        val summary = result
        if (summary != null) {
            FormSummary(movement, summary, apiKey, onGeminiKey, onAgain = { result = null }, onDismiss)
        } else {
            TrackingCamera(movement, front, { front = !front }, muted, { muted = !muted }) { result = it }
        }
    }
}

@Composable
private fun TrackingCamera(
    movement: Movement, front: Boolean, flip: () -> Unit, muted: Boolean, toggleMute: () -> Unit,
    onFinish: (SetMetrics) -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember { PreviewView(context).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FILL_CENTER
    } }
    val analysis = remember { ImageAnalysis.Builder()
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        .build() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var ready by remember { mutableStateOf(false) }
    var canFlip by remember { mutableStateOf(false) }
    var mirror by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var tracking by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf(TrackingState()) }
    var points by remember { mutableStateOf(emptyList<Joint>()) }
    var started by remember { mutableStateOf(false) }

    fun finish() {
        if (!tracking) return
        tracking = false
        onFinish(state.metrics)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { finish() }
    LaunchedEffect(owner, front, size) {
        if (size == IntSize.Zero) return@LaunchedEffect
        withContext(Dispatchers.Main.immediate) {
            val preview = Preview.Builder().build().apply { surfaceProvider = view.surfaceProvider }
            var provider: ProcessCameraProvider? = null
            val stream = Observer<PreviewView.StreamState> {
                ready = it == PreviewView.StreamState.STREAMING
                if (!ready) finish()
            }
            try {
                val cameras = ProcessCameraProvider.awaitInstance(context)
                provider = cameras
                val selfie = CameraSelector.DEFAULT_FRONT_CAMERA
                val rear = CameraSelector.DEFAULT_BACK_CAMERA
                val hasFront = cameras.hasCamera(selfie)
                canFlip = hasFront && cameras.hasCamera(rear)
                mirror = front && hasFront
                val group = UseCaseGroup.Builder().setViewPort(checkNotNull(view.viewPort))
                    .addUseCase(preview).addUseCase(analysis).build()
                cameras.bindToLifecycle(owner, if (mirror) selfie else rear, group)
                view.previewStreamState.observe(owner, stream)
                awaitCancellation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Camera unavailable. Close other camera apps and reopen Form check."
            } finally {
                view.previewStreamState.removeObserver(stream)
                provider?.unbind(preview, analysis)
                ready = false
            }
        }
    }

    val voice = if (!muted) rememberOfflineVoice() else null
    val speaker by rememberUpdatedState(voice?.engine)
    if (tracking) {
        DisposableEffect(analysis) {
            val analyzer = PoseAnalyzer(context.applicationContext, movement, analysis, { joints, update ->
                if (tracking) {
                    started = true
                    state = update
                    points = joints
                    update.spoken?.let { speaker?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "form") }
                }
            }, {
                tracking = false
                points = emptyList()
                error = "Couldn’t run the pose model. Try again or reopen Form check."
            })
            view.keepScreenOn = true
            analyzer.start()
            onDispose {
                view.keepScreenOn = false
                analyzer.close()
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        val landscape = maxWidth > maxHeight
        val camera: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier.clip(RoundedCornerShape(18.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                Box(Modifier.aspectRatio(if (landscape) 4f / 3 else 3f / 4, matchHeightConstraintsFirst = !landscape)) {
                    AndroidView(factory = { view }, modifier = Modifier.fillMaxSize().onSizeChanged { size = it })
                    Skeleton(points, mirror)
                }
                if (!tracking && canFlip) FilledIconButton(onClick = flip,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Outlined.FlipCameraAndroid, "Flip camera")
                }
            }
        }
        val controls: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (voice != null && voice.engine == null) {
                        Text(if (voice.loading) "Starting voice cues…" else "Text cues only · Install an offline English voice in Android settings",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (tracking) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${state.metrics.reps} reps", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                            Text("${movement.joint} · ${state.angle?.let { "$it°" } ?: "—"}", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(if (started) state.message else "Starting pose tracking…", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = toggleMute) { Text(if (muted) "Enable voice cues" else "Mute voice cues") }
                    } else {
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Side view", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = toggleMute) { Text(if (muted) "Enable voice cues" else "Mute voice cues") }
                        }
                        Text(if (movement == Movement.CURL) "Face sideways with your shoulder, elbow, wrist and hip in view. Curl both arms together."
                            else "Keep your full body in view from the side. Start with your ${movement.joint.lowercase()}s extended.")
                        Text("Estimates can miss movement and can’t verify safety. Video stays on this phone. MediaPipe sends usage and performance metrics to Google.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(
                    onClick = {
                        if (tracking) finish() else {
                            state = TrackingState()
                            error = null
                            started = false
                            tracking = true
                        }
                    },
                    enabled = tracking || ready,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) { Text(if (tracking) "Finish check" else "Start form check") }
            }
        }
        if (landscape) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                camera(Modifier.weight(1f).fillMaxHeight())
                controls(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                camera(Modifier.weight(1f).fillMaxWidth())
                controls(Modifier.fillMaxWidth().height((this@BoxWithConstraints.maxHeight * 0.43f).coerceAtMost(280.dp)))
            }
        }
    }
}

private val bones = listOf(11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16, 11 to 23, 12 to 24,
    23 to 24, 23 to 25, 25 to 27, 24 to 26, 26 to 28, 27 to 31, 28 to 32)

@Composable
private fun Skeleton(points: List<Joint>, mirror: Boolean) {
    if (points.size != 33) return
    Canvas(Modifier.fillMaxSize()) {
        fun Joint.position() = Offset((if (mirror) 1 - x else x) * size.width, y * size.height)
        for ((a, b) in bones) {
            if (points[a].visible && points[b].visible) {
                drawLine(Color.Black.copy(alpha = 0.5f), points[a].position(), points[b].position(), 5.dp.toPx())
                drawLine(Color(0xFFC2FA6B), points[a].position(), points[b].position(), 2.dp.toPx())
                drawCircle(Color.White, 3.dp.toPx(), points[a].position())
                drawCircle(Color.White, 3.dp.toPx(), points[b].position())
            }
        }
    }
}

private data class OfflineVoice(val loading: Boolean, val engine: TextToSpeech? = null)

@Composable
private fun rememberOfflineVoice(): OfflineVoice {
    val context = LocalContext.current
    var speaker by remember { mutableStateOf(OfflineVoice(loading = true)) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        val main = ContextCompat.getMainExecutor(context)
        engine = TextToSpeech(context.applicationContext) { status ->
            main.execute {
                val tts = engine ?: return@execute
                speaker = OfflineVoice(loading = false)
                if (status == TextToSpeech.SUCCESS) {
                    val voice = tts.voices?.firstOrNull {
                        it.locale.language == Locale.ENGLISH.language && !it.isNetworkConnectionRequired &&
                            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
                    }
                    if (voice != null && tts.setVoice(voice) == TextToSpeech.SUCCESS) speaker = OfflineVoice(loading = false, engine = tts)
                }
            }
        }
        onDispose {
            engine?.stop()
            engine?.shutdown()
            engine = null
        }
    }
    return speaker
}

@Composable
internal fun FormSummary(
    movement: Movement, metrics: SetMetrics, apiKey: String, onGeminiKey: () -> Unit,
    onAgain: () -> Unit, onDismiss: () -> Unit,
    review: suspend (String, Movement, SetMetrics) -> String = ::reviewForm,
) {
    var feedback by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Set summary", style = MaterialTheme.typography.headlineMedium)
        Text("${metrics.reps} reps detected", style = MaterialTheme.typography.titleLarge)
        if (metrics.reps == 0) {
            Text("No complete cycles detected. Use a clear side view and begin in the extended position.")
        } else {
            Text("${movement.joint} range · ${metrics.minAngle}°–${metrics.maxAngle}°")
            Text("Alignment reminders · ${metrics.cues}")
            if (metrics.cues > 0) Text(movement.cue)
            Text("Estimates only. Logged sets are unchanged.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text("Gemini review", style = MaterialTheme.typography.titleMedium)
            if (feedback != null) Text(feedback.orEmpty()) else {
                Text("Optional · Send only movement type, rep count, angle range and reminder details to Google Gemini. No frames or joint positions. API charges may apply.",
                    style = MaterialTheme.typography.bodyMedium)
                if (failed) Text("Review unavailable. Check your key, quota and connection.", color = MaterialTheme.colorScheme.error)
                OutlinedButton(enabled = !loading, onClick = {
                    if (apiKey.isBlank()) onGeminiKey() else {
                        loading = true
                        failed = false
                        scope.launch {
                            try {
                                feedback = review(apiKey, movement, metrics)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                failed = true
                            } finally {
                                loading = false
                            }
                        }
                    }
                }) {
                    Text(when {
                        apiKey.isBlank() -> "Add Gemini key"
                        loading -> "Reviewing…"
                        failed -> "Retry review"
                        else -> "Review with Gemini"
                    })
                }
            }
        }
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Check another set") }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Back to workout") }
    }
}
