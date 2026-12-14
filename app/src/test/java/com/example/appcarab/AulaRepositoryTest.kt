package com.example.appcarab

import com.example.appcarab.modelo.AlumnoAula
import com.example.appcarab.modelo.AlumnoProfesor
import com.example.appcarab.modelo.AlumnoVinculadoRemoto
import com.example.appcarab.modelo.ApiDocumentosRemotos
import com.example.appcarab.modelo.ApiDocumentosRepository
import com.example.appcarab.modelo.AbrirSesionRequest
import com.example.appcarab.modelo.AulaDao
import com.example.appcarab.modelo.AulaRepository
import com.example.appcarab.modelo.ComparticionRemota
import com.example.appcarab.modelo.CompartirDocumentoRequest
import com.example.appcarab.modelo.CrearMensajeAulaRequest
import com.example.appcarab.modelo.CrearTareaAulaRequest
import com.example.appcarab.modelo.Documento
import com.example.appcarab.modelo.DocumentoDao
import com.example.appcarab.modelo.DocumentoRemoto
import com.example.appcarab.modelo.MensajeAulaRemoto
import com.example.appcarab.modelo.MensajeDocente
import com.example.appcarab.modelo.MaterialCompartido
import com.example.appcarab.modelo.SesionRemota
import com.example.appcarab.modelo.TareaAulaRemota
import com.example.appcarab.modelo.TareaDocente
import com.example.appcarab.modelo.Textos
import com.example.appcarab.modelo.Usuario
import com.example.appcarab.modelo.UsuarioDao
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AulaRepositoryTest {
    @Test
    fun enviaMensajeRemotoASinEstudianteInstaladoLocalmente() = runBlocking {
        val fixture = Fixture()

        val mensaje = fixture.repository.enviarMensaje(
            profesorId = fixture.profesor.id,
            codigoAlumno = CODIGO_ALUMNO,
            texto = "Repasar unidad 1",
            token = "token-demo",
        )

        assertEquals("text:${com.example.appcarab.R.string.aula_mensaje_enviado}", mensaje)
        assertEquals(1, fixture.api.mensajesEnviados.size)
        assertEquals(CODIGO_ALUMNO, fixture.api.mensajesEnviados.single().codigoAlumno)
        assertTrue(fixture.aulaDao.mensajes.isEmpty())
    }

    @Test
    fun conservaMensajeOfflineYLoReintentaAlRecuperarSesion() = runBlocking {
        val fixture = Fixture(incluirAlumnoLocal = true)

        val mensaje = fixture.repository.enviarMensaje(
            fixture.profesor.id,
            CODIGO_ALUMNO,
            "Repasar unidad 2",
            token = null,
        )

        assertTrue(mensaje.contains("text:${com.example.appcarab.R.string.sync_pendiente}"))
        assertEquals(1, fixture.aulaDao.mensajes.size)
        assertFalse(fixture.aulaDao.mensajes.single().sincronizadoRemoto)

        assertEquals(1, fixture.repository.sincronizarPendientesAula(fixture.profesor.id, "token-demo"))
        assertEquals(1, fixture.api.mensajesEnviados.size)
        assertTrue(fixture.aulaDao.mensajes.single().sincronizadoRemoto)
    }

    @Test
    fun importaMensajesYTareasRemotasUnaSolaVez() = runBlocking {
        val fixture = Fixture(incluirAlumnoLocal = true)
        fixture.api.mensajesRemotos = listOf(
            MensajeAulaRemoto(
                id = UUID.randomUUID().toString(),
                codigoProfesor = fixture.profesor.codigoPerfil,
                codigoAlumno = CODIGO_ALUMNO,
                texto = "Mensaje remoto",
                enviadoEn = Instant.parse("2026-01-02T03:04:05Z").toString(),
            ),
        )
        fixture.api.tareasRemotas = listOf(
            TareaAulaRemota(
                id = UUID.randomUUID().toString(),
                codigoProfesor = fixture.profesor.codigoPerfil,
                codigoAlumno = CODIGO_ALUMNO,
                titulo = "Tarea remota",
                descripcion = "Resolver guía",
                creadaEn = Instant.parse("2026-01-02T03:04:05Z").toString(),
            ),
        )

        assertEquals(2, fixture.repository.importarMensajesYTareasRemotas(fixture.alumno!!.id, "token-demo"))
        assertEquals(0, fixture.repository.importarMensajesYTareasRemotas(fixture.alumno.id, "token-demo"))
        assertEquals("Mensaje remoto", fixture.aulaDao.mensajes.single().texto)
        assertEquals("Tarea remota", fixture.aulaDao.tareas.single().titulo)
        assertTrue(fixture.aulaDao.mensajes.single().sincronizadoRemoto)
    }

    @Test
    fun asignaTareaRemotaYValidaElRolLocal() = runBlocking {
        val fixture = Fixture()

        val result = fixture.repository.asignarTarea(
            fixture.profesor.id,
            CODIGO_ALUMNO,
            "Unidad 1",
            "Resolver guía",
            "token-demo",
        )

        assertEquals("text:${com.example.appcarab.R.string.aula_tarea_asignada}", result)
        assertEquals(1, fixture.api.tareasEnviadas.size)
        assertEquals(CODIGO_ALUMNO, fixture.api.tareasEnviadas.single().codigoAlumno)
        assertTrue(runCatching {
            fixture.repository.enviarMensaje(99, CODIGO_ALUMNO, "mensaje", "token-demo")
        }.isFailure)
    }

    @Test
    fun compartePdfSubidoConEstudianteVinculadoYActualizaElRegistroLocal() = runBlocking {
        val fixture = Fixture(incluirAlumnoLocal = true)
        val documento = Documento(
            id = 7,
            usuarioId = fixture.profesor.id,
            nombre = "unidad.pdf",
            archivoInterno = "unidad.pdf",
            resumen = "Resumen",
            idRemoto = "remote-pdf-7",
            propietarioRemoto = fixture.profesor.codigoPerfil,
        )
        fixture.documentoDao.documentos.add(documento)

        val result = fixture.repository.compartirMaterial(
            fixture.profesor.id,
            CODIGO_ALUMNO,
            documento.id,
            "token-demo",
        )

        assertEquals("text:${com.example.appcarab.R.string.aula_material_compartido}", result)
        assertEquals(1, fixture.api.comparticiones)
        assertEquals(1, fixture.aulaDao.materiales.size)
        assertEquals("materiales", fixture.sincronizador.tipos.single())
    }

    @Test
    fun procesaVinculacionRemotaYSincronizacionBestEffortDeSeccion() = runBlocking {
        val fixture = Fixture()
        fixture.api.alumnoVinculado = AlumnoVinculadoRemoto(CODIGO_ALUMNO, "Estudiante de prueba")

        val result = fixture.repository.agregarAlumno(fixture.profesor.id, CODIGO_ALUMNO, "token-demo")

        assertTrue(result.contains("text:${com.example.appcarab.R.string.aula_alumno_agregado}"))
        assertEquals(1, fixture.api.vinculaciones)
        assertEquals("secciones", fixture.sincronizador.tipos.single())
    }

    private class Fixture(incluirAlumnoLocal: Boolean = false) {
        val profesor = Usuario(
            id = 1,
            nombre = "Profesora Demo",
            email = "profesor@example.invalid",
            passwordHash = "hash",
            passwordSalt = "salt",
            codigoPerfil = CODIGO_PROFESOR,
            role = "PROFESOR",
        )
        val alumno = if (incluirAlumnoLocal) Usuario(
            id = 2,
            nombre = "Estudiante Demo",
            email = "estudiante@example.invalid",
            passwordHash = "hash",
            passwordSalt = "salt",
            codigoPerfil = CODIGO_ALUMNO,
        ) else null
        val usuarioDao = FakeUsers(listOfNotNull(profesor, alumno).toMutableList())
        val aulaDao = FakeAula(usuarioDao.usuarios)
        val documentoDao = FakeDocuments()
        val api = FakeAulaApi()
        val sincronizador = FakeSincronizador()
        val repository = AulaRepository(
            aulaDao,
            usuarioDao,
            sincronizador,
            Textos { id, _ -> "text:$id" },
            documentoDao,
            ApiDocumentosRepository(api),
        )

        init {
            if (alumno != null) aulaDao.relaciones.add(profesor.id to alumno.id)
        }
    }

    private class FakeUsers(val usuarios: MutableList<Usuario>) : UsuarioDao {
        override suspend fun insertar(usuario: Usuario) = usuario.id.toLong()
        override suspend fun actualizar(usuario: Usuario) {}
        override suspend fun buscarPorEmail(email: String) = usuarios.firstOrNull { it.email == email }
        override suspend fun buscarPorId(usuarioId: Int) = usuarios.firstOrNull { it.id == usuarioId }
        override suspend fun buscarPorCodigoPerfil(codigoPerfil: String) =
            usuarios.firstOrNull { it.codigoPerfil == codigoPerfil }
        override suspend fun actualizarPerfil(usuarioId: Int, nombre: String, email: String) = 0
    }

    private class FakeAula(private val usuarios: List<Usuario>) : AulaDao {
        val relaciones = mutableSetOf<Pair<Int, Int>>()
        val mensajes = mutableListOf<MensajeDocente>()
        val tareas = mutableListOf<TareaDocente>()
        val materiales = mutableListOf<MaterialCompartido>()
        private var siguienteId = 1

        override fun observarAlumnos(profesorId: Int): Flow<List<Usuario>> = emptyFlow()
        override fun observarMensajes(alumnoId: Int): Flow<List<MensajeDocente>> = emptyFlow()
        override fun observarTareas(alumnoId: Int): Flow<List<TareaDocente>> = emptyFlow()
        override fun observarMaterialCompartido(alumnoId: Int): Flow<List<Documento>> = emptyFlow()
        override suspend fun buscarAlumno(codigo: String) = usuarios.firstOrNull { it.codigoPerfil == codigo }
        override suspend fun asignarAlumno(relacion: AlumnoProfesor) = 1L
        override suspend fun enviarMensaje(mensaje: MensajeDocente): Long {
            val id = if (mensaje.id == 0) siguienteId++ else mensaje.id
            mensajes.add(mensaje.copy(id = id))
            return id.toLong()
        }
        override suspend fun compartirMaterial(material: MaterialCompartido): Long {
            materiales.add(material)
            return materiales.size.toLong()
        }
        override suspend fun crearTarea(tarea: TareaDocente): Long {
            val id = if (tarea.id == 0) siguienteId++ else tarea.id
            tareas.add(tarea.copy(id = id))
            return id.toLong()
        }
        override suspend fun buscarMensajeRemoto(idRemoto: String) = mensajes.firstOrNull { it.idRemoto == idRemoto }
        override suspend fun buscarTareaRemota(idRemoto: String) = tareas.firstOrNull { it.idRemoto == idRemoto }
        override suspend fun insertarMensajeRemoto(mensaje: MensajeDocente): Long {
            if (buscarMensajeRemoto(mensaje.idRemoto.orEmpty()) != null) return -1
            return enviarMensaje(mensaje)
        }
        override suspend fun insertarTareaRemota(tarea: TareaDocente): Long {
            if (buscarTareaRemota(tarea.idRemoto.orEmpty()) != null) return -1
            return crearTarea(tarea)
        }
        override suspend fun mensajesPendientesRemotos(profesorId: Int) =
            mensajes.filter { it.profesorId == profesorId && !it.sincronizadoRemoto }
        override suspend fun tareasPendientesRemotas(profesorId: Int) =
            tareas.filter { it.profesorId == profesorId && !it.sincronizadoRemoto }
        override suspend fun asignarIdRemotoMensaje(mensajeId: Int, idRemoto: String) {
            val index = mensajes.indexOfFirst { it.id == mensajeId }
            if (index >= 0) mensajes[index] = mensajes[index].copy(idRemoto = idRemoto)
        }
        override suspend fun asignarIdRemotoTarea(tareaId: Int, idRemoto: String) {
            val index = tareas.indexOfFirst { it.id == tareaId }
            if (index >= 0) tareas[index] = tareas[index].copy(idRemoto = idRemoto)
        }
        override suspend fun confirmarMensajeRemoto(mensajeId: Int, idRemoto: String) {
            val index = mensajes.indexOfFirst { it.id == mensajeId }
            if (index >= 0) mensajes[index] = mensajes[index].copy(idRemoto = idRemoto, sincronizadoRemoto = true)
        }
        override suspend fun confirmarTareaRemota(tareaId: Int, idRemoto: String) {
            val index = tareas.indexOfFirst { it.id == tareaId }
            if (index >= 0) tareas[index] = tareas[index].copy(idRemoto = idRemoto, sincronizadoRemoto = true)
        }
        override suspend fun documentoDelProfesor(documentoId: Int, profesorId: Int) = false
        override suspend fun alumnoAsignado(profesorId: Int, alumnoId: Int) = profesorId to alumnoId in relaciones
    }

    private class FakeDocuments : DocumentoDao {
        val documentos = mutableListOf<Documento>()
        override fun observarDocumentos(usuarioId: Int): Flow<List<Documento>> = emptyFlow()
        override suspend fun documentosDeUsuario(usuarioId: Int) = documentos.filter { it.usuarioId == usuarioId }
        override suspend fun buscarPorIdRemoto(idRemoto: String) = documentos.firstOrNull { it.idRemoto == idRemoto }
        override suspend fun buscarPorId(documentoId: Int) = documentos.firstOrNull { it.id == documentoId }
        override suspend fun vincularRemoto(documentoId: Int, idRemoto: String, propietarioRemoto: String) {}
        override suspend fun insertar(documento: Documento): Long {
            documentos.add(documento.copy(id = documentos.size + 1))
            return documentos.last().id.toLong()
        }
        override suspend fun eliminar(documento: Documento) { documentos.remove(documento) }
        override suspend fun actualizarCategoria(documentoId: Int, categoria: String) {}
        override suspend fun actualizarTextoExtraido(documentoId: Int, texto: String) {}
    }

    private class FakeAulaApi : ApiDocumentosRemotos {
        val mensajesEnviados = mutableListOf<CrearMensajeAulaRequest>()
        val tareasEnviadas = mutableListOf<CrearTareaAulaRequest>()
        var vinculaciones = 0
        var comparticiones = 0
        var mensajesRemotos = emptyList<MensajeAulaRemoto>()
        var tareasRemotas = emptyList<TareaAulaRemota>()
        var alumnoVinculado = AlumnoVinculadoRemoto(CODIGO_ALUMNO, "Estudiante")

        override suspend fun abrirSesion(body: AbrirSesionRequest) = SesionRemota("token", body.codigoPerfil, body.rol, "")
        override suspend fun cerrarSesion(authorization: String) {}
        override suspend fun vincularAlumno(authorization: String, body: com.example.appcarab.modelo.VincularAlumnoRequest): AlumnoVinculadoRemoto {
            vinculaciones++
            return alumnoVinculado
        }
        override suspend fun listarAlumnos(authorization: String) = listOf(alumnoVinculado)
        override suspend fun enviarMensaje(authorization: String, body: CrearMensajeAulaRequest): MensajeAulaRemoto {
            mensajesEnviados.add(body)
            return MensajeAulaRemoto(body.id, CODIGO_PROFESOR, body.codigoAlumno, body.texto, Instant.now().toString())
        }
        override suspend fun listarMensajes(authorization: String, codigoAlumno: String?) = mensajesRemotos
        override suspend fun asignarTarea(authorization: String, body: CrearTareaAulaRequest): TareaAulaRemota {
            tareasEnviadas.add(body)
            return TareaAulaRemota(
                body.id, CODIGO_PROFESOR, body.codigoAlumno, body.titulo, body.descripcion, Instant.now().toString(),
            )
        }
        override suspend fun listarTareas(authorization: String, codigoAlumno: String?) = tareasRemotas
        override suspend fun subirPdf(
            authorization: String,
            archivo: MultipartBody.Part,
            resumen: okhttp3.RequestBody,
            categoria: okhttp3.RequestBody,
        ) = error("not used")
        override suspend fun listarPropios(authorization: String) = emptyList<DocumentoRemoto>()
        override suspend fun listarCompartidos(authorization: String) = emptyList<DocumentoRemoto>()
        override suspend fun compartir(
            authorization: String,
            documentoId: String,
            body: CompartirDocumentoRequest,
        ): ComparticionRemota {
            comparticiones++
            return ComparticionRemota("share-id", documentoId, CODIGO_PROFESOR, body.codigoAlumno, Instant.now().toString())
        }
        override suspend fun descargar(authorization: String, documentoId: String): ResponseBody =
            error("not used")
        override suspend fun eliminar(authorization: String, documentoId: String) {}
    }

    private companion object {
        const val CODIGO_PROFESOR = "PROF-00000000-0000-4000-8000-000000000001"
        const val CODIGO_ALUMNO = "EST-000001"
    }
}
