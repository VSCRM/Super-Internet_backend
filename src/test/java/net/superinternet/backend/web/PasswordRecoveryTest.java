package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.PasswordResetCode;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.PasswordResetCodeRepository;
import net.superinternet.backend.repository.UserRepository;
import net.superinternet.backend.service.PasswordResetMailer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class PasswordRecoveryTest {
    private static final String EMAIL = "c1@gmail.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordResetCodeRepository codes;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private PasswordResetMailer mailer;

    private User client() {
        User user = new User();
        user.setEmail(EMAIL);
        user.setRole(Role.CLIENT);
        user.setPasswordHash(passwordEncoder.encode("OldPass123"));
        return users.saveAndFlush(user);
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void requestCode(String email) throws Exception {
        postJson("/api/auth/password-recovery/request", "{\"email\":\"" + email + "\"}").andExpect(status().isOk());
    }

    // The plain code only exists in the email, so the test reads it from the mocked mailer
    private String lastSentCode() {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(mailer, org.mockito.Mockito.atLeastOnce()).sendCode(eq(EMAIL), captor.capture());
        return captor.getValue();
    }

    private String verifyJson(String code) {
        return "{\"email\":\"" + EMAIL + "\",\"code\":\"" + code + "\"}";
    }

    private String resetJson(String code, String password) {
        return "{\"email\":\"" + EMAIL + "\",\"code\":\"" + code + "\",\"newPassword\":\"" + password + "\"}";
    }

    private String wrongCode(String real) {
        return real.equals("000000") ? "111111" : "000000";
    }

    @Test
    void fullFlowChangesPasswordAndLogsIn() throws Exception {
        client();
        requestCode(EMAIL);
        String code = lastSentCode();

        postJson("/api/auth/password-recovery/verify", verifyJson(code)).andExpect(status().isOk());
        postJson("/api/auth/password-recovery/reset", resetJson(code, "NewPass123")).andExpect(status().isOk()).andExpect(jsonPath("$.token").exists()).andExpect(jsonPath("$.user.email").value(EMAIL));

        postJson("/api/auth/login", "{\"email\":\"" + EMAIL + "\",\"password\":\"NewPass123\"}").andExpect(status().isOk());
        postJson("/api/auth/login", "{\"email\":\"" + EMAIL + "\",\"password\":\"OldPass123\"}").andExpect(status().isUnauthorized());
    }

    @Test
    void codeWorksOnlyOnce() throws Exception {
        client();
        requestCode(EMAIL);
        String code = lastSentCode();

        postJson("/api/auth/password-recovery/reset", resetJson(code, "NewPass123")).andExpect(status().isOk());
        postJson("/api/auth/password-recovery/reset", resetJson(code, "Another123")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownEmailLooksLikeSuccessAndSendsNothing() throws Exception {
        requestCode("nobody@gmail.com");

        verify(mailer, never()).sendCode(any(), any());
        postJson("/api/auth/password-recovery/verify", "{\"email\":\"nobody@gmail.com\",\"code\":\"123456\"}").andExpect(status().isUnauthorized());
    }

    @Test
    void wrongCodeIsRejectedAndFiveFailuresLockTheCode() throws Exception {
        client();
        requestCode(EMAIL);
        String code = lastSentCode();
        String wrong = wrongCode(code);

        for (int i = 0; i < 5; i++)
            postJson("/api/auth/password-recovery/verify", verifyJson(wrong)).andExpect(status().isUnauthorized());

        // Even the correct code is refused now: the code is locked until a new one is requested
        postJson("/api/auth/password-recovery/verify", verifyJson(code)).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredCodeIsRejected() throws Exception {
        User user = client();
        requestCode(EMAIL);
        String code = lastSentCode();
        PasswordResetCode stored = codes.findByUserId(user.getId()).orElseThrow();
        stored.setExpiresAt(Instant.now().minusSeconds(1));
        codes.saveAndFlush(stored);

        postJson("/api/auth/password-recovery/verify", verifyJson(code)).andExpect(status().isUnauthorized());
    }

    @Test
    void secondRequestInsideCooldownSendsNoNewEmail() throws Exception {
        client();
        requestCode(EMAIL);
        requestCode(EMAIL);

        verify(mailer, times(1)).sendCode(eq(EMAIL), any());
    }

    @Test
    void newCodeReplacesTheOldOne() throws Exception {
        User user = client();
        requestCode(EMAIL);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendCode(eq(EMAIL), captor.capture());
        String oldCode = captor.getValue();

        PasswordResetCode stored = codes.findByUserId(user.getId()).orElseThrow();
        stored.setCreatedAt(Instant.now().minusSeconds(120));
        codes.saveAndFlush(stored);
        requestCode(EMAIL);

        ArgumentCaptor<String> second = ArgumentCaptor.forClass(String.class);
        verify(mailer, times(2)).sendCode(eq(EMAIL), second.capture());
        String newCode = second.getValue();

        if (!newCode.equals(oldCode))
            postJson("/api/auth/password-recovery/verify", verifyJson(oldCode)).andExpect(status().isUnauthorized());
        postJson("/api/auth/password-recovery/verify", verifyJson(newCode)).andExpect(status().isOk());
    }

    @Test
    void codeOfOneUserDoesNotWorkForAnother() throws Exception {
        client();
        User other = new User();
        other.setEmail("c2@gmail.com");
        other.setRole(Role.CLIENT);
        users.saveAndFlush(other);
        requestCode(EMAIL);
        String code = lastSentCode();

        postJson("/api/auth/password-recovery/reset", "{\"email\":\"c2@gmail.com\",\"code\":\"" + code + "\"," +
                                                              "\"newPassword\":\"NewPass123\"}").andExpect(status().isUnauthorized());
    }

    @Test
    void weakPasswordAndMalformedInputAreRejectedWithoutBurningTheCode() throws Exception {
        client();
        requestCode(EMAIL);
        String code = lastSentCode();

        postJson("/api/auth/password-recovery/reset", resetJson(code, "abc")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.newPassword").exists());
        postJson("/api/auth/password-recovery/verify", verifyJson("12ab56")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.code").exists());
        postJson("/api/auth/password-recovery/request", "{}").andExpect(status().isBadRequest());

        postJson("/api/auth/password-recovery/verify", verifyJson(code)).andExpect(status().isOk());
    }

    @Test
    void endpointsArePublic() throws Exception {
        postJson("/api/auth/password-recovery/request", "{\"email\":\"nobody@gmail.com\"}").andExpect(status().isOk());
    }
}
