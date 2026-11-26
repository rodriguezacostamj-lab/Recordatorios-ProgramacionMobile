package com.marce.recordatorios.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey


@Entity(tableName = "recordatorios")
data class RecordatorioEntity(
    @PrimaryKey
    val id: String,                                         // UUID estable, generado al crear
    val titulo: String,
    val descripcion: String?,
    val categoria: String,                                  // "Estudio", "Trabajo"...
    val prioridad: String,                                  // "ALTA", "MEDIA", "BAJA"
    val completado: Boolean,
    @ColumnInfo(name = "fecha_completado") val fechaCompletado: Long?,  // días desde 1970
    @ColumnInfo(name = "fecha_limite") val fechaLimite: Long?,          // días desde 1970
    @ColumnInfo(name = "actualizado_en") val actualizadoEn: Long,       // milisegundos
    @ColumnInfo(name = "estado_sync") val estadoSync: String,           // EstadoSync.name
)