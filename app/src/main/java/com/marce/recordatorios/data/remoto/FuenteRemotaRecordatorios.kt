package com.marce.recordatorios.data.remoto

/**
 * Puerto de la fuente remota. El repositorio depende de esta interfaz;
 * hoy la implementa Firestore, mañana podría ser otra API sin tocar el resto.
 */
interface FuenteRemotaRecordatorios {
    suspend fun obtenerTodos(uid: String): ResultadoRemoto<List<RecordatorioDto>>
    suspend fun guardar(uid: String, dto: RecordatorioDto): ResultadoRemoto<RecordatorioDto>
    suspend fun eliminar(uid: String, id: String): ResultadoRemoto<Unit>
}
