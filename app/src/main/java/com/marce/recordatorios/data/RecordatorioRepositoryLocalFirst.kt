package com.marce.recordatorios.data

import com.marce.recordatorios.data.local.RecordatorioDao
import com.marce.recordatorios.data.local.RecordatorioEntity
import com.marce.recordatorios.data.remoto.RecordatorioRemoteDataSource
import com.marce.recordatorios.data.remoto.ResultadoRemoto
import com.marce.recordatorios.model.Categoria
import com.marce.recordatorios.model.EstadoSync
import com.marce.recordatorios.model.Prioridad
import com.marce.recordatorios.model.Recordatorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import java.time.LocalDate
import java.util.UUID

/**
 * Local-first: Room es la fuente de verdad para la interfaz.
 * El servidor solo actualiza Room; la interfaz nunca lee de la red.
 */
class RecordatorioRepositoryLocalFirst(
    private val dao: RecordatorioDao,
    private val remoto: RecordatorioRemoteDataSource,
) : RecordatorioRepository {

    private val mutexSync = Mutex()

    // ===================== LECTURAS (desde Room) =====================

    override fun observarRecordatorios(mostrarCompletados: Boolean): Flow<List<Recordatorio>> {
        val consulta = if (mostrarCompletados) dao.observarTodos() else dao.observarNoCompletados()
        return consulta.map { it.aDominioSeguro() }
    }

    override fun observarRecordatorio(id: String): Flow<Recordatorio?> =
        dao.observarPorId(id).map { entity ->
            entity?.let { listOf(it).aDominioSeguro().firstOrNull() }
        }

    override fun observarCantidadPendientes(): Flow<Int> = dao.observarCantidadPendientes()

    // ===================== ESCRITURAS (primero en Room) =====================

    override suspend fun guardar(
        titulo: String,
        descripcion: String?,
        categoria: Categoria,
        prioridad: Prioridad,
    ): Recordatorio {
        val nuevo = RecordatorioEntity(
            id = UUID.randomUUID().toString(),      // id estable: se genera UNA vez, acá
            titulo = titulo,
            descripcion = descripcion,
            categoria = categoria.nombre,
            prioridad = prioridad.codigo,
            completado = false,
            fechaCompletado = null,
            fechaLimite = null,
            actualizadoEn = System.currentTimeMillis(),
            estadoSync = EstadoSync.PENDIENTE.name,
        )
        dao.guardar(nuevo)                           // aparece en pantalla al instante, con o sin red
        return nuevo.aDominio()
    }

    override suspend fun cambiarCompletado(id: String, completado: Boolean) {
        val fecha = if (completado) LocalDate.now().toEpochDay() else null
        dao.actualizarCompletado(id, completado, fecha, System.currentTimeMillis())
    }

    override suspend fun eliminar(id: String) {
        dao.marcarParaBorrar(id, System.currentTimeMillis())
    }

    // ===================== SINCRONIZACIÓN =====================

    override suspend fun sincronizar(): ResultadoSync {
        if (!mutexSync.tryLock()) return ResultadoSync.YaEnCurso   // nunca dos a la vez
        try {
            var rechazados = 0
            // 1) Subir los cambios locales pendientes
            for (local in dao.buscarPendientesDeSincronizar()) {
                val paso = if (local.estadoSync == EstadoSync.PENDIENTE_BORRADO.name) {
                    subirBorrado(local)
                } else {
                    subirCambio(local)
                }
                when (paso) {
                    Paso.Ok -> Unit
                    Paso.Rechazado -> rechazados++
                    is Paso.Cortar -> return paso.resultado
                }
            }
            // 2) Bajar los cambios del servidor
            return bajarCambiosRemotos(rechazados)
        } finally {
            mutexSync.unlock()
        }
    }

    private suspend fun subirCambio(local: RecordatorioEntity): Paso =
        when (val resultado = remoto.guardar(local.aDto())) {
            is ResultadoRemoto.Exito -> {
                // Solo se marca como sincronizado si no cambió mientras se enviaba
                val actual = dao.buscarPorId(local.id)
                if (actual != null && actual.actualizadoEn == local.actualizadoEn) {
                    dao.guardar(resultado.datos.aEntity(EstadoSync.SINCRONIZADO))
                }
                Paso.Ok
            }
            is ResultadoRemoto.SolicitudInvalida -> {
                dao.actualizarEstadoSync(local.id, EstadoSync.RECHAZADO.name)
                Paso.Rechazado
            }
            ResultadoRemoto.SinConexion -> Paso.Cortar(ResultadoSync.SinConexion)  // queda PENDIENTE
            else -> {
                dao.actualizarEstadoSync(local.id, EstadoSync.ERROR.name)
                Paso.Cortar(resultado.aResultadoSync())
            }
        }

    private suspend fun subirBorrado(local: RecordatorioEntity): Paso =
        when (val resultado = remoto.eliminar(local.id)) {
            is ResultadoRemoto.Exito -> {
                dao.eliminarDefinitivo(local.id)
                Paso.Ok
            }
            is ResultadoRemoto.SolicitudInvalida ->
                if (resultado.codigo == 404) {
                    dao.eliminarDefinitivo(local.id)       // ya no existía en el servidor
                    Paso.Ok
                } else {
                    dao.actualizarEstadoSync(local.id, EstadoSync.RECHAZADO.name)
                    Paso.Rechazado
                }
            else -> Paso.Cortar(resultado.aResultadoSync())  // sigue como PENDIENTE_BORRADO
        }

    private suspend fun bajarCambiosRemotos(rechazados: Int): ResultadoSync =
        when (val resultado = remoto.obtenerTodos()) {
            is ResultadoRemoto.Exito -> {
                // No se pisan cambios locales que todavía no se enviaron
                val aGuardar = resultado.datos.filter { dto ->
                    val local = dao.buscarPorId(dto.id)
                    local == null || local.estadoSync == EstadoSync.SINCRONIZADO.name
                }.map { it.aEntity() }
                dao.guardarTodos(aGuardar)                   // upsert por id: nunca duplica
                if (rechazados > 0) {
                    ResultadoSync.ErrorPermanente("El servidor rechazó $rechazados recordatorio(s).")
                } else {
                    ResultadoSync.Exito
                }
            }
            else -> resultado.aResultadoSync()
        }
}

/** Resultado de procesar un registro pendiente. */
private sealed interface Paso {
    data object Ok : Paso
    data object Rechazado : Paso
    data class Cortar(val resultado: ResultadoSync) : Paso
}

/** Traduce el resultado HTTP a un resultado de sincronización. */
private fun ResultadoRemoto<*>.aResultadoSync(): ResultadoSync = when (this) {
    is ResultadoRemoto.Exito -> ResultadoSync.Exito
    ResultadoRemoto.SinConexion -> ResultadoSync.SinConexion
    ResultadoRemoto.Timeout -> ResultadoSync.ErrorReintentable("El servidor no respondió a tiempo (timeout).")
    is ResultadoRemoto.ErrorServidor -> ResultadoSync.ErrorReintentable("Error del servidor ($codigo).")
    is ResultadoRemoto.SolicitudInvalida -> ResultadoSync.ErrorPermanente("El servidor rechazó la solicitud ($codigo).")
    is ResultadoRemoto.DatosInvalidos -> ResultadoSync.ErrorReintentable("La respuesta del servidor no es válida.")
}