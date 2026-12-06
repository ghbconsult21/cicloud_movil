package com.example.cicloud.utils

import com.example.cicloud.FakeDeviceInfoProvider
import com.example.cicloud.FakeLocation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class HardwareInfoTest {

    @Test
    fun `LocationInfo expone latitud y longitud`() {
        val location: LocationInfo = FakeLocation(12.5, -77.25)

        assertEquals(12.5, location.latitude)
        assertEquals(-77.25, location.longitude)
    }

    @Test
    fun `systemDeviceInfoProvider implementa DeviceInfoProvider`() {
        assertIs<DeviceInfoProvider>(systemDeviceInfoProvider)
    }

    @Test
    fun `DeviceInfoProvider puede sustituirse para pruebas`() {
        val provider: DeviceInfoProvider = FakeDeviceInfoProvider(
            deviceId = "id-1",
            brand = "Marca",
            model = "Modelo",
            location = FakeLocation(-1.0, -2.0)
        )

        assertEquals("id-1", provider.getDeviceId())
        assertEquals("Marca", provider.getBrand())
        assertEquals("Modelo", provider.getModel())
    }

    @Test
    fun `FakeDeviceInfoProvider puede simular ausencia de ubicacion`() = runTest {
        val provider: DeviceInfoProvider = FakeDeviceInfoProvider(location = null)

        assertNull(provider.getCurrentLocation())
    }

    @Test
    fun `FakeDeviceInfoProvider retorna la ubicacion configurada`() = runTest {
        val provider = FakeDeviceInfoProvider(location = FakeLocation(10.0, 20.0))

        val location = provider.getCurrentLocation()

        assertEquals(10.0, location?.latitude)
        assertEquals(20.0, location?.longitude)
    }
}
