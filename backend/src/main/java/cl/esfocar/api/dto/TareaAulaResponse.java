package cl.esfocar.api.dto;

import java.time.Instant;

public record TareaAulaResponse(
    String id,
    String codigoProfesor,
    String codigoAlumno,
    String titulo,
    String descripcion,
    Instant creadaEn
) {}
