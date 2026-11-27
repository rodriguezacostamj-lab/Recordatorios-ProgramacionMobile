package com.marce.recordatorios.data

import android.util.Log
import com.marce.recordatorios.data.auth.EstadoSesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

data class EstadoSincronizacion(
    val sincronizando: Boolean = false,
    val ultimoResultado: ResultadoSync? = null,
)

/**
 * Decide CUÁNDO sincronizar: al iniciar sesión, al recuperar la red, cuando aparecen
 * cambios pendientes o cuando el usuario lo pide. Varios pedidos simultáneos se agrupan en uno.
 */
class Sincronizador(
    private val repositorio: RecordatorioRepository,
    private val conectividad: ConectividadObserver,
    private val sesion: Flow<EstadoSesion>,
    private val alcance: CoroutineScope,
) {
    private val _estado = MutableStateFlow(EstadoSincronizacion())
    val estado: StateFlow<EstadoSincronizacion> = _estado.asStateFlow()

    private val enCurso = AtomicBoolean(false)

    @Volatile
    private var hayOtroPedido = false

    fun iniciar() {
        alcance.launch {
            combine(conectividad.conectado, sesion) { conectado, s -> conectado && s is EstadoSesion.Activa }
                .distinctUntilChanged()
                .catch { Log.e("Sync", "Error observando red y sesión", it) }
                .collect { puedeSincronizar -> if (puedeSincronizar) solicitar() }
        }
        alcance.launch {
            repositorio.observarCantidadPendientes()
                .distinctUntilChanged()
                .catch { Log.e("Sync", "Error observando pendientes", it) }
                .collect { pendientes -> if (pendientes > 0) solicitar() }
        }
    }

    /** Si ya hay una sincronización corriendo, no lanza otra: la anota para después. */
    fun solicitar() {
        if (!enCurso.compareAndSet(false, true)) {
            hayOtroPedido = true
            return
        }
        alcance.launch {
            try {
                do {
                    hayOtroPedido = false
                    _estado.update { it.copy(sincronizando = true) }
                    val resultado = sincronizarConReintentos()
                    _estado.update { EstadoSincronizacion(sincronizando = false, ultimoResultado = resultado) }
                } while (hayOtroPedido)
            } finally {
                enCurso.set(false)
            }
        }
    }

    /** Reintentos limitados con espera creciente (1 s, 2 s), solo ante errores transitorios. */
    private suspend fun sincronizarConReintentos(maxIntentos: Int = 3): ResultadoSync {
        var intento = 1
        var espera = 1_000L
        var resultado = sincronizarSeguro()
        while (resultado is ResultadoSync.ErrorReintentable && intento < maxIntentos) {
            delay(espera)
            espera *= 2
            intento++
            resultado = sincronizarSeguro()
        }
        return resultado
    }

    private suspend fun sincronizarSeguro(): ResultadoSync {
        if (!conectividad.hayConexion()) return ResultadoSync.SinConexion
        return try {
            repositorio.sincronizar()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Sync", "Error de almacenamiento durante la sincronización", e)
            ResultadoSync.ErrorReintentable("No se pudo acceder a los datos guardados.")
        }
    }
}
