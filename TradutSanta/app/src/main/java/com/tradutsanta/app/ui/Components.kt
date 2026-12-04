package com.tradutsanta.app.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tradutsanta.app.data.Lang
import com.tradutsanta.app.data.Langs

/** Imposta la direzione del layout in base alla lingua (RTL per l'arabo). */
@Composable
fun Bidi(lang: Lang?, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang?.rtl == true) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

@Composable
fun FeatureCard(
    title: String, subtitle: String, icon: ImageVector, color: Color,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier.height(150.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = color),
        elevation = CardDefaults.cardElevation(6.dp),
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
                Text(subtitle, color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp, maxLines = 2)
            }
        }
    }
}

@Composable
fun HeadsetBadge(connected: Boolean) {
    Row(
        Modifier.padding(end = 8.dp).clip(CircleShape)
            .background(if (connected) Mint.copy(alpha = 0.2f) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (connected) Icons.Rounded.Headphones else Icons.Rounded.HeadsetOff,
            contentDescription = if (connected) "Auricolare collegato" else "Nessun auricolare",
            tint = if (connected) Mint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(22.dp),
        )
        if (connected) Text(" Audio ON", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String, onBack: () -> Unit, headset: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(title, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Indietro") }
                },
                actions = { HeadsetBadge(headset) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), content = content)
    }
}

@Composable
fun LangPicker(
    label: String, selected: String, options: List<Lang>, onSelect: (String) -> Unit,
    modifier: Modifier = Modifier, allowAuto: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    val cur = Langs.byCode(selected)
    Box(modifier) {
        Surface(
            onClick = { open = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (cur == null) "✨ Automatico" else "${cur.flag} ${cur.name}",
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1,
                    )
                    Icon(Icons.Rounded.ArrowDropDown, null)
                }
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (allowAuto) DropdownMenuItem(
                text = { Text("✨ Automatico") },
                onClick = { onSelect("auto"); open = false },
            )
            options.forEach { l ->
                DropdownMenuItem(
                    text = { Text("${l.flag} ${l.name}") },
                    onClick = { onSelect(l.code); open = false },
                )
            }
        }
    }
}

/** Card con la traduzione in carattere grande; supporta testo RTL. */
@Composable
fun TranslationCard(
    text: String, lang: Lang?, modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp, onSpeak: (() -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Navy),
        border = BorderStroke(2.dp, Amber),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "TRADUZIONE · ${lang?.let { "${it.flag} ${it.name}" } ?: ""}",
                    color = Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                )
                if (onSpeak != null) IconButton(onClick = onSpeak) {
                    Icon(Icons.Rounded.VolumeUp, "Leggi", tint = Color.White)
                }
            }
            Spacer(Modifier.height(6.dp))
            Bidi(lang) {
                Text(
                    text, color = Color.White, fontSize = fontSize, fontWeight = FontWeight.SemiBold,
                    lineHeight = fontSize * 1.25f,
                    style = TextStyle(textDirection = TextDirection.Content),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun MicButton(active: Boolean, onClick: () -> Unit) {
    val t = rememberInfiniteTransition(label = "pulse")
    val s by t.animateFloat(
        initialValue = 1f, targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "s",
    )
    Box(contentAlignment = Alignment.Center) {
        if (active) Box(Modifier.size(104.dp).scale(s).clip(CircleShape).background(Coral.copy(alpha = 0.25f)))
        FilledIconButton(
            onClick = onClick, modifier = Modifier.size(88.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (active) Coral else MaterialTheme.colorScheme.primary,
                contentColor = if (active) Color.White else MaterialTheme.colorScheme.onPrimary,
            ),
        ) { Icon(if (active) Icons.Rounded.Stop else Icons.Rounded.Mic, if (active) "Ferma" else "Parla", Modifier.size(42.dp)) }
    }
}

@Composable
fun StatusChip(text: String, ok: Boolean?) {
    val c = when (ok) { true -> Mint; false -> Coral; null -> Color.Gray }
    Text(
        text, color = c, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(CircleShape).background(c.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Chiede i permessi runtime; mostra una spiegazione finché non vengono concessi. */
@Composable
fun PermissionGate(perms: List<String>, why: String, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    fun granted() = perms.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
    var ok by remember { mutableStateOf(granted()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { ok = granted() }
    LaunchedEffect(Unit) { if (!ok) launcher.launch(perms.toTypedArray()) }
    if (ok) {
        Box(Modifier.fillMaxSize()) { content() }
    } else {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(why, textAlign = TextAlign.Center, fontSize = 16.sp)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { launcher.launch(perms.toTypedArray()) }) { Text("Concedi permesso") }
            TextButton(onClick = {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                )
            }) { Text("Apri impostazioni app") }
        }
    }
}
