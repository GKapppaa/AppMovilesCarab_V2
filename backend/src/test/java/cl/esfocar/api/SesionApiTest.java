package cl.esfocar.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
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
    "spring.datasource.url=jdbc:h2:mem:sesion-api-test;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.h2.console.enabled=false"
})
class SesionApiTest {
    @Autowired MockMvc mvc;

    @Test
    void creaSesionSoloCuandoElPerfilEstaSincronizadoYElRolCoincide() throws Exception {
        String codigo = "PROF-" + UUID.randomUUID().toString().toUpperCase();
        mvc.perform(post("/api/v1/sesiones")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"codigoPerfil":"%s","rol":"PROFESOR"}
                    """.formatted(codigo)))
            .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/perfiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"clave":"%s","contenido":"{\\"id\\":\\"%s\\",\\"rol\\":\\"PROFESOR\\"}"}
                    """.formatted(codigo, codigo)))
            .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/sesiones")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"codigoPerfil":"%s","rol":"PROFESOR"}
                    """.formatted(codigo)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.codigoPerfil").value(codigo))
            .andExpect(jsonPath("$.rol").value("PROFESOR"));

        mvc.perform(post("/api/v1/sesiones")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"codigoPerfil":"%s","rol":"ESTUDIANTE"}
                    """.formatted(codigo)))
            .andExpect(status().isForbidden());
    }
}
