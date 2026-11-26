package com.marce.recordatorios.data.remoto

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate

/** Situaciones que el servidor simulado puede forzar para probar cada caso. */
enum class ModoServidor(val descripcion: String) {
    NORMAL("Servidor disponible"),
    SIN_CONEXION("Sin conexión"),
    ERROR_SERVIDOR("Error del servidor (500)"),
    SOLICITUD_INVALIDA("Solicitud inválida (400)"),
    TIMEOUT("Timeout"),
}

/**
 * Interceptor de OkHttp que responde como si fuera una API REST real.
 * Guarda sus datos en un archivo para que sobrevivan al cierre de la app.
 */
class ServidorSimulado(
    private val archivo: File,
    moshi: Moshi,
    private val hayRedReal: () -> Boolean,
) : Interceptor {

    @Volatile
    var modo: ModoServidor = ModoServidor.NORMAL

    private val adapterLista: JsonAdapter<List<RecordatorioDto>> = moshi.adapter(
        Types.newParameterizedType(List::class.java, RecordatorioDto::class.java)
    )
    private val adapterUno: JsonAdapter<RecordatorioDto> = moshi.adapter(RecordatorioDto::class.java)

    private val datos: MutableMap<String, RecordatorioDto> by lazy { cargar() }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        Thread.sleep(800)   // latencia de red simulada

        if (!hayRedReal() || modo == ModoServidor.SIN_CONEXION) {
            throw UnknownHostException("Sin conexión (simulado)")
        }
        when (modo) {
            ModoServidor.TIMEOUT -> {
                Thread.sleep(2_000)
                throw SocketTimeoutException("Timeout (simulado)")
            }
            ModoServidor.ERROR_SERVIDOR -> return responder(request, 500, """{"error":"Error interno"}""")
            ModoServidor.SOLICITUD_INVALIDA -> return responder(request, 400, """{"error":"Solicitud inválida"}""")
            else -> Unit
        }

        val segmentos = request.url.pathSegments
        val id = segmentos.getOrNull(segmentos.indexOf("recordatorios") + 1)?.takeIf { it.isNotBlank() }

        return synchronized(this) {
            when {
                request.method == "GET" && id == null ->
                    responder(request, 200, adapterLista.toJson(datos.values.sortedBy { it.titulo }))

                request.method == "PUT" && id != null -> {
                    val dto = leerCuerpo(request)?.let { runCatching { adapterUno.fromJson(it) }.getOrNull() }
                    if (dto == null || dto.id != id || dto.titulo.isBlank()) {
                        responder(request, 400, """{"error":"Datos inválidos"}""")
                    } else {
                        datos[id] = dto          // mismo id → reemplaza, nunca duplica
                        persistir()
                        responder(request, 200, adapterUno.toJson(dto))
                    }
                }

                request.method == "DELETE" && id != null -> {
                    if (datos.remove(id) != null) {
                        persistir()
                        responder(request, 204, "")
                    } else {
                        responder(request, 404, """{"error":"No encontrado"}""")
                    }
                }

                else -> responder(request, 404, """{"error":"Ruta inexistente"}""")
            }
        }
    }

    private fun responder(request: Request, codigo: Int, json: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(codigo)
            .message(if (codigo < 400) "OK" else "Error")
            .body(json.toResponseBody("application/json".toMediaType()))
            .build()

    private fun leerCuerpo(request: Request): String? {
        val cuerpo = request.body ?: return null
        val buffer = Buffer()
        cuerpo.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun cargar(): MutableMap<String, RecordatorioDto> {
        val lista = runCatching {
            if (archivo.exists()) adapterLista.fromJson(archivo.readText()) else null
        }.getOrNull() ?: datosIniciales()
        return lista.associateBy { it.id }.toMutableMap()
    }

    private fun persistir() {
        archivo.writeText(adapterLista.toJson(datos.values.toList()))
    }

    private fun datosIniciales(): List<RecordatorioDto> {
        val hoy = LocalDate.now()
        val ahora = System.currentTimeMillis()
        return listOf(
            RecordatorioDto(
                id = "srv-0001", titulo = "Estudiar Kotlin", descripcion = "Room, DataStore y Retrofit",
                categoria = "Estudio", prioridad = "ALTA", completado = false,
                fechaCompletado = null, fechaLimite = hoy.plusDays(2).toString(), actualizadoEn = ahora,
            ),
            RecordatorioDto(
                id = "srv-0002", titulo = "Entregar Actividad 3", descripcion = null,
                categoria = "Estudio", prioridad = "ALTA", completado = false,
                fechaCompletado = null, fechaLimite = hoy.plusDays(5).toString(), actualizadoEn = ahora,
            ),
            RecordatorioDto(
                id = "srv-0003", titulo = "Turno con el médico", descripcion = null,
                categoria = "Salud", prioridad = "MEDIA", completado = false,
                fechaCompletado = null, fechaLimite = hoy.plusDays(7).toString(), actualizadoEn = ahora,
            ),
            RecordatorioDto(
                id = "srv-0004", titulo = "Reunión de equipo", descripcion = "Planificación semanal",
                categoria = "Trabajo", prioridad = "MEDIA", completado = false,
                fechaCompletado = null, fechaLimite = null, actualizadoEn = ahora,
            ),
            RecordatorioDto(
                id = "srv-0005", titulo = "Revisar apuntes", descripcion = null,
                categoria = "Personal", prioridad = "BAJA", completado = true,
                fechaCompletado = hoy.minusDays(1).toString(), fechaLimite = null, actualizadoEn = ahora,
            ),
        )
    }
}