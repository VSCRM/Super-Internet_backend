package net.superinternet.backend.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.config.JwtProperties;
import net.superinternet.backend.entity.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Log4j2
@Service
@RequiredArgsConstructor
public class JwtService {
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;

    public String issue(User user) {
        Instant now = Instant.now(clock);
        JwtClaimsSet claims =
                JwtClaimsSet.builder().issuer(properties.issuer()).issuedAt(now).expiresAt(now.plus(properties.expiration())).subject(String.valueOf(user.getId())).claim("email", user.getEmail()).claim("role", user.getRole().name()).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        log.debug("Issuing JWT for user id={}", user.getId());
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
