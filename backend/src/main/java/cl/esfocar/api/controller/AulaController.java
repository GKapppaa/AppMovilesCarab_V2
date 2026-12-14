package cl.esfocar.api.controller;

import cl.esfocar.api.dto.AlumnoVinculadoResponse;
import cl.esfocar.api.dto.CrearMensajeAulaRequest;
import cl.esfocar.api.dto.CrearTareaAulaRequest;
import cl.esfocar.api.dto.MensajeAulaResponse;
import cl.esfocar.api.dto.TareaAulaResponse;
import cl.esfocar.api.dto.VincularAlumnoRequest;
import cl.esfocar.api.service.AulaService;
import cl.esfocar.api.service.SesionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/aula")
@CrossOrigin
public class AulaController {
    private final AulaService aula;
    private final SesionService sesiones;

    public AulaController(AulaService aula, SesionService sesiones) {
        this.aula = aula;
        this.sesiones = sesiones;
    }

    @PostMapping("/alumnos")
    @ResponseStatus(HttpStatus.CREATED)
    public AlumnoVinculadoResponse vincular(
        @RequestHeader(value = "Authorization", required = false) String authorization,
        @Valid @RequestBody VincularAlumnoRequest body
    ) {
        return aula.vincular(sesiones.requerir(authorization), body.codigoAlumno());
    }

    @GetMapping("/alumnos")
    public List<AlumnoVinculadoResponse> listar(
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        return aula.listarAlumnos(sesiones.requerir(authorization));
    }

    @PostMapping("/mensajes")
    @ResponseStatus(HttpStatus.CREATED)
    public MensajeAulaResponse enviarMensaje(
        @RequestHeader(value = "Authorization", required = false) String authorization,
        @Valid @RequestBody CrearMensajeAulaRequest body
    ) {
        return aula.enviarMensaje(sesiones.requerir(authorization), body);
    }

    @GetMapping("/mensajes")
    public List<MensajeAulaResponse> listarMensajes(
        @RequestHeader(value = "Authorization", required = false) String authorization,
        @RequestParam(required = false) String codigoAlumno
    ) {
        return aula.listarMensajes(sesiones.requerir(authorization), codigoAlumno);
    }

    @PostMapping("/tareas")
    @ResponseStatus(HttpStatus.CREATED)
    public TareaAulaResponse asignarTarea(
        @RequestHeader(value = "Authorization", required = false) String authorization,
        @Valid @RequestBody CrearTareaAulaRequest body
    ) {
        return aula.asignarTarea(sesiones.requerir(authorization), body);
    }

    @GetMapping("/tareas")
    public List<TareaAulaResponse> listarTareas(
        @RequestHeader(value = "Authorization", required = false) String authorization,
        @RequestParam(required = false) String codigoAlumno
    ) {
        return aula.listarTareas(sesiones.requerir(authorization), codigoAlumno);
    }
}
