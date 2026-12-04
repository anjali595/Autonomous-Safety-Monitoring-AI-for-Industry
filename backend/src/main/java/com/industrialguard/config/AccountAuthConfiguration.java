package com.industrialguard.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
@Profile("!production & !presentation & !test")
public class AccountAuthConfiguration {
    @Bean
    SecretKey authSigningKey(@Value("${industrialguard.auth.jwt-secret}") String secret, Environment environment) {
        if (secret.isBlank()) {
            if (environment.acceptsProfiles(Profiles.of("vercel-demo"))) {
                throw new IllegalStateException("AUTH_JWT_SECRET is required for the vercel-demo profile.");
            }
            byte[] generatedKey = new byte[32];
            new SecureRandom().nextBytes(generatedKey);
            return new SecretKeySpec(generatedKey, "HmacSHA256");
        }
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length < 32) {
            throw new IllegalStateException("AUTH_JWT_SECRET must contain at least 32 bytes.");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey authSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(authSigningKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey authSigningKey) {
        return NimbusJwtDecoder.withSecretKey(authSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
