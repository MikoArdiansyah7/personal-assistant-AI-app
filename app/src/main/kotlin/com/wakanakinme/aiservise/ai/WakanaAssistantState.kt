package com.wakanakinme.aiservise.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.CopyOnWriteArrayList

enum class WakanaPhase {
    SLEEPING,
    PASSIVE_WAKE,
    LISTENING_COMMAND,
    THINKING,
    SPEAKING,
    ERROR,
}

data class WakanaUiSnapshot(
    val enabled: Boolean = false,
    val phase: WakanaPhase = WakanaPhase.SLEEPING,
    val jpLine: String = "",
    val subtitleId: String = "",
    val lastUserText: String = "",
    val lastActionNote: String = "",
    val errorText: String = "",
)

/** Shared observable runtime state for the Wakana Kinme AI assistant across UI, Launcher, and Overlay. */
object WakanaAssistantState {
    private val _snapshot = MutableStateFlow(WakanaUiSnapshot())
    val snapshot: StateFlow<WakanaUiSnapshot> = _snapshot.asStateFlow()

    private val listeners = CopyOnWriteArrayList<Runnable>()

    fun current(): WakanaUiSnapshot = _snapshot.value

    fun update(transform: (WakanaUiSnapshot) -> WakanaUiSnapshot) {
        _snapshot.update(transform)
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
