package cl.esfocar.api.service;

import cl.esfocar.api.model.Registro;
import cl.esfocar.api.model.PublicacionAula;
import cl.esfocar.api.repository.RegistroRepository;
import cl.esfocar.api.repository.RelacionAulaRepository;
import cl.esfocar.api.repository.PublicacionAulaRepository;
import cl.esfocar.api.model.SesionActiva;
import cl.esfocar.api.model.RelacionAula;
import cl.esfocar.api.dto.AlumnoVinculadoResponse;
import cl.esfocar.api.dto.CrearMensajeAulaRequest;
import cl.esfocar.api.dto.CrearTareaAulaRequest;
import cl.esfocar.api.dto.MensajeAulaResponse;
import cl.esfocar.api.dto.TareaAulaResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AulaService {
    private final RelacionAulaRepository relaciones;
    private final RegistroRepository registros;
    private final PublicacionAulaRepository publicaciones;
    private final ObjectMapper mapper;

    public AulaService(
        RelacionAulaRepository relaciones,
        RegistroRepository registros,
        PublicacionAulaRepository publicaciones,
        ObjectMapper mapper
    ) {
        this.relaciones = relaciones;
        this.registros = registros;
        this.publicaciones = publicaciones;
        this.mapper = mapper;
    }

    @Transactional
    public AlumnoVinculadoResponse vincular(SesionActiva sesion, String codigoAlumno) {
        requerirRol(sesion, "PROFESOR");
        String alumno = codigoAlumno.trim().toUpperCase();
        if (sesion.codigoPerfil().equals(alumno)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puedes vincularte contigo mismo");
        }
        validarPerfil(alumno, "ESTUDIANTE");
        if (!relaciones.existsByProfesorAndAlumno(sesion.codigoPerfil(), alumno)) {
            relaciones.save(new RelacionAula(
                UUID.randomUUID().toString(),
                sesion.codigoPerfil(),
                alumno,
                Instant.now()
            ));
        }
        return perfilBasico(alumno, "ESTUDIANTE");
    }

    public List<AlumnoVinculadoResponse> listarAlumnos(SesionActiva sesion) {
        requerirRol(sesion, "PROFESOR");
        return relaciones.findAllByProfesorOrderByCreadoEnDesc(sesion.codigoPerfil())
            .stream()
            .map(RelacionAula::getAlumno)
            .map(codigo -> perfilBasico(codigo, "ESTUDIANTE"))
            .toList();
    }

    public void requerirRelacion(String profesor, String alumno) {
        if (!relaciones.existsByProfesorAndAlumno(profesor, alumno)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El estudiante no pertenece a tu sección");
        }
    }

    @Transactional
    public MensajeAulaResponse enviarMensaje(SesionActiva sesion, CrearMensajeAulaRequest request) {
        requerirRol(sesion, "PROFESOR");
        String alumno = normalizarCodigo(request.codigoAlumno());
        requerirRelacion(sesion.codigoPerfil(), alumno);
        String id = validarId(request.id());
        String texto = request.texto().trim();
        if (texto.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El mensaje no puede estar vacío");

        PublicacionAula existente = publicaciones.findById(id).orElse(null);
        if (existente != null) {
            if (existente.getTipo().equals("MENSAJE") &&
                existente.getProfesor().equals(sesion.codigoPerfil()) &&
                existente.getAlumno().equals(alumno) && existente.getContenido().equals(texto)) {
                return respuestaMensaje(existente);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El identificador del mensaje ya está en uso");
        }

        return respuestaMensaje(publicaciones.save(new PublicacionAula(
            id, "MENSAJE", sesion.codigoPerfil(), alumno, null, texto, Instant.now()
        )));
    }

    public List<MensajeAulaResponse> listarMensajes(SesionActiva sesion, String codigoAlumno) {
        return publicacionesVisibles(sesion, "MENSAJE", codigoAlumno).stream()
            .map(this::respuestaMensaje)
            .toList();
    }

    @Transactional
    public TareaAulaResponse asignarTarea(SesionActiva sesion, CrearTareaAulaRequest request) {
        requerirRol(sesion, "PROFESOR");
        String alumno = normalizarCodigo(request.codigoAlumno());
        requerirRelacion(sesion.codigoPerfil(), alumno);
        String id = validarId(request.id());
        String titulo = request.titulo().trim();
        String descripcion = request.descripcion().trim();
        if (titulo.isBlank() || descripcion.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El título y la descripción son obligatorios");
        }

        PublicacionAula existente = publicaciones.findById(id).orElse(null);
        if (existente != null) {
            if (existente.getTipo().equals("TAREA") &&
                existente.getProfesor().equals(sesion.codigoPerfil()) &&
                existente.getAlumno().equals(alumno) && existente.getTitulo().equals(titulo) &&
                existente.getContenido().equals(descripcion)) {
                return respuestaTarea(existente);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El identificador de la tarea ya está en uso");
        }

        return respuestaTarea(publicaciones.save(new PublicacionAula(
            id, "TAREA", sesion.codigoPerfil(), alumno, titulo, descripcion, Instant.now()
        )));
    }

    public List<TareaAulaResponse> listarTareas(SesionActiva sesion, String codigoAlumno) {
        return publicacionesVisibles(sesion, "TAREA", codigoAlumno).stream()
            .map(this::respuestaTarea)
            .toList();
    }

    private List<PublicacionAula> publicacionesVisibles(SesionActiva sesion, String tipo, String codigoAlumno) {
        if ("PROFESOR".equals(sesion.rol())) {
            if (codigoAlumno == null || codigoAlumno.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el perfil del estudiante");
            }
            String alumno = normalizarCodigo(codigoAlumno);
            requerirRelacion(sesion.codigoPerfil(), alumno);
            return publicaciones.findAllByTipoAndProfesorAndAlumnoOrderByCreadoEnDesc(
                tipo, sesion.codigoPerfil(), alumno
            );
        }
        requerirRol(sesion, "ESTUDIANTE");
        if (codigoAlumno != null && !codigoAlumno.isBlank() &&
            !sesion.codigoPerfil().equals(normalizarCodigo(codigoAlumno))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes consultar tus publicaciones");
        }
        Set<String> profesoresVinculados = relaciones.findAllByAlumnoOrderByCreadoEnDesc(sesion.codigoPerfil())
            .stream()
            .map(RelacionAula::getProfesor)
            .collect(Collectors.toSet());
        return publicaciones.findAllByTipoAndAlumnoOrderByCreadoEnDesc(tipo, sesion.codigoPerfil()).stream()
            .filter(publicacion -> profesoresVinculados.contains(publicacion.getProfesor()))
            .toList();
    }

    private String normalizarCodigo(String codigo) {
        return codigo.trim().toUpperCase();
    }

    private String validarId(String id) {
        try {
            return UUID.fromString(id.trim()).toString();
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El identificador debe ser UUID", error);
        }
    }

    private MensajeAulaResponse respuestaMensaje(PublicacionAula publicacion) {
        return new MensajeAulaResponse(
            publicacion.getId(), publicacion.getProfesor(), publicacion.getAlumno(),
            publicacion.getContenido(), publicacion.getCreadoEn()
        );
    }

    private TareaAulaResponse respuestaTarea(PublicacionAula publicacion) {
        return new TareaAulaResponse(
            publicacion.getId(), publicacion.getProfesor(), publicacion.getAlumno(),
            publicacion.getTitulo(), publicacion.getContenido(), publicacion.getCreadoEn()
        );
    }

    private AlumnoVinculadoResponse perfilBasico(String codigo, String rol) {
        Registro registro = validarPerfil(codigo, rol);
        try {
            JsonNode contenido = mapper.readTree(registro.getContenido());
            return new AlumnoVinculadoResponse(codigo, contenido.path("nombre").asText("Estudiante"));
        } catch (Exception error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El perfil remoto no tiene un formato válido");
        }
    }

    private Registro validarPerfil(String codigo, String rolEsperado) {
        Registro registro = registros.findByTipoAndClave("perfiles", codigo)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el perfil indicado"));
        try {
            String rol = mapper.readTree(registro.getContenido()).path("rol").asText();
            if (!rolEsperado.equals(rol)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El perfil tiene un rol incorrecto");
            }
            return registro;
        } catch (ResponseStatusException error) {
            throw error;
        } catch (Exception error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El perfil remoto no tiene un formato válido");
        }
    }

    private void requerirRol(SesionActiva sesion, String rol) {
        if (!rol.equals(sesion.rol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acción no disponible para este perfil");
        }
    }
}
