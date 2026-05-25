package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("bezkoder.app")
public record JwtProperties(String jwtSecret, int jwtExpirationMs, long jwtRefreshExpirationMs) {}
