package com.example.appcarab.modelo

import com.example.appcarab.R
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.util.UUID

class AulaRepository(
    private val aulaDao: AulaDao,
    private val usuarioDao: UsuarioDao,
    private val sincronizacion: Sincronizador,
    private val textos: Textos,
    private val documentosDao: DocumentoDao,
    private val documentosRemotos: ApiDocumentosRepository,
) {
    private fun estadoSync(remoto: ResultadoSync) =
        textos.get(if (remoto.sincronizado) R.string.sync_remoto else R.string.sync_pendiente)

    suspend fun agregarAlumno(profesorId: Int, codigoAlumno: String, token: String?): String = withContext(Dispatchers.IO) {
        check(usuarioDao.buscarPorId(profesorId)?.role == "PROFESOR") { textos.get(R.string.aula_solo_profesor) }
        require(ValidadoresFormulario.codigoAlumnoValido(codigoAlumno)) { textos.get(R.string.aula_formato_id) }
        val codigo = codigoAlumno.trim().uppercase()
        val remoteToken = token ?: error(textos.get(R.string.sesion_remota_requerida))
        val alumnoRemoto = documentosRemotos.vincularAlumno(remoteToken, codigo)
        val alumnoLocal = aulaDao.buscarAlumno(codigo)
        if (alumnoLocal != null && alumnoLocal.id != profesorId) {
            aulaDao.asignarAlumno(AlumnoProfesor(profesorId, alumnoLocal.id))
        }
        val remote = sincronizacion.sincronizar(
            "secciones",
            "$profesorId-$codigo",
            JsonObject().apply {
                addProperty("profesorId", profesorId)
                addProperty("codigoAlumno", codigo)
            }.toString(),
        )
        "${textos.get(R.string.aula_alumno_agregado, alumnoRemoto.nombre)} ${estadoSync(remote)}"
    }

    suspend fun listarAlumnosRemotos(token: String): List<AlumnoAula> =
        documentosRemotos.listarAlumnos(token).map { AlumnoAula(it.codigoPerfil, it.nombre) }

    suspend fun enviarMensaje(
        profesorId: Int,
        codigoAlumno: String,
        texto: String,
        token: String?,
    ): String = withContext(Dispatchers.IO) {
        check(usuarioDao.buscarPorId(profesorId)?.role == "PROFESOR") { textos.get(R.string.aula_solo_profesor) }
        require(ValidadoresFormulario.codigoAlumnoValido(codigoAlumno)) { textos.get(R.string.aula_formato_id) }
        require(ValidadoresFormulario.mensajeValido(texto)) { textos.get(R.string.aula_mensaje_largo) }
        val codigo = codigoAlumno.trim().uppercase()
        val idRemoto = UUID.randomUUID().toString()
        val alumnoLocal = aulaDao.buscarAlumno(codigo)
        if (token.isNullOrBlank()) {
            val alumno = alumnoLocal ?: error(textos.get(R.string.sesion_remota_requerida))
            check(aulaDao.alumnoAsignado(profesorId, alumno.id)) { textos.get(R.string.aula_primero_vincular) }
            aulaDao.enviarMensaje(
                MensajeDocente(profesorId = profesorId, alumnoId = alumno.id, texto = texto.trim()),
            )
            return@withContext "${textos.get(R.string.aula_mensaje_enviado)} ${textos.get(R.string.sync_pendiente)}"
        }
        val idLocal = alumnoLocal?.let { alumno ->
            aulaDao.enviarMensaje(
                MensajeDocente(
                    profesorId = profesorId,
                    alumnoId = alumno.id,
                    texto = texto.trim(),
                    idRemoto = idRemoto,
                ),
            ).toInt()
        }

        try {
            val remoto = documentosRemotos.enviarMensaje(token, idRemoto, codigo, texto.trim())
            idLocal?.let { aulaDao.confirmarMensajeRemoto(it, remoto.id) }
            textos.get(R.string.aula_mensaje_enviado)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: IOException) {
            if (idLocal != null) {
                "${textos.get(R.string.aula_mensaje_enviado)} ${textos.get(R.string.sync_pendiente)}"
            } else {
                throw error
            }
        }
    }

    suspend fun importarMensajesYTareasRemotas(usuarioId: Int, token: String): Int = withContext(Dispatchers.IO) {
        val alumno = usuarioDao.buscarPorId(usuarioId)
            ?: error(textos.get(R.string.sesion_remota_requerida))
        check(alumno.role == "ESTUDIANTE") { textos.get(R.string.aula_solo_estudiante) }
        var importados = 0

        documentosRemotos.listarMensajes(token).forEach { remoto ->
            if (aulaDao.buscarMensajeRemoto(remoto.id) == null) {
                val profesorId = usuarioDao.buscarPorCodigoPerfil(remoto.codigoProfesor)?.id ?: ID_PROFESOR_REMOTO
                if (aulaDao.insertarMensajeRemoto(
                        MensajeDocente(
                            profesorId = profesorId,
                            alumnoId = alumno.id,
                            texto = remoto.texto,
                            enviadoEn = instanteAMillis(remoto.enviadoEn),
                            idRemoto = remoto.id,
                            sincronizadoRemoto = true,
                        ),
                    ) != -1L
                ) importados++
            }
        }

        documentosRemotos.listarTareas(token).forEach { remoto ->
            if (aulaDao.buscarTareaRemota(remoto.id) == null) {
                val profesorId = usuarioDao.buscarPorCodigoPerfil(remoto.codigoProfesor)?.id ?: ID_PROFESOR_REMOTO
                if (aulaDao.insertarTareaRemota(
                        TareaDocente(
                            profesorId = profesorId,
                            alumnoId = alumno.id,
                            titulo = remoto.titulo,
                            descripcion = remoto.descripcion,
                            creadaEn = instanteAMillis(remoto.creadaEn),
                            idRemoto = remoto.id,
                            sincronizadoRemoto = true,
                        ),
                    ) != -1L
                ) importados++
            }
        }
        importados
    }

    suspend fun sincronizarPendientesAula(profesorId: Int, token: String): Int = withContext(Dispatchers.IO) {
        val profesor = usuarioDao.buscarPorId(profesorId)
            ?: error(textos.get(R.string.aula_solo_profesor))
        check(profesor.role == "PROFESOR") { textos.get(R.string.aula_solo_profesor) }
        var sincronizados = 0

        aulaDao.mensajesPendientesRemotos(profesorId).forEach { mensaje ->
            val alumno = usuarioDao.buscarPorId(mensaje.alumnoId) ?: return@forEach
            val idRemoto = mensaje.idRemoto ?: UUID.randomUUID().toString().also {
                aulaDao.asignarIdRemotoMensaje(mensaje.id, it)
            }
            val remoto = documentosRemotos.enviarMensaje(token, idRemoto, alumno.codigoPerfil, mensaje.texto)
            aulaDao.confirmarMensajeRemoto(mensaje.id, remoto.id)
            sincronizados++
        }

        aulaDao.tareasPendientesRemotas(profesorId).forEach { tarea ->
            val alumno = usuarioDao.buscarPorId(tarea.alumnoId) ?: return@forEach
            val idRemoto = tarea.idRemoto ?: UUID.randomUUID().toString().also {
                aulaDao.asignarIdRemotoTarea(tarea.id, it)
            }
            val remoto = documentosRemotos.asignarTarea(
                token, idRemoto, alumno.codigoPerfil, tarea.titulo, tarea.descripcion,
            )
            aulaDao.confirmarTareaRemota(tarea.id, remoto.id)
            sincronizados++
        }
        sincronizados
    }

    suspend fun compartirMaterial(
        profesorId: Int,
        codigoAlumno: String,
        documentoId: Int,
        token: String?,
    ): String = withContext(Dispatchers.IO) {
        check(usuarioDao.buscarPorId(profesorId)?.role == "PROFESOR") { textos.get(R.string.aula_solo_profesor) }
        require(ValidadoresFormulario.codigoAlumnoValido(codigoAlumno)) { textos.get(R.string.aula_formato_id) }
        val remoteToken = token ?: error(textos.get(R.string.sesion_remota_requerida))
        val documento = documentosDao.buscarPorId(documentoId)
            ?: error(textos.get(R.string.aula_solo_documento_propio))
        check(documento.usuarioId == profesorId) { textos.get(R.string.aula_solo_documento_propio) }
        val idRemoto = documento.idRemoto
            ?: error(textos.get(R.string.aula_pdf_debe_subirse))
        documentosRemotos.compartir(remoteToken, idRemoto, codigoAlumno.trim().uppercase())
        val alumnoLocal = aulaDao.buscarAlumno(codigoAlumno.trim().uppercase())
        if (alumnoLocal != null && aulaDao.alumnoAsignado(profesorId, alumnoLocal.id)) {
            val id = aulaDao.compartirMaterial(
                MaterialCompartido(
                    profesorId = profesorId,
                    alumnoId = alumnoLocal.id,
                    documentoId = documentoId,
                ),
            )
            sincronizacion.sincronizar(
                "materiales",
                id.toString(),
                JsonObject().apply {
                    addProperty("profesorId", profesorId)
                    addProperty("codigoAlumno", codigoAlumno.trim().uppercase())
                    addProperty("documentoId", documentoId)
                    addProperty("documentoRemotoId", idRemoto)
                }
                    .toString(),
            )
        }
        textos.get(R.string.aula_material_compartido)
    }

    suspend fun asignarTarea(
        profesorId: Int,
        codigoAlumno: String,
        titulo: String,
        descripcion: String,
        token: String?,
    ): String = withContext(Dispatchers.IO) {
        check(usuarioDao.buscarPorId(profesorId)?.role == "PROFESOR") { textos.get(R.string.aula_solo_profesor) }
        require(ValidadoresFormulario.codigoAlumnoValido(codigoAlumno)) { textos.get(R.string.aula_formato_id) }
        require(ValidadoresFormulario.tituloTareaValido(titulo)) { textos.get(R.string.aula_titulo_largo) }
        require(ValidadoresFormulario.descripcionTareaValida(descripcion)) { textos.get(R.string.aula_descripcion_larga) }
        val codigo = codigoAlumno.trim().uppercase()
        val idRemoto = UUID.randomUUID().toString()
        val alumnoLocal = aulaDao.buscarAlumno(codigo)
        if (token.isNullOrBlank()) {
            val alumno = alumnoLocal ?: error(textos.get(R.string.sesion_remota_requerida))
            check(aulaDao.alumnoAsignado(profesorId, alumno.id)) { textos.get(R.string.aula_primero_vincular) }
            aulaDao.crearTarea(
                TareaDocente(
                    profesorId = profesorId,
                    alumnoId = alumno.id,
                    titulo = titulo.trim(),
                    descripcion = descripcion.trim(),
                ),
            )
            return@withContext "${textos.get(R.string.aula_tarea_asignada)} ${textos.get(R.string.sync_pendiente)}"
        }
        val idLocal = alumnoLocal?.let { alumno ->
            aulaDao.crearTarea(
                TareaDocente(
                    profesorId = profesorId,
                    alumnoId = alumno.id,
                    titulo = titulo.trim(),
                    descripcion = descripcion.trim(),
                    idRemoto = idRemoto,
                ),
            ).toInt()
        }

        try {
            val remoto = documentosRemotos.asignarTarea(
                token, idRemoto, codigo, titulo.trim(), descripcion.trim(),
            )
            idLocal?.let { aulaDao.confirmarTareaRemota(it, remoto.id) }
            textos.get(R.string.aula_tarea_asignada)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: IOException) {
            if (idLocal != null) {
                "${textos.get(R.string.aula_tarea_asignada)} ${textos.get(R.string.sync_pendiente)}"
            } else {
                throw error
            }
        }
    }

    private fun instanteAMillis(valor: String): Long =
        runCatching { Instant.parse(valor).toEpochMilli() }.getOrDefault(System.currentTimeMillis())

    private companion object {
        const val ID_PROFESOR_REMOTO = -1
    }
}
