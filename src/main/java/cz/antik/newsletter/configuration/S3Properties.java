package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Nastavení S3 pro presigned upload z adminu. Žádné AWS klíče — podepisuje role EC2 instance.
 */
@ConfigurationProperties("app.s3")
public record S3Properties(
    @DefaultValue("eu-north-1") String region,
    @DefaultValue("antik-pictures-new") String bucketAntik,
    @DefaultValue("artregionalnew") String bucketArt,
    String publicBaseAntik,
    @DefaultValue("5") long presignMinutes
) {}
