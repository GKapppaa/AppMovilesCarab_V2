package com.example.appcarab

import com.example.appcarab.vistaModelo.TipoErrorSesionRemota
import com.example.appcarab.vistaModelo.clasificarErrorSesionRemota
import java.io.IOException
import kotlinx.coroutines.CancellationException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class SesionRemotaErroresTest {
    @Test
    fun clasificaProblemasDeConexionSinUsarElTextoDeLaExcepcion() {
        assertEquals(
            TipoErrorSesionRemota.CONEXION,
            clasificarErrorSesionRemota(IOException("host inaccesible")),
        )
    }

    @Test
    fun distinguePerfilNoSincronizadoRolIncorrectoYErrorDeServidor() {
        assertEquals(TipoErrorSesionRemota.PERFIL_NO_SINCRONIZADO, clasificar(401))
        assertEquals(TipoErrorSesionRemota.ROL_INCORRECTO, clasificar(403))
        assertEquals(TipoErrorSesionRemota.SERVIDOR, clasificar(503))
        assertEquals(TipoErrorSesionRemota.SOLICITUD_RECHAZADA, clasificar(400))
    }

    @Test(expected = CancellationException::class)
    fun propagaLaCancelacionParaNoInterrumpirElCicloDeVida() {
        clasificarErrorSesionRemota(CancellationException("cancelado"))
    }

    private fun clasificar(status: Int) = clasificarErrorSesionRemota(
        HttpException(Response.error<Any>(status, "respuesta de prueba".toResponseBody())),
    )
}
