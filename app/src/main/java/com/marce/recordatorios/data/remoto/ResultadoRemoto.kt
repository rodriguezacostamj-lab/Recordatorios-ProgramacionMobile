package com.marce.recordatorios.data.remoto

/** Todas las formas en que puede terminar una operación remota, sin detalles del proveedor. */
sealed interface ResultadoRemoto<out T> {
    data class Exito<T>(val datos: T) : ResultadoRemoto<T>
    data object SinConexion : ResultadoRemoto<Nothing>
    data object Timeout : ResultadoRemoto<Nothing>
    data class ErrorServidor(val codigo: Int) : ResultadoRemoto<Nothing>       // se puede reintentar
    data class SolicitudInvalida(val codigo: Int) : ResultadoRemoto<Nothing>   // 4xx / permiso denegado: no se reintenta
    data class DatosInvalidos(val causa: Throwable) : ResultadoRemoto<Nothing>
}
