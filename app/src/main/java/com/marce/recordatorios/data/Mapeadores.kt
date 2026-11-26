package com.marce.recordatorios.data

import android.util.Log
import com.marce.recordatorios.data.local.RecordatorioEntity
import com.marce.recordatorios.data.remoto.RecordatorioDto
import com.marce.recordatorios.model.Categoria
import com.marce.recordatorios.model.Estado
import com.marce.recordatorios.model.EstadoSync
import com.marce.recordatorios.model.Prioridad
import com.marce.recordatorios.model.Recordatorio
import java.time.LocalDate

// ===================== Entity (Room) → Dominio =====================
fun RecordatorioEntity.aDominio(): Recordatorio {
    val hoy = LocalDate.now()
    val estadoDominio = if (completado) {
        val fecha = fechaCompletado?.let { LocalDate.ofEpochDay(it) } ?: hoy
        Estado.Completado(if (fecha.isAfter(hoy)) hoy else fecha)
    } else {
        Estado.Pendiente
    }
    return Recordatorio(
        id = id,
        titulo = titulo,
        categoria = Categoria.desdeNombre(categoria) ?: Categoria.Personal,   // dato desconocido → predeterminado
        prioridad = Prioridad.desdeCodigo(prioridad) ?: Prioridad.Media,
        estado = estadoDominio,
        descripcion = descripcion?.takeIf { it.isNotBlank() },
        fechaLimite = fechaLimite?.let { LocalDate.ofEpochDay(it) },
        estadoSync = EstadoSync.entries.firstOrNull { it.name == estadoSync } ?: EstadoSync.PENDIENTE,
    )
}

/** Convierte una lista; si una fila está corrupta, se ignora y se registra en el log. */
fun List<RecordatorioEntity>.aDominioSeguro(): List<Recordatorio> = mapNotNull { entity ->
    runCatching { entity.aDominio() }
        .onFailure { Log.w("Mapeo", "Registro inválido ignorado: ${entity.id}", it) }
        .getOrNull()
}

// ===================== Entity → DTO (para enviar) =====================
fun RecordatorioEntity.aDto(): RecordatorioDto = RecordatorioDto(
    id = id,
    titulo = titulo,
    descripcion = descripcion,
    categoria = categoria,
    prioridad = prioridad,
    completado = completado,
    fechaCompletado = fechaCompletado?.let { LocalDate.ofEpochDay(it).toString() },
    fechaLimite = fechaLimite?.let { LocalDate.ofEpochDay(it).toString() },
    actualizadoEn = actualizadoEn,
)

// ===================== DTO (recibido) → Entity =====================
fun RecordatorioDto.aEntity(estadoSync: EstadoSync = EstadoSync.SINCRONIZADO): RecordatorioEntity =
    RecordatorioEntity(
        id = id,
        titulo = titulo.trim().take(Recordatorio.MAX_TITULO),
        descripcion = descripcion?.takeIf { it.isNotBlank() },
        categoria = (Categoria.desdeNombre(categoria) ?: Categoria.Personal).nombre,
        prioridad = (Prioridad.desdeCodigo(prioridad) ?: Prioridad.Media).codigo,
        completado = completado,
        fechaCompletado = fechaCompletado.aDiaEpoch(),
        fechaLimite = fechaLimite.aDiaEpoch(),
        actualizadoEn = actualizadoEn,
        estadoSync = estadoSync.name,
    )

private fun String?.aDiaEpoch(): Long? =
    this?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }