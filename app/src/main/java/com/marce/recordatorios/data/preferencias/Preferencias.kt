package com.marce.recordatorios.data.preferencias

enum class Tema(val etiqueta: String) {
    SISTEMA("Sistema"),
    CLARO("Claro"),
    OSCURO("Oscuro"),
}

enum class OrdenListado(val etiqueta: String) {
    PRIORIDAD("Prioridad"),
    FECHA("Fecha límite"),
    TITULO("Título"),
}


data class Preferencias(
    val tema: Tema = Tema.SISTEMA,
    val mostrarCompletados: Boolean = true,
    val orden: OrdenListado = OrdenListado.PRIORIDAD,
)

