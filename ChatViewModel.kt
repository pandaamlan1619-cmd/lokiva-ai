package com.lokiva.app

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.*

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    val models = ModelManager(app)
    private val store = ChatStore(app)
    var messages by mutableStateOf(store.load()); private set
    var ready by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var status by mutableStateOf(models.problem() ?: ""); private set
    private var engine: Engine? = null
    private var chat: Conversation? = null

    init {
        viewModelScope.launch {
            while (models.problem() == null && !models.model.exists()) {
                models.poll()?.let { status = it }
                delay(1000)
            }
            if (models.problem() == null) load()
        }
    }

    fun download() { models.start(); status = "Starting…" }

    private suspend fun load() {
        status = "Loading the model on your phone…"
        try {
            withContext(Dispatchers.IO) {
                fun open(b: Backend) = Engine(EngineConfig(modelPath = models.model.path, backend = b,
                    cacheDir = getApplication<Application>().cacheDir.path)).also { it.initialize() }
                engine = runCatching { open(Backend.GPU()) }.getOrElse { open(Backend.CPU()) }
                newChat()
            }
            ready = true; status = ""
        } catch (e: Throwable) {
            models.delete()
            status = "The model couldn’t load. Download it again. (${e.message})"
        }
    }

    private fun newChat() {
        chat?.close()
        chat = engine?.createConversation(ConversationConfig(
            systemInstruction = Contents.of("You are LOKIVA, a helpful assistant running on the user's phone."),
            initialMessages = messages.takeLast(10).map { if (it.fromUser) Message.user(it.text) else Message.model(it.text) }
        ))
    }

    fun send(text: String) {
        val c = chat ?: return
        busy = true; status = ""
        messages = messages + Msg(true, text) + Msg(false, "")
        viewModelScope.launch {
            try {
                c.sendMessageAsync(text).collect { chunk ->
                    val last = messages.last()
                    messages = messages.dropLast(1) + last.copy(text = last.text + chunk.toString())
                }
            } catch (e: Throwable) {
                status = "Reply stopped. Try a shorter message or clear the chat."
            } finally {
                store.save(messages); busy = false
            }
        }
    }

    fun stop() { chat?.cancelProcess() }

    fun clear() { messages = emptyList(); store.delete(); newChat() }

    override fun onCleared() { chat?.close(); engine?.close() }
}
