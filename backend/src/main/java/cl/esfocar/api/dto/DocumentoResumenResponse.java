package cl.esfocar.api.dto;

import cl.esfocar.api.model.DocumentoPdf;
import java.time.Instant;

public record DocumentoResumenResponse(
    String id,
    String propietario,
    String nombre,
    String resumen,
    String categoria,
    long bytes,
    Instant creadoEn
) {
    public static DocumentoResumenResponse desde(DocumentoPdf documento) {
        return new DocumentoResumenResponse(
            documento.getId(),
            documento.getPropietario(),
            documento.getNombre(),
            documento.getResumen(),
            documento.getCategoria(),
            documento.getBytes(),
            documento.getCreadoEn()
        );
    }
}
