package com.example.cicloud.utils

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/**
 * Cierra la aplicación de forma nativa.
 */
expect fun exitApp()

/**
 * Punto de indirección sobre [exitApp] usado por la capa de red.
 *
 * Por defecto delega en [exitApp], por lo que el comportamiento en producción
 * no cambia. Existe para poder sustituir el cierre del proceso en pruebas
 * unitarias (donde `System.exit` terminaría con la JVM de test).
 */
internal var exitAppHandler: () -> Unit = { exitApp() }

/**
 * Abre una URL en el navegador del sistema o tienda.
 */
expect fun openUrl(url: String)
