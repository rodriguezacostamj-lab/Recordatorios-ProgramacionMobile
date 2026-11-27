package com.marce.recordatorios.data.remoto

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/**
 * Adaptador de Cloud Firestore. Estructura: users/{uid}/reminders/{reminderId}.
 * Traduce los errores de Firestore a ResultadoRemoto: el resto de la app no conoce el proveedor.
 */
class FirestoreFuenteRemota(
    private val db: FirebaseFirestore,
) : FuenteRemotaRecordatorios {

    private fun coleccion(uid: String): CollectionReference =
        db.collection("users").document(uid).collection("reminders")

    override suspend fun obtenerTodos(uid: String): ResultadoRemoto<List<RecordatorioDto>> =
        ejecutar {
            coleccion(uid).get(Source.SERVER).await().documents.mapNotNull { documento ->
                documento.data?.let { recordatorioDtoDesdeMapa(documento.id, it) }
            }
        }

    /** set() sobre un id conocido: crear o reemplazar. Repetirlo no duplica (idempotente). */
    override suspend fun guardar(uid: String, dto: RecordatorioDto): ResultadoRemoto<RecordatorioDto> =
        ejecutar {
            coleccion(uid).document(dto.id).set(dto.aMapa()).await()
            dto
        }

    override suspend fun eliminar(uid: String, id: String): ResultadoRemoto<Unit> =
        ejecutar {
            coleccion(uid).document(id).delete().await()
        }

    private suspend fun <T> ejecutar(operacion: suspend () -> T): ResultadoRemoto<T> = try {
        withTimeout(TIEMPO_MAXIMO_MS) { ResultadoRemoto.Exito(operacion()) }
    } catch (e: TimeoutCancellationException) {
        ResultadoRemoto.Timeout
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFirestoreException) {
        Log.w("Firestore", "Error ${e.code}", e)
        when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE -> ResultadoRemoto.SinConexion
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> ResultadoRemoto.Timeout
            FirebaseFirestoreException.Code.UNAUTHENTICATED -> ResultadoRemoto.SolicitudInvalida(401)
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> ResultadoRemoto.SolicitudInvalida(403)
            FirebaseFirestoreException.Code.NOT_FOUND -> ResultadoRemoto.SolicitudInvalida(404)
            FirebaseFirestoreException.Code.INVALID_ARGUMENT,
            FirebaseFirestoreException.Code.FAILED_PRECONDITION -> ResultadoRemoto.SolicitudInvalida(400)
            else -> ResultadoRemoto.ErrorServidor(500)
        }
    } catch (e: Exception) {
        ResultadoRemoto.DatosInvalidos(e)
    }

    private companion object {
        const val TIEMPO_MAXIMO_MS = 15_000L
    }
}
