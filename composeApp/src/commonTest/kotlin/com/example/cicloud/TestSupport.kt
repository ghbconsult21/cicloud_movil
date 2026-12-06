package com.example.cicloud

import com.example.cicloud.network.SessionManager
import com.example.cicloud.ui.ThemeManager
import com.example.cicloud.utils.DeviceInfoProvider
import com.example.cicloud.utils.LocationInfo
import com.example.cicloud.utils.exitAppHandler
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json

/**
 * Dispatcher usado por los MockEngine mientras corre un test de ViewModel.
 *
 * Permite que las peticiones simuladas se ejecuten en el mismo scheduler virtual
 * del test, de modo que `advanceUntilIdle` sea determinista.
 */
private var mockEngineDispatcher: CoroutineDispatcher? = null

/**
 * Cliente Ktor con MockEngine y negociación de contenido JSON,
 * equivalente a la configuración usada en producción.
 */
fun jsonClient(engine: MockEngine): HttpClient {
    mockEngineDispatcher?.let { engine.config.dispatcher = it }
    return HttpClient(engine) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
        // En producción este header lo coloca el plugin DefaultRequest del cliente global.
        defaultRequest {
            header(HttpHeaders.ContentType, ContentType.Application.Json)
        }
    }
}

/** Respuesta JSON de un MockEngine. */
fun MockRequestHandleScope.jsonResponse(
    body: String,
    status: HttpStatusCode = HttpStatusCode.OK
) = respond(
    content = body,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
)

/**
 * Ejecuta un test de ViewModel instalando el Main dispatcher de pruebas,
 * necesario porque `viewModelScope` usa `Dispatchers.Main`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun runViewModelTest(block: suspend TestScope.() -> Unit) = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    Dispatchers.setMain(dispatcher)
    mockEngineDispatcher = dispatcher
    try {
        block()
    } finally {
        mockEngineDispatcher = null
        Dispatchers.resetMain()
    }
}

/** Reinicia los singletons globales mutables entre pruebas. */
fun resetGlobalState() {
    GlobalMessageManager.showAlert = false
    GlobalMessageManager.title = ""
    GlobalMessageManager.message = ""
    GlobalMessageManager.severity = "info"
    GlobalMessageManager.isConfirmation = false
    GlobalMessageManager.isDismissable = true
    GlobalMessageManager.onConfirmAction = null
    GlobalMessageManager.onCancelAction = null

    SessionManager.resetSession()
    SessionManager.timeSource = kotlin.time.TimeSource.Monotonic
    ThemeManager.isDarkMode = false

    exitAppHandler = { }
}

/**
 * Implementación falsa de [DeviceInfoProvider] para pruebas unitarias,
 * evitando depender de las APIs nativas de Android/iOS.
 */
class FakeDeviceInfoProvider(
    private val deviceId: String = "device-test-123",
    private val brand: String = "TestBrand",
    private val model: String = "TestModel",
    private val location: LocationInfo? = FakeLocation(-12.05, -77.04),
    private val failWith: Throwable? = null
) : DeviceInfoProvider {
    override fun getDeviceId(): String {
        failWith?.let { throw it }
        return deviceId
    }

    override fun getBrand(): String {
        failWith?.let { throw it }
        return brand
    }

    override fun getModel(): String {
        failWith?.let { throw it }
        return model
    }

    override suspend fun getCurrentLocation(): LocationInfo? {
        failWith?.let { throw it }
        return location
    }
}

data class FakeLocation(
    override val latitude: Double,
    override val longitude: Double
) : LocationInfo
