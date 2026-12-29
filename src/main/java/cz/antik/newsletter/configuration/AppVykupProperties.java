package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Nastavení aplikace pro výkupy (příjemky od prodávajících).
 *
 * @param photoBucket   privátní S3 bucket – dlouhodobý archiv fotek a podpisů (žádné ACL, žádné veřejné URL)
 * @param photoRegion   region bucketu archivu
 * @param presignMinutes platnost presigned PUT/GET URL v minutách
 * @param itemIdStart   poslední existující ID položky v obchodě; první nové ID = itemIdStart + 1
 * @param maxPhotoBytes maximální velikost nahrané fotky / podpisu v bajtech
 */
@ConfigurationProperties("app.vykup")
public record AppVykupProperties(
    @DefaultValue("antik-vykup-archiv") String photoBucket,
    @DefaultValue("eu-central-1") String photoRegion,
    @DefaultValue("5") long presignMinutes,
    @DefaultValue("0") long itemIdStart,
    @DefaultValue("5000000") long maxPhotoBytes
) {}
