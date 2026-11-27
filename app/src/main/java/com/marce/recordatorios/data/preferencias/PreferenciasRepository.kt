package com.marce.recordatorios.data.preferencias

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** ÚNICA instancia de DataStore para toda la app. */
val Context.dataStorePreferencias: DataStore<Preferences> by preferencesDataStore(
    name = "preferencias_usuario",
)

/** Claves tipadas. Sus nombres internos no deben cambiar entre versiones. */
private object Claves {
    val TEMA = stringPreferencesKey("tema")
    val MOSTRAR_COMPLETADOS = booleanPreferencesKey("mostrar_completados")
    val ORDEN = stringPreferencesKey("orden_listado")

    /** uid dueño de los datos guardados en Room. Es un identificador, no una credencial. */
    val UID_DATOS_LOCALES = stringPreferencesKey("uid_datos_locales")
}

class PreferenciasRepository(
    private val dataStore: DataStore<Preferences>,
) {

    private val datos: Flow<Preferences> = dataStore.data
        .catch { error ->
            // Error de lectura recuperable → se continúa con valores predeterminados
            if (error is IOException) {
                Log.e("Preferencias", "No se pudieron leer las preferencias", error)
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    val preferencias: Flow<Preferencias> = datos.map { valores ->
        Preferencias(
            tema = convertir(valores[Claves.TEMA], Tema.SISTEMA),
            mostrarCompletados = valores[Claves.MOSTRAR_COMPLETADOS] ?: true,
            orden = convertir(valores[Claves.ORDEN], OrdenListado.PRIORIDAD),
        )
    }

    val uidDatosLocales: Flow<String?> = datos.map { it[Claves.UID_DATOS_LOCALES] }

    suspend fun cambiarTema(tema: Tema) {
        dataStore.edit { it[Claves.TEMA] = tema.name }
    }

    suspend fun cambiarMostrarCompletados(mostrar: Boolean) {
        dataStore.edit { it[Claves.MOSTRAR_COMPLETADOS] = mostrar }
    }

    suspend fun cambiarOrden(orden: OrdenListado) {
        dataStore.edit { it[Claves.ORDEN] = orden.name }
    }

    suspend fun guardarUidDatosLocales(uid: String?) {
        dataStore.edit {
            if (uid == null) it.remove(Claves.UID_DATOS_LOCALES) else it[Claves.UID_DATOS_LOCALES] = uid
        }
    }

    /** Solo para la prueba de la consigna: guarda un valor que no es ninguna opción válida. */
    suspend fun guardarOrdenInvalido() {
        dataStore.edit { it[Claves.ORDEN] = "ORDEN_INEXISTENTE" }
    }
}

/** Convierte el texto guardado en un enum. Si no existe o es desconocido, usa el predeterminado. */
private inline fun <reified T : Enum<T>> convertir(valor: String?, predeterminado: T): T {
    if (valor == null) return predeterminado
    val encontrado = enumValues<T>().firstOrNull { it.name == valor }
    if (encontrado == null) {
        Log.w("Preferencias", "Valor desconocido '$valor', se usa ${predeterminado.name}")
    }
    return encontrado ?: predeterminado
}
