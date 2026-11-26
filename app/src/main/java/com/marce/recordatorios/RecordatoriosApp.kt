package com.marce.recordatorios

import android.app.Application
import com.marce.recordatorios.data.ContenedorApp


class RecordatoriosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ContenedorApp.inicializar(this)
    }
}