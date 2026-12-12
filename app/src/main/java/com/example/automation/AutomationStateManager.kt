package com.example.automation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AutomationPhase {
    IDLE,
    RUNNING,
    STOPPED,
    ERROR
}

data class AutomationState(
    val overlayRunning: Boolean = false,
    val accessibilityConnected: Boolean = false,
    val phase: AutomationPhase = AutomationPhase.IDLE,
    val statusMessage: String = "Painel pronto",
    val errorMessage: String? = null,
    val cycleCount: Int = 0
)

object AutomationStateManager {
    private val _state = MutableStateFlow(AutomationState())
    val state: StateFlow<AutomationState> = _state.asStateFlow()

    @Volatile
    var liveDelayMs: Int? = null
        private set

    fun setLiveDelayMs(delayMs: Int) {
        liveDelayMs = delayMs.coerceIn(0, 800)
    }

    fun setOverlayRunning(running: Boolean) {
        _state.update { current ->
            current.copy(
                overlayRunning = running,
                phase = if (!running && current.phase != AutomationPhase.ERROR) AutomationPhase.IDLE else current.phase,
                statusMessage = if (running) "Pronto para iniciar" else "Painel inativo",
                errorMessage = if (running) null else current.errorMessage
            )
        }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _state.update { it.copy(accessibilityConnected = connected) }
    }

    fun setRunning(message: String = "Enviando em loop...") {
        _state.update {
            it.copy(
                phase = AutomationPhase.RUNNING,
                statusMessage = message,
                errorMessage = null
            )
        }
    }

    fun incrementCycle() {
        _state.update {
            it.copy(cycleCount = it.cycleCount + 1)
        }
    }

    fun setStopped(message: String = "Parado") {
        _state.update {
            it.copy(
                phase = AutomationPhase.STOPPED,
                statusMessage = message,
                errorMessage = null
            )
        }
    }

    fun setError(error: String) {
        _state.update {
            it.copy(
                phase = AutomationPhase.ERROR,
                statusMessage = "Erro",
                errorMessage = error
            )
        }
    }
}
