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
        @Positive long jwtRefreshExpirationMs
) {}
