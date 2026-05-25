package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

@ConfigurationProperties("openai.api")
@Validated
public record OpenAiProperties(
        @NotBlank String key,
        @NotBlank String url
) {}
