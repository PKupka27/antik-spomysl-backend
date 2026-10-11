package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.pofil")
public record AppPofilProperties(
    String webUrl,
    @DefaultValue("0") int orderSeqStart
) {}
