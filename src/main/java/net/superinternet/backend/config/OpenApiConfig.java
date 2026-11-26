package net.superinternet.backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

import static java.util.Map.entry;

@Configuration
public class OpenApiConfig {
    private static final String BEARER = "bearerAuth";

    private static final Map<String, String> SUMMARIES = Map.ofEntries(
            entry("POST /api/auth/register", "Register a new client"),
            entry("POST /api/auth/login", "Log in and get a JWT"),
            entry("GET /api/auth/me", "Get the current user profile"),
            entry("POST /api/auth/password-recovery/request", "Send a recovery code by email"),
            entry("POST /api/auth/password-recovery/verify", "Check a recovery code"),
            entry("POST /api/auth/password-recovery/reset", "Set a new password with a recovery code"),
            entry("GET /api/health", "Health check"),
            entry("POST /api/admin/staff", "Create a support account"),
            entry("GET /api/users", "List users, optionally by role"),
            entry("GET /api/users/{id}", "Get a user by id"),
            entry("PATCH /api/users/{id}/equipment-status", "Change the equipment status of a client"),
            entry("PATCH /api/users/me", "Edit my name and phone"),
            entry("DELETE /api/users/me", "Delete my account"),
            entry("DELETE /api/users/{id}", "Delete a client or support account"),
            entry("POST /api/contracts", "Submit a connection contract"),
            entry("GET /api/contracts/me", "Get my contract"),
            entry("GET /api/contracts", "List contracts, optionally by status"),
            entry("POST /api/contracts/{id}/approve", "Approve a pending contract"),
            entry("PATCH /api/contracts/me", "Change the address of my contract"),
            entry("DELETE /api/contracts/me", "Cancel my contract"),
            entry("PATCH /api/contracts/{id}", "Correct the contact data of a contract"),
            entry("POST /api/payments", "Top up the balance"),
            entry("POST /api/payments/privat24/checkout", "Start a Privat24 payment and get its page link"),
            entry("POST /api/payments/privat24/callback", "Payment confirmation from the bank (signed, no JWT)"),
            entry("PATCH /api/payments/recurring", "Turn the recurring payment on or off"),
            entry("GET /api/payments/balance", "Get my balance"),
            entry("GET /api/payments/me", "Get my payment history"),
            entry("GET /api/payments", "Get the payment history of a client"),
            entry("POST /api/chat/messages", "Write to support"),
            entry("GET /api/chat/messages", "Read my chat thread"),
            entry("POST /api/chat/clients/{clientId}/messages", "Reply to a client"),
            entry("DELETE /api/chat/clients/{clientId}/messages", "Close a ticket (deletes the client's thread)"),
            entry("GET /api/chat/clients/{clientId}/messages", "Read a client's chat thread"),
            entry("GET /api/chat/conversations", "List conversations with unread counts"),
            entry("POST /api/billing/run", "Run monthly billing now"),
            entry("GET /api/billing/charges", "Get my tariff charges"));

    @Bean
    OpenAPI superInternetOpenApi() {
        return new OpenAPI().info(new Info().title("Super Internet API").version("1.0").description("Provider portal "
                +
                "backend" + "." + " " + "Call " + "POST " + "/api" + "/auth" + "/login, " + "copy the" + " token " + "from the" + " " + "response, press Authorize and paste it (without the word Bearer).")).components(new Components().addSecuritySchemes(BEARER, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    // Tags, summaries and the lock icon are set in one place, so controllers stay free of documentation noise
    @Bean
    OpenApiCustomizer operationDocs() {
        return openApi -> openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method,
                                                                                                       operation) -> {
            operation.setTags(List.of(tagOf(path)));
            String summary = SUMMARIES.get(method + " " + path);
            if (summary != null)
                operation.setSummary(summary);
            if (!isPublic(method.name(), path))
                operation.addSecurityItem(new SecurityRequirement().addList(BEARER));
        }));
    }

    // Must mirror the permitAll rules in SecurityConfig: a lock on a public operation would send a stale token to it
    private static boolean isPublic(String method, String path) {
        return (method.equals("GET") && path.equals("/api/health")) || (method.equals("POST") && (path.equals("/api/auth/register") || path.equals("/api/auth/login") || path.equals("/api/payments/privat24/callback") || path.startsWith("/api/auth/password-recovery/")));
    }

    private static String tagOf(String path) {
        if (path.startsWith("/api/auth/password-recovery"))
            return "Password recovery";
        if (path.startsWith("/api/auth"))
            return "Auth";
        if (path.startsWith("/api/health"))
            return "Health";
        if (path.startsWith("/api/admin"))
            return "Admin";
        if (path.startsWith("/api/users"))
            return "Users";
        if (path.startsWith("/api/contracts"))
            return "Contracts";
        if (path.startsWith("/api/payments"))
            return "Payments";
        if (path.startsWith("/api/chat"))
            return "Chat";
        if (path.startsWith("/api/billing"))
            return "Billing";
        return "Other";
    }
}
