package com.marce.recordatorios

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.marce.recordatorios.data.ContenedorApp
import com.marce.recordatorios.data.preferencias.Preferencias
import com.marce.recordatorios.data.preferencias.Tema
import com.marce.recordatorios.ui.navegacion.NavegacionApp
import com.marce.recordatorios.ui.theme.RecordatoriosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferencias by ContenedorApp.preferencias.preferencias
                .collectAsStateWithLifecycle(initialValue = Preferencias())

            val temaOscuro = when (preferencias.tema) {
                Tema.CLARO -> false
                Tema.OSCURO -> true
                Tema.SISTEMA -> isSystemInDarkTheme()
            }

            RecordatoriosTheme(darkTheme = temaOscuro) {
                NavegacionApp()
            }
        }
    }
}