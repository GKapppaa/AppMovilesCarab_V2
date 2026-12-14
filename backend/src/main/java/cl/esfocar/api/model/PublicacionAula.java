package cl.esfocar.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(
    name = "publicaciones_aula",
    indexes = {
        @Index(name = "idx_publicacion_alumno_tipo", columnList = "alumno,tipo"),
        @Index(name = "idx_publicacion_profesor_alumno", columnList = "profesor,alumno")
    }
)
public class PublicacionAula {
    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 16)
    private String tipo;

    @Column(nullable = false, length = 80)
    private String profesor;

    @Column(nullable = false, length = 80)
    private String alumno;

    @Column(length = 120)
    private String titulo;

    @Lob
    @Column(nullable = false)
    private String contenido;

    @Column(nullable = false)
    private Instant creadoEn;

    protected PublicacionAula() {}

    public PublicacionAula(
        String id,
        String tipo,
        String profesor,
        String alumno,
        String titulo,
        String contenido,
        Instant creadoEn
    ) {
        this.id = id;
        this.tipo = tipo;
        this.profesor = profesor;
        this.alumno = alumno;
        this.titulo = titulo;
        this.contenido = contenido;
        this.creadoEn = creadoEn;
    }

    public String getId() { return id; }
    public String getTipo() { return tipo; }
    public String getProfesor() { return profesor; }
    public String getAlumno() { return alumno; }
    public String getTitulo() { return titulo; }
    public String getContenido() { return contenido; }
    public Instant getCreadoEn() { return creadoEn; }
}
