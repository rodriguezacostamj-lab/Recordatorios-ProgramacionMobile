package com.marce.recordatorios.data

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.marce.recordatorios.data.auth.AutenticacionRepository
import com.marce.recordatorios.data.auth.FirebaseAutenticacionRepository
import com.marce.recordatorios.data.auth.GestorSesion
import com.marce.recordatorios.data.local.AppDatabase
import com.marce.recordatorios.data.preferencias.PreferenciasRepository
import com.marce.recordatorios.data.preferencias.dataStorePreferencias
import com.marce.recordatorios.data.remoto.FirestoreFuenteRemota
import com.marce.recordatorios.data.remoto.FuenteRemotaRecordatorios
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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

    // ---------- Local ----------
    val preferencias: PreferenciasRepository by lazy {
        PreferenciasRepository(appContext.dataStorePreferencias)
    }

    val baseDeDatos: AppDatabase by lazy { AppDatabase.crear(appContext) }

    val conectividad: ConectividadObserver by lazy { ConectividadObserver(appContext) }

    // ---------- Firebase ----------
    val autenticacion: AutenticacionRepository by lazy {
        FirebaseAutenticacionRepository(FirebaseAuth.getInstance())
    }

    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            // Caché solo en memoria: la persistencia local la maneja Room, no Firestore
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
    }

    private val fuenteRemota: FuenteRemotaRecordatorios by lazy { FirestoreFuenteRemota(firestore) }

    // ---------- Coordinación ----------
    val repositorio: RecordatorioRepository by lazy {
        RecordatorioRepositoryLocalFirst(
            dao = baseDeDatos.recordatorioDao(),
            remoto = fuenteRemota,
            uidActual = autenticacion::uidActual,
        )
    }

    /** Solo para la prueba de seguridad de la consigna 3. */
    val pruebaSeguridad: PruebaSeguridad by lazy {
        PruebaSeguridad(fuenteRemota, autenticacion::uidActual)
    }

    val gestorSesion: GestorSesion by lazy {
        GestorSesion(autenticacion, baseDeDatos.recordatorioDao(), preferencias, alcanceApp)
    }

    val sincronizador: Sincronizador by lazy {
        Sincronizador(repositorio, conectividad, gestorSesion.estado, alcanceApp)
    }
}
