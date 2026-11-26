package com.marce.recordatorios.data.remoto

/** Contrato del servicio: exactamente lo que viaja en el JSON. */
data class RecordatorioDto(
    val id: String,
    val titulo: String,
    val descripcion: String?,
    val categoria: String,
    val prioridad: String,
    val completado: Boolean,
    val fechaCompletado: String?,   // "2026-11-21"
    val fechaLimite: String?,
    val actualizadoEn: Long,
)