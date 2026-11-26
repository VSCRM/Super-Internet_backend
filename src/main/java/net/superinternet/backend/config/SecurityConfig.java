package net.superinternet.backend.config;

import net.superinternet.backend.security.ApiSecurityHandlers;
import net.superinternet.backend.security.GoogleLoginSuccessHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    // Chain 1: Google OAuth2 handshake only. Needs a short-lived session for "state"/"nonce"
    @Bean
    @Order(1)
    SecurityFilterChain oauth2Chain(HttpSecurity http, GoogleLoginSuccessHandler successHandler,
                                    @Value("${app.frontend-url}") String frontendUrl) throws Exception {
        String failureUrl = frontendUrl.replaceAll("/+$", "") + "/login?error=google";
        http.securityMatcher("/oauth2/**", "/login/oauth2/**").sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)).authorizeHttpRequests(auth -> auth.anyRequest().permitAll()).oauth2Login(oauth -> oauth.successHandler(successHandler).failureHandler(new SimpleUrlAuthenticationFailureHandler(failureUrl)));
        return http.build();
    }

    // Chain 2: the JSON API. Stateless, Bearer JWT only, deny by default.
    @Bean
    @Order(2)
    SecurityFilterChain apiChain(HttpSecurity http, ApiSecurityHandlers handlers) throws Exception {
        http.csrf(csrf -> csrf.disable()).cors(Customizer.withDefaults()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.GET, "/api/health", "/actuator/health").permitAll().requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login", "/api/auth/password-recovery/**", "/api/payments/privat24/callback").permitAll().requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll().anyRequest().authenticated()).exceptionHandling(e -> e.authenticationEntryPoint(handlers).accessDeniedHandler(handlers)).oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())).authenticationEntryPoint(handlers).accessDeniedHandler(handlers));
        return http.build();
    }

    // "role" claim (CLIENT, SUPPORT, ADMIN) -> ROLE_CLIENT, ROLE_SUPPORT, ROLE_ADMIN
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
