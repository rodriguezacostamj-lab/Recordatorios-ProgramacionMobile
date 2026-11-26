package com.marce.recordatorios.model

sealed class Prioridad(val etiqueta: String, val nivel: Int, val codigo: String) {
    data object Alta : Prioridad("Alta", 3, "ALTA")
    data object Media : Prioridad("Media", 2, "MEDIA")
    data object Baja : Prioridad("Baja", 1, "BAJA")

    companion object {
        val todas: List<Prioridad> by lazy { listOf(Alta, Media, Baja) }

        fun desdeCodigo(codigo: String): Prioridad? = todas.firstOrNull { it.codigo == codigo }
    }
}