package cl.esfocar.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistroRequest(
    @NotBlank @Size(max = 120) String clave,
    @NotBlank String contenido
) {}
