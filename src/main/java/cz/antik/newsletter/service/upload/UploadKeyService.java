package cz.antik.newsletter.service.upload;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import cz.antik.newsletter.configuration.S3Properties;
import cz.antik.newsletter.model.upload.PresignUploadRequest;
import cz.antik.newsletter.model.upload.UploadTarget;

/**
 * Generuje S3 klíče na serveru stejně, jak je dřív generoval admin
 * (antik-admin-fe s3-upload.service.ts), a validuje vstup.
 */
@Service
public class UploadKeyService {

    static final String JPEG = "image/jpeg";
    static final String ICON_CACHE_CONTROL = "public, max-age=31536000, immutable";
    static final Map<String, String> CATEGORY_ICON_TYPES = Map.of(
        "image/png", ".png",
        "image/svg+xml", ".svg",
        "image/webp", ".webp"
    );
    private static final Pattern ORIGINAL_FILE = Pattern.compile("^\\d+\\.jpg$");

    private final S3Properties props;
    private final Clock clock;

    public UploadKeyService(S3Properties props, Clock clock) {
        this.props = props;
        this.clock = clock;
    }

    public UploadSpec resolve(PresignUploadRequest req) {
        if (req == null || req.target() == null) {
            throw new InvalidUploadRequestException("Chybí target");
        }
        return switch (req.target()) {
            case PRODUCT -> image(req, props.bucketAntik());
            case ARTREGIONAL -> image(req, props.bucketArt());
            case CATEGORY_ICON -> categoryIcon(req);
        };
    }

    private UploadSpec image(PresignUploadRequest req, String bucket) {
        if (!JPEG.equals(req.contentType())) {
            throw new InvalidUploadRequestException("contentType musí být image/jpeg");
        }
        String type = req.type() == null ? "original" : req.type();
        String key = switch (type) {
            case "original" -> clock.millis() + ".jpg";
            case "thumbnail" -> {
                String original = req.originalFile();
                if (original == null || !ORIGINAL_FILE.matcher(original).matches()) {
                    throw new InvalidUploadRequestException("Neplatný originalFile");
                }
                yield "thumb_" + original;
            }
            default -> throw new InvalidUploadRequestException("Neplatný type: " + type);
        };
        String publicUrl = "https://" + bucket + ".s3." + props.region() + ".amazonaws.com/" + key;
        return new UploadSpec(bucket, key, JPEG, null, publicUrl);
    }

    private UploadSpec categoryIcon(PresignUploadRequest req) {
        String ext = req.contentType() == null ? null : CATEGORY_ICON_TYPES.get(req.contentType());
        if (ext == null) {
            throw new InvalidUploadRequestException("Nepodporovaný typ souboru (povoleno PNG, SVG, WEBP)");
        }
        String kind = req.kind() == null ? "default" : req.kind();
        if (!kind.equals("default") && !kind.equals("hover")) {
            throw new InvalidUploadRequestException("Neplatný kind: " + kind);
        }
        String slug = slug(req.className());
        String key = "categories/icons/" + slug + "-" + clock.millis()
                     + ("hover".equals(kind) ? "-hover" : "") + ext;
        String publicUrl = stripTrailingSlash(props.publicBaseAntik()) + "/" + key;
        return new UploadSpec(props.bucketAntik(), key, req.contentType(), ICON_CACHE_CONTROL, publicUrl);
    }

    static String slug(String className) {
        String slug = (className == null ? "" : className).trim().toLowerCase(Locale.ROOT)
                                                           .replaceAll("[^a-z0-9-]", "-");
        // admin kontroloval jen prázdný řetězec; navíc odmítáme slug složený jen z pomlček
        if (slug.isEmpty() || slug.chars().allMatch(c -> c == '-')) {
            throw new InvalidUploadRequestException("Chybí className kategorie");
        }
        if (slug.equals("svatebni-prvky")) {
            slug = "stavebni-prvky"; // starý překlep v DB
        }
        return slug;
    }

    private static String stripTrailingSlash(String s) {
        if (s == null || s.isBlank()) {
            throw new IllegalStateException("app.s3.public-base-antik není nastaveno");
        }
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
