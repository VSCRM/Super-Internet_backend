package net.superinternet.backend.config;

import net.superinternet.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocsTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void declaresBearerSchemeAndInfo() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.info.title").value(
                "Super Internet API")).andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"
        )).andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer")).andExpect(jsonPath(
                "$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
    }

    @Test
    void publicOperationsHaveNoLock() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(jsonPath("$.paths['/api/auth/login'].post.security").doesNotExist()).andExpect(jsonPath("$.paths['/api/auth/register'].post.security").doesNotExist()).andExpect(jsonPath("$.paths['/api/auth/password-recovery/request'].post.security").doesNotExist()).andExpect(jsonPath("$.paths['/api/auth/password-recovery/verify'].post.security").doesNotExist()).andExpect(jsonPath("$.paths['/api/auth/password-recovery/reset'].post.security").doesNotExist()).andExpect(jsonPath("$.paths['/api/health'].get.security").doesNotExist());
    }

    @Test
    void protectedOperationsAreLocked() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(jsonPath("$.paths['/api/auth/me'].get.security[0].bearerAuth").isArray()).andExpect(jsonPath("$.paths['/api/users'].get.security[0].bearerAuth").isArray()).andExpect(jsonPath("$.paths['/api/payments'].post.security[0].bearerAuth").isArray()).andExpect(jsonPath("$.paths['/api/chat/conversations'].get.security[0].bearerAuth").isArray()).andExpect(jsonPath("$.paths['/api/billing/run'].post.security[0].bearerAuth").isArray()).andExpect(jsonPath("$.paths['/api/admin/staff'].post.security[0].bearerAuth").isArray());
    }

    @Test
    void operationsHaveTagsAndSummaries() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(jsonPath("$.paths['/api/auth/login'].post.summary").value("Log in and get a JWT")).andExpect(jsonPath("$.paths['/api/auth/login'].post.tags[0]").value("Auth")).andExpect(jsonPath("$.paths['/api/auth/password-recovery/request'].post.tags[0]").value("Password recovery")).andExpect(jsonPath("$.paths['/api/chat/conversations'].get.tags[0]").value("Chat")).andExpect(jsonPath("$.paths['/api/payments'].post.summary").value("Top up the balance"));
    }

    @Test
    void editAndDeleteOperationsAreDocumentedAndLocked() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/users/me'].patch.summary").value("Edit my name and phone"))
                .andExpect(jsonPath("$.paths['/api/users/me'].delete.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/users/{id}'].delete.tags[0]").value("Users"))
                .andExpect(jsonPath("$.paths['/api/contracts/me'].patch.summary").value("Change the address of my contract"))
                .andExpect(jsonPath("$.paths['/api/contracts/me'].delete.summary").value("Cancel my contract"))
                .andExpect(jsonPath("$.paths['/api/contracts/{id}'].patch.tags[0]").value("Contracts"))
                .andExpect(jsonPath("$.paths['/api/payments/recurring'].patch.summary")
                        .value("Turn the recurring payment on or off"))
                .andExpect(jsonPath("$.paths['/api/chat/clients/{clientId}/messages'].delete.summary")
                        .value("Close a ticket (deletes the client's thread)"));
    }
}
