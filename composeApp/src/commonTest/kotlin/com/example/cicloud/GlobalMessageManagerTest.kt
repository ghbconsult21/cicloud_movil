package com.example.cicloud

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GlobalMessageManagerTest {

    @BeforeTest
    fun setUp() {
        resetGlobalState()
    }

    @Test
    fun `show configura el mensaje y lo hace visible`() {
        GlobalMessageManager.show("Título", "Mensaje", "warn", dismissable = false)

        assertTrue(GlobalMessageManager.showAlert)
        assertEquals("Título", GlobalMessageManager.title)
        assertEquals("Mensaje", GlobalMessageManager.message)
        assertEquals("warn", GlobalMessageManager.severity)
        assertFalse(GlobalMessageManager.isDismissable)
        assertFalse(GlobalMessageManager.isConfirmation)
        assertNull(GlobalMessageManager.onConfirmAction)
        assertNull(GlobalMessageManager.onCancelAction)
    }

    @Test
    fun `show registra la accion de confirmacion`() {
        var ejecutado = false
        GlobalMessageManager.show("T", "M", onConfirm = { ejecutado = true })

        assertNotNull(GlobalMessageManager.onConfirmAction)
        GlobalMessageManager.onConfirmAction!!.invoke()

        assertTrue(ejecutado)
        assertTrue(GlobalMessageManager.isDismissable)
    }

    @Test
    fun `showConfirm configura confirmacion y acciones`() {
        var confirmado = false
        var cancelado = false
        GlobalMessageManager.showConfirm(
            title = "¿Continuar?",
            message = "Confirme la acción",
            onConfirm = { confirmado = true },
            onCancel = { cancelado = true }
        )

        assertTrue(GlobalMessageManager.showAlert)
        assertTrue(GlobalMessageManager.isConfirmation)
        assertTrue(GlobalMessageManager.isDismissable)
        assertEquals("info", GlobalMessageManager.severity)
        assertEquals("¿Continuar?", GlobalMessageManager.title)
        assertEquals("Confirme la acción", GlobalMessageManager.message)

        GlobalMessageManager.onConfirmAction!!.invoke()
        GlobalMessageManager.onCancelAction!!.invoke()

        assertTrue(confirmado)
        assertTrue(cancelado)
    }

    @Test
    fun `showConfirm sin onCancel deja la accion nula`() {
        GlobalMessageManager.showConfirm("T", "M", onConfirm = {})

        assertNull(GlobalMessageManager.onCancelAction)
    }

    @Test
    fun `dismiss oculta la alerta`() {
        GlobalMessageManager.show("T", "M")

        GlobalMessageManager.dismiss()

        assertFalse(GlobalMessageManager.showAlert)
    }

    @Test
    fun `getSeverityColor devuelve el color de cada severidad`() {
        GlobalMessageManager.severity = "success"
        assertEquals(ColorConstants.Success, GlobalMessageManager.getSeverityColor())

        GlobalMessageManager.severity = "warn"
        assertEquals(ColorConstants.Warning, GlobalMessageManager.getSeverityColor())

        GlobalMessageManager.severity = "error"
        assertEquals(ColorConstants.Error, GlobalMessageManager.getSeverityColor())

        GlobalMessageManager.severity = "info"
        assertEquals(ColorConstants.Info, GlobalMessageManager.getSeverityColor())

        GlobalMessageManager.severity = "desconocida"
        assertEquals(ColorConstants.Info, GlobalMessageManager.getSeverityColor())
    }

    @Test
    fun `getSeverityIcon devuelve el icono de cada severidad`() {
        GlobalMessageManager.severity = "success"
        assertEquals(Icons.Default.Check, GlobalMessageManager.getSeverityIcon())

        GlobalMessageManager.severity = "warn"
        assertEquals(Icons.Default.Warning, GlobalMessageManager.getSeverityIcon())

        GlobalMessageManager.severity = "error"
        assertEquals(Icons.Default.Warning, GlobalMessageManager.getSeverityIcon())

        GlobalMessageManager.severity = "info"
        assertEquals(Icons.Default.Info, GlobalMessageManager.getSeverityIcon())

        GlobalMessageManager.severity = "otra"
        assertEquals(Icons.Default.Info, GlobalMessageManager.getSeverityIcon())
    }
}
