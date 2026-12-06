package com.example.cicloud.viewmodels

import com.example.cicloud.FakeDeviceInfoProvider
import com.example.cicloud.GlobalMessageManager
import com.example.cicloud.jsonClient
import com.example.cicloud.jsonResponse
import com.example.cicloud.models.MarcacionDto
import com.example.cicloud.repository.AsistenciaRepository
import com.example.cicloud.resetGlobalState
import com.example.cicloud.runViewModelTest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

class AsistenciaViewModelTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    private fun marcacion(
        id: Long = 1,
        aperturaInicio: String? = null,
        aperturaFin: String? = null,
        cierreInicio: String? = null,
        cierreFin: String? = null
    ) = MarcacionDto(
        id = id,
        horaAperturaInicio = aperturaInicio,
        horaAperturaFin = aperturaFin,
        horaCierreInicio = cierreInicio,
        horaCierreFin = cierreFin,
        registraIngreso = aperturaInicio != null,
        registraSalida = cierreInicio != null
    )

    private fun repository(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = AsistenciaRepository(jsonClient(MockEngine { request -> handler(request) }))

    private fun localNowPlusHours(hours: Long): String {
        val instant = Clock.System.now().plus(hours.hours)
        return instant.toLocalDateTime(TimeZone.currentSystemDefault()).toString()
    }

    @Test
    fun `init carga las marcaciones`() = runViewModelTest {
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse(
                    """{"success":true,"content":[{"id":1,"registraIngreso":true,"registraSalida":false}]}"""
                )
            } else {
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.marcaciones.size)
        assertEquals(1L, viewModel.uiState.marcaciones[0].id)
        assertFalse(viewModel.uiState.isLoading)
        assertNull(viewModel.uiState.error)
    }

    @Test
    fun `init registra el error cuando falla la carga`() = runViewModelTest {
        val repository = repository { throw IllegalStateException("boom") }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        assertTrue(viewModel.uiState.marcaciones.isEmpty())
        assertFalse(viewModel.uiState.isLoading)
        assertEquals("boom", viewModel.uiState.error)
    }

    @Test
    fun `loadMarcaciones puede recargarse manualmente`() = runViewModelTest {
        var llamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                llamadas++
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()
        assertEquals(1, llamadas)

        viewModel.loadMarcaciones()
        advanceUntilIdle()

        assertEquals(2, llamadas)
    }

    @Test
    fun `registrarFuncion rechaza marcacion fuera de rango`() = runViewModelTest {
        var registrarLlamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                registrarLlamadas++
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        val futuroInicio = localNowPlusHours(2)
        val futuroFin = localNowPlusHours(3)
        viewModel.registrarFuncion(
            proceso = 1,
            marcacion = marcacion(aperturaInicio = futuroInicio, aperturaFin = futuroFin)
        )
        advanceUntilIdle()

        assertEquals(0, registrarLlamadas)
        assertTrue(GlobalMessageManager.showAlert)
        assertEquals("Fuera de Rango", GlobalMessageManager.title)
        assertEquals("warn", GlobalMessageManager.severity)
        assertTrue(GlobalMessageManager.message.startsWith("La entrada debe ser entre"))
    }

    @Test
    fun `registrarFuncion registra entrada dentro de rango y refresca`() = runViewModelTest {
        var registrarLlamadas = 0
        var listarLlamadas = 0
        val repository = repository { request ->
            when {
                request.url.encodedPath.contains("listar-marcaciones") -> {
                    listarLlamadas++
                    jsonResponse(
                        """{"success":true,"content":[{"id":1,"registraIngreso":true,"registraSalida":false}]}"""
                    )
                }
                request.url.encodedPath.contains("registrar-ingreso") -> {
                    registrarLlamadas++
                    jsonResponse("""{"success":true}""")
                }
                else -> jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(
            proceso = 1,
            marcacion = marcacion(
                aperturaInicio = localNowPlusHours(-2),
                aperturaFin = localNowPlusHours(2)
            )
        )
        advanceUntilIdle()

        assertEquals(1, registrarLlamadas)
        assertEquals(2, listarLlamadas)
        assertFalse(viewModel.uiState.isLoading)
        assertEquals(1, viewModel.uiState.marcaciones.size)
    }

    @Test
    fun `registrarFuncion de salida usa el rango de cierre`() = runViewModelTest {
        var registrarLlamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                registrarLlamadas++
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(
            proceso = 2,
            marcacion = marcacion(
                cierreInicio = localNowPlusHours(-1),
                cierreFin = localNowPlusHours(1)
            )
        )
        advanceUntilIdle()

        assertEquals(1, registrarLlamadas)
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `registrarFuncion sin rangos definidos no valida horario`() = runViewModelTest {
        var registrarLlamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                registrarLlamadas++
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(proceso = 3, marcacion = marcacion())
        advanceUntilIdle()

        assertEquals(1, registrarLlamadas)
    }

    @Test
    fun `registrarFuncion apaga el loading cuando el backend rechaza`() = runViewModelTest {
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                jsonResponse("""{"success":false,"textMessage":"No permitido"}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(proceso = 1, marcacion = marcacion())
        advanceUntilIdle()

        assertFalse(viewModel.uiState.isLoading)
        assertTrue(viewModel.uiState.marcaciones.isEmpty())
    }

    @Test
    fun `registrarFuncion informa error si las fechas no son parseables`() = runViewModelTest {
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(
            proceso = 1,
            marcacion = marcacion(aperturaInicio = "fecha-invalida", aperturaFin = "otra-invalida")
        )
        advanceUntilIdle()

        assertTrue(GlobalMessageManager.showAlert)
        assertEquals("Error", GlobalMessageManager.title)
    }

    @Test
    fun `sin DeviceInfoProvider explicito usa el proveedor del sistema`() = runViewModelTest {
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.marcaciones.isEmpty())
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `una respuesta sin contenido deja la lista vacia`() = runViewModelTest {
        val repository = repository { jsonResponse("""{"success":true,"content":null}""") }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        assertTrue(viewModel.uiState.marcaciones.isEmpty())
        assertFalse(viewModel.uiState.isLoading)
        assertNull(viewModel.uiState.error)
    }

    @Test
    fun `un error sin mensaje usa el texto por defecto`() = runViewModelTest {
        val repository = repository { throw IllegalStateException() }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        assertEquals("Error desconocido", viewModel.uiState.error)
    }

    @Test
    fun `registrarFuncion sin hora de inicio omite la validacion`() = runViewModelTest {
        var registrarLlamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                registrarLlamadas++
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(
            proceso = 1,
            marcacion = marcacion(aperturaFin = localNowPlusHours(2))
        )
        advanceUntilIdle()

        assertEquals(1, registrarLlamadas)
    }

    @Test
    fun `registrarFuncion sin hora de fin omite la validacion`() = runViewModelTest {
        var registrarLlamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                registrarLlamadas++
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(
            proceso = 1,
            marcacion = marcacion(aperturaInicio = localNowPlusHours(-2))
        )
        advanceUntilIdle()

        assertEquals(1, registrarLlamadas)
    }

    @Test
    fun `registrarFuncion rechaza marcacion despues del rango`() = runViewModelTest {
        var registrarLlamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                registrarLlamadas++
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.registrarFuncion(
            proceso = 1,
            marcacion = marcacion(
                aperturaInicio = localNowPlusHours(-4),
                aperturaFin = localNowPlusHours(-3)
            )
        )
        advanceUntilIdle()

        assertEquals(0, registrarLlamadas)
        assertEquals("Fuera de Rango", GlobalMessageManager.title)
    }

    @Test
    fun `registrarFuncion sin ubicacion envia coordenadas vacias`() = runViewModelTest {
        var registrarLlamadas = 0
        val repository = repository { request ->
            if (request.url.encodedPath.contains("listar-marcaciones")) {
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                registrarLlamadas++
                jsonResponse("""{"success":true}""")
            }
        }

        val viewModel = AsistenciaViewModel(
            repository,
            FakeDeviceInfoProvider(location = null)
        )
        advanceUntilIdle()

        viewModel.registrarFuncion(proceso = 3, marcacion = marcacion())
        advanceUntilIdle()

        assertEquals(1, registrarLlamadas)
    }
}
