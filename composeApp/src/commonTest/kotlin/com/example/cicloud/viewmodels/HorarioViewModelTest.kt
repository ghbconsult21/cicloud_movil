package com.example.cicloud.viewmodels

import com.example.cicloud.jsonClient
import com.example.cicloud.jsonResponse
import com.example.cicloud.repository.AsistenciaRepository
import com.example.cicloud.resetGlobalState
import com.example.cicloud.runViewModelTest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.datetime.Month
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HorarioViewModelTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    private fun repository(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = AsistenciaRepository(jsonClient(MockEngine { request -> handler(request) }))

    @Test
    fun `loadHorarios carga los dias del mes`() = runViewModelTest {
        var requests = 0
        val repository = repository { request ->
            requests++
            jsonResponse(
                """
                {"success":true,"content":[
                  {"fecha":"2026-01-05","items":[{"id":1,"cod":"E","bg":"#0F0","tx":"#000"}]}
                ]}
                """.trimIndent()
            )
        }

        val viewModel = HorarioViewModel(repository)
        viewModel.loadHorarios(2026, Month.JANUARY)
        advanceUntilIdle()

        assertEquals(1, requests)
        assertEquals(1, viewModel.uiState.horarios.size)
        assertEquals("2026-01-05", viewModel.uiState.horarios[0].fecha)
        assertFalse(viewModel.uiState.isLoading)
        assertNull(viewModel.uiState.error)
    }

    @Test
    fun `loadHorarios retorna lista vacia cuando el backend no envia content`() = runViewModelTest {
        val repository = repository { jsonResponse("""{"success":true}""") }

        val viewModel = HorarioViewModel(repository)
        viewModel.loadHorarios(2026, Month.DECEMBER)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.horarios.isEmpty())
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `loadHorarios registra el error del repositorio`() = runViewModelTest {
        val repository = repository { throw IllegalStateException("horario caido") }

        val viewModel = HorarioViewModel(repository)
        viewModel.loadHorarios(2026, Month.MARCH)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.horarios.isEmpty())
        assertFalse(viewModel.uiState.isLoading)
        assertEquals("horario caido", viewModel.uiState.error)
    }

    @Test
    fun `loadHorarios usa el mensaje por defecto si no hay mensaje`() = runViewModelTest {
        val repository = repository { throw IllegalStateException() }

        val viewModel = HorarioViewModel(repository)
        viewModel.loadHorarios(2026, Month.MAY)
        advanceUntilIdle()

        assertEquals("Error al cargar horarios", viewModel.uiState.error)
    }
}
