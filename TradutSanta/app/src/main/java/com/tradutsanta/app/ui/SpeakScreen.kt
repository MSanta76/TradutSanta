package com.tradutsanta.app.ui

import android.Manifest
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tradutsanta.app.AppViewModel
import com.tradutsanta.app.data.Langs
import com.tradutsanta.app.engine.SpeechController
import com.tradutsanta.app.engine.SttResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun SpeakScreen(vm: AppViewModel, headset: Boolean, onBack: () -> Unit) {
    ScreenScaffold("Parla", onBack, headset) {
        PermissionGate(listOf(Manifest.permission.RECORD_AUDIO), "Serve il permesso microfono per tradurre la tua voce.") {
            SpeakContent(vm, headset)
        }
    }
}

@Composable
private fun SpeakContent(vm: AppViewModel, headset: Boolean) {
    val ready by vm.readyLangs.collectAsStateWithLifecycle()
    var source by rememberSaveable { mutableStateOf("it") }
    var target by rememberSaveable { mutableStateOf("en") }
    var heard by remember { mutableStateOf("") }
    var heardLang by remember { mutableStateOf<String?>(null) }
    var out by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Tocca il microfono e parla") }
    var listening by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var partialJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) { onDispose { job?.cancel(); partialJob?.cancel(); vm.stt.cancel(); vm.tts.stop() } }

    fun live(text: String, code: String) {
        partialJob?.cancel()
        partialJob = scope.launch {
            delay(300)
            try { out = vm.engine.translate(text, code, target) } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
    }

    fun stop() { job?.cancel(); job = null; listening = false; status = "Ascolto fermato" }

    fun start() {
        val prev = job
        job = scope.launch {
            prev?.cancelAndJoin()
            listening = true
            var rot = 0
            try {
                while (isActive) {
                    val tgtLang = Langs.byCode(target)!!
                    val auto = source == "auto"
                    val order = ready.filter { it.code != target }
                    val lang = if (auto) order.getOrNull(rot % order.size.coerceAtLeast(1)) ?: Langs.byCode("it")!!
                    else Langs.byCode(source)!!
                    status = "🎙️ In ascolto (${lang.name})…"
                    when (val r = vm.stt.listenOnce(lang) { p -> heard = p; heardLang = lang.code; live(p, lang.code) }) {
                        is SttResult.Text -> {
                            partialJob?.cancel()
                            status = "Traduco…"
                            val res = vm.translate(r.text, if (auto) "auto" else source, target, ready.map { it.code })
                            heard = r.text; heardLang = res.source; out = res.text
                            // Il microfono resta spento finché la lettura non è finita (niente loop audio)
                            if (headset) { status = "🔊 Leggo la traduzione…"; vm.tts.speak(res.text, tgtLang) }
                        }
                        SttResult.NoSpeech -> if (auto) rot++
                        is SttResult.Error -> { status = SpeechController.message(r.code); break }
                    }
                    delay(150)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = AppViewModel.friendlyError(e)
            } finally {
                listening = false
            }
        }
    }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LangPicker("Parlo in", source, ready, { source = it }, Modifier.weight(1f), allowAuto = true)
            Spacer(Modifier.width(10.dp))
            LangPicker("Traduci in", target, ready, { target = it }, Modifier.weight(1f))
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (heard.isNotBlank()) {
                val hl = Langs.byCode(heardLang ?: source)
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("HAI DETTO · ${hl?.flag ?: ""} ${hl?.name ?: ""}", fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Bidi(hl) { Text(heard, fontSize = 20.sp, style = TextStyle(textDirection = TextDirection.Content)) }
                    }
                }
            }
            if (out.isNotBlank()) TranslationCard(out, Langs.byCode(target), fontSize = 30.sp)
        }
        Text(status, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        MicButton(listening) { if (listening) stop() else start() }
        Spacer(Modifier.height(20.dp))
    }
}
