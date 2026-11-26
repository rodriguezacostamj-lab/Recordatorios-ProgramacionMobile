package com.marce.recordatorios.data

import com.marce.recordatorios.data.remoto.FuenteRemotaRecordatorios
import com.marce.recordatorios.data.remoto.ResultadoRemoto

/**
 * Herramienta de prueba (consigna 3): intenta leer en Firestore los recordatorios de OTRO uid,
 * saltándose la interfaz. Demuestra que la autorización la aplica el servicio, no la app.
 */
class PruebaSeguridad(
    private val remoto: FuenteRemotaRecordatorios,
    private val uidActual: () -> String?,
) {
    suspend fun intentarLeerDatosDe(uidObjetivo: String): String {
        val propio = uidActual() ?: return "No hay sesión activa."
        val objetivo = uidObjetivo.trim()
        if (objetivo.isEmpty()) return "Ingresá un uid."

        return when (val resultado = remoto.obtenerTodos(objetivo)) {
            is ResultadoRemoto.Exito ->
                if (objetivo == propio) {
                    "✓ Acceso permitido: ${resultado.datos.size} recordatorio(s) de tu propia cuenta."
                } else {
                    "⚠ El servicio devolvió ${resultado.datos.size} registro(s) ajenos: las reglas NO están protegiendo los datos."
                }
            is ResultadoRemoto.SolicitudInvalida ->
                if (resultado.codigo == 403 || resultado.codigo == 401) {
                    "✕ Acceso denegado por Firestore (PERMISSION_DENIED). Las reglas de seguridad impiden leer datos de otra cuenta."
                } else {
                    "✕ Solicitud rechazada (${resultado.codigo})."
                }
            ResultadoRemoto.SinConexion -> "Sin conexión: no se pudo realizar la prueba."
            ResultadoRemoto.Timeout -> "El servicio no respondió a tiempo."
            is ResultadoRemoto.ErrorServidor -> "Error del servicio."
            is ResultadoRemoto.DatosInvalidos -> "La respuesta no es válida."
        }
    }
}
