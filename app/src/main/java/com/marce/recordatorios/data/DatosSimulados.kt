package com.marce.recordatorios.data

import androidx.compose.ui.graphics.Color
import com.marce.recordatorios.model.Categoria
import com.marce.recordatorios.model.Estado
import com.marce.recordatorios.model.EstadoSync
import com.marce.recordatorios.model.Prioridad
import com.marce.recordatorios.model.Recordatorio
import java.time.LocalDate

/** Ahora solo se usa para los Preview y los colores. Los datos reales vienen de Room. */
object DatosSimulados {

    private val hoy: LocalDate = LocalDate.now()

    val recordatorios: List<Recordatorio> = listOf(
        Recordatorio(
            id = "demo-1", titulo = "Estudiar Kotlin", categoria = Categoria.Estudio,
            prioridad = Prioridad.Alta, descripcion = "Room y DataStore", fechaLimite = hoy.plusDays(2),
        ),
        Recordatorio(
            id = "demo-2", titulo = "Entregar Actividad 3", categoria = Categoria.Estudio,
            prioridad = Prioridad.Media, estadoSync = EstadoSync.PENDIENTE,
        ),
        Recordatorio(
            id = "demo-3", titulo = "Revisar apuntes", categoria = Categoria.Personal,
            prioridad = Prioridad.Baja, estado = Estado.Completado(hoy.minusDays(1)),
        ),
        Recordatorio(
            id = "demo-4", titulo = "Reunión de equipo", categoria = Categoria.Trabajo,
            prioridad = Prioridad.Media, estadoSync = EstadoSync.ERROR,
        ),
    )

    val coloresPorCategoria: Map<Categoria, Color> = mapOf(
        Categoria.Estudio to Color(0xFF1E88E5),
        Categoria.Trabajo to Color(0xFF8E24AA),
        Categoria.Personal to Color(0xFF43A047),
        Categoria.Salud to Color(0xFFE53935),
    )
}