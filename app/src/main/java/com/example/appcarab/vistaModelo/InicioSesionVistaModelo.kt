package com.example.appcarab.vistaModelo

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcarab.R
import com.example.appcarab.modelo.Textos
import com.example.appcarab.modelo.ResultadoRestablecimiento
import com.example.appcarab.modelo.UsuarioRepository
import com.example.appcarab.modelo.ValidadoresFormulario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class PantallaAcceso {
    BIENVENIDA,
    INICIAR_SESION,
    REGISTRO,
    RECUPERAR_SOLICITUD,
    RECUPERAR_RESTABLECER,
    EDITAR_PERFIL,
    INICIO,
}

data class EstadoAcceso(
    val pantalla: PantallaAcceso = PantallaAcceso.BIENVENIDA,
    val cargando: Boolean = false,
    val mensaje: String? = null,
    val correoUsuario: String? = null,
    val usuarioId: Int? = null,
    val nombreUsuario: String = "",
    val codigoPerfil: String = "",
    val rolUsuario: String = "ESTUDIANTE",
    val correoRecuperacion: String = "",
    val codigoRecuperacionDemo: String? = null,
    val mensajeEsError: Boolean = true,
)

class InicioSesionVistaModelo(
    private val repository: UsuarioRepository,
    private val textos: Textos,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoAcceso())
    val estado: StateFlow<EstadoAcceso> = _estado.asStateFlow()

    fun irA(pantalla: PantallaAcceso) {
        _estado.value = _estado.value.copy(pantalla = pantalla, mensaje = null, mensajeEsError = true)
    }

    fun iniciarSesion(email: String, password: String) {
        if (!ValidadoresFormulario.correoValido(email) || password.isBlank()) {
            _estado.value = _estado.value.copy(
                pantalla = PantallaAcceso.INICIAR_SESION,
                mensaje = textos.get(R.string.vm_revisa_correo_contrasena),
                mensajeEsError = true,
            )
            return
        }
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, mensaje = null, mensajeEsError = true)
            runCatching { repository.validarSesion(email, password) }
                .onSuccess { usuario ->
                    _estado.value = _estado.value.copy(
                        pantalla = if (usuario == null) PantallaAcceso.INICIAR_SESION else PantallaAcceso.INICIO,
                        cargando = false,
                        mensaje = if (usuario == null) textos.get(R.string.vm_credenciales_incorrectas) else null,
                        mensajeEsError = usuario == null,
                        correoUsuario = usuario?.email,
                        usuarioId = usuario?.id,
                        nombreUsuario = usuario?.nombre.orEmpty(),
                        codigoPerfil = usuario?.codigoPerfil.orEmpty(),
                        rolUsuario = usuario?.role ?: "ESTUDIANTE",
                    )
                }
                .onFailure { error ->
                    Log.e(TAG, "Falló el inicio de sesión", error)
                    _estado.value = _estado.value.copy(
                        cargando = false,
                        mensaje = textos.get(R.string.vm_error_inicio),
                        mensajeEsError = true,
                    )
                }
        }
    }

    fun registrar(nombre: String, email: String, password: String, role: String, codigoProfesor: String) {
        if (!ValidadoresFormulario.nombreValido(nombre) ||
            !ValidadoresFormulario.correoValido(email) ||
            !ValidadoresFormulario.contrasenaValida(password) ||
            role !in setOf("ESTUDIANTE", "PROFESOR") ||
            (role == "PROFESOR" && !ValidadoresFormulario.codigoProfesorValido(codigoProfesor))
        ) {
            val mensaje = if (role == "PROFESOR" && !ValidadoresFormulario.codigoProfesorValido(codigoProfesor)) {
                textos.get(R.string.vm_codigo_docente_invalido)
            } else textos.get(R.string.vm_revisa_datos)
            _estado.value = _estado.value.copy(
                pantalla = PantallaAcceso.REGISTRO,
                mensaje = mensaje,
                mensajeEsError = true,
            )
            return
        }
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, mensaje = null, mensajeEsError = true)
            runCatching { repository.registrarUsuario(nombre, email, password, role) }
                .onSuccess { usuario ->
                    _estado.value = _estado.value.copy(
                        pantalla = if (usuario != null) PantallaAcceso.INICIO else PantallaAcceso.REGISTRO,
                        cargando = false,
                        mensaje = if (usuario != null) null else textos.get(R.string.vm_correo_existente),
                        mensajeEsError = usuario == null,
                        correoUsuario = usuario?.email,
                        usuarioId = usuario?.id,
                        nombreUsuario = usuario?.nombre.orEmpty(),
                        codigoPerfil = usuario?.codigoPerfil.orEmpty(),
                        rolUsuario = usuario?.role ?: role,
                    )
                }
                .onFailure { error ->
                    Log.e(TAG, "Falló el registro de usuario", error)
                    _estado.value = _estado.value.copy(
                        cargando = false,
                        mensaje = textos.get(R.string.vm_error_registro),
                        mensajeEsError = true,
                    )
                }
        }
    }

    fun guardarPerfil(nombre: String, email: String) {
        val usuarioId = _estado.value.usuarioId ?: return
        if (!ValidadoresFormulario.nombreValido(nombre) || !ValidadoresFormulario.correoValido(email)) {
            _estado.value = _estado.value.copy(
                pantalla = PantallaAcceso.EDITAR_PERFIL,
                mensaje = textos.get(R.string.vm_revisa_nombre_correo),
                mensajeEsError = true,
            )
            return
        }
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, mensaje = null, mensajeEsError = true)
            runCatching { repository.actualizarPerfil(usuarioId, nombre, email) }
                .onSuccess { usuario ->
                    _estado.value = _estado.value.copy(
                        pantalla = if (usuario == null) PantallaAcceso.EDITAR_PERFIL else PantallaAcceso.INICIO,
                        cargando = false,
                        mensaje = if (usuario == null) textos.get(R.string.vm_correo_en_uso) else null,
                        mensajeEsError = usuario == null,
                        correoUsuario = usuario?.email ?: _estado.value.correoUsuario,
                        nombreUsuario = usuario?.nombre ?: _estado.value.nombreUsuario,
                    )
                }
                .onFailure { error ->
                    Log.e(TAG, "Falló la actualización del perfil", error)
                    _estado.value = _estado.value.copy(
                        cargando = false,
                        mensaje = textos.get(R.string.vm_error_perfil),
                        mensajeEsError = true,
                    )
                }
        }
    }

    fun solicitarRecuperacion(email: String) {
        val correo = email.trim().lowercase()
        if (!ValidadoresFormulario.correoValido(correo)) {
            _estado.value = _estado.value.copy(
                pantalla = PantallaAcceso.RECUPERAR_SOLICITUD,
                mensaje = textos.get(R.string.error_correo),
                mensajeEsError = true,
            )
            return
        }
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, mensaje = null, mensajeEsError = true)
            runCatching { repository.solicitarRecuperacion(correo) }
                .onSuccess { codigo ->
                    _estado.value = if (codigo == null) {
                        _estado.value.copy(
                            cargando = false,
                            pantalla = PantallaAcceso.RECUPERAR_SOLICITUD,
                            correoRecuperacion = correo,
                            codigoRecuperacionDemo = null,
                            mensaje = textos.get(R.string.recuperacion_cuenta_no_encontrada),
                            mensajeEsError = true,
                        )
                    } else {
                        _estado.value.copy(
                            cargando = false,
                            pantalla = PantallaAcceso.RECUPERAR_RESTABLECER,
                            correoRecuperacion = correo,
                            codigoRecuperacionDemo = codigo.codigo,
                            mensaje = null,
                            mensajeEsError = true,
                        )
                    }
                }
                .onFailure { error ->
                    Log.e(TAG, "Falló la solicitud de recuperación local", error)
                    _estado.value = _estado.value.copy(
                        cargando = false,
                        mensaje = textos.get(R.string.recuperacion_error_generico),
                        mensajeEsError = true,
                    )
                }
        }
    }

    fun restablecerContrasena(codigo: String, nuevaContrasena: String, confirmacion: String) {
        if (!ValidadoresFormulario.codigoRecuperacionValido(codigo)) {
            _estado.value = _estado.value.copy(
                mensaje = textos.get(R.string.recuperacion_codigo_formato),
                mensajeEsError = true,
            )
            return
        }
        if (!ValidadoresFormulario.contrasenaValida(nuevaContrasena)) {
            _estado.value = _estado.value.copy(
                mensaje = textos.get(R.string.error_contrasena_reglas),
                mensajeEsError = true,
            )
            return
        }
        if (!ValidadoresFormulario.contrasenasCoinciden(nuevaContrasena, confirmacion)) {
            _estado.value = _estado.value.copy(
                mensaje = textos.get(R.string.error_contrasenas_distintas),
                mensajeEsError = true,
            )
            return
        }

        val correo = _estado.value.correoRecuperacion
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, mensaje = null)
            runCatching { repository.restablecerContrasena(correo, codigo, nuevaContrasena) }
                .onSuccess { resultado ->
                    when (resultado) {
                        ResultadoRestablecimiento.EXITO -> _estado.value = _estado.value.copy(
                            pantalla = PantallaAcceso.INICIAR_SESION,
                            cargando = false,
                            mensaje = textos.get(R.string.recuperacion_contrasena_actualizada),
                            mensajeEsError = false,
                            codigoRecuperacionDemo = null,
                        )
                        ResultadoRestablecimiento.CORREO_NO_ENCONTRADO -> mostrarErrorRecuperacion(
                            R.string.recuperacion_cuenta_no_encontrada,
                            limpiarCodigo = true,
                        )
                        ResultadoRestablecimiento.CODIGO_NO_SOLICITADO -> mostrarErrorRecuperacion(
                            R.string.recuperacion_codigo_no_solicitado,
                            limpiarCodigo = true,
                        )
                        ResultadoRestablecimiento.CODIGO_INVALIDO -> mostrarErrorRecuperacion(
                            R.string.recuperacion_codigo_invalido,
                        )
                        ResultadoRestablecimiento.CODIGO_EXPIRADO -> mostrarErrorRecuperacion(
                            R.string.recuperacion_codigo_expirado,
                            limpiarCodigo = true,
                        )
                        ResultadoRestablecimiento.INTENTOS_AGOTADOS -> mostrarErrorRecuperacion(
                            R.string.recuperacion_intentos_agotados,
                            limpiarCodigo = true,
                        )
                        ResultadoRestablecimiento.CONTRASENA_INVALIDA -> mostrarErrorRecuperacion(
                            R.string.error_contrasena_reglas,
                        )
                    }
                }
                .onFailure { error ->
                    Log.e(TAG, "Falló el restablecimiento local de contraseña", error)
                    _estado.value = _estado.value.copy(
                        cargando = false,
                        mensaje = textos.get(R.string.recuperacion_error_generico),
                        mensajeEsError = true,
                    )
                }
        }
    }

    private fun mostrarErrorRecuperacion(mensajeId: Int, limpiarCodigo: Boolean = false) {
        _estado.value = _estado.value.copy(
            pantalla = PantallaAcceso.RECUPERAR_RESTABLECER,
            cargando = false,
            mensaje = textos.get(mensajeId),
            mensajeEsError = true,
            codigoRecuperacionDemo = if (limpiarCodigo) null else _estado.value.codigoRecuperacionDemo,
        )
    }

    fun cerrarSesion() {
        _estado.value = EstadoAcceso(pantalla = PantallaAcceso.BIENVENIDA)
    }

    private companion object {
        const val TAG = "InicioSesionVM"
    }
}
