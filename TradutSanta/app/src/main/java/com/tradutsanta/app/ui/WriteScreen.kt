package com.tradutsanta.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tradutsanta.app.AppViewModel
import com.tradutsanta.app.data.Langs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WriteScreen(vm: AppViewModel, headset: Boolean, onBack: () -> Unit) {
    val ready by vm.readyLangs.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("it") }
    var target by rememberSaveable { mutableStateOf("en") }
    var output by remember { mutableStateOf("") }
    var detected by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val tgt = Langs.byCode(target)!!

    // Traduzione immediata (con piccolo debounce) + lettura in auricolare
    LaunchedEffect(input, source, target, headset) {
        if (input.isBlank()) { output = ""; detected = null; error = null; return@LaunchedEffect }
        delay(500)
        busy = true; error = null
        try {
            val r = vm.translate(input.trim(), source, target)
            output = r.text; detected = r.source; busy = false
            if (headset) vm.tts.speak(r.text, tgt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = AppViewModel.friendlyError(e); busy = false
        }
    }
    DisposableEffect(Unit) { onDispose { vm.tts.stop() } }

    ScreenScaffold("Scrivi", onBack, headset) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                LangPicker("Da", source, ready, { source = it }, Modifier.weight(1f), allowAuto = true)
                IconButton(onClick = { if (source != "auto") { val s = source; source = target; target = s } }) {
                    Icon(Icons.Rounded.SwapHoriz, "Inverti")
                }
                LangPicker("A", target, ready, { target = it }, Modifier.weight(1f))
            }
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Scrivi qui il testo da tradurre…") },
                minLines = 3, maxLines = 6, shape = RoundedCornerShape(24.dp),
                textStyle = TextStyle(fontSize = 20.sp, textDirection = TextDirection.Content),
                trailingIcon = {
                    if (input.isNotEmpty()) IconButton(onClick = { input = "" }) { Icon(Icons.Rounded.Close, "Cancella") }
                },
            )
            if (source == "auto" && detected != null) {
                val d = Langs.byCode(detected!!)
                AssistChip(onClick = {}, label = { Text("Rilevata: ${d?.flag ?: ""} ${d?.name ?: detected}") })
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = Coral) }
            if (output.isNotBlank()) {
                TranslationCard(output, tgt, onSpeak = {
                    scope.launch { vm.tts.speak(output, tgt, requireHeadset = false) }
                })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
