package com.lokiva.ai

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(val fromUser: Boolean, val text: String)

enum class ModelState { MISSING, IMPORTING, LOADING, READY }

/** Runs the model on the phone. Messages stay in memory and are never uploaded. */
class ChatViewModel(app: Application) : AndroidViewModel(app) {
    // One thread for all engine work, so load, reply and close never overlap.
    private val executor = Executors.newSingleThreadExecutor()
    private val worker = executor.asCoroutineDispatcher()

    private val modelFile = File(app.filesDir, "model.litertlm")
    private var engine: Engine? = null
    @Volatile private var conversation: Conversation? = null

    val messages = mutableStateListOf<ChatMessage>()
    var state by mutableStateOf(if (modelFile.exists()) ModelState.LOADING else ModelState.MISSING)
        private set
    var busy by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0L)
        private set
    var error by mutableStateOf("")
        private set

    init {
        if (modelFile.exists()) viewModelScope.launch { load() }
    }

    fun import(uri: Uri) {
        if (state == ModelState.IMPORTING || state == ModelState.LOADING) return
        state = ModelState.IMPORTING
        progress = 0
        error = ""
        viewModelScope.launch {
            val temp = File(modelFile.path + ".part")
            try {
                withContext(worker) {
                    val input = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: error("Couldn’t open that file.")
                    input.use { source ->
                        temp.outputStream().use { target ->
                            val buffer = ByteArray(1 shl 20)
                            var total = 0L
                            var shown = 0L
                            while (true) {
                                val read = source.read(buffer)
                                if (read < 0) break
                                target.write(buffer, 0, read)
                                total += read
                                if (total - shown >= 10_000_000) {
                                    shown = total
                                    withContext(kotlinx.coroutines.Dispatchers.Main) { progress = total }
                                }
                            }
                        }
                    }
                    check(temp.renameTo(modelFile)) { "Couldn’t save the model." }
                }
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                temp.delete()
                state = ModelState.MISSING
                error = "Import failed. ${e.message}"
            }
        }
    }

    private suspend fun load() {
        state = ModelState.LOADING
        try {
            withContext(worker) {
                val created = Engine(
                    EngineConfig(
                        modelPath = modelFile.path,
                        backend = Backend.CPU(),
                        cacheDir = getApplication<Application>().cacheDir.path,
                    )
                )
                created.initialize()
                engine = created
                conversation = newConversation(created)
            }
            state = ModelState.READY
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            withContext(worker) { closeEngine() }
            modelFile.delete()
            state = ModelState.MISSING
            error = "This model didn’t load, so it was removed. ${e.message}"
        }
    }

    // "/no_think" is Qwen3's switch for turning off long reasoning.
    private fun newConversation(engine: Engine) = engine.createConversation(
        ConversationConfig(
            systemInstruction = Contents.of("You are LOKIVA AI, a helpful assistant. /no_think")
        )
    )

    fun send(text: String) {
        if (state != ModelState.READY || busy || text.isBlank()) return
        busy = true
        error = ""
        messages.add(ChatMessage(true, text.trim()))
        messages.add(ChatMessage(false, ""))
        val index = messages.lastIndex
        viewModelScope.launch {
            val raw = StringBuilder()
            try {
                withContext(worker) {
                    checkNotNull(conversation).sendMessageAsync(text.trim()).collect { chunk ->
                        raw.append(chunk.toString())
                        val visible = withoutThinking(raw.toString())
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            messages[index] = ChatMessage(false, visible)
                        }
                    }
                }
            } catch (e: CancellationException) {
                // Stop button: keep the partial reply.
            } catch (e: Exception) {
                error = "No reply. Try “New chat”. ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    private fun withoutThinking(text: String) =
        text.replace(Regex("<think>.*?(</think>|$)", RegexOption.DOT_MATCHES_ALL), "").trimStart()

    fun stop() {
        if (busy) conversation?.cancelProcess()
    }

    fun newChat() {
        if (busy || state != ModelState.READY) return
        busy = true
        error = ""
        messages.clear()
        viewModelScope.launch {
            try {
                withContext(worker) {
                    conversation?.close()
                    conversation = null
                    conversation = newConversation(checkNotNull(engine))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Couldn’t start a new chat. ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    /** Called on log out so the next account can't see or continue this chat. */
    fun forget() {
        stop()
        messages.clear()
        viewModelScope.launch {
            withContext(worker) {
                val current = engine ?: return@withContext
                conversation?.close()
                conversation = null
                conversation = newConversation(current)
            }
        }
    }

    private fun closeEngine() {
        conversation?.close()
        conversation = null
        engine?.close()
        engine = null
    }

    override fun onCleared() {
        conversation?.cancelProcess()
        executor.execute { closeEngine() }
        executor.shutdown()
    }
}
