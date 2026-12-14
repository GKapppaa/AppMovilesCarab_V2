package com.example.appcarab.vistaModelo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcarab.R
import com.example.appcarab.modelo.ApiDocumentosRepository
import com.example.appcarab.modelo.Textos
import kotlinx.coroutines.CancellationException
import java.io.IOException
import retrofit2.HttpException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoSesionRemota(
    val codigoPerfil: String? = null,
    val token: String? = null,
    val cargando: Boolean = false,
    val error: String? = null,
)

enum class TipoErrorSesionRemota {
    CONEXION,
    PERFIL_NO_SINCRONIZADO,
    ROL_INCORRECTO,
    SERVIDOR,
    SOLICITUD_RECHAZADA,
    DESCONOCIDO,
}

internal fun clasificarErrorSesionRemota(error: Throwable): TipoErrorSesionRemota = when (error) {
    is CancellationException -> throw error
    is IOException -> TipoErrorSesionRemota.CONEXION
    is HttpException -> when (error.code()) {
        401 -> TipoErrorSesionRemota.PERFIL_NO_SINCRONIZADO
        403 -> TipoErrorSesionRemota.ROL_INCORRECTO
        in 500..599 -> TipoErrorSesionRemota.SERVIDOR
        else -> TipoErrorSesionRemota.SOLICITUD_RECHAZADA
    }
    else -> TipoErrorSesionRemota.DESCONOCIDO
}

class SesionRemotaVistaModelo(
    private val api: ApiDocumentosRepository,
    private val textos: Textos,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoSesionRemota())
    val estado: StateFlow<EstadoSesionRemota> = _estado.asStateFlow()

    fun abrir(codigoPerfil: String, rol: String, reintentar: Boolean = false) {
        if (!reintentar && _estado.value.codigoPerfil == codigoPerfil &&
            (_estado.value.token != null || _estado.value.cargando)
        ) return

        viewModelScope.launch {
            _estado.value = EstadoSesionRemota(codigoPerfil = codigoPerfil, cargando = true)
            try {
                val sesion = api.abrirSesion(codigoPerfil, rol)
                _estado.value = EstadoSesionRemota(codigoPerfil = codigoPerfil, token = sesion.token)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val mensaje = when (clasificarErrorSesionRemota(error)) {
                    TipoErrorSesionRemota.CONEXION -> R.string.sesion_remota_error_conexion
                    TipoErrorSesionRemota.PERFIL_NO_SINCRONIZADO -> R.string.sesion_remota_error_perfil
                    TipoErrorSesionRemota.ROL_INCORRECTO -> R.string.sesion_remota_error_rol
                    TipoErrorSesionRemota.SERVIDOR -> R.string.sesion_remota_error_servidor
                    TipoErrorSesionRemota.SOLICITUD_RECHAZADA -> R.string.sesion_remota_error_solicitud
                    TipoErrorSesionRemota.DESCONOCIDO -> R.string.sesion_remota_no_disponible
                }
                _estado.value = EstadoSesionRemota(
                    codigoPerfil = codigoPerfil,
                    error = textos.get(mensaje),
                )
            }
        }
    }

    fun cerrar() {
        val token = _estado.value.token
        _estado.value = EstadoSesionRemota()
        if (token != null) {
            viewModelScope.launch {
                runCatching { api.cerrarSesion(token) }
            }
        }
    }
}
