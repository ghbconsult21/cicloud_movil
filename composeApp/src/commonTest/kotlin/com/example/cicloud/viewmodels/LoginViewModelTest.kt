package com.example.cicloud.viewmodels

import com.example.cicloud.FakeDeviceInfoProvider
import com.example.cicloud.GlobalMessageManager
import com.example.cicloud.jsonClient
import com.example.cicloud.jsonResponse
import com.example.cicloud.network.SessionManager
import com.example.cicloud.repository.AuthRepository
import com.example.cicloud.resetGlobalState
import com.example.cicloud.runViewModelTest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class LoginViewModelTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    private fun authRepository(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ): AuthRepository = AuthRepository(jsonClient(MockEngine { request -> handler(request) }))

    private fun successRepository(
        instituciones: String = """[{"id":1,"text":"Colegio A"}]""",
        login: String = """{"success":true,"content":{"token":"tk","userId":"u1","personId":1,"rolId":"2","changedPassword":true}}"""
    ): AuthRepository = authRepository { request ->
        when {
            request.url.encodedPath.contains("autocomplete") ->
                jsonResponse("""{"success":true,"content":$instituciones}""")
            request.url.encodedPath.contains("Auth/mobile") -> jsonResponse(login)
            else -> jsonResponse("""{"success":true}""")
        }
    }

    @Test
    fun `init carga instituciones y actualiza la etiqueta`() = runViewModelTest {
        val viewModel = LoginViewModel(successRepository(), FakeDeviceInfoProvider())

        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.instituciones.size)
        assertEquals("Colegio A", viewModel.uiState.instituciones[0].text)
        assertEquals("Seleccione la institución", viewModel.uiState.labelText)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `init muestra error cuando falla la carga de instituciones`() = runViewModelTest {
        val repository = authRepository { throw IllegalStateException("sin red") }
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        advanceUntilIdle()

        assertEquals("Error al cargar datos", viewModel.uiState.labelText)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `init mantiene loading si el backend no responde el contrato esperado`() = runViewModelTest {
        val repository = authRepository { jsonResponse("null") }
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        advanceUntilIdle()

        assertTrue(viewModel.uiState.instituciones.isEmpty())
        assertEquals("Cargando instituciones...", viewModel.uiState.labelText)
        assertTrue(viewModel.uiState.isLoading)
    }

    @Test
    fun `onSearchQueryChanged aplica debounce de 500ms`() = runViewModelTest {
        var autocompleteRequests = 0
        val repository = authRepository { request ->
            if (request.url.encodedPath.contains("autocomplete")) {
                autocompleteRequests++
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                jsonResponse("""{"success":true}""")
            }
        }
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()
        assertEquals(1, autocompleteRequests)

        viewModel.onSearchQueryChanged("cole")
        runCurrent()
        advanceTimeBy(499.milliseconds)
        runCurrent()
        assertEquals(1, autocompleteRequests)

        advanceTimeBy(2.milliseconds)
        runCurrent()
        assertEquals(2, autocompleteRequests)
        assertEquals("Buscando: cole", viewModel.uiState.labelText)
    }

    @Test
    fun `onSearchQueryChanged cancela busquedas previas`() = runViewModelTest {
        val terms = mutableListOf<String?>()
        val repository = authRepository { request ->
            if (request.url.encodedPath.contains("autocomplete")) {
                terms.add(request.url.parameters["term"])
                jsonResponse("""{"success":true,"content":[]}""")
            } else {
                jsonResponse("""{"success":true}""")
            }
        }
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.onSearchQueryChanged("co")
        viewModel.onSearchQueryChanged("col")
        viewModel.onSearchQueryChanged("cole")
        advanceUntilIdle()

        assertEquals(listOf(null, "cole"), terms)
    }

    @Test
    fun `login exitoso guarda la sesion y marca loginSuccess`() = runViewModelTest {
        val repository = successRepository()
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        viewModel.login("admin", "clave")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.loginSuccess)
        assertFalse(viewModel.uiState.requiresPasswordChange)
        assertFalse(viewModel.uiState.isLoading)
        assertEquals("tk", SessionManager.token)
        assertEquals("admin", SessionManager.userName)
    }

    @Test
    fun `login requiere cambio de password cuando el backend lo indica`() = runViewModelTest {
        val repository = successRepository(
            login = """{"success":true,"content":{"token":"tk","userId":"u1","personId":1,"rolId":"2","changedPassword":0}}"""
        )
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        viewModel.login("admin", "clave")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.loginSuccess)
        assertTrue(viewModel.uiState.requiresPasswordChange)
        assertEquals("clave", viewModel.uiState.enteredPassword)
        assertEquals("tk", SessionManager.token)
    }

    @Test
    fun `login informa cuando la respuesta no se puede procesar`() = runViewModelTest {
        val repository = successRepository(login = """{"success":true,"content":null}""")
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        viewModel.login("admin", "clave")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.loginSuccess)
        assertFalse(viewModel.uiState.isLoading)
        assertTrue(GlobalMessageManager.showAlert)
        assertEquals("Error", GlobalMessageManager.title)
        assertEquals("No se pudo procesar la respuesta del servidor", GlobalMessageManager.message)
    }

    @Test
    fun `login muestra credenciales incorrectas ante excepcion`() = runViewModelTest {
        val repository = successRepository(
            login = """{"success":false,"textMessage":"Usuario o clave incorrectos"}"""
        )
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        viewModel.login("admin", "mala")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.loginSuccess)
        assertFalse(viewModel.uiState.isLoading)
        assertEquals("Credenciales Incorrectas", GlobalMessageManager.title)
        assertEquals("Usuario o clave incorrectos", GlobalMessageManager.message)
    }

    @Test
    fun `login usa los datos del dispositivo inyectado`() = runViewModelTest {
        val repository = successRepository()
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider(deviceId = "device-xyz"))

        viewModel.login("admin", "clave")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.loginSuccess)
    }

    @Test
    fun `onPasswordChangeSuccess habilita el login`() = runViewModelTest {
        val repository = successRepository(
            login = """{"success":true,"content":{"token":"tk","userId":"u1","personId":1,"rolId":"2","changedPassword":0}}"""
        )
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())
        viewModel.login("admin", "clave")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.requiresPasswordChange)

        viewModel.onPasswordChangeSuccess()

        assertTrue(viewModel.uiState.loginSuccess)
        assertFalse(viewModel.uiState.requiresPasswordChange)
    }

    @Test
    fun `onPasswordChangeCancelled limpia la sesion`() = runViewModelTest {
        val viewModel = LoginViewModel(successRepository(), FakeDeviceInfoProvider())
        viewModel.login("admin", "clave")
        advanceUntilIdle()

        viewModel.onPasswordChangeCancelled()

        assertFalse(viewModel.uiState.loginSuccess)
        assertFalse(viewModel.uiState.requiresPasswordChange)
        assertNull(SessionManager.token)
        assertEquals("", SessionManager.userName)
    }

    @Test
    fun `checkAppVersion no interrumpe la carga de instituciones`() = runViewModelTest {
        val repository = successRepository()
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        advanceUntilIdle()

        assertFalse(viewModel.uiState.isLoading)
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `sin DeviceInfoProvider explicito usa el proveedor del sistema`() = runViewModelTest {
        val viewModel = LoginViewModel(successRepository())

        advanceUntilIdle()

        assertEquals("Seleccione la institución", viewModel.uiState.labelText)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `onSearchQueryChanged con consulta en blanco restaura la etiqueta`() = runViewModelTest {
        val viewModel = LoginViewModel(successRepository(), FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.onSearchQueryChanged("   ")
        advanceUntilIdle()

        assertEquals("Seleccione la institución", viewModel.uiState.labelText)
    }

    @Test
    fun `checkAppVersion absorbe las excepciones del repositorio`() = runViewModelTest {
        val client = jsonClient(MockEngine { jsonResponse("""{"success":true,"content":[]}""") })
        val repository = object : AuthRepository(client) {
            override suspend fun checkVersion(): Boolean = throw IllegalStateException("version")
        }
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())

        advanceUntilIdle()

        assertEquals("Seleccione la institución", viewModel.uiState.labelText)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun `login sin respuesta no duplica una alerta ya visible`() = runViewModelTest {
        val repository = successRepository(login = """{"success":true,"content":null}""")
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        GlobalMessageManager.title = "ALERTA PREVIA"
        GlobalMessageManager.showAlert = true

        viewModel.login("admin", "clave")
        advanceUntilIdle()

        assertEquals("ALERTA PREVIA", GlobalMessageManager.title)
        assertFalse(viewModel.uiState.loginSuccess)
    }

    @Test
    fun `login con excepcion no duplica una alerta ya visible`() = runViewModelTest {
        val repository = authRepository { throw IllegalStateException("fallo") }
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        GlobalMessageManager.title = "ALERTA PREVIA"
        GlobalMessageManager.showAlert = true

        viewModel.login("admin", "clave")
        advanceUntilIdle()

        assertEquals("ALERTA PREVIA", GlobalMessageManager.title)
        assertFalse(viewModel.uiState.loginSuccess)
    }

    @Test
    fun `login con excepcion sin mensaje usa el texto por defecto`() = runViewModelTest {
        val repository = authRepository { throw IllegalStateException() }
        val viewModel = LoginViewModel(repository, FakeDeviceInfoProvider())
        advanceUntilIdle()

        viewModel.login("admin", "clave")
        advanceUntilIdle()

        assertEquals("Credenciales Incorrectas", GlobalMessageManager.title)
        assertEquals(
            "Por favor, verifique su usuario y contraseña",
            GlobalMessageManager.message
        )
    }
}
