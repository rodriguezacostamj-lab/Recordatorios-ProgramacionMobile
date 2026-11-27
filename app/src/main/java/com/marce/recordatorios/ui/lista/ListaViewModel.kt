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
import com.marce.recordatorios.data.auth.EstadoSesion
import com.marce.recordatorios.data.auth.GestorSesion
import com.marce.recordatorios.data.preferencias.OrdenListado
import com.marce.recordatorios.data.preferencias.PreferenciasRepository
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

data class ListaUiState(
    val contenido: ContenidoLista = ContenidoLista.Cargando,
    val enLinea: Boolean = true,
    val sincronizando: Boolean = false,
    val cambiosPendientes: Int = 0,
    val mensajeSync: String? = null,
    val emailUsuario: String? = null,
    val confirmarCierreSesion: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ListaViewModel(
    private val repositorio: RecordatorioRepository,
    preferencias: PreferenciasRepository,
    private val sincronizador: Sincronizador,
    conectividad: ConectividadObserver,
    private val gestorSesion: GestorSesion,
) : ViewModel() {

    private val reintentos = MutableStateFlow(0)
    private val confirmarCierre = MutableStateFlow(false)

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

    private val infoSesion: Flow<Pair<String?, Boolean>> =
        combine(gestorSesion.estado, confirmarCierre) { sesion, confirmar ->
            (sesion as? EstadoSesion.Activa)?.email to confirmar
        }

    val uiState: StateFlow<ListaUiState> = combine(
        contenido,
        conectividad.conectado,
        sincronizador.estado,
        repositorio.observarCantidadPendientes(),
        infoSesion,
    ) { c, enLinea, sync, pendientes, (email, confirmar) ->
        ListaUiState(
            contenido = c,
            enLinea = enLinea,
            sincronizando = sync.sincronizando,
            cambiosPendientes = pendientes,
            mensajeSync = sync.ultimoResultado?.aMensaje(),
            emailUsuario = email,
            confirmarCierreSesion = confirmar,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListaUiState())

    // ----- Eventos -----
    fun onSincronizar() {
        sincronizador.solicitar()
    }

    fun onReintentar() {
        reintentos.update { it + 1 }
    }

    /** Si hay cambios sin sincronizar, primero se pide confirmación: se perderían al cerrar sesión. */
    fun onCerrarSesion() {
        if (uiState.value.cambiosPendientes > 0) {
            confirmarCierre.value = true
        } else {
            gestorSesion.cerrarSesion()
        }
    }

    fun onConfirmarCierreSesion() {
        confirmarCierre.value = false
        gestorSesion.cerrarSesion()
    }

    fun onCancelarCierreSesion() {
        confirmarCierre.value = false
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ListaViewModel(
                    repositorio = ContenedorApp.repositorio,
                    preferencias = ContenedorApp.preferencias,
                    sincronizador = ContenedorApp.sincronizador,
                    conectividad = ContenedorApp.conectividad,
                    gestorSesion = ContenedorApp.gestorSesion,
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
    ResultadoSync.Exito -> "✓ Datos sincronizados con la nube"
    ResultadoSync.YaEnCurso -> null
    ResultadoSync.SinConexion -> "Sin conexión con la nube · los cambios se enviarán más tarde"
    ResultadoSync.SinSesion -> null
    is ResultadoSync.ErrorReintentable -> "⚠ $mensaje Se reintentará."
    is ResultadoSync.ErrorPermanente -> "✕ $mensaje"
}
