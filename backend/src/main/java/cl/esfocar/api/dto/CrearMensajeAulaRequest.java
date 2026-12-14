package cl.esfocar.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearMensajeAulaRequest(
    @NotBlank @Size(max = 36) String id,
    @NotBlank @Size(max = 80) String codigoAlumno,
    @NotBlank @Size(max = 2000) String texto
) {}
