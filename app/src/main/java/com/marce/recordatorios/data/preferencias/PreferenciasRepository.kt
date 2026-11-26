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
}

class PreferenciasRepository(
    private val dataStore: DataStore<Preferences>,
) {

    val preferencias: Flow<Preferencias> = dataStore.data
        .catch { error ->
            // Error de lectura recuperable → se continúa con valores predeterminados
            if (error is IOException) {
                Log.e("Preferencias", "No se pudieron leer las preferencias", error)
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { valores ->
            Preferencias(
                tema = convertir(valores[Claves.TEMA], Tema.SISTEMA),
                mostrarCompletados = valores[Claves.MOSTRAR_COMPLETADOS] ?: true,
                orden = convertir(valores[Claves.ORDEN], OrdenListado.PRIORIDAD),
            )
        }

    suspend fun cambiarTema(tema: Tema) {
        dataStore.edit { it[Claves.TEMA] = tema.name }
    }

    suspend fun cambiarMostrarCompletados(mostrar: Boolean) {
        dataStore.edit { it[Claves.MOSTRAR_COMPLETADOS] = mostrar }
    }

    suspend fun cambiarOrden(orden: OrdenListado) {
        dataStore.edit { it[Claves.ORDEN] = orden.name }
    }


    suspend fun guardarOrdenInvalido() {
        dataStore.edit { it[Claves.ORDEN] = "ORDEN_INEXISTENTE" }
    }
}


private inline fun <reified T : Enum<T>> convertir(valor: String?, predeterminado: T): T {
    if (valor == null) return predeterminado
    val encontrado = enumValues<T>().firstOrNull { it.name == valor }
    if (encontrado == null) {
        Log.w("Preferencias", "Valor desconocido '$valor', se usa ${predeterminado.name}")
    }
    return encontrado ?: predeterminado
}