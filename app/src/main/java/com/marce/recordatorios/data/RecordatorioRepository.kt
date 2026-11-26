package com.marce.recordatorios.data

import com.marce.recordatorios.model.Categoria
import com.marce.recordatorios.model.Prioridad
import com.marce.recordatorios.model.Recordatorio
import kotlinx.coroutines.flow.Flow

/** El puerto. Los ViewModels dependen de esto, no de Room ni de Firebase. */
interface RecordatorioRepository {

    // Lecturas observables: siempre desde Room
    fun observarRecordatorios(mostrarCompletados: Boolean): Flow<List<Recordatorio>>
    fun observarRecordatorio(id: String): Flow<Recordatorio?>
    fun observarCantidadPendientes(): Flow<Int>

    // Escrituras: primero en Room, marcadas como pendientes
    suspend fun guardar(
        titulo: String,
        descripcion: String?,
        categoria: Categoria,
        prioridad: Prioridad,
    ): Recordatorio

    suspend fun cambiarCompletado(id: String, completado: Boolean)
    suspend fun eliminar(id: String)

    // Coordinación con la nube
    suspend fun sincronizar(): ResultadoSync
}

/** Cómo terminó una sincronización completa. */
sealed interface ResultadoSync {
    data object Exito : ResultadoSync
    data object YaEnCurso : ResultadoSync
    data object SinConexion : ResultadoSync
    data object SinSesion : ResultadoSync
    data class ErrorReintentable(val mensaje: String) : ResultadoSync   // timeout, error del servicio
    data class ErrorPermanente(val mensaje: String) : ResultadoSync     // permiso denegado, datos inválidos
}
