package com.example.cicloud.repository

import com.example.cicloud.jsonClient
import com.example.cicloud.jsonResponse
import com.example.cicloud.models.HorarioDiaDto
import com.example.cicloud.models.HorarioItemDto
import com.example.cicloud.models.MarcacionDto
import com.example.cicloud.models.RegistrarMarcacionRequest
import com.example.cicloud.resetGlobalState
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AsistenciaRepositoryTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    @Test
    fun `getMarcaciones deserializa la lista`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { request ->
                captured = request
                jsonResponse(
                    """
                    {"success":true,"content":[
                      {"id":1,"registraIngreso":true,"registraSalida":false,"horaRegistroEntrada":"08:00"},
                      {"id":2,"registraIngreso":false,"registraSalida":true}
                    ]}
                    """.trimIndent()
                )
            })
        )

        val result = repository.getMarcaciones()

        assertEquals(2, result?.size)
        assertEquals(1L, result!![0].id)
        assertEquals("08:00", result[0].horaRegistroEntrada)
        assertTrue(result[0].registraIngreso)
        assertFalse(result[0].registraSalida)
        assertEquals(HttpMethod.Get, captured!!.method)
        assertEquals("/api/asistencia/listar-marcaciones", captured!!.url.encodedPath)
    }

    @Test
    fun `getMarcaciones retorna null con cuerpo invalido`() = runTest {
        val repository = AsistenciaRepository(jsonClient(MockEngine { jsonResponse("null") }))

        assertNull(repository.getMarcaciones())
    }

    @Test
    fun `getMarcaciones lanza excepcion si success es falso`() = runTest {
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { jsonResponse("""{"success":false,"textMessage":"No autorizado"}""") })
        )

        val error = assertFailsWith<Exception> { repository.getMarcaciones() }
        assertEquals("No autorizado", error.message)
    }

    @Test
    fun `registrarMarcacion retorna true en exito`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { request ->
                captured = request
                jsonResponse("""{"success":true}""")
            })
        )

        val request = RegistrarMarcacionRequest(10, 1, "-12.0", "-77.0", "device")
        val result = repository.registrarMarcacion(request)

        assertTrue(result)
        assertEquals(HttpMethod.Post, captured!!.method)
        assertEquals("/api/asistencia/registrar-ingreso", captured!!.url.encodedPath)
    }

    @Test
    fun `registrarMarcacion retorna false cuando el backend falla`() = runTest {
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { jsonResponse("""{"success":false,"textMessage":"Fuera de horario"}""") })
        )

        val result = repository.registrarMarcacion(RegistrarMarcacionRequest(1, 1, "", "", "id"))

        assertFalse(result)
    }

    @Test
    fun `registrarMarcacion retorna false ante respuesta invalida`() = runTest {
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { jsonResponse("no-json") })
        )

        assertFalse(repository.registrarMarcacion(RegistrarMarcacionRequest(1, 1, "", "", "id")))
    }

    @Test
    fun `registrarMarcacion retorna false ante errores de red`() = runTest {
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { throw IllegalStateException("sin conexión") })
        )

        assertFalse(repository.registrarMarcacion(RegistrarMarcacionRequest(1, 1, "", "", "id")))
    }

    @Test
    fun `getMiHorario deserializa dias e items`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { request ->
                captured = request
                jsonResponse(
                    """
                    {"success":true,"content":[
                      {"fecha":"2026-12-01","items":[{"id":1,"cod":"E","bg":"#0F0","tx":"#000"}]}
                    ]}
                    """.trimIndent()
                )
            })
        )

        val result = repository.getMiHorario(2026, 12)

        assertEquals(
            listOf(
                HorarioDiaDto(
                    fecha = "2026-12-01",
                    items = listOf(HorarioItemDto(1, "E", "#0F0", "#000"))
                )
            ),
            result
        )
        assertEquals(HttpMethod.Post, captured!!.method)
        assertEquals("/api/Asistencia/obtener-mi-horario", captured!!.url.encodedPath)
    }

    @Test
    fun `getMiHorario retorna null con cuerpo invalido`() = runTest {
        val repository = AsistenciaRepository(jsonClient(MockEngine { jsonResponse("[]") }))

        assertNull(repository.getMiHorario(2026, 1))
    }

    @Test
    fun `getMiHorario lanza excepcion cuando success es falso`() = runTest {
        val repository = AsistenciaRepository(
            jsonClient(MockEngine { jsonResponse("""{"success":false,"textMessage":"Error horario"}""") })
        )

        val error = assertFailsWith<Exception> { repository.getMiHorario(2026, 1) }
        assertEquals("Error horario", error.message)
    }
}
