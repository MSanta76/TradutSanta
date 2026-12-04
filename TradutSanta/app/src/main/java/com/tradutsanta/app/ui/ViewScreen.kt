package com.tradutsanta.app.ui

import android.Manifest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tradutsanta.app.AppViewModel
import com.tradutsanta.app.data.Langs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@Composable
fun ViewScreen(vm: AppViewModel, headset: Boolean, onBack: () -> Unit) {
    ScreenScaffold("Visualizza", onBack, headset) {
        PermissionGate(listOf(Manifest.permission.CAMERA), "Serve il permesso fotocamera per leggere i testi inquadrati.") {
            CameraTranslate(vm, headset)
        }
    }
}

@Composable
private fun CameraTranslate(vm: AppViewModel, headset: Boolean) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val main = remember { Handler(Looper.getMainLooper()) }
    val scope = rememberCoroutineScope()
    val italian = remember { Langs.byCode("it")!! }

    var ocrText by remember { mutableStateOf("") }
    var frozen by remember { mutableStateOf(false) }
    val frozenState = rememberUpdatedState(frozen)
    var translation by remember { mutableStateOf("") }
    var srcLabel by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Inquadra un testo…") }
    var lastSpoken by remember { mutableStateOf("") }

    val executor = remember { Executors.newSingleThreadExecutor() }
    // Latino + CJK + Devanagari (ML Kit non ha un modulo OCR offline per l'arabo)
    val recs = remember {
        listOf(
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS),
            TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()),
            TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()),
            TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()),
            TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()),
        )
    }
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(ctx)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            val p = future.get()
            provider = p
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            var idx = 0; var blank = 0; var last = 0L
            analysis.setAnalyzer(executor) { proxy ->
                val now = SystemClock.elapsedRealtime()
                val media = proxy.image
                if (frozenState.value || media == null || now - last < 700) { proxy.close(); return@setAnalyzer }
                last = now
                val img = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                recs[idx].process(img)
                    .addOnSuccessListener { r ->
                        val t = r.text.trim()
                        if (t.length >= 3) { blank = 0; main.post { ocrText = t } }
                        else { blank++; if (blank >= 3) { idx = (idx + 1) % recs.size; blank = 0 } }
                    }
                    .addOnCompleteListener { proxy.close() }
            }
            p.unbindAll()
            p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        }, ContextCompat.getMainExecutor(ctx))
        onDispose {
            provider?.unbindAll(); executor.shutdown(); recs.forEach { it.close() }; vm.tts.stop()
        }
    }

    // OCR -> lingua rilevata -> traduzione in italiano
    LaunchedEffect(ocrText) {
        if (ocrText.isBlank()) return@LaunchedEffect
        delay(350)
        var label = ""
        try {
            val code = vm.engine.detect(ocrText.take(500), null)
            if (code == null) { status = "Lingua non riconosciuta"; return@LaunchedEffect }
            label = Langs.byCode(code)?.let { "${it.flag} ${it.name}" } ?: code
            srcLabel = label
            if (code == "it") { translation = ocrText; status = "" }
            else { translation = vm.engine.translate(ocrText.take(1000), code, "it"); status = "" }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = "Scarica il pacchetto ${label.ifBlank { "della lingua rilevata" }} da AGGIUNGI LINGUE"
        }
    }

    // Lettura in auricolare quando il testo è stabile
    LaunchedEffect(translation, headset) {
        if (translation.isNotBlank() && headset && translation != lastSpoken) {
            delay(1500)
            lastSpoken = translation
            vm.tts.speak(translation, italian)
        }
    }

    Box(Modifier.fillMaxSize().padding(bottom = 12.dp).clip(RoundedCornerShape(28.dp))) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        if (srcLabel.isNotBlank()) {
            Text(
                "Testo: $srcLabel${if (frozen) " · BLOCCATO" else ""}",
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp).clip(CircleShape)
                    .background(Navy.copy(alpha = 0.85f)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        FilledIconButton(
            onClick = { frozen = !frozen },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(52.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Amber, contentColor = Navy),
        ) { Icon(if (frozen) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (frozen) "Riprendi" else "Blocca") }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)
                .clip(RoundedCornerShape(24.dp)).background(Navy.copy(alpha = 0.9f)).padding(16.dp),
        ) {
            if (translation.isBlank() || status.isNotBlank()) {
                Text(status.ifBlank { "Inquadra un testo…" }, color = Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            if (translation.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("IN ITALIANO", color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { scope.launch { vm.tts.speak(translation, italian, requireHeadset = false) } }) {
                        Icon(Icons.Rounded.VolumeUp, "Leggi", tint = Color.White)
                    }
                }
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        translation, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                        style = TextStyle(textDirection = TextDirection.Content),
                    )
                }
            }
        }
    }
}
