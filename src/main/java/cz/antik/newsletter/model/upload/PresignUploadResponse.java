package cz.antik.newsletter.model.upload;

import java.util.Map;

/**
 * @param uploadUrl presigned PUT URL
 * @param key       S3 klíč objektu
 * @param publicUrl veřejná URL objektu po nahrání
 * @param headers   hlavičky, které klient MUSÍ poslat s PUT (jsou součástí podpisu)
 */
public record PresignUploadResponse(
    String uploadUrl,
    String key,
    String publicUrl,
    Map<String, String> headers
) {}
