package com.campuscare.security;

import com.campuscare.domain.AppUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Creates the signed JWT (HS256) that the app sends as "Authorization: Bearer ...". */
@Component
public class JwtService {

    private final JwtEncoder encoder;
    private final Clock clock;
    private final Duration lifetime;

    public JwtService(JwtEncoder encoder, Clock clock, @Value("${campuscare.jwt.ttl-minutes:480}") long ttlMinutes) {
        this.encoder = encoder;
        this.clock = clock;
        this.lifetime = Duration.ofMinutes(ttlMinutes);
    }

    public String issue(AppUser user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("campuscare")
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .claim("role", user.getRole().name())
                .claim("name", user.getName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
