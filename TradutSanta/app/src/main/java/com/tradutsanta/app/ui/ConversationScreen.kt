package com.tradutsanta.app.ui

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tradutsanta.app.AppViewModel
import com.tradutsanta.app.data.Lang
import com.tradutsanta.app.data.Langs
import com.tradutsanta.app.engine.SpeechController
import com.tradutsanta.app.engine.SttResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class Msg(val who: Int, val original: String, val translated: String, val from: Lang, val to: Lang)

@Composable
fun ConversationScreen(vm: AppViewModel, headset: Boolean, onBack: () -> Unit) {
    ScreenScaffold("Conversazione", onBack, headset) {
        PermissionGate(listOf(Manifest.permission.RECORD_AUDIO), "Serve il permesso microfono per la conversazione.") {
            ConversationContent(vm, headset)
        }
    }
}

@Composable
private fun ConversationContent(vm: AppViewModel, headset: Boolean) {
    val ready by vm.readyLangs.collectAsStateWithLifecycle()
    var a by rememberSaveable { mutableStateOf("it") }
    var b by rememberSaveable { mutableStateOf("en") }
    val msgs = remember { mutableStateListOf<Msg>() }
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Premi AVVIA: l'app riconosce chi parla") }
    var live by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1) }
    DisposableEffect(Unit) { onDispose { job?.cancel(); vm.stt.cancel(); vm.tts.stop() } }

    fun other(l: Lang) = if (l.code == a) Langs.byCode(b)!! else Langs.byCode(a)!!

    /** Traduce un turno e lo legge in auricolare. Ritorna la lingua effettivamente parlata. */
    suspend fun handle(text: String, heard: Lang): Lang {
        val la = Langs.byCode(a)!!; val lb = Langs.byCode(b)!!
        val det = vm.engine.detect(text, listOf(la.code, lb.code))
        val from = Langs.byCode(det ?: heard.code)!!
        val to = other(from)
        status = "Traduco…"
        val out = vm.engine.translate(text, from.code, to.code)
        msgs.add(Msg(if (from.code == la.code) 0 else 1, text, out, from, to))
        if (headset) { status = "🔊 Leggo la traduzione…"; vm.tts.speak(out, to) }
        return from
    }

    fun stop() { job?.cancel(); job = null; running = false; live = ""; status = "Conversazione in pausa" }

    fun startAuto() {
        if (a == b) { status = "Scegli due lingue diverse"; return }
        val prev = job
        job = scope.launch {
            prev?.cancelAndJoin()
            running = true
            var turn = Langs.byCode(a)!!
            try {
                while (isActive) {
                    status = "🎙️ In ascolto… (${turn.flag} ${turn.name})"
                    when (val r = vm.stt.listenOnce(turn) { live = it }) {
                        is SttResult.Text -> { live = ""; turn = other(handle(r.text, turn)) }
                        SttResult.NoSpeech -> turn = other(turn)   // alterna i modelli vocali A/B
                        is SttResult.Error -> { status = SpeechController.message(r.code); break }
                    }
                    delay(120)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = AppViewModel.friendlyError(e)
            } finally { running = false; live = "" }
        }
    }

    /** Override manuale: un solo turno nella lingua scelta. */
    fun manual(code: String) {
        val prev = job
        job = scope.launch {
            prev?.cancelAndJoin()
            vm.tts.stop()
            running = true
            val l = Langs.byCode(code)!!
            try {
                status = "🎙️ Parla in ${l.name}…"
                when (val r = vm.stt.listenOnce(l) { live = it }) {
                    is SttResult.Text -> { live = ""; handle(r.text, l); status = "Pronto" }
                    SttResult.NoSpeech -> status = "Non ho sentito nulla, riprova"
                    is SttResult.Error -> status = SpeechController.message(r.code)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = AppViewModel.friendlyError(e)
            } finally { running = false; live = "" }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LangPicker("Interlocutore 1", a, ready, { a = it }, Modifier.weight(1f))
            IconButton(onClick = { val t = a; a = b; b = t }) { Icon(Icons.Rounded.SwapHoriz, "Inverti") }
            LangPicker("Interlocutore 2", b, ready, { b = it }, Modifier.weight(1f))
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = listState,
            contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(msgs) { _, m -> Bubble(m) }
            if (live.isNotBlank()) item {
                Text("…$live", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                    style = TextStyle(textDirection = TextDirection.Content))
            }
        }
        Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = { manual(a) }, modifier = Modifier.weight(1f).height(52.dp)) {
                Text("${Langs.byCode(a)?.flag} Parla 1", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { if (running && job?.isActive == true) stop() else startAuto() },
                modifier = Modifier.weight(1.4f).height(60.dp), shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = if (running) Coral else Teal, contentColor = Color.White),
            ) {
                Icon(if (running) Icons.Rounded.Stop else Icons.Rounded.Mic, null)
                Text(if (running) "  STOP" else "  AVVIA", fontWeight = FontWeight.ExtraBold)
            }
            FilledTonalButton(onClick = { manual(b) }, modifier = Modifier.weight(1f).height(52.dp)) {
                Text("${Langs.byCode(b)?.flag} Parla 2", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Bubble(m: Msg) {
    val left = m.who == 0
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (left) Arrangement.Start else Arrangement.End) {
        Column(
            Modifier.widthIn(max = 310.dp)
                .clip(RoundedCornerShape(22.dp, 22.dp, if (left) 22.dp else 4.dp, if (left) 4.dp else 22.dp))
                .background(if (left) Teal else Coral).padding(14.dp),
        ) {
            Bidi(m.from) {
                Text(m.original, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                    style = TextStyle(textDirection = TextDirection.Content))
            }
            Spacer(Modifier.height(6.dp))
            Bidi(m.to) {
                Text(m.translated, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    style = TextStyle(textDirection = TextDirection.Content))
            }
            Text("${m.from.flag} → ${m.to.flag}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
        }
    }
}
