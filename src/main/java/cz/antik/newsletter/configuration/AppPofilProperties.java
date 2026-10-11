package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.pofil")
public record AppPofilProperties(
    String webUrl
) {}
