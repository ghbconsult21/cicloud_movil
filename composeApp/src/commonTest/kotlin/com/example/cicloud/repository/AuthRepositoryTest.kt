package com.example.cicloud.repository

import com.example.cicloud.GlobalMessageManager
import com.example.cicloud.jsonClient
import com.example.cicloud.jsonResponse
import com.example.cicloud.models.InstitucionDto
import com.example.cicloud.models.auth.ChangePasswordRequest
import com.example.cicloud.models.auth.LoginRequest
import com.example.cicloud.network.ApiConfig
import com.example.cicloud.resetGlobalState
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthRepositoryTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    private fun engine(handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData) =
        MockEngine { request -> handler(request) }

    @Test
    fun `getInstituciones sin filtro no envia parametro term`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AuthRepository(
            jsonClient(engine { request ->
                captured = request
                jsonResponse("""{"success":true,"content":[{"id":1,"text":"A"}]}""")
            })
        )

        val result = repository.getInstituciones()

        assertEquals(listOf(InstitucionDto(1, "A")), result)
        assertEquals(HttpMethod.Get, captured!!.method)
        assertEquals("/api/Institucion/autocomplete", captured!!.url.encodedPath)
        assertNull(captured!!.url.parameters["term"])
    }

    @Test
    fun `getInstituciones envia parametro term cuando hay consulta`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AuthRepository(
            jsonClient(engine { request ->
                captured = request
                jsonResponse("""{"success":true,"content":[]}""")
            })
        )

        val result = repository.getInstituciones("colegio")

        assertEquals(emptyList(), result)
        assertEquals("colegio", captured!!.url.parameters["term"])
    }

    @Test
    fun `getInstituciones ignora consulta en blanco`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AuthRepository(
            jsonClient(engine { request ->
                captured = request
                jsonResponse("""{"success":true,"content":[]}""")
            })
        )

        repository.getInstituciones("   ")

        assertNull(captured!!.url.parameters["term"])
    }

    @Test
    fun `getInstituciones retorna null con cuerpo invalido`() = runTest {
        val repository = AuthRepository(jsonClient(engine { jsonResponse("null") }))

        assertNull(repository.getInstituciones())
    }

    @Test
    fun `login deserializa la respuesta del backend`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AuthRepository(
            jsonClient(engine { request ->
                captured = request
                jsonResponse(
                    """{"success":true,"content":{"token":"t1","userId":"u1","personId":5,"rolId":"2","changedPassword":1}}"""
                )
            })
        )

        val result = repository.login(LoginRequest("admin", "clave"))

        assertNotNull(result)
        assertEquals("t1", result.token)
        assertEquals("u1", result.userId)
        assertEquals(5, result.personId)
        assertEquals("2", result.rolId)
        assertTrue(result.isPasswordChanged)
        assertEquals(HttpMethod.Post, captured!!.method)
        assertEquals("/api/Auth/mobile", captured!!.url.encodedPath)
        assertEquals(ApiConfig.baseUrl.removeSuffix("/"), captured!!.url.toString().removeSuffix("/api/Auth/mobile"))
    }

    @Test
    fun `login lanza excepcion cuando success es falso`() = runTest {
        val repository = AuthRepository(
            jsonClient(engine { jsonResponse("""{"success":false,"textMessage":"Credenciales inválidas"}""") })
        )

        val error = assertFailsWith<Exception> {
            repository.login(LoginRequest("admin", "mala"))
        }
        assertEquals("Credenciales inválidas", error.message)
    }

    @Test
    fun `cambiarPassword retorna true en exito`() = runTest {
        var captured: HttpRequestData? = null
        val repository = AuthRepository(
            jsonClient(engine { request ->
                captured = request
                jsonResponse("""{"success":true}""")
            })
        )

        val result = repository.cambiarPassword(ChangePasswordRequest("vieja", "nueva"))

        assertTrue(result)
        assertEquals(HttpMethod.Put, captured!!.method)
        assertEquals("/api/Auth/change-password", captured!!.url.encodedPath)
    }

    @Test
    fun `cambiarPassword lanza excepcion en fallo`() = runTest {
        val repository = AuthRepository(
            jsonClient(engine { jsonResponse("""{"success":false,"textMessage":"Contraseña incorrecta"}""") })
        )

        val error = assertFailsWith<Exception> {
            repository.cambiarPassword(ChangePasswordRequest("mala", "nueva"))
        }
        assertEquals("Contraseña incorrecta", error.message)
    }

    @Test
    fun `checkVersion retorna true en Android sin consultar red`() = runTest {
        var requests = 0
        val repository = AuthRepository(
            jsonClient(engine {
                requests++
                jsonResponse("""{"success":true}""")
            })
        )

        assertTrue(repository.checkVersion())
        assertEquals(0, requests)
    }

    @Test
    fun `checkVersion maneja errores sin romper`() = runTest {
        val repository = AuthRepository(
            jsonClient(engine { throw IllegalStateException("sin red") })
        )

        assertTrue(repository.checkVersion())
    }

    @Test
    fun `login retorna null cuando el cuerpo no es decodificable`() = runTest {
        val repository = AuthRepository(jsonClient(engine { jsonResponse("<html></html>") }))

        assertNull(repository.login(LoginRequest("a", "b")))
        assertFalse(com.example.cicloud.GlobalMessageManager.showAlert)
    }

    // ------------------------- checkVersion en plataforma iOS -------------------------

    private fun repositoryOnIos(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = AuthRepository(jsonClient(engine { handler(it) }), { "iOS" })

    @Test
    fun `checkVersion iOS consulta la red y no exige actualizacion`() = runTest {
        var captured: HttpRequestData? = null
        val repository = repositoryOnIos { request ->
            captured = request
            jsonResponse("""{"success":true,"content":{"version":"1.0.0","code":"3"}}""")
        }

        assertTrue(repository.checkVersion())
        assertFalse(GlobalMessageManager.showAlert)
        assertEquals("/api/version/ios", captured!!.url.encodedPath)
    }

    @Test
    fun `checkVersion iOS exige actualizacion cuando el codigo es mayor`() = runTest {
        val repository = repositoryOnIos {
            jsonResponse(
                """{"success":true,"content":{"version":"1.1.0","code":"9","downloadUrl":"https://example.com/app.apk"}}"""
            )
        }

        assertFalse(repository.checkVersion())
        assertTrue(GlobalMessageManager.showAlert)
        assertEquals("ACTUALIZACIÓN OBLIGATORIA", GlobalMessageManager.title)
        assertTrue(GlobalMessageManager.message.contains("1.1.0"))
        assertFalse(GlobalMessageManager.isDismissable)

        // Simula la confirmación del usuario (abre la URL de descarga y cierra la app).
        GlobalMessageManager.onConfirmAction?.invoke()
    }

    @Test
    fun `checkVersion iOS exige actualizacion cuando el nombre de version es mayor`() = runTest {
        val repository = repositoryOnIos {
            jsonResponse("""{"success":true,"content":{"version":"2.0","code":"no-numerico"}}""")
        }

        assertFalse(repository.checkVersion())
        assertEquals("ACTUALIZACIÓN OBLIGATORIA", GlobalMessageManager.title)

        // Sin downloadUrl la confirmación solo cierra la app.
        GlobalMessageManager.onConfirmAction?.invoke()
    }

    @Test
    fun `checkVersion iOS compara versiones de distinta longitud`() = runTest {
        val repository = repositoryOnIos {
            jsonResponse("""{"success":true,"content":{"version":"1","code":"0"}}""")
        }

        assertTrue(repository.checkVersion())
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `checkVersion iOS compara codigos con distinta longitud`() = runTest {
        val repository = repositoryOnIos {
            jsonResponse("""{"success":true,"content":{"version":"1.1.0","code":"3.0"}}""")
        }

        assertTrue(repository.checkVersion())
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `checkVersion iOS ignora una url de descarga en blanco`() = runTest {
        val repository = repositoryOnIos {
            jsonResponse(
                """{"success":true,"content":{"version":"9.9.9","code":"99","downloadUrl":"   "}}"""
            )
        }

        assertFalse(repository.checkVersion())
        assertEquals("ACTUALIZACIÓN OBLIGATORIA", GlobalMessageManager.title)

        GlobalMessageManager.onConfirmAction?.invoke()
    }

    @Test
    fun `checkVersion iOS retorna true cuando no hay respuesta valida`() = runTest {
        val repository = repositoryOnIos { jsonResponse("null") }

        assertTrue(repository.checkVersion())
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `checkVersion iOS maneja excepciones del cliente`() = runTest {
        val repository = repositoryOnIos { throw IllegalStateException("sin red") }

        assertTrue(repository.checkVersion())
    }
}
