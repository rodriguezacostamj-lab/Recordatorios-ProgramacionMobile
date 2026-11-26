package com.marce.recordatorios.model


enum class EstadoSync(val etiqueta: String) {
    SINCRONIZADO("Sincronizado"),
    PENDIENTE("Pendiente de sincronizar"),
    PENDIENTE_BORRADO("Eliminación pendiente"),
    ERROR("Error · se reintentará"),
    RECHAZADO("Rechazado por el servidor"),
}