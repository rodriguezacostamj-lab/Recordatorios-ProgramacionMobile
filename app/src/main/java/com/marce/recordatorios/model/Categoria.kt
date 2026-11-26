package com.marce.recordatorios.model

sealed class Categoria(val nombre: String) {
    data object Estudio : Categoria("Estudio")
    data object Trabajo : Categoria("Trabajo")
    data object Personal : Categoria("Personal")
    data object Salud : Categoria("Salud")

    companion object {
        val todas: List<Categoria> by lazy { listOf(Estudio, Trabajo, Personal, Salud) }

        fun desdeNombre(nombre: String): Categoria? = todas.firstOrNull { it.nombre == nombre }
    }
}