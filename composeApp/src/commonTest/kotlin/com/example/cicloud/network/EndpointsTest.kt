package com.example.cicloud.network

import com.example.cicloud.BuildValues
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EndpointsTest {

    @Test
    fun `expone las rutas del backend`() {
        assertEquals("/api/Auth/mobile", Endpoints.AUTH_MOBILE)
        assertEquals("/api/Auth/change-password", Endpoints.CHANGE_PASSWORD)
        assertEquals("/api/asistencia/listar-marcaciones", Endpoints.ASISTENCIA_LISTAR)
        assertEquals("/api/asistencia/registrar-ingreso", Endpoints.ASISTENCIA_REGISTRAR)
        assertEquals("/api/Asistencia/obtener-mi-horario", Endpoints.ASISTENCIA_HORARIO)
        assertEquals("/api/Institucion/autocomplete", Endpoints.INSTITUCION_AUTOCOMPLETE)
        assertEquals("/api/version/android", Endpoints.VERSION_ANDROID)
        assertEquals("/api/version/ios", Endpoints.VERSION_IOS)
    }

    @Test
    fun `getUrl une base y endpoint evitando dobles barras`() {
        val base = ApiConfig.baseUrl.removeSuffix("/")
        assertEquals("$base/api/Auth/mobile", Endpoints.getUrl(Endpoints.AUTH_MOBILE))
        assertEquals("$base/api/Auth/mobile", Endpoints.getUrl("/api/Auth/mobile"))
        assertFalse(Endpoints.getUrl(Endpoints.AUTH_MOBILE).contains("//api"))
    }

    @Test
    fun `ApiConfig usa la URL configurada en BuildValues`() {
        assertEquals(BuildValues.BACKEND_URL, ApiConfig.baseUrl)
        assertTrue(ApiConfig.baseUrl.isNotBlank())
    }

    @Test
    fun `getUrl no duplica la barra final de la base`() {
        val url = Endpoints.getUrl("/test")
        assertEquals(ApiConfig.baseUrl.removeSuffix("/") + "/test", url)
        assertFalse(url.endsWith("//test"))
    }
}
