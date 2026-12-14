package cl.esfocar.api.repository;

import cl.esfocar.api.model.RelacionAula;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RelacionAulaRepository extends JpaRepository<RelacionAula, String> {
    boolean existsByProfesorAndAlumno(String profesor, String alumno);
    List<RelacionAula> findAllByProfesorOrderByCreadoEnDesc(String profesor);
    List<RelacionAula> findAllByAlumnoOrderByCreadoEnDesc(String alumno);
}
