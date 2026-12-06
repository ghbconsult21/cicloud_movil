package com.example.cicloud.utils

/**
 * Implementación iOS de [systemDeviceInfoProvider].
 *
 * Es un wrapper directo sobre [HardwareProvider] (SDK de iOS), por lo que su
 * cobertura queda excluida junto con el resto de `iosMain`.
 */
actual val systemDeviceInfoProvider: DeviceInfoProvider = object : DeviceInfoProvider {
    override fun getDeviceId(): String = HardwareProvider.getDeviceId()
    override fun getBrand(): String = HardwareProvider.getBrand()
    override fun getModel(): String = HardwareProvider.getModel()
    override suspend fun getCurrentLocation(): LocationInfo? = HardwareProvider.getCurrentLocation()
}
