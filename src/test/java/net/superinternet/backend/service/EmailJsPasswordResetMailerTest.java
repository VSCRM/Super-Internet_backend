package net.superinternet.backend.service;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EmailJsPasswordResetMailerTest {
    private static EmailJsPasswordResetMailer mailer(RestClient.Builder builder) {
        return new EmailJsPasswordResetMailer(builder, "service_1", "template_1", "pub-1", "priv-1");
    }

    @Test
    void postsCodeAndKeysToEmailJs() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(EmailJsPasswordResetMailer.API_URL))
                .andExpect(jsonPath("$.service_id").value("service_1"))
                .andExpect(jsonPath("$.template_id").value("template_1"))
                .andExpect(jsonPath("$.user_id").value("pub-1"))
                .andExpect(jsonPath("$.accessToken").value("priv-1"))
                .andExpect(jsonPath("$.template_params.to_email").value("c1@gmail.com"))
                .andExpect(jsonPath("$.template_params.passcode").value("172034"))
                .andExpect(jsonPath("$.template_params.time").value(Matchers.matchesPattern("\\d{2}:\\d{2}")))
                .andRespond(withSuccess("OK", MediaType.TEXT_PLAIN));

        mailer(builder).sendCode("c1@gmail.com", "172034");

        server.verify();
    }

    @Test
    void providerErrorIsSwallowed() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(EmailJsPasswordResetMailer.API_URL)).andRespond(withServerError());

        mailer(builder).sendCode("c1@gmail.com", "172034");

        server.verify();
    }

    @Test
    void missingKeysFailAtStartup() {
        assertThatThrownBy(() -> new EmailJsPasswordResetMailer(RestClient.builder(), "s", "t", "p", " "))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("EMAILJS_PRIVATE_KEY");
    }
}
