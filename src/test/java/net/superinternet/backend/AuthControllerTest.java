package net.superinternet.backend;

import com.jayway.jsonpath.JsonPath;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class AuthControllerTest {
    private static final String VALID_REGISTRATION = """
            {"email":"client@gmail.com","phone":"+380501234567",
             "fio":"Іваненко Іван Іванович","password":"Secret1"}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    private MvcResult register(String json) throws Exception {
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private String tokenFrom(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    @Test
    void registerCreatesClientAndReturnsToken() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION)).andExpect(status().isCreated()).andExpect(jsonPath("$.token").isNotEmpty()).andExpect(jsonPath("$.tokenType").value("Bearer")).andExpect(jsonPath("$.user.email").value("client@gmail.com")).andExpect(jsonPath("$.user.role").value("CLIENT")).andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void registerIgnoresRoleSentByClient() throws Exception {
        String withRole = """
                {"email":"sneaky@gmail.com","phone":"+380501234567",
                 "fio":"Іваненко Іван Іванович","password":"Secret1","role":"ADMIN"}""";

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(withRole)).andExpect(status().isCreated()).andExpect(jsonPath("$.user.role").value("CLIENT"));
    }

    @Test
    void registerStoresBcryptHashInsteadOfPassword() throws Exception {
        register(VALID_REGISTRATION);

        String stored = users.findByEmailIgnoreCase("client@gmail.com").orElseThrow().getPasswordHash();

        assertThat(stored).startsWith("$2").doesNotContain("Secret1");
        assertThat(users.findByEmailIgnoreCase("client@gmail.com").orElseThrow().getRole()).isEqualTo(Role.CLIENT);
    }

    @Test
    void registerRejectsDuplicateEmailRegardlessOfCase() throws Exception {
        register(VALID_REGISTRATION);

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION.replace("client@gmail.com", "CLIENT@Gmail.com"))).andExpect(status().isConflict());
    }

    @Test
    void registerReportsEveryInvalidField() throws Exception {
        String invalid = """
                {"email":"bad@example.org","phone":"123","fio":"Іван","password":"weak"}""";

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(invalid)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.email").exists()).andExpect(jsonPath("$.fieldErrors.phone").exists()).andExpect(jsonPath("$.fieldErrors.fio").exists()).andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginSucceedsWithCorrectPassword() throws Exception {
        register(VALID_REGISTRATION);

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"Client@gmail.com","password":"Secret1"}""")).andExpect(status().isOk()).andExpect(jsonPath(
                        "$.token").isNotEmpty());
    }

    @Test
    void loginGivesSameAnswerForWrongPasswordAndUnknownEmail() throws Exception {
        register(VALID_REGISTRATION);

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"client@gmail.com","password":"Wrong999"}""")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"nobody@gmail.com","password":"Secret1"}""")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void meRequiresToken() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    void meReturnsCurrentUserForValidToken() throws Exception {
        String token = tokenFrom(register(VALID_REGISTRATION));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("client@gmail.com")).andExpect(jsonPath("$.role").value("CLIENT"));
    }

    @Test
    void meRejectsGarbageToken() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer not.a.token")).andExpect(status().isUnauthorized());
    }
}
