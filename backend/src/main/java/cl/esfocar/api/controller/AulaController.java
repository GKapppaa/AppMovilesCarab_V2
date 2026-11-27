package cl.esfocar.api.controller;

import cl.esfocar.api.dto.AlumnoVinculadoResponse;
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
}
