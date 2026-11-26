package com.marce.recordatorios.data.remoto

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/** Endpoints del servicio, declarados como una interfaz. Retrofit genera la implementación. */
interface RecordatorioApi {

    @GET("recordatorios")
    suspend fun obtenerTodos(): Response<List<RecordatorioDto>>

    /** PUT con el id en la URL: crear o reemplazar. Repetirlo da el mismo resultado (idempotente). */
    @PUT("recordatorios/{id}")
    suspend fun guardar(
        @Path("id") id: String,
        @Body recordatorio: RecordatorioDto,
    ): Response<RecordatorioDto>

    @DELETE("recordatorios/{id}")
    suspend fun eliminar(@Path("id") id: String): Response<Unit>
}

