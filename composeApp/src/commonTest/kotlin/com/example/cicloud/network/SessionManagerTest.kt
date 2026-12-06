package com.example.cicloud.network

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeMark
import kotlin.time.TimeSource

class SessionManagerTest {

    @BeforeTest
    fun setUp() {
        SessionManager.resetSession()
        SessionManager.timeSource = TimeSource.Monotonic
    }

    @AfterTest
    fun tearDown() {
        SessionManager.resetSession()
        SessionManager.timeSource = TimeSource.Monotonic
    }

    @Test
    fun `estado inicial limpio`() {
        assertNull(SessionManager.token)
        assertEquals(0, SessionManager.institucionId)
        assertEquals("", SessionManager.userName)
        assertFalse(SessionManager.isLoggedIn)
    }

    @Test
    fun `resetSession limpia todos los datos`() {
        SessionManager.token = "abc"
        SessionManager.institucionId = 12
        SessionManager.userName = "usuario"
        SessionManager.isLoggedIn = true

        SessionManager.resetSession()

        assertNull(SessionManager.token)
        assertEquals(0, SessionManager.institucionId)
        assertEquals("", SessionManager.userName)
        assertFalse(SessionManager.isLoggedIn)
    }

    @Test
    fun `updateActivity sin sesion no provoca cierre`() {
        var loggedOut = false
        SessionManager.updateActivity()
        SessionManager.checkInactivity { loggedOut = true }
        assertFalse(loggedOut)
    }

    @Test
    fun `checkInactivity con sesion activa reciente no cierra sesion`() {
        SessionManager.isLoggedIn = true
        SessionManager.token = "token"
        SessionManager.updateActivity()

        var loggedOut = false
        SessionManager.checkInactivity { loggedOut = true }

        assertFalse(loggedOut)
        assertTrue(SessionManager.isLoggedIn)
        assertEquals("token", SessionManager.token)
    }

    @Test
    fun `checkInactivity sin actividad previa no cierra sesion`() {
        SessionManager.isLoggedIn = true
        SessionManager.token = "token"

        var loggedOut = false
        SessionManager.checkInactivity { loggedOut = true }

        assertFalse(loggedOut)
        assertTrue(SessionManager.isLoggedIn)
    }

    @Test
    fun `checkInactivity tras reset no cierra sesion`() {
        SessionManager.isLoggedIn = true
        SessionManager.updateActivity()
        SessionManager.resetSession()

        var loggedOut = false
        SessionManager.checkInactivity { loggedOut = true }

        assertFalse(loggedOut)
    }

    @Test
    fun `checkInactivity cierra la sesion tras mas de una hora sin actividad`() {
        SessionManager.timeSource = timeSourceTrasUnaHora()
        SessionManager.isLoggedIn = true
        SessionManager.token = "token"
        SessionManager.userName = "usuario"
        SessionManager.updateActivity()

        var loggedOut = false
        SessionManager.checkInactivity { loggedOut = true }

        assertTrue(loggedOut)
        assertFalse(SessionManager.isLoggedIn)
        assertNull(SessionManager.token)
        assertEquals("", SessionManager.userName)
    }

    private fun timeSourceTrasUnaHora(): TimeSource = object : TimeSource {
        override fun markNow(): TimeMark = object : TimeMark {
            override fun elapsedNow(): Duration = 2.hours
        }
    }
}
