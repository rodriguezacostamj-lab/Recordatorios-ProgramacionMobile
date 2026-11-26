package com.marce.recordatorios.data

import android.content.Context
import android.util.Log
import com.marce.recordatorios.BuildConfig
import com.marce.recordatorios.data.local.AppDatabase
import com.marce.recordatorios.data.preferencias.PreferenciasRepository
import com.marce.recordatorios.data.preferencias.dataStorePreferencias
import com.marce.recordatorios.data.remoto.ClienteHttp
import com.marce.recordatorios.data.remoto.RecordatorioRemoteDataSource
import com.marce.recordatorios.data.remoto.ServidorSimulado
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Crea UNA instancia de cada pieza y la comparte con toda la app. */
object ContenedorApp {

    private lateinit var appContext: Context

    /** Alcance de toda la app: la sincronización no depende de qué pantalla esté abierta. */
    private val alcanceApp = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
                CoroutineExceptionHandler { _, e -> Log.e("App", "Error no controlado", e) }
    )

    fun inicializar(context: Context) {
        appContext = context.applicationContext
        sincronizador.iniciar()
    }

    val preferencias: PreferenciasRepository by lazy {
        PreferenciasRepository(appContext.dataStorePreferencias)
    }

    val baseDeDatos: AppDatabase by lazy { AppDatabase.crear(appContext) }

    val conectividad: ConectividadObserver by lazy { ConectividadObserver(appContext) }

    private val moshi by lazy { ClienteHttp.crearMoshi() }

    val servidorSimulado: ServidorSimulado? by lazy {
        if (BuildConfig.API_SIMULADA) {
            ServidorSimulado(
                archivo = File(appContext.filesDir, "servidor_simulado.json"),
                moshi = moshi,
                hayRedReal = conectividad::hayConexion,
            )
        } else {
            null
        }
    }

    val remoto: RecordatorioRemoteDataSource by lazy {
        RecordatorioRemoteDataSource(
            ClienteHttp.crearApi(BuildConfig.API_BASE_URL, moshi, servidorSimulado)
        )
    }

    /** El cambio de adaptador es esta única línea: de memoria a Room + servidor. */
    val repositorio: RecordatorioRepository by lazy {
        RecordatorioRepositoryLocalFirst(baseDeDatos.recordatorioDao(), remoto)
    }

    val sincronizador: Sincronizador by lazy {
        Sincronizador(repositorio, conectividad, alcanceApp)
    }
}