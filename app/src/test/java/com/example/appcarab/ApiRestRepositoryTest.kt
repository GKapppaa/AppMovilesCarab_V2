package com.example.appcarab

import com.example.appcarab.modelo.ActualizarRegistroRequest
import com.example.appcarab.modelo.ApiRestRepository
import com.example.appcarab.modelo.EsfocarApi
import com.example.appcarab.modelo.RegistroApi
import com.example.appcarab.modelo.RegistroApiRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiRestRepositoryTest {

    @Test
    fun configuraRetrofitConLaBaseUrlYUsaLasRutasDeRegistro() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"id":1,"tipo":"perfiles","clave":"PROF-TEST","contenido":"perfil"}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":1,"tipo":"perfiles","clave":"PROF-TEST","contenido":"perfil"}""",
            ),
        )
        server.start()
        try {
            val repository = ApiRestRepository(server.url("/api/v1/").toString())
            val result = repository.sincronizar("perfiles", "PROF-TEST", "perfil")
            val post = server.takeRequest()
            val get = server.takeRequest()

            assertTrue(result.sincronizado)
            assertEquals("POST", post.method)
            assertEquals("/api/v1/perfiles", post.path)
            assertEquals("GET", get.method)
            assertEquals("/api/v1/perfiles/PROF-TEST", get.path)
        } finally {
            server.shutdown()
        }
    }

    // API falsa: cuenta las llamadas y devuelve lo que le indicamos desde cada prueba.
    class FakeEsfocarApi : EsfocarApi {
        var llamadasPost = 0
        var llamadasPut = 0
        var llamadasGet = 0
        var responderCon409 = false
        var lanzarError = false
        var lanzarCancelacion = false
        var contenidoDevuelto = ""

        override suspend fun crear(tipo: String, body: RegistroApiRequest): RegistroApi {
            llamadasPost++
            if (lanzarCancelacion) throw CancellationException("cancelado")
            if (lanzarError) throw IllegalStateException("sin conexión")
            if (responderCon409) {
                val respuesta = Response.error<RegistroApi>(409, "conflicto".toResponseBody())
                throw HttpException(respuesta)
            }
            return RegistroApi(1L, tipo, body.clave, body.contenido)
        }

        override suspend fun actualizar(
            tipo: String,
            clave: String,
            body: ActualizarRegistroRequest,
        ): RegistroApi {
            llamadasPut++
            return RegistroApi(1L, tipo, clave, body.contenido)
        }

        override suspend fun obtener(tipo: String, clave: String): RegistroApi {
            llamadasGet++
            return RegistroApi(1L, tipo, clave, contenidoDevuelto)
        }

        override suspend fun eliminar(tipo: String, clave: String) {
            // No hace falta para estas pruebas.
        }
    }

    @Test
    fun sincronizaCorrectamenteConPost() = runBlocking {
        val api = FakeEsfocarApi()
        val contenido = "datos del perfil"
        api.contenidoDevuelto = contenido
        val repositorio = ApiRestRepository(api)

        val resultado = repositorio.sincronizar("perfiles", "EST-000123", contenido)

        assertTrue(resultado.sincronizado)
        assertEquals("Sincronizado con el servicio remoto.", resultado.mensaje)
        assertEquals(1, api.llamadasPost)
        assertEquals(0, api.llamadasPut)
        assertEquals(1, api.llamadasGet)
    }

    @Test
    fun actualizaCuandoElServidorRespondeConflicto409() = runBlocking {
        val api = FakeEsfocarApi()
        val contenido = "datos actualizados"
        api.responderCon409 = true
        api.contenidoDevuelto = contenido
        val repositorio = ApiRestRepository(api)

        val resultado = repositorio.sincronizar("perfiles", "EST-000124", contenido)

        assertTrue(resultado.sincronizado)
        assertEquals(1, api.llamadasPost)
        assertEquals(1, api.llamadasPut)
        assertEquals(1, api.llamadasGet)
    }

    @Test
    fun marcaComoNoSincronizadoSiElContenidoVerificadoNoCoincide() = runBlocking {
        val api = FakeEsfocarApi()
        api.contenidoDevuelto = "contenido distinto"
        val repositorio = ApiRestRepository(api)

        val resultado = repositorio.sincronizar("perfiles", "EST-000125", "contenido original")

        assertFalse(resultado.sincronizado)
        assertEquals(0, api.llamadasPut)
        assertEquals("Guardado localmente; se sincronizará al volver la conexión.", resultado.mensaje)
    }

    @Test
    fun guardaLocalmenteSiLaApiFalla() = runBlocking {
        val api = FakeEsfocarApi()
        api.lanzarError = true
        val repositorio = ApiRestRepository(api)

        val resultado = repositorio.sincronizar("perfiles", "EST-000126", "contenido")

        assertFalse(resultado.sincronizado)
        assertEquals("Guardado localmente; se sincronizará al volver la conexión.", resultado.mensaje)
        assertEquals(0, api.llamadasGet)
    }


}
