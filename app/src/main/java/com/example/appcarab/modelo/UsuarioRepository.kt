package com.example.appcarab.modelo

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import com.google.gson.JsonObject
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

enum class ResultadoRestablecimiento {
    EXITO,
    CORREO_NO_ENCONTRADO,
    CODIGO_NO_SOLICITADO,
    CODIGO_INVALIDO,
    CODIGO_EXPIRADO,
    INTENTOS_AGOTADOS,
    CONTRASENA_INVALIDA,
}

data class CodigoRecuperacionDemo(val codigo: String)

class UsuarioRepository(
    private val usuarioDao: UsuarioDao,
    private val sincronizacion: Sincronizador,
    private val relojMillis: () -> Long = { System.currentTimeMillis() },
    private val generadorAleatorio: SecureRandom = SecureRandom(),
) {
    private data class DesafioRecuperacion(
        val usuarioId: Int,
        val salt: ByteArray,
        val hashCodigo: ByteArray,
        val expiraEn: Long,
        var intentosFallidos: Int = 0,
    )

    private val mutexRecuperacion = Mutex()
    private val desafiosRecuperacion = mutableMapOf<String, DesafioRecuperacion>()

    suspend fun registrarUsuario(nombre: String, email: String, password: String, role: String): Usuario? = withContext(Dispatchers.IO) {
        val correoNormalizado = email.trim().lowercase()
        if (usuarioDao.buscarPorEmail(correoNormalizado) != null) {
            null
        } else {
            val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
            val usuario = Usuario(
                nombre = nombre.trim(),
                email = correoNormalizado,
                passwordHash = hashPassword(password, salt),
                passwordSalt = salt.toHex(),
                role = role,
            )
            val id = usuarioDao.insertar(usuario).toInt()
            val prefijo = if (role == "PROFESOR") "PROF" else "EST"
            val codigo = "$prefijo-${UUID.randomUUID().toString().uppercase()}"
            val creado = usuario.copy(id = id, codigoPerfil = codigo)
            usuarioDao.actualizar(creado)
            sincronizacion.sincronizar(
                "perfiles",
                creado.codigoPerfil,
                """{"id":"${creado.codigoPerfil}","nombre":"${creado.nombre}","correo":"${creado.email}","rol":"${creado.role}"}""",
            )
            creado
        }
    }

    suspend fun actualizarPerfil(usuarioId: Int, nombre: String, email: String): Usuario? = withContext(Dispatchers.IO) {
        val correoNormalizado = email.trim().lowercase()
        val existente = usuarioDao.buscarPorEmail(correoNormalizado)
        if (existente != null && existente.id != usuarioId) return@withContext null
        val old = usuarioDao.buscarPorId(usuarioId) ?: return@withContext null
        usuarioDao.actualizarPerfil(usuarioId, nombre.trim(), correoNormalizado)
        val actualizado = old.copy(nombre = nombre.trim(), email = correoNormalizado)
        sincronizacion.sincronizar(
            "perfiles",
            actualizado.codigoPerfil,
            """{"id":"${actualizado.codigoPerfil}","nombre":"${actualizado.nombre}","correo":"${actualizado.email}","rol":"${actualizado.role}"}""",
        )
        actualizado
    }

    suspend fun validarSesion(email: String, password: String): Usuario? = withContext(Dispatchers.IO) {
        val usuario = usuarioDao.buscarPorEmail(email.trim().lowercase())
        val validado = when {
            usuario == null -> null
            usuario.passwordSalt.isBlank() && usuario.passwordHash == password -> {
                val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
                val actualizado = usuario.copy(passwordHash = hashPassword(password, salt), passwordSalt = salt.toHex())
                usuarioDao.actualizar(actualizado)
                actualizado
            }
            usuario.passwordSalt.isBlank() -> null
            else -> usuario.takeIf { hashPassword(password, it.passwordSalt.hexToBytes()) == it.passwordHash }
        }
        if (validado != null && validado.codigoPerfil.isNotBlank()) {
            sincronizacion.sincronizar(
                "perfiles",
                validado.codigoPerfil,
                JsonObject().apply {
                    addProperty("id", validado.codigoPerfil)
                    addProperty("nombre", validado.nombre)
                    addProperty("correo", validado.email)
                    addProperty("rol", validado.role)
                }.toString(),
            )
        }
        validado
    }

    /**
     * Recuperación local para la demo académica. El código se devuelve a la interfaz
     * para que pueda probarse sin un proveedor de correo ni cuentas reales.
     */
    suspend fun solicitarRecuperacion(email: String): CodigoRecuperacionDemo? = withContext(Dispatchers.IO) {
        val correoNormalizado = email.trim().lowercase()
        mutexRecuperacion.lock()
        try {
            val usuario = usuarioDao.buscarPorEmail(correoNormalizado)
            if (usuario == null) {
                desafiosRecuperacion.remove(correoNormalizado)
                return@withContext null
            }

            val codigo = generadorAleatorio.nextInt(1_000_000).toString().padStart(CODIGO_DIGITOS, '0')
            val salt = ByteArray(SALT_BYTES).also(generadorAleatorio::nextBytes)
            desafiosRecuperacion[correoNormalizado] = DesafioRecuperacion(
                usuarioId = usuario.id,
                salt = salt,
                hashCodigo = hashCodigoRecuperacion(codigo, salt),
                expiraEn = relojMillis() + RECUPERACION_DURACION_MS,
            )
            CodigoRecuperacionDemo(codigo)
        } finally {
            mutexRecuperacion.unlock()
        }
    }

    suspend fun restablecerContrasena(
        email: String,
        codigo: String,
        nuevaContrasena: String,
    ): ResultadoRestablecimiento = withContext(Dispatchers.IO) {
        if (!ValidadoresFormulario.contrasenaValida(nuevaContrasena)) {
            return@withContext ResultadoRestablecimiento.CONTRASENA_INVALIDA
        }

        val correoNormalizado = email.trim().lowercase()
        mutexRecuperacion.lock()
        try {
            val desafio = desafiosRecuperacion[correoNormalizado]
                ?: return@withContext ResultadoRestablecimiento.CODIGO_NO_SOLICITADO

            if (relojMillis() >= desafio.expiraEn) {
                desafiosRecuperacion.remove(correoNormalizado)
                return@withContext ResultadoRestablecimiento.CODIGO_EXPIRADO
            }

            val usuario = usuarioDao.buscarPorEmail(correoNormalizado)
            if (usuario == null || usuario.id != desafio.usuarioId) {
                desafiosRecuperacion.remove(correoNormalizado)
                return@withContext ResultadoRestablecimiento.CORREO_NO_ENCONTRADO
            }

            val codigoIngresado = codigo.trim()
            val codigoCorrecto = ValidadoresFormulario.codigoRecuperacionValido(codigoIngresado) &&
                MessageDigest.isEqual(
                    desafio.hashCodigo,
                    hashCodigoRecuperacion(codigoIngresado, desafio.salt),
                )
            if (!codigoCorrecto) {
                desafio.intentosFallidos += 1
                if (desafio.intentosFallidos >= RECUPERACION_MAX_INTENTOS) {
                    desafiosRecuperacion.remove(correoNormalizado)
                    return@withContext ResultadoRestablecimiento.INTENTOS_AGOTADOS
                }
                return@withContext ResultadoRestablecimiento.CODIGO_INVALIDO
            }

            val passwordSalt = ByteArray(SALT_BYTES).also(generadorAleatorio::nextBytes)
            usuarioDao.actualizar(
                usuario.copy(
                    passwordHash = hashPassword(nuevaContrasena, passwordSalt),
                    passwordSalt = passwordSalt.toHex(),
                ),
            )
            desafiosRecuperacion.remove(correoNormalizado)
            ResultadoRestablecimiento.EXITO
        } finally {
            mutexRecuperacion.unlock()
        }
    }

    private fun hashPassword(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded.toHex()
        } finally {
            spec.clearPassword()
        }
    }

    private fun hashCodigoRecuperacion(codigo: String, salt: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256")
            .digest(salt + codigo.toByteArray(StandardCharsets.UTF_8))

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
    private fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private companion object {
        const val SALT_BYTES = 16
        const val ITERATIONS = 120_000
        const val HASH_BITS = 256
        const val CODIGO_DIGITOS = 6
        const val RECUPERACION_DURACION_MS = 10 * 60 * 1000L
        const val RECUPERACION_MAX_INTENTOS = 5
    }
}
