package com.example.cicloud.di

import com.example.cicloud.network.httpClient
import com.example.cicloud.repository.AsistenciaRepository
import com.example.cicloud.repository.AuthRepository
import io.ktor.client.HttpClient
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertSame

class AppModuleTest {

    @Test
    fun `appModule provee el cliente http y los repositorios`() {
        val koin = koinApplication {
            modules(appModule)
        }.koin

        try {
            val client = koin.get<HttpClient>()
            assertSame(httpClient, client)
            assertIs<AuthRepository>(koin.get<AuthRepository>())
            assertIs<AsistenciaRepository>(koin.get<AsistenciaRepository>())
            assertSame(koin.get<AuthRepository>(), koin.get<AuthRepository>())
        } finally {
            koin.close()
        }
    }

    @Test
    fun `appModule registra el modulo sin errores`() {
        val koin = koinApplication {
            modules(appModule)
        }.koin

        try {
            assertIs<AuthRepository>(koin.get<AuthRepository>())
        } finally {
            koin.close()
        }
    }
}
