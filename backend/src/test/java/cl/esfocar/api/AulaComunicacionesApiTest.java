package cl.esfocar.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.hasSize;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:aula-comunicaciones-test;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.h2.console.enabled=false"
})
class AulaComunicacionesApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private String codigoProfesor;
    private String codigoAlumno;
    private String codigoAlumnoAjeno;
    private String tokenProfesor;
    private String tokenAlumno;
    private String tokenAlumnoAjeno;

    @BeforeEach
    void prepararPerfilesYSesiones() throws Exception {
        String sufijo = UUID.randomUUID().toString().toUpperCase();
        codigoProfesor = "PROF-" + sufijo;
        codigoAlumno = "EST-" + sufijo;
        codigoAlumnoAjeno = "EST-AJENO-" + sufijo;
        tokenProfesor = registrarYCrearSesion(codigoProfesor, "Profesor demo", "PROFESOR");
        tokenAlumno = registrarYCrearSesion(codigoAlumno, "Estudiante demo", "ESTUDIANTE");
        tokenAlumnoAjeno = registrarYCrearSesion(codigoAlumnoAjeno, "Estudiante ajeno", "ESTUDIANTE");

        mvc.perform(post("/api/v1/aula/alumnos")
                .header("Authorization", bearer(tokenProfesor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"codigoAlumno":"%s"}
                    """.formatted(codigoAlumno)))
            .andExpect(status().isCreated());
    }

    @Test
    void profesorPublicaMensajeYSoloElAlumnoVinculadoPuedeLeerlo() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenProfesor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":"%s","codigoAlumno":"%s","texto":"Repasar unidad 1"}
                    """.formatted(id, codigoAlumno)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.codigoProfesor").value(codigoProfesor));

        mvc.perform(post("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenProfesor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":"%s","codigoAlumno":"%s","texto":"Repasar unidad 1"}
                    """.formatted(id, codigoAlumno)))
            .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenAlumno)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].texto").value("Repasar unidad 1"));

        mvc.perform(get("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenAlumnoAjeno)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenProfesor))
                .param("codigoAlumno", codigoAlumno))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void profesorPublicaTareasYLaLecturaRespetaLaRelacionDeAula() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/aula/tareas")
                .header("Authorization", bearer(tokenProfesor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":"%s","codigoAlumno":"%s","titulo":"Unidad 1","descripcion":"Resolver guía"}
                    """.formatted(id, codigoAlumno)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.titulo").value("Unidad 1"));

        mvc.perform(get("/api/v1/aula/tareas")
                .header("Authorization", bearer(tokenAlumno)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].descripcion").value("Resolver guía"));

        mvc.perform(get("/api/v1/aula/tareas")
                .header("Authorization", bearer(tokenAlumnoAjeno)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void requiereSesionRolCorrectoYRelacionParaPublicar() throws Exception {
        mvc.perform(get("/api/v1/aula/mensajes"))
            .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenAlumno))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":"%s","codigoAlumno":"%s","texto":"No permitido"}
                    """.formatted(UUID.randomUUID(), codigoAlumno)))
            .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/aula/tareas")
                .header("Authorization", bearer(tokenProfesor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":"%s","codigoAlumno":"%s","titulo":"Unidad 2","descripcion":"Guía"}
                    """.formatted(UUID.randomUUID(), codigoAlumnoAjeno)))
            .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenAlumno))
                .param("codigoAlumno", codigoAlumnoAjeno))
            .andExpect(status().isForbidden());
    }

    @Test
    void rechazaIdentificadorInvalidoYNoExponeMensajesEnRutaGenerica() throws Exception {
        mvc.perform(post("/api/v1/aula/mensajes")
                .header("Authorization", bearer(tokenProfesor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":"mensaje-1","codigoAlumno":"%s","texto":"Repasar"}
                    """.formatted(codigoAlumno)))
            .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/mensajes"))
            .andExpect(status().isBadRequest());
    }

    private String registrarYCrearSesion(String codigo, String nombre, String rol) throws Exception {
        String contenido = mapper.createObjectNode()
            .put("id", codigo)
            .put("nombre", nombre)
            .put("correo", codigo.toLowerCase() + "@demo.invalid")
            .put("rol", rol)
            .toString();
        String contenidoEscapado = mapper.writeValueAsString(contenido);
        mvc.perform(post("/api/v1/perfiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"clave":"%s","contenido":%s}
                    """.formatted(codigo, contenidoEscapado)))
            .andExpect(status().isCreated());

        String respuesta = mvc.perform(post("/api/v1/sesiones")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"codigoPerfil":"%s","rol":"%s"}
                    """.formatted(codigo, rol)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return mapper.readTree(respuesta).path("token").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
