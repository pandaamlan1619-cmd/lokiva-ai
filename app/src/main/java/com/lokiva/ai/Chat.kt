package com.lokiva.ai

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun Chat(chat: ChatViewModel, back: () -> Unit) {
    BackHandler(onBack = back)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) chat.import(uri)
    }
    var draft by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(chat.messages.size, chat.messages.lastOrNull()?.text) {
        if (chat.messages.isNotEmpty()) list.scrollToItem(chat.messages.lastIndex, Int.MAX_VALUE)
    }

    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(back) { Text("Back") }
            Text("Offline chat", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            TextButton({ chat.newChat() }, enabled = !chat.busy && chat.state == ModelState.READY) { Text("New chat") }
        }
        when (chat.state) {
            ModelState.MISSING -> Glass(Modifier.fillMaxWidth()) {
                Text("Add the AI model", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Download Qwen3-0.6B.litertlm (about 590 MB), then choose it here. Chat then works without internet.", color = Mist)
                Spacer(Modifier.height(16.dp))
                NeonButton("Choose model file") { picker.launch(arrayOf("*/*")) }
            }
            ModelState.IMPORTING -> Text("Copying model… ${chat.progress / 1_000_000} MB", color = Mist)
            ModelState.LOADING -> {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Neon)
                Text("Loading model…", color = Mist)
            }
            ModelState.READY -> Unit
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chat.messages) { message ->
                Glass(Modifier.fillMaxWidth().padding(start = if (message.fromUser) 48.dp else 0.dp)) {
                    Text(if (message.fromUser) "You" else "LOKIVA", color = Neon, style = MaterialTheme.typography.labelMedium)
                    Text(message.text.ifEmpty { "…" })
                }
            }
        }
        if (chat.error.isNotEmpty()) Text(chat.error, color = Mist)
        if (chat.state == ModelState.READY) {
            OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth(), placeholder = { Text("Ask anything") }, maxLines = 4)
            NeonButton(if (chat.busy) "Stop" else "Send") {
                if (chat.busy) chat.stop() else if (draft.isNotBlank()) {
                    chat.send(draft)
                    draft = ""
                }
            }
        }
    }
}
