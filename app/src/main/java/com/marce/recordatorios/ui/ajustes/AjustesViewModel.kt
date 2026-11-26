package com.marce.recordatorios.ui.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.marce.recordatorios.data.ContenedorApp
import com.marce.recordatorios.data.preferencias.OrdenListado
import com.marce.recordatorios.data.preferencias.Preferencias
import com.marce.recordatorios.data.preferencias.PreferenciasRepository
import com.marce.recordatorios.data.preferencias.Tema
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AjustesViewModel(
    private val repositorio: PreferenciasRepository,
) : ViewModel() {


    val preferencias: StateFlow<Preferencias> = repositorio.preferencias.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = Preferencias(),
    )

    // Las escrituras son suspendidas: se lanzan en viewModelScope, sin bloquear la interfaz
    fun onTemaChange(tema: Tema) {
        viewModelScope.launch { repositorio.cambiarTema(tema) }
    }

    fun onMostrarCompletadosChange(mostrar: Boolean) {
        viewModelScope.launch { repositorio.cambiarMostrarCompletados(mostrar) }
    }

    fun onOrdenChange(orden: OrdenListado) {
        viewModelScope.launch { repositorio.cambiarOrden(orden) }
    }

    fun onProbarValorInvalido() {
        viewModelScope.launch { repositorio.guardarOrdenInvalido() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AjustesViewModel(ContenedorApp.preferencias) }
        }
    }
}