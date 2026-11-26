package com.marce.recordatorios.ui.detalle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.marce.recordatorios.data.ContenedorApp
import com.marce.recordatorios.data.RecordatorioRepository
import com.marce.recordatorios.model.Recordatorio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetalleUiState {
    data object Cargando : DetalleUiState
    data class Encontrado(val recordatorio: Recordatorio) : DetalleUiState
    data class Error(val mensaje: String) : DetalleUiState
}

class DetalleViewModel(
    private val repositorio: RecordatorioRepository,
    private val id: String,
) : ViewModel() {

    /** Observa Room: si el registro cambia (completar, sincronizar), la pantalla se actualiza sola. */
    val uiState: StateFlow<DetalleUiState> = repositorio.observarRecordatorio(id)
        .map<Recordatorio?, DetalleUiState> { recordatorio ->
            if (recordatorio != null) {
                DetalleUiState.Encontrado(recordatorio)
            } else {
                DetalleUiState.Error("El recordatorio no existe o fue eliminado.")
            }
        }
        .catch { emit(DetalleUiState.Error("No se pudo leer el recordatorio guardado.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalleUiState.Cargando)

    private val _eliminado = MutableStateFlow(false)
    val eliminado: StateFlow<Boolean> = _eliminado.asStateFlow()

    fun onCambiarCompletado(completado: Boolean) {
        viewModelScope.launch { repositorio.cambiarCompletado(id, completado) }
    }

    fun onEliminar() {
        viewModelScope.launch {
            repositorio.eliminar(id)
            _eliminado.value = true
        }
    }

    companion object {
        fun factory(id: String): ViewModelProvider.Factory = viewModelFactory {
            initializer { DetalleViewModel(ContenedorApp.repositorio, id) }
        }
    }
}