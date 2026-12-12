package LibraryManagementSystem.LibraryPackage;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end tests of the HTTP API against real PostgreSQL and Redis. They run
 * when JWT_SECRET_KEY is set (CI provides it and both databases as service
 * containers; locally use {@code docker compose up -d} and the variables from .env.example).
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "JWT_SECRET_KEY", matches = ".+")
class LibraryApiIT {

    private static final String PASSWORD = "Kx9#mQ2$vL7!";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;

    private String registerAndGetToken() throws Exception {
        String email = "reader-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String body = mapper.writeValueAsString(java.util.Map.of(
                "name", "Test Reader",
                "email", email,
                "password", PASSWORD,
                "phone_number", "0100000000",
                "address", "1 Library Street"));
        String response = mvc.perform(post("/api/Auth/Register/patron")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = mapper.readTree(response);
        String token = json.get("token").asText();
        assertTrue(token.length() > 20);
        return token;
    }

    @Test
    void apiDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void booksRequireAToken() throws Exception {
        mvc.perform(get("/api/books")).andExpect(status().is4xxClientError());
    }

    @Test
    void registeredPatronCanCreateAndListBooks() throws Exception {
        String token = registerAndGetToken();
        String isbn = "ISBN-" + UUID.randomUUID();
        String book = mapper.writeValueAsString(java.util.Map.of(
                "author", "Ursula K. Le Guin",
                "publicationYear", 1969,
                "isbn", isbn,
                "description", "The Left Hand of Darkness"));

        mvc.perform(post("/api/books")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(book))
                .andExpect(status().is2xxSuccessful());

        mvc.perform(get("/api/books").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.isbn=='" + isbn + "')]").exists());
    }

    @Test
    void loginReturnsAToken() throws Exception {
        String email = "login-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        mvc.perform(post("/api/Auth/Register/patron")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(java.util.Map.of(
                                "name", "Login Reader", "email", email, "password", PASSWORD,
                                "phone_number", "0100000001", "address", "2 Library Street"))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/Auth/Login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(java.util.Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }
}
