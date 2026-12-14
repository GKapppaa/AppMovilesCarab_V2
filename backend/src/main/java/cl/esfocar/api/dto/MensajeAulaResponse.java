package cl.esfocar.api.dto;

import java.time.Instant;

public record MensajeAulaResponse(
    String id,
    String codigoProfesor,
    String codigoAlumno,
    String texto,
    Instant enviadoEn
) {}
