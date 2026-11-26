package com.marce.recordatorios.data.remoto

import com.squareup.moshi.JsonEncodingException
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/** Traduce respuestas HTTP y excepciones de red a un ResultadoRemoto. Las pantallas nunca ven códigos HTTP. */
class RecordatorioRemoteDataSource(
    private val api: RecordatorioApi,
) {

    suspend fun obtenerTodos(): ResultadoRemoto<List<RecordatorioDto>> =
        ejecutar { api.obtenerTodos() }

    suspend fun guardar(dto: RecordatorioDto): ResultadoRemoto<RecordatorioDto> =
        ejecutar { api.guardar(dto.id, dto) }

    suspend fun eliminar(id: String): ResultadoRemoto<Unit> =
        ejecutar(permitirCuerpoVacio = true) { api.eliminar(id) }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> ejecutar(
        permitirCuerpoVacio: Boolean = false,
        llamada: suspend () -> Response<T>,
    ): ResultadoRemoto<T> {
        return try {
            val respuesta = llamada()
            val codigo = respuesta.code()
            when {
                respuesta.isSuccessful -> {
                    val cuerpo = respuesta.body()
                    when {
                        cuerpo != null -> ResultadoRemoto.Exito(cuerpo)
                        permitirCuerpoVacio -> ResultadoRemoto.Exito(Unit as T)
                        else -> ResultadoRemoto.DatosInvalidos(IllegalStateException("Respuesta sin datos"))
                    }
                }
                codigo in 500..599 -> ResultadoRemoto.ErrorServidor(codigo)
                else -> ResultadoRemoto.SolicitudInvalida(codigo)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            ResultadoRemoto.Timeout
        } catch (e: JsonEncodingException) {
            ResultadoRemoto.DatosInvalidos(e)
        } catch (e: IOException) {
            ResultadoRemoto.SinConexion
        } catch (e: Exception) {
            ResultadoRemoto.DatosInvalidos(e)
        }
    }
}