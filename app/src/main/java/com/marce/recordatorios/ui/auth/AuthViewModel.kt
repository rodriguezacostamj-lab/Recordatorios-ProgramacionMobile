package com.marce.recordatorios.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.marce.recordatorios.data.ContenedorApp
import com.marce.recordatorios.data.auth.AutenticacionRepository
import com.marce.recordatorios.data.auth.ResultadoAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ModoAuth { INICIAR_SESION, REGISTRARSE }

object ValidadorAuth {
    private val patronEmail = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    const val MIN_CONTRASENA = 6

    fun validarEmail(email: String): String? =
        if (patronEmail.matches(email.trim())) null else "Ingresá un email válido"

    fun validarContrasena(contrasena: String): String? =
        if (contrasena.length >= MIN_CONTRASENA) null else "Mínimo $MIN_CONTRASENA caracteres"

    fun validarConfirmacion(contrasena: String, confirmacion: String): String? =
        if (contrasena == confirmacion) null else "Las contraseñas no coinciden"
}

data class AuthUiState(
    val modo: ModoAuth = ModoAuth.INICIAR_SESION,
    val email: String = "",
    val contrasena: String = "",
    val confirmacion: String = "",
    val errorEmail: String? = null,
    val errorContrasena: String? = null,
    val errorConfirmacion: String? = null,
    val enviando: Boolean = false,        // autenticación en curso
    val errorGeneral: String? = null,     // error de autenticación
) {
    val puedeEnviar: Boolean
        get() = !enviando &&
            ValidadorAuth.validarEmail(email) == null &&
            ValidadorAuth.validarContrasena(contrasena) == null &&
            (modo == ModoAuth.INICIAR_SESION || ValidadorAuth.validarConfirmacion(contrasena, confirmacion) == null)
}

class AuthViewModel(
    private val autenticacion: AutenticacionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onEmailChange(valor: String) = _uiState.update {
        it.copy(email = valor, errorEmail = ValidadorAuth.validarEmail(valor), errorGeneral = null)
    }

    fun onContrasenaChange(valor: String) = _uiState.update {
        it.copy(
            contrasena = valor,
            errorContrasena = ValidadorAuth.validarContrasena(valor),
            errorConfirmacion = if (it.confirmacion.isEmpty()) null
            else ValidadorAuth.validarConfirmacion(valor, it.confirmacion),
            errorGeneral = null,
        )
    }

    fun onConfirmacionChange(valor: String) = _uiState.update {
        it.copy(
            confirmacion = valor,
            errorConfirmacion = ValidadorAuth.validarConfirmacion(it.contrasena, valor),
            errorGeneral = null,
        )
    }

    fun onCambiarModo() = _uiState.update {
        val nuevoModo = if (it.modo == ModoAuth.INICIAR_SESION) ModoAuth.REGISTRARSE else ModoAuth.INICIAR_SESION
        AuthUiState(modo = nuevoModo, email = it.email)
    }

    fun onEnviar() {
        val actual = _uiState.value
        if (!actual.puedeEnviar) return
        _uiState.update { it.copy(enviando = true, errorGeneral = null) }

        viewModelScope.launch {
            val resultado = when (actual.modo) {
                ModoAuth.INICIAR_SESION -> autenticacion.iniciarSesion(actual.email, actual.contrasena)
                ModoAuth.REGISTRARSE -> autenticacion.registrar(actual.email, actual.contrasena)
            }
            when (resultado) {
                // Éxito: no se navega desde acá. La sesión cambia y la raíz de la app muestra el listado.
                // Se limpian los campos para que la contraseña no quede en memoria ni en pantalla.
                ResultadoAuth.Exito -> _uiState.value = AuthUiState()
                is ResultadoAuth.Error -> _uiState.update {
                    it.copy(enviando = false, contrasena = "", confirmacion = "", errorGeneral = resultado.mensaje)
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AuthViewModel(ContenedorApp.autenticacion) }
        }
    }
}
