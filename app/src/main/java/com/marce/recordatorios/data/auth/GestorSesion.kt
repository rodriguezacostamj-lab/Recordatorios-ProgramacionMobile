package com.marce.recordatorios.data.auth

import com.marce.recordatorios.data.local.RecordatorioDao
import com.marce.recordatorios.data.preferencias.PreferenciasRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Coordina la sesión con los datos locales.
 * Garantiza que una cuenta nunca vea en Room los recordatorios de otra:
 * si el usuario que entra no es el dueño de los datos guardados, se borran ANTES de mostrar nada.
 */
class GestorSesion(
    private val autenticacion: AutenticacionRepository,
    private val dao: RecordatorioDao,
    private val preferencias: PreferenciasRepository,
    private val alcance: CoroutineScope,
) {
    val estado: StateFlow<EstadoSesion> = autenticacion.sesion
        .map { sesion ->
            if (sesion is EstadoSesion.Activa) prepararDatosLocales(sesion.uid)
            sesion
        }
        .stateIn(alcance, SharingStarted.Eagerly, EstadoSesion.Verificando)

    init {
        // Al abrir la app con una sesión guardada, se comprueba que siga siendo válida
        alcance.launch { autenticacion.verificarSesion() }
    }

    private suspend fun prepararDatosLocales(uid: String) {
        val propietario = preferencias.uidDatosLocales.first()
        if (propietario != uid) {
            dao.borrarTodo()
            preferencias.guardarUidDatosLocales(uid)
        }
    }

    /** Cierra la sesión y borra los datos locales. Corre en el alcance de la app: no se cancela al cambiar de pantalla. */
    fun cerrarSesion() {
        alcance.launch {
            autenticacion.cerrarSesion()
            dao.borrarTodo()
            preferencias.guardarUidDatosLocales(null)
        }
    }
}
