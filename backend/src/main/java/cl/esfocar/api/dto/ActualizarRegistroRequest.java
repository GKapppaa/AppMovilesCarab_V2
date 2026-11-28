package cl.esfocar.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ActualizarRegistroRequest(@NotBlank String contenido) {}
