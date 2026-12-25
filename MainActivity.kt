package com.lokiva.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.viewmodel.compose.viewModel

private val Violet = Color(0xFF9D6BFF)
private val Deep = Color(0xFF1B0B36)
private val Glass = Color(0x1FB79CFF)
private val Glow = Brush.horizontalGradient(listOf(Color(0xFF6A2CF5), Color(0xFFB45CFF)))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Violet)) {
                Surface(color = Color.Black, contentColor = Color.White) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Deep, Color.Black))).safeDrawingPadding().padding(20.dp)) { App() }
                }
            }
        }
    }
}

@Composable
private fun GlowButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, enabled = enabled, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Glow, alpha = if (enabled) 1f else .35f)) { Text(label, color = Color.White) }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Glass)
        .border(1.dp, Violet.copy(alpha = .35f), RoundedCornerShape(24.dp)).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content)

@Composable
private fun App(vm: ChatViewModel = viewModel()) {
    var started by rememberSaveable { mutableStateOf(false) }
    when {
        vm.ready -> Chat(vm)
        else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.Center) {
            Text("LOKIVA", fontSize = 48.sp, fontWeight = FontWeight.Black, color = Violet)
            Text("Your AI. Your Phone. Your Privacy.")
            Spacer(Modifier.height(32.dp))
            Card {
                if (!started && !vm.models.model.exists()) {
                    Text("Chats are answered and stored on this phone. The one-time model download (about 2.6 GB, Wi-Fi) connects to Hugging Face, which sees your IP address.")
                    GlowButton("Get started") { started = true }
                } else {
                    Text(vm.status.ifEmpty { "Download the AI model to chat offline." })
                    if (vm.status.startsWith("Downloading") || vm.status.startsWith("Loading")) LinearProgressIndicator(Modifier.fillMaxWidth())
                    val idle = vm.status.isEmpty() || vm.status.startsWith("Download failed") || vm.status.startsWith("The model")
                    if (idle && vm.models.problem() == null && !vm.models.model.exists()) GlowButton("Download model") { vm.download() }
                }
            }
        }
    }
}

@Composable
private fun Chat(vm: ChatViewModel) {
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(vm.messages.size, vm.messages.lastOrNull()?.text?.length) {
        if (vm.messages.isNotEmpty()) list.scrollToItem(vm.messages.lastIndex, Int.MAX_VALUE / 2)
    }
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("LOKIVA", fontWeight = FontWeight.Black, color = Violet, fontSize = 22.sp)
            TextButton({ vm.clear() }, enabled = !vm.busy && vm.messages.isNotEmpty()) { Text("Delete chat") }
        }
        LazyColumn(Modifier.weight(1f), list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(vm.messages) { m ->
                Box(Modifier.fillMaxWidth(), if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                    Text(m.text.ifEmpty { "Thinking…" }, Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (m.fromUser) Color(0xFF5A27C9) else Glass).padding(14.dp))
                }
            }
        }
        if (vm.status.isNotEmpty()) Text(vm.status, color = Violet)
        OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), placeholder = { Text("Ask anything") }, maxLines = 4)
        if (vm.busy) GlowButton("Stop") { vm.stop() }
        else GlowButton("Send", input.isNotBlank()) { vm.send(input.trim()); input = "" }
    }
}
