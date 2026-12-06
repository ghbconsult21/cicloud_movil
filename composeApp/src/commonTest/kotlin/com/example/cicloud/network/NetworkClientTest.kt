package com.example.cicloud.network

import com.example.cicloud.GlobalMessageManager
import com.example.cicloud.jsonClient
import com.example.cicloud.jsonResponse
import com.example.cicloud.resetGlobalState
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Serializable
data class NetworkTestItem(val id: Int, val name: String)

class NetworkClientTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    private fun clientReturning(body: String) = jsonClient(
        MockEngine { jsonResponse(body) }
    )

    @Test
    fun `process devuelve el contenido tipado`() = runTest {
        val client = clientReturning(
            """{"success":true,"content":{"id":1,"name":"Uno"}}"""
        )

        val result = client.get("https://test.local/item").process<NetworkTestItem>()

        assertEquals(NetworkTestItem(1, "Uno"), result)
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `process muestra alerta con severidad success`() = runTest {
        val client = clientReturning(
            """{"success":true,"titleMessage":"Exito!","textMessage":"Guardado","showAlert":true,"content":{"id":2,"name":"Dos"}}"""
        )

        val result = client.get("https://test.local/item").process<NetworkTestItem>()

        assertEquals(NetworkTestItem(2, "Dos"), result)
        assertTrue(GlobalMessageManager.showAlert)
        assertEquals("success", GlobalMessageManager.severity)
        assertEquals("Guardado", GlobalMessageManager.message)
        assertTrue(GlobalMessageManager.isDismissable)
    }

    @Test
    fun `process lanza excepcion cuando success es falso`() = runTest {
        val client = clientReturning(
            """{"success":false,"titleMessage":"Error!","textMessage":"Fallo del servidor"}"""
        )

        val error = assertFailsWith<Exception> {
            client.get("https://test.local/item").process<NetworkTestItem>()
        }

        assertEquals("Fallo del servidor", error.message)
    }

    @Test
    fun `process retorna null si el cuerpo no es un GeneralResponse`() = runTest {
        val client = clientReturning("esto no es json")

        val result = client.get("https://test.local/item").process<NetworkTestItem>()

        assertEquals(null, result)
    }

    @Test
    fun `process retorna null cuando no hay content`() = runTest {
        val client = clientReturning("""{"success":true}""")

        val result = client.get("https://test.local/item").process<NetworkTestItem>()

        assertEquals(null, result)
    }

    @Test
    fun `processBase retorna true cuando success es verdadero`() = runTest {
        val client = clientReturning("""{"success":true}""")

        val result = client.get("https://test.local/base").processBase()

        assertTrue(result)
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `processBase lanza excepcion cuando success es falso`() = runTest {
        val client = clientReturning("""{"success":false,"textMessage":"No permitido"}""")

        val error = assertFailsWith<Exception> {
            client.get("https://test.local/base").processBase()
        }

        assertEquals("No permitido", error.message)
    }

    @Test
    fun `processBase retorna false si el cuerpo es invalido`() = runTest {
        val client = clientReturning("<html>error</html>")

        val result = client.get("https://test.local/base").processBase()

        assertFalse(result)
    }

    @Test
    fun `handleBaseResponse mapea severidades de alerta`() {
        handleBaseResponse(success = true, showAlert = true, title = "Exito!", text = "ok")
        assertEquals("success", GlobalMessageManager.severity)
        assertTrue(GlobalMessageManager.isDismissable)

        resetGlobalState()
        handleBaseResponse(success = true, showAlert = true, title = "Alerta!!", text = "cuidado")
        assertEquals("warn", GlobalMessageManager.severity)

        resetGlobalState()
        handleBaseResponse(success = true, showAlert = true, title = "Error!", text = "error")
        assertEquals("error", GlobalMessageManager.severity)

        resetGlobalState()
        handleBaseResponse(success = true, showAlert = true, title = "Otro", text = "ok")
        assertEquals("success", GlobalMessageManager.severity)

        resetGlobalState()
        assertFailsWith<Exception> {
            handleBaseResponse(success = false, showAlert = true, title = "Otro", text = "fallo")
        }
        assertEquals("error", GlobalMessageManager.severity)
    }

    @Test
    fun `handleBaseResponse no muestra alerta cuando showAlert es falso`() {
        handleBaseResponse(success = true, showAlert = false, title = "titulo", text = "texto")
        assertFalse(GlobalMessageManager.showAlert)

        assertFailsWith<Exception> {
            handleBaseResponse(success = false, showAlert = false, title = "titulo", text = "texto")
        }
        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `handleBaseResponse sin mensaje de alerta lanza excepcion con el texto`() {
        val error = assertFailsWith<Exception> {
            handleBaseResponse(success = false, showAlert = false, title = "", text = "texto de error")
        }
        assertEquals("texto de error", error.message)
    }

    // ----------------------- Cliente global (buildHttpClient) -----------------------

    private fun globalClient(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ): HttpClient = buildHttpClientFor(MockEngine) {
        engine { addHandler { request -> handler(request) } }
    }

    @Test
    fun `el cliente global se inicializa con el motor de plataforma`() {
        runCatching { httpClient }
    }

    @Test
    fun `el cliente global cierra la sesion ante un 401`() = runTest {
        SessionManager.token = "token-activo"
        SessionManager.isLoggedIn = true

        val client = globalClient { jsonResponse("""{"detail":"no"}""", HttpStatusCode.Unauthorized) }
        runCatching { client.get("https://test.local/protegido") }

        assertEquals("SESIÓN INVÁLIDA", GlobalMessageManager.title)
        assertEquals("warn", GlobalMessageManager.severity)
        assertNull(SessionManager.token)
        assertFalse(SessionManager.isLoggedIn)
    }

    @Test
    fun `el cliente global informa permisos insuficientes ante un 403`() = runTest {
        val client = globalClient { jsonResponse("""{"detail":"no"}""", HttpStatusCode.Forbidden) }
        runCatching { client.get("https://test.local/protegido") }

        assertEquals("ACCIÓN NO PERMITIDA", GlobalMessageManager.title)
        assertEquals("error", GlobalMessageManager.severity)
    }

    @Test
    fun `el cliente global informa error de servidor ante un 500`() = runTest {
        val client = globalClient { jsonResponse("""{"detail":"no"}""", HttpStatusCode.InternalServerError) }
        runCatching { client.get("https://test.local/protegido") }

        assertEquals("ERROR", GlobalMessageManager.title)
        assertEquals("error", GlobalMessageManager.severity)
    }

    @Test
    fun `el cliente global ignora otros codigos de error`() = runTest {
        val client = globalClient { jsonResponse("""{"detail":"no"}""", HttpStatusCode.NotFound) }
        runCatching { client.get("https://test.local/protegido") }

        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `el cliente global no interrumpe la actualizacion obligatoria`() = runTest {
        val client = globalClient { throw Exception("UPDATE_REQUIRED") }
        runCatching { client.get("https://test.local/protegido") }

        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `el cliente global informa error de conexion sin mensaje`() = runTest {
        val client = globalClient { throw IllegalStateException() }
        runCatching { client.get("https://test.local/protegido") }

        assertEquals("SIN CONEXIÓN", GlobalMessageManager.title)
        assertEquals("Error desconocido", GlobalMessageManager.message)
        assertEquals("error", GlobalMessageManager.severity)

        // Simula la confirmación del usuario: debe cerrar la app sin matar el proceso real.
        GlobalMessageManager.onConfirmAction?.invoke()
    }

    @Test
    fun `el cliente global informa el mensaje tecnico de la excepcion`() = runTest {
        val client = globalClient { throw IllegalStateException("sin red") }
        runCatching { client.get("https://test.local/protegido") }

        assertEquals("SIN CONEXIÓN", GlobalMessageManager.title)
        assertEquals("sin red", GlobalMessageManager.message)
    }

    @Test
    fun `el cliente global agrega las cabeceras de sesion`() = runTest {
        SessionManager.token = "tk"
        SessionManager.institucionId = 7
        SessionManager.isLoggedIn = true

        var authorization: String? = null
        var institucion: String? = null
        val client = globalClient { request ->
            authorization = request.headers["Authorization"]
            institucion = request.headers["Institucion"]
            jsonResponse("""{"success":true}""")
        }

        client.get("https://test.local/protegido")

        assertEquals("Bearer tk", authorization)
        assertEquals("7", institucion)
        assertTrue(SessionManager.isLoggedIn)
    }

    @Test
    fun `el cliente global no agrega Authorization sin token`() = runTest {
        var authorization: String? = "sin-valor"
        val client = globalClient { request ->
            authorization = request.headers["Authorization"]
            jsonResponse("""{"success":true}""")
        }

        client.get("https://test.local/protegido")

        assertNull(authorization)
    }

    @Test
    fun `handleBaseResponse con actualizacion requerida notifica y lanza excepcion`() {
        val error = assertFailsWith<Exception> {
            handleBaseResponse(
                success = true,
                showAlert = true,
                title = "ACTUALIZACIÓN",
                text = "Actualice la app",
                updateRequired = true
            )
        }

        assertEquals("UPDATE_REQUIRED", error.message)
        assertEquals("ACTUALIZACIÓN REQUERIDA", GlobalMessageManager.title)
        assertEquals("Actualice la app", GlobalMessageManager.message)
        assertFalse(GlobalMessageManager.isDismissable)

        // Confirmación del usuario: cierra la app usando el handler de prueba.
        GlobalMessageManager.onConfirmAction?.invoke()
    }

    @Test
    fun `handleBaseResponse con actualizacion requerida usa el texto por defecto`() {
        val error = assertFailsWith<Exception> {
            handleBaseResponse(
                success = true,
                showAlert = false,
                title = "ACTUALIZACIÓN",
                text = "   ",
                updateRequired = true
            )
        }

        assertEquals("UPDATE_REQUIRED", error.message)
        assertEquals(
            "Debe actualizar la aplicación para continuar.",
            GlobalMessageManager.message
        )
    }
}
