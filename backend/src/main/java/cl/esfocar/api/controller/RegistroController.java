package cl.esfocar.api.controller;

import cl.esfocar.api.dto.ActualizarRegistroRequest;
import cl.esfocar.api.dto.HealthResponse;
import cl.esfocar.api.dto.RegistroRequest;
import cl.esfocar.api.model.Registro;
import cl.esfocar.api.service.RegistroService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin
public class RegistroController {
    private final RegistroService service;

    public RegistroController(RegistroService service) {
        this.service = service;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("ok", "ESFOCAR academic API");
    }

    @GetMapping("/{tipo}")
    public List<Registro> listar(@PathVariable String tipo) {
        return service.listar(tipo);
    }

    @GetMapping("/{tipo}/{clave}")
    public Registro obtener(@PathVariable String tipo, @PathVariable String clave) {
        return service.obtener(tipo, clave);
    }

    @PostMapping("/{tipo}")
    @ResponseStatus(HttpStatus.CREATED)
    public Registro crear(@PathVariable String tipo, @Valid @RequestBody RegistroRequest request) {
        return service.crear(tipo, request);
    }

    @PutMapping("/{tipo}/{clave}")
    public Registro actualizar(
        @PathVariable String tipo,
        @PathVariable String clave,
        @Valid @RequestBody ActualizarRegistroRequest request
    ) {
        return service.actualizar(tipo, clave, request);
    }

    @DeleteMapping("/{tipo}/{clave}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String tipo, @PathVariable String clave) {
        service.eliminar(tipo, clave);
    }
}
