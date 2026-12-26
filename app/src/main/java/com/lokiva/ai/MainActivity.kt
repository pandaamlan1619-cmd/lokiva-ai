package com.lokiva.ai

import android.os.Bundle
import com.google.firebase.auth.FirebaseAuth
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val chat: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(0),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(0),
        )
        val prefs = getSharedPreferences("lokiva", MODE_PRIVATE)
        setContent {
            LokivaTheme {
                var user by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser) }
                var screen by rememberSaveable { mutableStateOf("splash") }
                LaunchedEffect(Unit) {
                    if (screen == "splash") {
                        delay(1200)
                        screen = if (prefs.getBoolean("onboarded", false)) "home" else "intro"
                    }
                }
                Box(Modifier.fillMaxSize().background(Night).safeDrawingPadding().padding(24.dp)) {
                    AnimatedContent(screen, label = "screen") { s ->
                        when (s) {
                            "splash" -> Splash()
                            "intro" -> Onboarding {
                                prefs.edit().putBoolean("onboarded", true).apply()
                                screen = "home"
                            }
                            "chat" -> if (user == null) SignIn { user = it } else Chat(chat) { screen = "home" }
                            else -> if (user == null) SignIn { user = it } else Column {
                                Box(Modifier.weight(1f)) { Home { screen = "chat" } }
                                Account(user!!) {
                                    chat.forget()
                                    user = null
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Splash() = Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
    Text("LOKIVA AI", fontSize = 36.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
    Spacer(Modifier.height(24.dp))
    CircularProgressIndicator(color = Neon)
}

@Composable
fun Onboarding(done: () -> Unit) {
    val pages = listOf(
        "Your AI. Your phone." to "Chat, make photos and make videos in one app.",
        "Clear about privacy" to "Chat is designed to run on your phone. Photos and videos need the internet and an outside AI service.",
        "${Config.DAILY_FREE_CREDITS} free credits a day" to "Each message, photo or video uses ${Config.COST_PER_ACTION} credits.",
    )
    var page by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
        Spacer(Modifier)
        AnimatedContent(page, label = "page") { i ->
            Glass(Modifier.fillMaxWidth()) {
                Text(pages[i].first, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text(pages[i].second, color = Mist)
            }
        }
        NeonButton(if (page < pages.lastIndex) "Next" else "Start creating") {
            if (page < pages.lastIndex) page++ else done()
        }
    }
}

@Composable
fun Home(openChat: () -> Unit) {
    var note by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
        Text("LOKIVA AI", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        Box(Modifier.size(200.dp).align(Alignment.CenterHorizontally), Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                drawArc(Neon, -90f, 360f, false, style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${Config.DAILY_FREE_CREDITS}", fontSize = 56.sp, fontWeight = FontWeight.Black)
                Text("daily credits", color = Mist)
            }
        }
        listOf(
            Triple("Chat", Icons.Filled.Email, 3),
            Triple("Create a photo", Icons.Filled.Face, 4),
            Triple("Create a video", Icons.Filled.PlayArrow, 5),
        ).forEach { (name, icon, stage) ->
            Glass(Modifier.fillMaxWidth(), onClick = { if (stage == 3) openChat() else note = "$name arrives in Stage $stage." }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = Neon)
                    Spacer(Modifier.width(16.dp))
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text("${Config.COST_PER_ACTION} credits", color = Mist)
                }
            }
        }
        if (note.isNotEmpty()) Text(note, color = Mist)
        Text("Premium: ${Config.PREMIUM_PRICE}. Unlimited use, no logo watermark.", color = Mist)
    }
}
