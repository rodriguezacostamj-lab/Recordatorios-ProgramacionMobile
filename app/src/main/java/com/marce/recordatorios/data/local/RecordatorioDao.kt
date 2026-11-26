package com.marce.recordatorios.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordatorioDao {

    // ---------- CONSULTAS OBSERVABLES (Flow): la interfaz se actualiza sola ----------

    /** Listado completo (sin los marcados para borrar). */
    @Query("SELECT * FROM recordatorios WHERE estado_sync != 'PENDIENTE_BORRADO'")
    fun observarTodos(): Flow<List<RecordatorioEntity>>

    /** FILTRO POR ESTADO: solo los no completados. */
    @Query("SELECT * FROM recordatorios WHERE completado = 0 AND estado_sync != 'PENDIENTE_BORRADO'")
    fun observarNoCompletados(): Flow<List<RecordatorioEntity>>

    /** Un recordatorio por identificador. */
    @Query("SELECT * FROM recordatorios WHERE id = :id AND estado_sync != 'PENDIENTE_BORRADO'")
    fun observarPorId(id: String): Flow<RecordatorioEntity?>

    /** Cantidad de cambios que todavía no llegaron al servidor. */
    @Query("SELECT COUNT(*) FROM recordatorios WHERE estado_sync IN ('PENDIENTE', 'PENDIENTE_BORRADO', 'ERROR')")
    fun observarCantidadPendientes(): Flow<Int>

    // ---------- OPERACIONES PUNTUALES (suspend) ----------

    @Query("SELECT * FROM recordatorios WHERE id = :id")
    suspend fun buscarPorId(id: String): RecordatorioEntity?

    @Query("SELECT * FROM recordatorios WHERE estado_sync IN ('PENDIENTE', 'PENDIENTE_BORRADO', 'ERROR') ORDER BY actualizado_en ASC")
    suspend fun buscarPendientesDeSincronizar(): List<RecordatorioEntity>

    /** Inserta si no existe, actualiza si ya existe (mismo id → nunca duplica). */
    @Upsert
    suspend fun guardar(recordatorio: RecordatorioEntity)

    @Upsert
    suspend fun guardarTodos(recordatorios: List<RecordatorioEntity>)

    @Query(
        """
        UPDATE recordatorios
        SET completado = :completado, fecha_completado = :fechaCompletado,
            actualizado_en = :ahora, estado_sync = 'PENDIENTE'
        WHERE id = :id
        """
    )
    suspend fun actualizarCompletado(id: String, completado: Boolean, fechaCompletado: Long?, ahora: Long)

    @Query("UPDATE recordatorios SET estado_sync = :estado WHERE id = :id")
    suspend fun actualizarEstadoSync(id: String, estado: String)

    /** Borrado "lógico": se oculta ya, se borra de verdad cuando el servidor lo confirma. */
    @Query("UPDATE recordatorios SET estado_sync = 'PENDIENTE_BORRADO', actualizado_en = :ahora WHERE id = :id")
    suspend fun marcarParaBorrar(id: String, ahora: Long)

    @Query("DELETE FROM recordatorios WHERE id = :id")
    suspend fun eliminarDefinitivo(id: String)

    /** Al cerrar sesión o cambiar de cuenta: no quedan datos de la cuenta anterior. */
    @Query("DELETE FROM recordatorios")
    suspend fun borrarTodo()
}
