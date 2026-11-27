package cl.esfocar.api.service;

import cl.esfocar.api.dto.ActualizarRegistroRequest;
import cl.esfocar.api.dto.RegistroRequest;
import cl.esfocar.api.model.Registro;
import cl.esfocar.api.repository.RegistroRepository;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistroService {
    private static final Set<String> TIPOS = Set.of("perfiles", "secciones", "mensajes", "materiales", "tareas");

    private final RegistroRepository repository;

    public RegistroService(RegistroRepository repository) {
        this.repository = repository;
    }

    public List<Registro> listar(String tipo) {
        validarTipo(tipo);
        return repository.findAllByTipoOrderByIdDesc(tipo);
    }

    public Registro obtener(String tipo, String clave) {
        validarTipo(tipo);
        return buscar(tipo, clave);
    }

    public Registro crear(String tipo, RegistroRequest request) {
        validarTipo(tipo);
        if (repository.findByTipoAndClave(tipo, request.clave()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La clave ya existe");
        }
        return repository.save(new Registro(tipo, request.clave().trim(), request.contenido()));
    }

    public Registro actualizar(String tipo, String clave, ActualizarRegistroRequest request) {
        validarTipo(tipo);
        Registro registro = buscar(tipo, clave);
        registro.setContenido(request.contenido());
        return repository.save(registro);
    }

    @Transactional
    public void eliminar(String tipo, String clave) {
        validarTipo(tipo);
        buscar(tipo, clave);
        repository.deleteByTipoAndClave(tipo, clave);
    }

    private Registro buscar(String tipo, String clave) {
        return repository.findByTipoAndClave(tipo, clave)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro no encontrado"));
    }

    private void validarTipo(String tipo) {
        if (!TIPOS.contains(tipo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de recurso inválido");
        }
    }
}
