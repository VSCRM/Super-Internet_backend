package net.superinternet.backend.security;

import net.superinternet.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class GoogleLoginSuccessHandlerTest {
    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Autowired
    private GoogleLoginSuccessHandler handler;

    @Autowired
    private JwtDecoder decoder;

    private String base() {
        return frontendUrl.replaceAll("/+$", "");
    }

    private OAuth2AuthenticationToken token(Map<String, Object> attributes) {
        var principal = new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), attributes, "sub");
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
    }

    @Test
    void redirectsToFrontendWithValidClientTokenInFragment() throws Exception {
        var response = new MockHttpServletResponse();
        String prefix = base() + "/oauth-callback#token=";

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, token(Map.of("sub", "555", "email",
                "g.user@gmail.com", "email_verified", true)));

        String location = response.getRedirectedUrl();
        assertThat(location).startsWith(prefix);
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");

        Jwt jwt = decoder.decode(location.substring(prefix.length()));
        assertThat(jwt.getClaimAsString("role")).isEqualTo("CLIENT");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("g.user@gmail.com");
    }

    @Test
    void unverifiedEmailRedirectsToErrorPageWithoutToken() throws Exception {
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, token(Map.of("sub", "556", "email",
                "x@gmail.com", "email_verified", false)));

        assertThat(response.getRedirectedUrl()).isEqualTo(base() + "/login?error=google");
    }
}
