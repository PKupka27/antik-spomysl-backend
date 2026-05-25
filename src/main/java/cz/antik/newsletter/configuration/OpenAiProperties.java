package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("openai.api")
public record OpenAiProperties(String key, String url) {}
