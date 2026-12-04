package com.tradutsanta.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tradutsanta.app.AppViewModel
import com.tradutsanta.app.data.LanguageManager.State
import com.tradutsanta.app.data.Langs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STEPS = 6

/** Procedura guidata: permessi, lingue, voci, ascolto offline, prova finale. */
@Composable
fun SetupWizardScreen(vm: AppViewModel, headset: Boolean, onFinish: () -> Unit, onOpenLanguages: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val states by vm.langs.states.collectAsStateWithLifecycle()
    val ready by vm.readyLangs.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    var ttsOk by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var sttInstalled by remember { mutableStateOf<Set<String>?>(null) }

    // Aggiorna gli stati quando si torna all'app dalle impostazioni di sistema
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(tick) { vm.langs.refresh() }
    LaunchedEffect(ready, tick, step) {
        if (step == 3 || step == 4) {
            delay(700)
            ttsOk = ready.associate { it.code to vm.tts.hasVoice(it) }
            if (Build.VERSION.SDK_INT >= 33) vm.stt.installedOffline { sttInstalled = it }
        }
    }

    val perms = buildList {
        add(Manifest.permission.RECORD_AUDIO); add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    @Suppress("UNUSED_VARIABLE") val t = tick
    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    fun open(i: Intent) { runCatching { ctx.startActivity(i) } }

    val baseReady = Langs.defaults.count { states[it.code] == State.READY }
    val downloading = Langs.defaults.any { states[it.code] == State.DOWNLOADING }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Text("Configurazione guidata", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        Text("Passo ${step + 1} di $STEPS", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { (step + 1) / STEPS.toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp))
        Spacer(Modifier.height(16.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (step) {
                0 -> Step("👋", "Benvenuto in TradutSanta",
                    "In 5 minuti prepariamo tutto per tradurre SENZA internet. Ti serve la connessione solo ora, per scaricare i pacchetti. " +
                        "Ti consiglio il Wi-Fi: i pacchetti pesano circa 30 MB a lingua.")

                1 -> {
                    Step("🔐", "Permessi", "Microfono (per PARLA e CONVERSAZIONE), fotocamera (per VISUALIZZA)" +
                        "${if (Build.VERSION.SDK_INT >= 31) " e Bluetooth (per riconoscere le cuffie wireless)" else ""}.")
                    Check("Microfono", has(Manifest.permission.RECORD_AUDIO))
                    Check("Fotocamera", has(Manifest.permission.CAMERA))
                    if (Build.VERSION.SDK_INT >= 31) Check("Bluetooth", has(Manifest.permission.BLUETOOTH_CONNECT))
                    Button(onClick = { launcher.launch(perms.toTypedArray()) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Concedi i permessi") }
                    TextButton(onClick = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))) }) {
                        Text("Se non compare la richiesta: apri impostazioni app")
                    }
                }

                2 -> {
                    Step("🌍", "Pacchetti di traduzione", "Scarica Italiano, Inglese, Francese, Spagnolo e Arabo. Altre lingue si aggiungono quando vuoi.")
                    Langs.defaults.forEach { l ->
                        Check("${l.flag} ${l.name}", when (states[l.code]) { State.READY -> true; State.DOWNLOADING -> null; else -> false },
                            if (states[l.code] == State.DOWNLOADING) "Download…" else null)
                    }
                    Button(
                        onClick = { vm.downloadAll(Langs.defaults.map { it.code }) },
                        enabled = !downloading && baseReady < Langs.defaults.size,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Icon(Icons.Rounded.Download, null)
                        Text(if (downloading) "  Scarico…" else if (baseReady == Langs.defaults.size) "  Tutte scaricate ✓" else "  Scarica le 5 lingue base")
                    }
                    OutlinedButton(onClick = onOpenLanguages, modifier = Modifier.fillMaxWidth()) { Text("Aggiungi altre lingue (tedesco, cinese, russo…)") }
                }

                3 -> {
                    Step("🔊", "Voci per leggere la traduzione", "Servono le voci sintetiche installate, così la traduzione viene letta in cuffia anche offline.")
                    ready.forEach { l -> Check("${l.flag} ${l.name}", ttsOk[l.code]) }
                    Button(onClick = { open(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text("Installa / scarica le voci")
                    }
                    Text("Nella schermata che si apre scegli la lingua e tocca il download, poi torna qui: lo stato si aggiorna da solo.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                4 -> {
                    Step("🎙️", "Riconoscimento vocale offline", "Serve il modello di ascolto di ogni lingua che parlerai, per capire la tua voce senza rete.")
                    if (Build.VERSION.SDK_INT >= 33) {
                        ready.forEach { l ->
                            val ok = sttInstalled?.contains(l.code)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { Check("${l.flag} ${l.name}", ok) }
                                if (ok == false) TextButton(onClick = { vm.stt.downloadOffline(l) }) { Text("Scarica") }
                            }
                        }
                    } else {
                        Text("Su questa versione di Android la verifica automatica non è possibile: apri le impostazioni e scarica le lingue " +
                            "in «Riconoscimento vocale offline».", fontSize = 14.sp)
                    }
                    Button(onClick = { open(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text("Apri impostazioni voce")
                    }
                    OutlinedButton(onClick = { tick++ }, modifier = Modifier.fillMaxWidth()) { Text("Ricontrolla") }
                }

                else -> {
                    Step("🎧", "Prova finale", "Collega le cuffie (cavo o Bluetooth): l'icona in alto deve diventare verde. Poi prova la voce.")
                    Check("Cuffie collegate", headset, if (headset) null else "Collegale per sentire le traduzioni in cuffia")
                    Button(
                        onClick = { scope.launch { vm.tts.speak("Ciao! TradutSanta è pronta.", Langs.byCode("it")!!, requireHeadset = false) } },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Icon(Icons.Rounded.VolumeUp, null); Text("  Prova la voce") }
                    Text("Tutto fatto! Puoi rifare questa guida quando vuoi dal pulsante «Guida passo passo» nella home.", fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f).height(54.dp)) { Text("Indietro") }
            Button(
                onClick = { if (step < STEPS - 1) step++ else onFinish() },
                modifier = Modifier.weight(1.4f).height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Navy),
            ) { Text(if (step < STEPS - 1) "Avanti" else "INIZIA A TRADURRE", fontWeight = FontWeight.ExtraBold) }
        }
        if (step in 1..4) TextButton(onClick = { step++ }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Salta questo passo") }
    }
}

@Composable
private fun Step(emoji: String, title: String, text: String) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Sand)) {
        Column(Modifier.padding(18.dp)) {
            Text("$emoji  $title", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Navy)
            Spacer(Modifier.height(6.dp))
            Text(text, fontSize = 14.sp, color = Navy)
        }
    }
}

@Composable
private fun Check(label: String, ok: Boolean?, note: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.SemiBold)
            if (note != null) Text(note, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StatusChip(when (ok) { true -> "OK"; false -> "Da fare"; null -> "…" }, ok)
    }
}
