package com.wakanakinme.aiservise.ai

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class WakanaPhase {
    SLEEPING,
    PASSIVE_WAKE,
    LISTENING_COMMAND,
    THINKING,
    SPEAKING,
    ERROR,
}

data class WakanaChatTurn(
    val id: Long,
    val isUser: Boolean,
    val textId: String,
    val jpLine: String = "",
    val actionNote: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)

data class WakanaUiSnapshot(
    val enabled: Boolean = false,
    val phase: WakanaPhase = WakanaPhase.SLEEPING,
    val jpLine: String = "",
    val subtitleId: String = "",
    val lastUserText: String = "",
    val lastActionNote: String = "",
    val errorText: String = "",
    val popupExpanded: Boolean = false,
    val micLevel: Float = 0f,
    val autoVoiceContinue: Boolean = true,
    val wakeHearing: Boolean = false,
    val passiveVadMode: Boolean = false,
    val chatHistory: List<WakanaChatTurn> = emptyList(),
)

/** Shared observable runtime state for the Wakana Kinme AI assistant across UI, Launcher, and Overlay. */
object WakanaAssistantState {
    private const val MAX_STORED_TURNS = 40
    private val nextTurnId = AtomicLong(1L)
    private val _snapshot = MutableStateFlow(WakanaUiSnapshot())
    val snapshot: StateFlow<WakanaUiSnapshot> = _snapshot.asStateFlow()

    private val listeners = CopyOnWriteArrayList<Runnable>()

    fun current(): WakanaUiSnapshot = _snapshot.value

    fun update(transform: (WakanaUiSnapshot) -> WakanaUiSnapshot) {
        _snapshot.update(transform)
        notifyListeners()
    }

    fun appendTurn(
        isUser: Boolean,
        textId: String,
        jpLine: String = "",
        actionNote: String = "",
    ) {
        val clean = textId.trim()
        if (clean.isEmpty()) return
        val turn = WakanaChatTurn(
            id = nextTurnId.getAndIncrement(),
            isUser = isUser,
            textId = clean,
            jpLine = jpLine.trim(),
            actionNote = actionNote.trim(),
        )
        _snapshot.update { prev ->
            val updated = (prev.chatHistory + turn).takeLast(MAX_STORED_TURNS)
            prev.copy(chatHistory = updated)
        }
        notifyListeners()
    }

    fun clearHistory() {
        _snapshot.update { it.copy(chatHistory = emptyList()) }
        notifyListeners()
    }

    fun resetSleeping() {
        _snapshot.value = WakanaUiSnapshot(
            enabled = false,
            phase = WakanaPhase.SLEEPING,
            jpLine = "",
            subtitleId = "",
            lastUserText = "",
            lastActionNote = "",
            errorText = "",
            popupExpanded = false,
            micLevel = 0f,
            chatHistory = emptyList(),
        )
        notifyListeners()
    }

    fun addListener(r: Runnable) {
        listeners.addIfAbsent(r)
    }

    fun removeListener(r: Runnable) {
        listeners.remove(r)
    }

    private fun notifyListeners() {
        for (l in listeners) {
            try {
                l.run()
            } catch (_: Throwable) {
            }
        }
    }
}
