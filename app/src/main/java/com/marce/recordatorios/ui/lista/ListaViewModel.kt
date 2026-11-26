package com.marce.recordatorios.ui.lista

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.marce.recordatorios.data.ConectividadObserver
import com.marce.recordatorios.data.ContenedorApp
import com.marce.recordatorios.data.RecordatorioRepository
import com.marce.recordatorios.data.ResultadoSync
import com.marce.recordatorios.data.Sincronizador
import com.marce.recordatorios.data.preferencias.OrdenListado
import com.marce.recordatorios.data.preferencias.PreferenciasRepository
import com.marce.recordatorios.data.remoto.ModoServidor
import com.marce.recordatorios.data.remoto.ServidorSimulado
import com.marce.recordatorios.model.Recordatorio
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Contenido del listado: estados excluyentes. */
sealed interface ContenidoLista {
    data object Cargando : ContenidoLista
    data object Vacio : ContenidoLista
    data class ConDatos(val recordatorios: List<Recordatorio>) : ContenidoLista
    data class Error(val mensaje: String) : ContenidoLista
}

/** El contenido + la información de red y sincronización, que conviven con él. */
data class ListaUiState(
    val contenido: ContenidoLista = ContenidoLista.Cargando,
    val enLinea: Boolean = true,
    val sincronizando: Boolean = false,
    val cambiosPendientes: Int = 0,
    val mensajeSync: String? = null,
    val modoServidor: ModoServidor = ModoServidor.NORMAL,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ListaViewModel(
    private val repositorio: RecordatorioRepository,
    preferencias: PreferenciasRepository,
    private val sincronizador: Sincronizador,
    conectividad: ConectividadObserver,
    private val servidorSimulado: ServidorSimulado?,
) : ViewModel() {

    private val reintentos = MutableStateFlow(0)
    private val modoServidor = MutableStateFlow(servidorSimulado?.modo ?: ModoServidor.NORMAL)

    /** Room + preferencias: cada cambio en cualquiera de los dos recalcula la lista. */
    private val contenido: Flow<ContenidoLista> = reintentos
        .flatMapLatest { preferencias.preferencias }
        .flatMapLatest { prefs ->
            repositorio.observarRecordatorios(prefs.mostrarCompletados)
                .map { lista -> ordenar(lista, prefs.orden) }
        }
        .map<List<Recordatorio>, ContenidoLista> { lista ->
            if (lista.isEmpty()) ContenidoLista.Vacio else ContenidoLista.ConDatos(lista)
        }
        .catch { emit(ContenidoLista.Error("No se pudieron leer los recordatorios guardados.")) }

    val uiState: StateFlow<ListaUiState> = combine(
        contenido,
        conectividad.conectado,
        sincronizador.estado,
        repositorio.observarCantidadPendientes(),
        modoServidor,
    ) { c, enLinea, sync, pendientes, modo ->
        ListaUiState(
            contenido = c,
            enLinea = enLinea,
            sincronizando = sync.sincronizando,
            cambiosPendientes = pendientes,
            mensajeSync = sync.ultimoResultado?.aMensaje(),
            modoServidor = modo,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListaUiState())

    // ----- Eventos -----
    fun onSincronizar() {
        sincronizador.solicitar()
    }

    fun onReintentar() {
        reintentos.update { it + 1 }
    }

    fun onModoServidorChange(modo: ModoServidor) {
        servidorSimulado?.modo = modo
        modoServidor.value = modo
        sincronizador.solicitar()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ListaViewModel(
                    repositorio = ContenedorApp.repositorio,
                    preferencias = ContenedorApp.preferencias,
                    sincronizador = ContenedorApp.sincronizador,
                    conectividad = ContenedorApp.conectividad,
                    servidorSimulado = ContenedorApp.servidorSimulado,
                )
            }
        }
    }
}

private fun ordenar(lista: List<Recordatorio>, orden: OrdenListado): List<Recordatorio> = when (orden) {
    OrdenListado.PRIORIDAD -> lista.sortedByDescending { it.prioridad.nivel }
    OrdenListado.FECHA -> lista.sortedBy { it.fechaLimite?.toEpochDay() ?: Long.MAX_VALUE }
    OrdenListado.TITULO -> lista.sortedBy { it.titulo.lowercase() }
}

private fun ResultadoSync.aMensaje(): String? = when (this) {
    ResultadoSync.Exito -> "✓ Datos sincronizados con el servidor"
    ResultadoSync.YaEnCurso -> null
    ResultadoSync.SinConexion -> "Sin conexión con el servidor · los cambios se enviarán más tarde"
    is ResultadoSync.ErrorReintentable -> "⚠ $mensaje Se reintentará."
    is ResultadoSync.ErrorPermanente -> "✕ $mensaje"
}