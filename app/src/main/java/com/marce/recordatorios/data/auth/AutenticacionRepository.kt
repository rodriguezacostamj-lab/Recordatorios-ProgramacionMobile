package com.marce.recordatorios.data.auth

import kotlinx.coroutines.flow.Flow

/** Estado de la sesión, sin ningún detalle del proveedor (Firebase). */
sealed interface EstadoSesion {
    data object Verificando : EstadoSesion
    data object SinSesion : EstadoSesion
    data class Activa(val uid: String, val email: String?) : EstadoSesion
}

/** Resultado de registrarse o iniciar sesión, con un mensaje apto para la interfaz. */
sealed interface ResultadoAuth {
    data object Exito : ResultadoAuth
    data class Error(val mensaje: String) : ResultadoAuth
}

/** Puerto de autenticación: los ViewModels dependen de esto, no de Firebase. */
interface AutenticacionRepository {
    val sesion: Flow<EstadoSesion>
    fun uidActual(): String?
    suspend fun registrar(email: String, contrasena: String): ResultadoAuth
    suspend fun iniciarSesion(email: String, contrasena: String): ResultadoAuth
    fun cerrarSesion()

    /** Consulta al servidor si la sesión guardada sigue siendo válida. Si no, la cierra. */
    suspend fun verificarSesion()
}
