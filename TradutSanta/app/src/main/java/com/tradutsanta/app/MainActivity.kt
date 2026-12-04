package com.tradutsanta.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tradutsanta.app.data.LanguageManager
import com.tradutsanta.app.data.Langs
import com.tradutsanta.app.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TradutSantaTheme { App() } }
    }
}

@Composable
fun App() {
    val vm: AppViewModel = viewModel()
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val headset by vm.headset.connected.collectAsStateWithLifecycle()
    val states by vm.langs.states.collectAsStateWithLifecycle()
    val missing = Langs.defaults.any { states[it.code] != LanguageManager.State.READY }

    val prefs = remember { ctx.getSharedPreferences("tradut", android.content.Context.MODE_PRIVATE) }
    val start = remember { if (prefs.getBoolean("setupDone", false)) "home" else "setup" }

    val back = { nav.popBackStack(); Unit }
    NavHost(nav, startDestination = start) {
        composable("setup") {
            SetupWizardScreen(
                vm, headset,
                onFinish = {
                    prefs.edit().putBoolean("setupDone", true).apply()
                    nav.navigate("home") { popUpTo("setup") { inclusive = true } }
                },
                onOpenLanguages = { nav.navigate("languages") },
            )
        }
        composable("home") { HomeScreen(headset, missing) { nav.navigate(it) } }
        composable("languages") { LanguagesScreen(vm, headset, back) }
        composable("write") { WriteScreen(vm, headset, back) }
        composable("speak") { SpeakScreen(vm, headset, back) }
        composable("conversation") { ConversationScreen(vm, headset, back) }
        composable("view") { ViewScreen(vm, headset, back) }
    }
}
