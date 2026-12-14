package com.example.appcarab.modelo

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AulaDao {
    @Query("SELECT usuario.* FROM usuario INNER JOIN alumno_profesor ON usuario.id = alumno_profesor.alumnoId WHERE alumno_profesor.profesorId = :profesorId ORDER BY usuario.nombre")
    fun observarAlumnos(profesorId: Int): Flow<List<Usuario>>

    @Query("SELECT * FROM mensaje_docente WHERE alumnoId = :alumnoId ORDER BY enviadoEn DESC")
    fun observarMensajes(alumnoId: Int): Flow<List<MensajeDocente>>

    @Query("SELECT * FROM tarea_docente WHERE alumnoId = :alumnoId ORDER BY creadaEn DESC")
    fun observarTareas(alumnoId: Int): Flow<List<TareaDocente>>

    @Query("SELECT * FROM mensaje_docente WHERE idRemoto = :idRemoto LIMIT 1")
    suspend fun buscarMensajeRemoto(idRemoto: String): MensajeDocente?

    @Query("SELECT * FROM tarea_docente WHERE idRemoto = :idRemoto LIMIT 1")
    suspend fun buscarTareaRemota(idRemoto: String): TareaDocente?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarMensajeRemoto(mensaje: MensajeDocente): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarTareaRemota(tarea: TareaDocente): Long

    @Query("SELECT * FROM mensaje_docente WHERE profesorId = :profesorId AND sincronizadoRemoto = 0 ORDER BY enviadoEn")
    suspend fun mensajesPendientesRemotos(profesorId: Int): List<MensajeDocente>

    @Query("SELECT * FROM tarea_docente WHERE profesorId = :profesorId AND sincronizadoRemoto = 0 ORDER BY creadaEn")
    suspend fun tareasPendientesRemotas(profesorId: Int): List<TareaDocente>

    @Query("UPDATE mensaje_docente SET idRemoto = :idRemoto WHERE id = :mensajeId AND idRemoto IS NULL")
    suspend fun asignarIdRemotoMensaje(mensajeId: Int, idRemoto: String)

    @Query("UPDATE tarea_docente SET idRemoto = :idRemoto WHERE id = :tareaId AND idRemoto IS NULL")
    suspend fun asignarIdRemotoTarea(tareaId: Int, idRemoto: String)

    @Query("UPDATE mensaje_docente SET sincronizadoRemoto = 1 WHERE id = :mensajeId AND idRemoto = :idRemoto")
    suspend fun confirmarMensajeRemoto(mensajeId: Int, idRemoto: String)

    @Query("UPDATE tarea_docente SET sincronizadoRemoto = 1 WHERE id = :tareaId AND idRemoto = :idRemoto")
    suspend fun confirmarTareaRemota(tareaId: Int, idRemoto: String)

    @Query("SELECT documento.* FROM documento INNER JOIN material_compartido ON documento.id = material_compartido.documentoId WHERE material_compartido.alumnoId = :alumnoId ORDER BY material_compartido.compartidoEn DESC")
    fun observarMaterialCompartido(alumnoId: Int): Flow<List<Documento>>

    @Query("SELECT * FROM usuario WHERE codigoPerfil = :codigo AND role = 'ESTUDIANTE' LIMIT 1")
    suspend fun buscarAlumno(codigo: String): Usuario?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun asignarAlumno(relacion: AlumnoProfesor): Long

    @Insert
    suspend fun enviarMensaje(mensaje: MensajeDocente): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun compartirMaterial(material: MaterialCompartido): Long

    @Insert
    suspend fun crearTarea(tarea: TareaDocente): Long

    @Query("SELECT EXISTS(SELECT 1 FROM documento WHERE id = :documentoId AND usuarioId = :profesorId)")
    suspend fun documentoDelProfesor(documentoId: Int, profesorId: Int): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM alumno_profesor WHERE profesorId = :profesorId AND alumnoId = :alumnoId)")
    suspend fun alumnoAsignado(profesorId: Int, alumnoId: Int): Boolean
}
