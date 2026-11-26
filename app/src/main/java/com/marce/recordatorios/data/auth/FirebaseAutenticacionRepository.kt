package com.marce.recordatorios.data.auth

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

/**
 * Adaptador de Firebase Authentication.
 * Firebase guarda las contraseñas (con hash) y administra los tokens: la app no los almacena.
 */
class FirebaseAutenticacionRepository(
    private val auth: FirebaseAuth,
) : AutenticacionRepository {

    override val sesion: Flow<EstadoSesion> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val usuario = firebaseAuth.currentUser
            trySend(
                if (usuario != null) EstadoSesion.Activa(usuario.uid, usuario.email)
                else EstadoSesion.SinSesion
            )
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override fun uidActual(): String? = auth.currentUser?.uid

    override suspend fun registrar(email: String, contrasena: String): ResultadoAuth =
        ejecutar { auth.createUserWithEmailAndPassword(email.trim(), contrasena).await() }

    override suspend fun iniciarSesion(email: String, contrasena: String): ResultadoAuth =
        ejecutar { auth.signInWithEmailAndPassword(email.trim(), contrasena).await() }

    override fun cerrarSesion() {
        auth.signOut()
    }

    override suspend fun verificarSesion() {
        val usuario = auth.currentUser ?: return
        try {
            usuario.reload().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            // La cuenta fue eliminada o deshabilitada: la sesión guardada ya no es válida
            Log.w("Auth", "Sesión inválida, se cierra", e)
            auth.signOut()
        } catch (e: Exception) {
            // Sin red u otro error transitorio: se conserva la sesión para trabajar offline
            Log.w("Auth", "No se pudo verificar la sesión", e)
        }
    }

    private suspend fun ejecutar(operacion: suspend () -> Unit): ResultadoAuth = try {
        operacion()
        ResultadoAuth.Exito
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Auth", "Error de autenticación", e)
        ResultadoAuth.Error(traducir(e))
    }

    /** Traduce las excepciones del proveedor a mensajes comprensibles. */
    private fun traducir(e: Exception): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "La contraseña es muy débil: usá al menos 6 caracteres."
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese email."
        is FirebaseAuthInvalidUserException -> "La cuenta no existe o fue deshabilitada."
        is FirebaseAuthInvalidCredentialsException -> "Email o contraseña incorrectos."
        is FirebaseNetworkException -> "Sin conexión. Revisá tu red e intentá de nuevo."
        is FirebaseTooManyRequestsException -> "Demasiados intentos. Esperá unos minutos."
        else -> "No se pudo completar la operación. Intentá de nuevo."
    }
}
