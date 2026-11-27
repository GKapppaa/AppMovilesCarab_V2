package cl.esfocar.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompartirDocumentoRequest(@NotBlank @Size(max = 80) String codigoAlumno) {}
