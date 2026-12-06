package com.example.cicloud.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cicloud.GlobalMessageManager
import com.example.cicloud.utils.DeviceInfoProvider
import com.example.cicloud.utils.systemDeviceInfoProvider
import com.example.cicloud.models.InstitucionDto
import com.example.cicloud.models.auth.LoginRequest
import com.example.cicloud.network.SessionManager
import com.example.cicloud.repository.AuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class LoginUiState(
    val instituciones: List<InstitucionDto> = emptyList(),
    val labelText: String = "Cargando instituciones...",
    val isLoading: Boolean = false,
    val loginSuccess: Boolean = false,
    val requiresPasswordChange: Boolean = false,
    val enteredPassword: String = ""
)

class LoginViewModel(
    private val repository: AuthRepository,
    private val deviceInfo: DeviceInfoProvider = systemDeviceInfoProvider
) : ViewModel() {
    
    var uiState by mutableStateOf(LoginUiState())
        private set

    private var searchJob: Job? = null

    init {
        checkAppVersion()
        loadInstituciones()
    }

    private fun checkAppVersion() {
        viewModelScope.launch {
            try {
                repository.checkVersion()
            } catch (e: Exception) {
                // Si es UPDATE_REQUIRED, el manejador global ya lo gestionó.
            }
        }
    }

    /**
     * Implementa debounce para buscar instituciones solo cuando el usuario deja de escribir.
     */
    fun onSearchQueryChanged(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(500.milliseconds) // Espera 500ms tras el último cambio
            loadInstituciones(query)
        }
    }

    private fun loadInstituciones(query: String? = null) {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true)
            try {
                val res = repository.getInstituciones(query)
                if (res != null) {
                    uiState = uiState.copy(
                        instituciones = res,
                        labelText = if (query.isNullOrBlank()) "Seleccione la institución" else "Buscando: $query",
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                uiState = uiState.copy(
                    labelText = "Error al cargar datos",
                    isLoading = false
                )
            }
        }
    }

    fun login(usuario: String, clave: String) {
        viewModelScope.launch {
            // Reiniciamos el estado de éxito y activamos carga
            uiState = uiState.copy(isLoading = true, loginSuccess = false, requiresPasswordChange = false)
            try {
                val request = LoginRequest(
                    userName = usuario,
                    password = clave,
                    identificadorCelular = deviceInfo.getDeviceId(),
                    modeloCelular = deviceInfo.getModel(),
                    marcaCelular = deviceInfo.getBrand()
                )
                val response = repository.login(request)
                
                if (response != null) {
                    // Guardamos el token y usuario en el SessionManager
                    SessionManager.token = response.token
                    SessionManager.userName = usuario

                    // Si changePassword/changedPassword viene en 0 o false (o nulo),
                    // debe mostrarse el modal de cambio de contraseña
                    if (!response.isPasswordChanged) {
                        uiState = uiState.copy(
                            isLoading = false,
                            requiresPasswordChange = true,
                            enteredPassword = clave,
                            loginSuccess = false
                        )
                    } else {
                        uiState = uiState.copy(isLoading = false, loginSuccess = true)
                    }
                } else {
                    uiState = uiState.copy(isLoading = false)
                    // Si no hubo excepción pero la respuesta es nula, informamos
                    if (!GlobalMessageManager.showAlert) {
                        GlobalMessageManager.show("Error", "No se pudo procesar la respuesta del servidor", "error")
                    }
                }
            } catch (e: Exception) {
                uiState = uiState.copy(isLoading = false, loginSuccess = false, requiresPasswordChange = false)
                // Si el Interceptor/process() no mostró ya una alerta, la mostramos nosotros
                if (!GlobalMessageManager.showAlert) {
                    GlobalMessageManager.show(
                        "Credenciales Incorrectas", 
                        e.message ?: "Por favor, verifique su usuario y contraseña", 
                        "error"
                    )
                }
            }
        }
    }

    fun onPasswordChangeSuccess() {
        uiState = uiState.copy(requiresPasswordChange = false, loginSuccess = true)
    }

    fun onPasswordChangeCancelled() {
        SessionManager.resetSession()
        uiState = uiState.copy(requiresPasswordChange = false, loginSuccess = false)
    }
}
