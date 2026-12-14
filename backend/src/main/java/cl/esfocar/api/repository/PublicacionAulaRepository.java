package cl.esfocar.api.repository;

import cl.esfocar.api.model.PublicacionAula;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicacionAulaRepository extends JpaRepository<PublicacionAula, String> {
    List<PublicacionAula> findAllByTipoAndAlumnoOrderByCreadoEnDesc(String tipo, String alumno);
    List<PublicacionAula> findAllByTipoAndProfesorAndAlumnoOrderByCreadoEnDesc(
        String tipo,
        String profesor,
        String alumno
    );
}
