package com.example.cicloud.models

import com.example.cicloud.models.auth.ChangePasswordRequest
import com.example.cicloud.models.auth.FlexibleBooleanSerializer
import com.example.cicloud.models.auth.LoginRequest
import com.example.cicloud.models.auth.LoginResponseDto
import kotlinx.serialization.encoding.AbstractDecoder
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelsSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    // ------------------------------- GeneralResponse -------------------------------

    @Test
    fun `GeneralResponse deserializa contenido tipado`() {
        val payload = """
            {
              "success": true,
              "titleMessage": "OK",
              "textMessage": "Todo bien",
              "showAlert": true,
              "updateRequired": false,
              "content": { "id": 7, "text": "Colegio Central" }
            }
        """.trimIndent()

        val response = json.decodeFromString(
            GeneralResponse.serializer(InstitucionDto.serializer()),
            payload
        )

        assertTrue(response.success)
        assertEquals("OK", response.titleMessage)
        assertEquals("Todo bien", response.textMessage)
        assertTrue(response.showAlert)
        assertFalse(response.updateRequired)
        assertEquals(InstitucionDto(7, "Colegio Central"), response.content)
    }

    @Test
    fun `GeneralResponse aplica valores por defecto`() {
        val response = json.decodeFromString(
            GeneralResponse.serializer(InstitucionDto.serializer()),
            """{"success": false}"""
        )

        assertFalse(response.success)
        assertEquals("", response.titleMessage)
        assertEquals("", response.textMessage)
        assertFalse(response.showAlert)
        assertFalse(response.updateRequired)
        assertNull(response.content)
    }

    @Test
    fun `GeneralResponse ignora campos desconocidos`() {
        val response = json.decodeFromString(
            GeneralResponse.serializer(InstitucionDto.serializer()),
            """{"success": true, "extra": 123, "content": {"id": 1, "text": "X", "otro": true}}"""
        )
        assertEquals(InstitucionDto(1, "X"), response.content)
    }

    @Test
    fun `GeneralResponse serializa y deserializa de vuelta`() {
        val original = GeneralResponse(
            success = true,
            titleMessage = "T",
            textMessage = "M",
            showAlert = true,
            updateRequired = true,
            content = InstitucionDto(3, "Institución")
        )
        val encoded = json.encodeToString(GeneralResponse.serializer(InstitucionDto.serializer()), original)
        val decoded = json.decodeFromString(GeneralResponse.serializer(InstitucionDto.serializer()), encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun `BaseResponse soporta valores por defecto y serializacion`() {
        val decoded = json.decodeFromString(BaseResponse.serializer(), """{"success": true}""")
        assertTrue(decoded.success)
        assertEquals("", decoded.titleMessage)
        assertEquals("", decoded.textMessage)
        assertFalse(decoded.showAlert)
        assertFalse(decoded.updateRequired)

        val encoded = json.encodeToString(BaseResponse.serializer(), decoded)
        assertEquals("""{"success":true}""", encoded)

        val explicitJson = Json { encodeDefaults = true }
        assertEquals(
            """{"success":true,"titleMessage":"","textMessage":"","showAlert":false,"updateRequired":false}""",
            explicitJson.encodeToString(BaseResponse.serializer(), decoded)
        )
    }

    // ---------------------------------- Horarios ----------------------------------

    @Test
    fun `HorarioRequest serializa anio y mes`() {
        val encoded = json.encodeToString(HorarioRequest.serializer(), HorarioRequest(anio = 2026, mes = 12))
        assertEquals("""{"anio":2026,"mes":12}""", encoded)
        assertEquals(HorarioRequest(2026, 12), json.decodeFromString(HorarioRequest.serializer(), encoded))
    }

    @Test
    fun `HorarioDiaDto e items deserializan correctamente`() {
        val payload = """
            {
              "fecha": "2026-12-05",
              "items": [
                { "id": 1, "cod": "E", "bg": "#00FF00", "tx": "#000000" },
                { "id": 2, "cod": "S", "bg": "#FF0000", "tx": "#FFFFFF" }
              ]
            }
        """.trimIndent()

        val dia = json.decodeFromString(HorarioDiaDto.serializer(), payload)

        assertEquals("2026-12-05", dia.fecha)
        assertEquals(2, dia.items.size)
        assertEquals(HorarioItemDto(1, "E", "#00FF00", "#000000"), dia.items[0])
        assertEquals(HorarioItemDto(2, "S", "#FF0000", "#FFFFFF"), dia.items[1])
    }

    @Test
    fun `HorarioDetalleDto usa valores por defecto en campos opcionales`() {
        val detalle = json.decodeFromString(
            HorarioDetalleDto.serializer(),
            """{"id": 5, "horario": "Mañana", "rangoHoras": "08:00 - 12:00", "lugar": "Aula 1"}"""
        )

        assertEquals(5, detalle.id)
        assertEquals("Mañana", detalle.horario)
        assertEquals("08:00 - 12:00", detalle.rangoHoras)
        assertEquals("Aula 1", detalle.lugar)
        assertNull(detalle.tardanza)
        assertNull(detalle.evaluacion)
        assertNull(detalle.observacion)
        assertNull(detalle.estado)
    }

    @Test
    fun `HorarioDetalleDto conserva campos opcionales presentes`() {
        val detalle = json.decodeFromString(
            HorarioDetalleDto.serializer(),
            """
            {
              "id": 9, "horario": "Tarde", "rangoHoras": "14:00 - 18:00", "lugar": "Lab",
              "tardanza": "5 min", "evaluacion": "Bueno", "observacion": "Ninguna", "estado": "Activo"
            }
            """.trimIndent()
        )

        assertEquals("5 min", detalle.tardanza)
        assertEquals("Bueno", detalle.evaluacion)
        assertEquals("Ninguna", detalle.observacion)
        assertEquals("Activo", detalle.estado)
    }

    // --------------------------------- Institucion ---------------------------------

    @Test
    fun `InstitucionDto round trip`() {
        val original = InstitucionDto(id = 42, text = "Institución 42")
        val encoded = json.encodeToString(InstitucionDto.serializer(), original)
        assertEquals("""{"id":42,"text":"Institución 42"}""", encoded)
        assertEquals(original, json.decodeFromString(InstitucionDto.serializer(), encoded))
    }

    // ---------------------------------- Marcacion ----------------------------------

    @Test
    fun `MarcacionDto deserializa con campos opcionales`() {
        val payload = """
            {
              "id": 100,
              "horarioCodigo": "H-01",
              "fechaInicio": "2026-12-05T08:00:00",
              "fechaFin": "2026-12-05T17:00:00",
              "horaRegistroEntrada": "08:01",
              "horaRegistroSalida": "17:02",
              "horaAperturaInicio": "07:00",
              "horaAperturaFin": "09:00",
              "horaCierreInicio": "16:00",
              "horaCierreFin": "18:00",
              "conceptoAsistencia": "Normal",
              "registraIngreso": true,
              "registraSalida": true
            }
        """.trimIndent()

        val marcacion = json.decodeFromString(MarcacionDto.serializer(), payload)

        assertEquals(100L, marcacion.id)
        assertEquals("H-01", marcacion.horarioCodigo)
        assertEquals("08:01", marcacion.horaRegistroEntrada)
        assertEquals("17:02", marcacion.horaRegistroSalida)
        assertEquals("Normal", marcacion.conceptoAsistencia)
        assertTrue(marcacion.registraIngreso)
        assertTrue(marcacion.registraSalida)
    }

    @Test
    fun `MarcacionDto requiere flags booleanos y por defecto los opcionales son nulos`() {
        val marcacion = json.decodeFromString(
            MarcacionDto.serializer(),
            """{"id": 1, "registraIngreso": false, "registraSalida": true}"""
        )

        assertEquals(1L, marcacion.id)
        assertNull(marcacion.horarioCodigo)
        assertNull(marcacion.fechaInicio)
        assertNull(marcacion.horaRegistroEntrada)
        assertFalse(marcacion.registraIngreso)
        assertTrue(marcacion.registraSalida)
    }

    // ----------------------------- RegistrarMarcacion ------------------------------

    @Test
    fun `RegistrarMarcacionRequest round trip`() {
        val request = RegistrarMarcacionRequest(
            id = 15,
            proceso = 1,
            latitude = "-12.05",
            longitude = "-77.04",
            idCelular = "device-1"
        )

        val encoded = json.encodeToString(RegistrarMarcacionRequest.serializer(), request)
        assertEquals(
            """{"id":15,"proceso":1,"latitude":"-12.05","longitude":"-77.04","idCelular":"device-1"}""",
            encoded
        )
        assertEquals(request, json.decodeFromString(RegistrarMarcacionRequest.serializer(), encoded))
    }

    // ---------------------------------- Version -----------------------------------

    @Test
    fun `VersionResponse deserializa y omite downloadUrl nulo`() {
        val version = json.decodeFromString(
            VersionResponse.serializer(),
            """{"version": "1.2.0", "code": "12"}"""
        )

        assertEquals("1.2.0", version.version)
        assertEquals("12", version.code)
        assertNull(version.downloadUrl)

        val encoded = json.encodeToString(VersionResponse.serializer(), version)
        assertEquals("""{"version":"1.2.0","code":"12"}""", encoded)
    }

    @Test
    fun `VersionResponse con downloadUrl`() {
        val version = json.decodeFromString(
            VersionResponse.serializer(),
            """{"version": "2.0", "code": "20", "downloadUrl": "https://example.com/app.apk"}"""
        )
        assertEquals("https://example.com/app.apk", version.downloadUrl)
    }

    // ------------------------------- Auth: requests --------------------------------

    @Test
    fun `LoginRequest serializa todos los campos`() {
        val request = LoginRequest(
            userName = "admin",
            password = "secreto",
            identificadorCelular = "id-1",
            modeloCelular = "Pixel",
            marcaCelular = "Google"
        )

        val encoded = json.encodeToString(LoginRequest.serializer(), request)
        assertEquals(
            """{"userName":"admin","password":"secreto","identificadorCelular":"id-1","modeloCelular":"Pixel","marcaCelular":"Google"}""",
            encoded
        )
    }

    @Test
    fun `LoginRequest aplica valores por defecto de hardware`() {
        val request = json.decodeFromString(LoginRequest.serializer(), """{"userName":"u","password":"p"}""")
        assertEquals("", request.identificadorCelular)
        assertEquals("", request.modeloCelular)
        assertEquals("", request.marcaCelular)
    }

    @Test
    fun `ChangePasswordRequest conserva los nombres de campo del backend`() {
        val request = ChangePasswordRequest(oldPasswod = "vieja", newPasswod = "nueva")
        val encoded = json.encodeToString(ChangePasswordRequest.serializer(), request)
        assertEquals("""{"oldPasswod":"vieja","newPasswod":"nueva"}""", encoded)
        assertEquals(request, json.decodeFromString(ChangePasswordRequest.serializer(), encoded))
    }

    // ----------------------------- Auth: LoginResponse -----------------------------

    private fun loginJson(changedPassword: String = "false", changePassword: String = "null"): String =
        """
        {
          "token": "token-123",
          "userId": "user-1",
          "personId": 10,
          "rolId": "2",
          "changedPassword": $changedPassword,
          "changePassword": $changePassword
        }
        """.trimIndent()

    private fun decodeLogin(changedPassword: String = "false", changePassword: String = "null") =
        json.decodeFromString(LoginResponseDto.serializer(), loginJson(changedPassword, changePassword))

    @Test
    fun `LoginResponseDto deserializa booleanos flexibles`() {
        assertFalse(decodeLogin("false").changedPassword!!)
        assertTrue(decodeLogin("true").changedPassword!!)
        assertTrue(decodeLogin("1").changedPassword!!)
        assertFalse(decodeLogin("0").changedPassword!!)
        assertTrue(decodeLogin("\"true\"").changedPassword!!)
        assertFalse(decodeLogin("\"false\"").changedPassword!!)
        assertTrue(decodeLogin("\"1\"").changedPassword!!)
        // Una propiedad nullable se decodifica como null antes de llegar al serializer flexible.
        assertNull(decodeLogin("null").changedPassword)
        assertEquals(true, decodeLogin("\"false\"", changePassword = "1").changePassword)
    }

    @Test
    fun `LoginResponseDto calcula isPasswordChanged`() {
        assertFalse(decodeLogin("false", "null").isPasswordChanged)
        assertTrue(decodeLogin("true", "null").isPasswordChanged)
        assertTrue(decodeLogin("false", "true").isPasswordChanged)
        assertTrue(decodeLogin("false", "1").isPasswordChanged)
        assertTrue(decodeLogin("\"true\"", "null").isPasswordChanged)
    }

    @Test
    fun `LoginResponseDto expone los campos del usuario`() {
        val response = decodeLogin("true")
        assertEquals("token-123", response.token)
        assertEquals("user-1", response.userId)
        assertEquals(10, response.personId)
        assertEquals("2", response.rolId)
    }

    @Test
    fun `LoginResponseDto serializa booleanos nulos como null`() {
        val explicitJson = Json {
            encodeDefaults = true
            explicitNulls = true
        }
        val dto = LoginResponseDto(
            token = "t",
            userId = "u",
            personId = 1,
            rolId = "1",
            changedPassword = null,
            changePassword = null
        )

        val encoded = explicitJson.encodeToString(LoginResponseDto.serializer(), dto)
        assertTrue(encoded.contains("\"changedPassword\":null"))
        assertTrue(encoded.contains("\"changePassword\":null"))
    }

    @Test
    fun `FlexibleBooleanSerializer serializa booleanos`() {
        assertEquals("true", json.encodeToString(FlexibleBooleanSerializer, true))
        assertEquals("false", json.encodeToString(FlexibleBooleanSerializer, false))
        assertEquals("null", json.encodeToString(FlexibleBooleanSerializer, null))
    }

    @Test
    fun `FlexibleBooleanSerializer tiene descriptor booleano`() {
        assertEquals("FlexibleBoolean", FlexibleBooleanSerializer.descriptor.serialName)
    }

    // -------------------- Cobertura de constructores y data class --------------------

    @Test
    fun `BaseResponse expone constructor completo y utilidades de data class`() {
        val base = BaseResponse(
            success = true,
            titleMessage = "Titulo",
            textMessage = "Mensaje",
            showAlert = true,
            updateRequired = false
        )

        assertEquals(true, base.success)
        assertEquals("Titulo", base.titleMessage)
        assertEquals("Mensaje", base.textMessage)
        assertTrue(base.showAlert)
        assertFalse(base.updateRequired)
        assertTrue(base.copy(updateRequired = true).updateRequired)
        assertEquals(base.success, base.component1())
        assertEquals(base.titleMessage, base.component2())
        assertEquals(base.textMessage, base.component3())
        assertEquals(base.showAlert, base.component4())
        assertEquals(base.updateRequired, base.component5())
        assertEquals(base, base.copy())
        assertEquals(base.hashCode(), base.copy().hashCode())
        assertTrue(base.toString().contains("BaseResponse"))
    }

    @Test
    fun `BaseResponse aplica los valores por defecto`() {
        val base = BaseResponse(success = false)

        assertEquals("", base.titleMessage)
        assertEquals("", base.textMessage)
        assertFalse(base.showAlert)
        assertFalse(base.updateRequired)
    }

    @Test
    fun `VersionResponse expone constructor completo y utilidades de data class`() {
        val version = VersionResponse(
            version = "3.2.1",
            code = "32",
            downloadUrl = "https://example.com/app.apk"
        )

        assertEquals("3.2.1", version.version)
        assertEquals("32", version.code)
        assertEquals("https://example.com/app.apk", version.downloadUrl)
        assertEquals("9.9", version.copy(version = "9.9").version)
        assertEquals(version.version, version.component1())
        assertEquals(version.code, version.component2())
        assertEquals(version.downloadUrl, version.component3())
        assertEquals(version, version.copy())
        assertTrue(version.toString().contains("VersionResponse"))
    }

    @Test
    fun `VersionResponse omite el downloadUrl por defecto`() {
        val version = VersionResponse(version = "1.0", code = "1")

        assertNull(version.downloadUrl)
    }

    @Test
    fun `HorarioDetalleDto expone constructor completo y utilidades de data class`() {
        val detalle = HorarioDetalleDto(
            id = 3,
            horario = "Noche",
            rangoHoras = "18:00 - 22:00",
            lugar = "Aula 9",
            tardanza = "0 min",
            evaluacion = "Regular",
            observacion = "Sin observaciones",
            estado = "Activo"
        )

        assertEquals(3, detalle.id)
        assertEquals("Noche", detalle.horario)
        assertEquals("18:00 - 22:00", detalle.rangoHoras)
        assertEquals("Aula 9", detalle.lugar)
        assertEquals("0 min", detalle.tardanza)
        assertEquals("Regular", detalle.evaluacion)
        assertEquals("Sin observaciones", detalle.observacion)
        assertEquals("Activo", detalle.estado)
        assertEquals("Mañana", detalle.copy(horario = "Mañana").horario)
        assertEquals(detalle.id, detalle.component1())
        assertEquals(detalle.horario, detalle.component2())
        assertEquals(detalle.rangoHoras, detalle.component3())
        assertEquals(detalle.lugar, detalle.component4())
        assertEquals(detalle.tardanza, detalle.component5())
        assertEquals(detalle.evaluacion, detalle.component6())
        assertEquals(detalle.observacion, detalle.component7())
        assertEquals(detalle.estado, detalle.component8())
        assertEquals(detalle, detalle.copy())
        assertTrue(detalle.toString().contains("HorarioDetalleDto"))
    }

    @Test
    fun `HorarioDetalleDto aplica los valores por defecto`() {
        val detalle = HorarioDetalleDto(
            id = 1,
            horario = "Mañana",
            rangoHoras = "08:00 - 12:00",
            lugar = "Aula 1"
        )

        assertNull(detalle.tardanza)
        assertNull(detalle.evaluacion)
        assertNull(detalle.observacion)
        assertNull(detalle.estado)
    }

    @Test
    fun `LoginResponseDto permite omitir los booleanos opcionales`() {
        val dto = LoginResponseDto(
            token = "tk",
            userId = "u",
            personId = 2,
            rolId = "3"
        )

        assertEquals(false, dto.changedPassword)
        assertNull(dto.changePassword)
        assertFalse(dto.isPasswordChanged)
        assertEquals(dto, dto.copy())
        assertEquals(false, dto.component5())
        assertNull(dto.component6())
        assertTrue(dto.toString().contains("LoginResponseDto"))
    }

    @Test
    fun `LoginResponseDto usa el contenido textual cuando no es booleano ni entero`() {
        assertFalse(decodeLogin("\"yes\"").changedPassword!!)
        assertTrue(decodeLogin("\"TRUE\"").changedPassword!!)
        assertFalse(decodeLogin("\"falso\"").changedPassword!!)
    }

    @Test
    fun `FlexibleBooleanSerializer acepta decoders que no son JSON`() {
        assertEquals(true, FlexibleBooleanSerializer.deserialize(PlainBooleanDecoder(true)))
        assertEquals(false, FlexibleBooleanSerializer.deserialize(PlainBooleanDecoder(false)))
        assertEquals(false, FlexibleBooleanSerializer.deserialize(PlainBooleanDecoder(null)))
    }

    @Test
    fun `FlexibleBooleanSerializer trata JsonNull como falso`() {
        val result = Json.decodeFromJsonElement(FlexibleBooleanSerializer, JsonNull)

        assertEquals(false, result)
    }

    /** Decoder mínimo que no es [kotlinx.serialization.json.JsonDecoder]. */
    private class PlainBooleanDecoder(private val value: Boolean?) : AbstractDecoder() {
        override val serializersModule: SerializersModule = EmptySerializersModule()

        override fun decodeElementIndex(descriptor: SerialDescriptor): Int = 0

        override fun decodeBoolean(): Boolean = value ?: throw IllegalStateException("sin booleano")
    }
}
