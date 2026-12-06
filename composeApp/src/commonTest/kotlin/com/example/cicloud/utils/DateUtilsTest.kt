package com.example.cicloud.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class DateUtilsTest {

    @Test
    fun `formatIsoDateToDisplay convierte fecha ISO a dd MM yyyy`() {
        assertEquals("28/06/2026", DateUtils.formatIsoDateToDisplay("2026-06-28"))
    }

    @Test
    fun `formatIsoDateToDisplay ignora la parte de tiempo`() {
        assertEquals("28/06/2026", DateUtils.formatIsoDateToDisplay("2026-06-28T13:00:00"))
    }

    @Test
    fun `formatIsoDateToDisplay retorna N A para nulos o vacios`() {
        assertEquals("N/A", DateUtils.formatIsoDateToDisplay(null))
        assertEquals("N/A", DateUtils.formatIsoDateToDisplay(""))
        assertEquals("N/A", DateUtils.formatIsoDateToDisplay("   "))
    }

    @Test
    fun `formatIsoDateToDisplay retorna el original si no hay tres componentes`() {
        assertEquals("2026-06", DateUtils.formatIsoDateToDisplay("2026-06"))
        assertEquals("sin-formato", DateUtils.formatIsoDateToDisplay("sin-formato"))
    }

    @Test
    fun `formatIsoTimeToDisplay extrae HH mm`() {
        assertEquals("13:00", DateUtils.formatIsoTimeToDisplay("2026-06-28T13:00:00"))
        assertEquals("08:45", DateUtils.formatIsoTimeToDisplay("2026-06-28T08:45:59.123"))
    }

    @Test
    fun `formatIsoTimeToDisplay retorna guion para nulos o vacios`() {
        assertEquals("--:--", DateUtils.formatIsoTimeToDisplay(null))
        assertEquals("--:--", DateUtils.formatIsoTimeToDisplay(""))
        assertEquals("--:--", DateUtils.formatIsoTimeToDisplay("   "))
    }

    @Test
    fun `formatIsoTimeToDisplay toma los primeros cinco caracteres tras la T`() {
        assertEquals("2026-", DateUtils.formatIsoTimeToDisplay("2026-06-28"))
    }
}
