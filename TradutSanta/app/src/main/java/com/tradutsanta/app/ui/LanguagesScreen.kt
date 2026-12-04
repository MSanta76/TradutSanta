package com.tradutsanta.app.ui

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tradutsanta.app.AppViewModel
import com.tradutsanta.app.data.Lang
import com.tradutsanta.app.data.LanguageManager.State
import com.tradutsanta.app.data.Langs
import kotlinx.coroutines.delay

@Composable
fun LanguagesScreen(vm: AppViewModel, headset: Boolean, onBack: () -> Unit) {
    val states by vm.langs.states.collectAsStateWithLifecycle()
    val error by vm.langs.error.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.langs.refresh() }

    ScreenScaffold("Aggiungi lingue", onBack, headset) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Sand)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Pacchetti offline", fontWeight = FontWeight.ExtraBold, color = Navy, fontSize = 18.sp)
                        Text(
                            "Scaricali una volta (serve internet, circa 30 MB a lingua). Poi tutto funziona senza rete in ogni modalità.",
                            color = Navy, fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { vm.downloadAll(Langs.defaults.map { it.code }) },
                            colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = androidx.compose.ui.graphics.Color.White),
                        ) { Icon(Icons.Rounded.Download, null); Text("  Scarica le 5 lingue base") }
                    }
                }
            }
            error?.let { e -> item { Text(e, color = Coral, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) } }
            item { Section("Lingue predefinite") }
            items(Langs.defaults) { LangRow(it, states[it.code] ?: State.MISSING, vm) }
            item { Section("Altre lingue") }
            items(Langs.extras) { LangRow(it, states[it.code] ?: State.MISSING, vm) }
            item { Section("Pacchetti vocali offline") }
            item { VoicePackages(vm) }
        }
    }
}

@Composable
private fun Section(t: String) =
    Text(t.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp))

@Composable
private fun LangRow(l: Lang, st: State, vm: AppViewModel) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(l.flag, fontSize = 28.sp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(l.name, fontWeight = FontWeight.Bold)
                Text(l.native, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when (st) {
                State.READY -> {
                    StatusChip(if (l.code == "en") "Integrata" else "Scaricata", true)
                    if (l.code != "en") IconButton(onClick = { vm.delete(l.code) }) {
                        Icon(Icons.Rounded.Delete, "Elimina", tint = Coral)
                    }
                }
                State.DOWNLOADING -> {
                    StatusChip("In download", null)
                    CircularProgressIndicator(Modifier.padding(start = 10.dp).size(24.dp), strokeWidth = 3.dp)
                }
                State.MISSING -> {
                    StatusChip("Da scaricare", false)
                    FilledTonalButton(onClick = { vm.download(l.code) }, modifier = Modifier.padding(start = 8.dp)) { Text("Scarica") }
                }
            }
        }
    }
}

@Composable
private fun VoicePackages(vm: AppViewModel) {
    val ctx = LocalContext.current
    val ready by vm.readyLangs.collectAsStateWithLifecycle()
    var tick by remember { mutableIntStateOf(0) }
    var sttInstalled by remember { mutableStateOf<Set<String>?>(null) }
    var ttsOk by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    LaunchedEffect(ready, tick) {
        delay(800)
        ttsOk = ready.associate { it.code to vm.tts.hasVoice(it) }
        if (Build.VERSION.SDK_INT >= 33) vm.stt.installedOffline { sttInstalled = it }
    }
    fun open(i: Intent) { runCatching { ctx.startActivity(i) } }

    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ready.forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${l.flag} ${l.name}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    StatusChip("Voce", ttsOk[l.code])
                    Spacer(Modifier.width(6.dp))
                    StatusChip("Ascolto", if (Build.VERSION.SDK_INT >= 33) sttInstalled?.contains(l.code) else null)
                    if (Build.VERSION.SDK_INT >= 33 && sttInstalled != null && sttInstalled?.contains(l.code) == false) {
                        TextButton(onClick = { vm.stt.downloadOffline(l); }) { Text("Scarica") }
                    }
                }
            }
            Text(
                "• Voce = sintesi vocale installata • Ascolto = riconoscimento vocale offline (verifica automatica da Android 13; " +
                    "prima: Impostazioni → Lingua e voce → Riconoscimento vocale offline).",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { open(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }) { Text("Voci", fontSize = 12.sp) }
                OutlinedButton(onClick = { open(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }) { Text("Voce/ascolto", fontSize = 12.sp) }
                Button(onClick = { tick++ }) { Text("Ricontrolla", fontSize = 12.sp) }
            }
        }
    }
}
