package com.example.cicloud.utils

interface LocationInfo {
    val latitude: Double
    val longitude: Double
}

expect object HardwareProvider {
    fun getDeviceId(): String
    fun getBrand(): String
    fun getModel(): String
    fun hasLocationPermission(): Boolean
    suspend fun getCurrentLocation(): LocationInfo?
}

/**
 * Abstracción inyectable sobre [HardwareProvider].
 *
 * Existe únicamente como costura de inyección para poder probar los ViewModels
 * en `commonTest` sin depender de APIs de Android/iOS. En producción se usa
 * siempre [systemDeviceInfoProvider], por lo que el comportamiento no cambia.
 */
interface DeviceInfoProvider {
    fun getDeviceId(): String
    fun getBrand(): String
    fun getModel(): String
    suspend fun getCurrentLocation(): LocationInfo?
}

/**
 * Implementación de [DeviceInfoProvider] respaldada por [HardwareProvider].
 *
 * La provisión concreta vive en cada plataforma (`androidMain` / `iosMain`),
 * que solo son wrappers del SDK nativo. En producción se usa siempre esta
 * instancia; los ViewModels la reciben como dependencia por defecto.
 */
expect val systemDeviceInfoProvider: DeviceInfoProvider
