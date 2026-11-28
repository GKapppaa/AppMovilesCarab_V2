package cl.esfocar.api.dto;

import jakarta.validation.constraints.NotBlank;

public record SesionRequest(
    @NotBlank String codigoPerfil,
    @NotBlank String rol
) {}
