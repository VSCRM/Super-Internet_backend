package net.superinternet.backend.security;

import lombok.extern.slf4j.Slf4j;

import java.io.FileWriter;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;

@Slf4j
public class SecretGenerator {
    public static void main(String[] args) {
        byte[] randomBytes = new byte[32];
        new SecureRandom().nextBytes(randomBytes);
        String secret = Base64.getEncoder().encodeToString(randomBytes);

        try (FileWriter writer = new FileWriter("JWT.env", false)) {
            writer.write("JWT_SECRET=" + secret);
            log.info("JWT secret successfully generated and saved to JWT.env");
            System.out.println("JWT secret successfully generated and saved to JWT.env");
        } catch (IOException e) {
            log.error("Failed to write JWT secret to file", e);
            System.out.println("Failed to write JWT secret to file" + e.toString());
        }
    }
}
