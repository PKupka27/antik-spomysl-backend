package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

@ConfigurationProperties("bezkoder.app")
@Validated
public record JwtProperties(
        @NotBlank String jwtSecret,
        @Positive int jwtExpirationMs,
        @Positive long jwtRefreshExpirationMs,
        /**
         * Signing secret for pofil customer JWTs (the httpOnly cookie).
         * When blank (default), falls back to {@code jwtSecret} — set a distinct value in
         * production via env {@code POFIL_JWT_SECRET} to fully isolate customer and admin tokens.
         */
        String pflUserJwtSecret
) {}
