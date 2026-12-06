package com.example.cicloud.network

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlin.time.Duration.Companion.hours

object SessionManager {
    var token: String? = null
    var institucionId: Int = 0
    var userName by mutableStateOf("")
    var isLoggedIn by mutableStateOf(false)
    
    /**
     * Fuente de tiempo usada para medir la inactividad. Se puede sustituir en
     * pruebas para simular el paso de las horas sin esperar en tiempo real.
     */
    internal var timeSource: TimeSource = TimeSource.Monotonic

    // Usamos TimeMark para medir inactividad de forma precisa
    private var lastActivityMark: TimeMark? = null
    
    fun resetSession() {
        token = null
        institucionId = 0
        userName = ""
        isLoggedIn = false
        lastActivityMark = null
    }

    fun updateActivity() {
        if (isLoggedIn) {
            lastActivityMark = timeSource.markNow()
        }
    }

    fun checkInactivity(onLogout: () -> Unit) {
        val mark = lastActivityMark
        if (isLoggedIn && mark != null) {
            // Si el tiempo transcurrido es mayor a 1 hora
            if (mark.elapsedNow() > 1.hours) {
                resetSession()
                onLogout()
            }
        }
    }
}
