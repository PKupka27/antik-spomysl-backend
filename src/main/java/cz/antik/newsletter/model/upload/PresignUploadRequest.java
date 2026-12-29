package cz.antik.newsletter.model.upload;

/**
 * @param target       PRODUCT | ARTREGIONAL | CATEGORY_ICON
 * @param type         "original" (výchozí) | "thumbnail" — jen PRODUCT/ARTREGIONAL
 * @param originalFile u thumbnailu klíč originálu, např. "1700000000000.jpg"
 * @param contentType  MIME typ nahrávaného souboru
 * @param className    className kořenové kategorie — jen CATEGORY_ICON
 * @param kind         "default" (výchozí) | "hover" — jen CATEGORY_ICON
 */
public record PresignUploadRequest(
    UploadTarget target,
    String type,
    String originalFile,
    String contentType,
    String className,
    String kind
) {}
