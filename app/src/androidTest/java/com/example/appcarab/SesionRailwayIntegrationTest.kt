package com.example.appcarab

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.appcarab.BuildConfig
import com.example.appcarab.modelo.ApiDocumentosRepository
import com.example.appcarab.modelo.ApiRestRepository
import com.example.appcarab.modelo.EsfocarApi
import com.example.appcarab.modelo.RegistroApiRequest
import java.util.UUID
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Verifica con datos ficticios que el perfil sincronizado permita crear una sesión en la API configurada. */
@RunWith(AndroidJUnit4::class)
class SesionRailwayIntegrationTest {
    @Test
    fun sincronizaPerfilYAbreSesionConElRolCorrecto() = runBlocking {
        val codigo = "PROF-${UUID.randomUUID()}".uppercase()
        val correoFicticio = "qa-${UUID.randomUUID()}@example.invalid"
        val contenido = JSONObject()
            .put("id", codigo)
            .put("nombre", "Perfil de prueba")
            .put("correo", correoFicticio)
            .put("rol", "PROFESOR")
            .toString()
        val apiBaseUrl = BuildConfig.API_BASE_URL
        assertTrue("API_BASE_URL debe terminar en /api/v1/", apiBaseUrl.endsWith("/api/v1/"))

        val sync = ApiRestRepository().sincronizar("perfiles", codigo, contenido)
        assertTrue("El perfil ficticio debe sincronizarse antes de abrir la sesión", sync.sincronizado)

        val cleanupApi = Retrofit.Builder()
            .baseUrl(apiBaseUrl.toHttpUrl())
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EsfocarApi::class.java)
        val sesiones = ApiDocumentosRepository()
        var token: String? = null
        try {
            val sesion = sesiones.abrirSesion(codigo, "PROFESOR")
            token = sesion.token
            assertEquals(codigo, sesion.codigoPerfil)
            assertEquals("PROFESOR", sesion.rol)
            assertTrue(sesion.token.isNotBlank())

            val errorRol = runCatching { sesiones.abrirSesion(codigo, "ESTUDIANTE") }.exceptionOrNull()
            assertTrue("El backend debe responder 403 si el rol no coincide", errorRol is HttpException)
            assertEquals(403, (errorRol as HttpException).code())
        } finally {
            token?.let { runCatching { sesiones.cerrarSesion(it) } }
            runCatching { cleanupApi.eliminar("perfiles", codigo) }
        }
    }
}
