package com.example.cicloud.viewmodels

import com.example.cicloud.GlobalMessageManager
import com.example.cicloud.jsonClient
import com.example.cicloud.jsonResponse
import com.example.cicloud.repository.AuthRepository
import com.example.cicloud.resetGlobalState
import com.example.cicloud.runViewModelTest
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChangePasswordViewModelTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    private fun repositoryReturning(body: String) =
        AuthRepository(jsonClient(MockEngine { jsonResponse(body) }))

    @Test
    fun `valida que la contrasena actual no este vacia`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(repositoryReturning("""{"success":true}"""))
        var success = false

        viewModel.cambiarPassword("", "nueva123", "nueva123") { success = true }
        advanceUntilIdle()

        assertFalse(success)
        assertEquals("Alerta", GlobalMessageManager.title)
        assertEquals("Ingrese su contraseña actual", GlobalMessageManager.message)
    }

    @Test
    fun `valida que la nueva contrasena no este vacia`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(repositoryReturning("""{"success":true}"""))
        var success = false

        viewModel.cambiarPassword("vieja", "", "") { success = true }
        advanceUntilIdle()

        assertFalse(success)
        assertEquals("Ingrese la nueva contraseña", GlobalMessageManager.message)
    }

    @Test
    fun `valida el largo minimo de la nueva contrasena`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(repositoryReturning("""{"success":true}"""))
        var success = false

        viewModel.cambiarPassword("vieja", "12345", "12345") { success = true }
        advanceUntilIdle()

        assertFalse(success)
        assertEquals("La nueva contraseña debe tener al menos 6 caracteres", GlobalMessageManager.message)
    }

    @Test
    fun `valida que las contrasenas coincidan`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(repositoryReturning("""{"success":true}"""))
        var success = false

        viewModel.cambiarPassword("vieja", "nueva123", "otra123") { success = true }
        advanceUntilIdle()

        assertFalse(success)
        assertEquals("Las contraseñas no coinciden", GlobalMessageManager.message)
    }

    @Test
    fun `cambio exitoso marca isSuccess y ejecuta callback`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(repositoryReturning("""{"success":true}"""))
        var success = false

        viewModel.cambiarPassword("vieja", "nueva123", "nueva123") { success = true }
        advanceUntilIdle()

        assertTrue(success)
        assertTrue(viewModel.uiState.isSuccess)
        assertFalse(viewModel.uiState.isLoading)
        assertNull(viewModel.uiState.errorMessage)
    }

    @Test
    fun `cambio fallido por contrato del backend expone el error`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(
            repositoryReturning("""{"success":false,"textMessage":"La contraseña actual no coincide"}""")
        )
        var success = false

        viewModel.cambiarPassword("vieja", "nueva123", "nueva123") { success = true }
        advanceUntilIdle()

        assertFalse(success)
        assertFalse(viewModel.uiState.isSuccess)
        assertFalse(viewModel.uiState.isLoading)
        assertEquals("La contraseña actual no coincide", viewModel.uiState.errorMessage)
        assertEquals("Error", GlobalMessageManager.title)
    }

    @Test
    fun `respuesta invalida apaga el loading sin exito`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(repositoryReturning("no-json"))
        var success = false

        viewModel.cambiarPassword("vieja", "nueva123", "nueva123") { success = true }
        advanceUntilIdle()

        assertFalse(success)
        assertFalse(viewModel.uiState.isSuccess)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `clearState reinicia el estado`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(repositoryReturning("""{"success":true}"""))

        viewModel.cambiarPassword("vieja", "nueva123", "nueva123") {}
        advanceUntilIdle()
        assertTrue(viewModel.uiState.isSuccess)

        viewModel.clearState()

        assertFalse(viewModel.uiState.isSuccess)
        assertNull(viewModel.uiState.errorMessage)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `un fallo de red no duplica una alerta ya visible`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(
            AuthRepository(jsonClient(MockEngine { throw IllegalStateException("sin red") }))
        )

        GlobalMessageManager.title = "ALERTA PREVIA"
        GlobalMessageManager.showAlert = true

        viewModel.cambiarPassword("vieja", "nueva123", "nueva123") {}
        advanceUntilIdle()

        assertEquals("ALERTA PREVIA", GlobalMessageManager.title)
        assertEquals("sin red", viewModel.uiState.errorMessage)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `un fallo de red sin mensaje usa el texto por defecto`() = runViewModelTest {
        val viewModel = ChangePasswordViewModel(
            AuthRepository(jsonClient(MockEngine { throw IllegalStateException() }))
        )

        viewModel.cambiarPassword("vieja", "nueva123", "nueva123") {}
        advanceUntilIdle()

        assertEquals("Error", GlobalMessageManager.title)
        assertEquals("No se pudo cambiar la contraseña", GlobalMessageManager.message)
        assertNull(viewModel.uiState.errorMessage)
        assertFalse(viewModel.uiState.isLoading)
    }
}
