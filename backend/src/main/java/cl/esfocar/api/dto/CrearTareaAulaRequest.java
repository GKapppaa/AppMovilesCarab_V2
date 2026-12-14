package cl.esfocar.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearTareaAulaRequest(
    @NotBlank @Size(max = 36) String id,
    @NotBlank @Size(max = 80) String codigoAlumno,
    @NotBlank @Size(max = 120) String titulo,
    @NotBlank @Size(max = 2000) String descripcion
) {}
