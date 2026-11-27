package com.marce.recordatorios.ui.navegacion

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.marce.recordatorios.data.ContenedorApp
import com.marce.recordatorios.data.auth.EstadoSesion
import com.marce.recordatorios.data.auth.GestorSesion
import com.marce.recordatorios.ui.auth.AuthScreen
import com.marce.recordatorios.ui.componentes.MensajeEstado
import kotlinx.coroutines.flow.StateFlow

class SesionViewModel(gestorSesion: GestorSesion) : ViewModel() {
    val estado: StateFlow<EstadoSesion> = gestorSesion.estado

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { SesionViewModel(ContenedorApp.gestorSesion) }
        }
    }
}

/**
 * Raíz de la app: decide qué mostrar según la sesión.
 * Sin sesión → login. Con sesión → la navegación de la app, recreada para cada uid
 * (key) para que ningún estado de una cuenta quede visible para la siguiente.
 */
@Composable
fun RaizApp(
    viewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory),
) {
    val sesion by viewModel.estado.collectAsStateWithLifecycle()

    when (val actual = sesion) {
        EstadoSesion.Verificando -> Surface(modifier = Modifier.fillMaxSize()) {
            MensajeEstado(mensaje = "Verificando sesión…", cargando = true)
        }
        EstadoSesion.SinSesion -> AuthScreen()
        is EstadoSesion.Activa -> key(actual.uid) {
            NavegacionApp()
        }
    }
}
