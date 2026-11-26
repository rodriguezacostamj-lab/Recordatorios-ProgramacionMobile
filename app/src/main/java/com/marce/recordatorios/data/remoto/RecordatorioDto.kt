package com.marce.recordatorios.data.remoto

/**
 * Contrato remoto: cómo se guarda un recordatorio en Firestore,
 * en users/{uid}/reminders/{id}. El id del documento es el mismo UUID que en Room.
 */
data class RecordatorioDto(
    val id: String,
    val titulo: String,
    val descripcion: String?,
    val categoria: String,
    val prioridad: String,
    val completado: Boolean,
    val fechaCompletado: String?,   // "2026-11-25"
    val fechaLimite: String?,
    val actualizadoEn: Long,
)

/** DTO → documento de Firestore. Conversión manual: sin reflexión, segura con R8 en release. */
fun RecordatorioDto.aMapa(): Map<String, Any?> = mapOf(
    "titulo" to titulo,
    "descripcion" to descripcion,
    "categoria" to categoria,
    "prioridad" to prioridad,
    "completado" to completado,
    "fechaCompletado" to fechaCompletado,
    "fechaLimite" to fechaLimite,
    "actualizadoEn" to actualizadoEn,
)

/** Documento de Firestore → DTO. Si faltan campos obligatorios, devuelve null y el documento se ignora. */
fun recordatorioDtoDesdeMapa(id: String, datos: Map<String, Any?>): RecordatorioDto? {
    val titulo = datos["titulo"] as? String ?: return null
    val categoria = datos["categoria"] as? String ?: return null
    val prioridad = datos["prioridad"] as? String ?: return null
    return RecordatorioDto(
        id = id,
        titulo = titulo,
        descripcion = datos["descripcion"] as? String,
        categoria = categoria,
        prioridad = prioridad,
        completado = datos["completado"] as? Boolean ?: false,
        fechaCompletado = datos["fechaCompletado"] as? String,
        fechaLimite = datos["fechaLimite"] as? String,
        actualizadoEn = (datos["actualizadoEn"] as? Number)?.toLong() ?: 0L,
    )
}
