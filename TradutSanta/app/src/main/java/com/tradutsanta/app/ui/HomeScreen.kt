package com.tradutsanta.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradutsanta.app.R

@Composable
fun HomeScreen(headset: Boolean, missingPacks: Boolean, onNav: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TradutSanta", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                Text("Traduci ovunque, anche senza internet", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HeadsetBadge(headset)
        }
        Spacer(Modifier.height(14.dp))
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(4.dp),
        ) {
            Image(
                painterResource(R.drawable.hero), "TradutSanta",
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(190.dp).padding(8.dp),
            )
        }
        if (missingPacks) {
            Spacer(Modifier.height(12.dp))
            Card(
                onClick = { onNav("setup") },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Sand),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudDownload, null, tint = Navy)
                    Text(
                        "  Tocca qui: guida passo passo per usare l'app senza rete",
                        color = Navy, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("SCRIVI", "Digita e traduci subito", Icons.Rounded.Edit, Amber, Modifier.weight(1f)) { onNav("write") }
            FeatureCard("PARLA", "Detta e ascolta la traduzione", Icons.Rounded.Mic, Coral, Modifier.weight(1f)) { onNav("speak") }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("CONVERSAZIONE", "Botta e risposta a due voci", Icons.Rounded.Forum, Teal, Modifier.weight(1f)) { onNav("conversation") }
            FeatureCard("VISUALIZZA", "Inquadra un testo con la camera", Icons.Rounded.CameraAlt, Navy, Modifier.weight(1f)) { onNav("view") }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onNav("languages") },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Navy),
        ) {
            Icon(Icons.Rounded.Language, null)
            Text("  AGGIUNGI LINGUE", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
        TextButton(onClick = { onNav("setup") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("🧭 Guida passo passo", fontWeight = FontWeight.Bold)
        }
        Text(
            "🔒 Voce, testo e immagini restano sul tuo telefono.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.navigationBarsPadding().height(8.dp))
    }
}

