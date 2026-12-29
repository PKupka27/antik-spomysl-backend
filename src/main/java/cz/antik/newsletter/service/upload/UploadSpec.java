package cz.antik.newsletter.service.upload;

/** Výsledek validace: kam a s jakými podepsanými hlavičkami se smí nahrát. */
public record UploadSpec(
    String bucket,
    String key,
    String contentType,
    String cacheControl,
    String publicUrl
) {}
