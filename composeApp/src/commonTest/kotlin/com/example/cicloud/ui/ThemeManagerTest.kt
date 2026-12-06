package com.example.cicloud.ui

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeManagerTest {

    @BeforeTest
    fun setUp() {
        ThemeManager.isDarkMode = false
    }

    @Test
    fun `inicia en modo claro`() {
        assertFalse(ThemeManager.isDarkMode)
    }

    @Test
    fun `toggleTheme alterna el modo oscuro`() {
        ThemeManager.toggleTheme()
        assertTrue(ThemeManager.isDarkMode)

        ThemeManager.toggleTheme()
        assertFalse(ThemeManager.isDarkMode)
    }
}
