package cz.antik.newsletter.service.upload;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import cz.antik.newsletter.configuration.S3Properties;
import cz.antik.newsletter.model.upload.PresignUploadRequest;
import cz.antik.newsletter.model.upload.UploadTarget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadKeyServiceTest {

    private static final long TS = 1_735_000_000_123L;
    private static final S3Properties PROPS = new S3Properties(
        "eu-north-1", "antik-pictures-new", "artregionalnew", "https://d1863of9jbuv4a.cloudfront.net", 5);

    private final UploadKeyService service =
        new UploadKeyService(PROPS, Clock.fixed(Instant.ofEpochMilli(TS), ZoneOffset.UTC));

    private static PresignUploadRequest req(UploadTarget target, String type, String originalFile,
                                            String contentType, String className, String kind) {
        return new PresignUploadRequest(target, type, originalFile, contentType, className, kind);
    }

    // ─── PRODUCT / ARTREGIONAL ──────────────────────────────────────────────

    @Test
    void productOriginal() {
        UploadSpec spec = service.resolve(req(UploadTarget.PRODUCT, "original", null, "image/jpeg", null, null));
        assertThat(spec.bucket()).isEqualTo("antik-pictures-new");
        assertThat(spec.key()).isEqualTo(TS + ".jpg");
        assertThat(spec.contentType()).isEqualTo("image/jpeg");
        assertThat(spec.cacheControl()).isNull();
        assertThat(spec.publicUrl())
            .isEqualTo("https://antik-pictures-new.s3.eu-north-1.amazonaws.com/" + TS + ".jpg");
    }

    @Test
    void typeDefaultsToOriginal() {
        UploadSpec spec = service.resolve(req(UploadTarget.PRODUCT, null, null, "image/jpeg", null, null));
        assertThat(spec.key()).isEqualTo(TS + ".jpg");
    }

    @Test
    void artregionalThumbnail() {
        UploadSpec spec = service.resolve(
            req(UploadTarget.ARTREGIONAL, "thumbnail", "1700000000000.jpg", "image/jpeg", null, null));
        assertThat(spec.bucket()).isEqualTo("artregionalnew");
        assertThat(spec.key()).isEqualTo("thumb_1700000000000.jpg");
        assertThat(spec.publicUrl())
            .isEqualTo("https://artregionalnew.s3.eu-north-1.amazonaws.com/thumb_1700000000000.jpg");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "abc.jpg", "123.png", "../123.jpg", "123.jpg/x", "thumb_123.jpg", "123.jpg\n"})
    void thumbnailRejectsInvalidOriginalFile(String originalFile) {
        assertThatThrownBy(() -> service.resolve(
            req(UploadTarget.PRODUCT, "thumbnail", originalFile, "image/jpeg", null, null)))
            .isInstanceOf(InvalidUploadRequestException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"image/png", "image/jpg", "text/html", "IMAGE/JPEG"})
    void imageRejectsNonJpeg(String contentType) {
        assertThatThrownBy(() -> service.resolve(req(UploadTarget.PRODUCT, "original", null, contentType, null, null)))
            .isInstanceOf(InvalidUploadRequestException.class);
    }

    @Test
    void imageRejectsUnknownType() {
        assertThatThrownBy(() -> service.resolve(req(UploadTarget.PRODUCT, "big", null, "image/jpeg", null, null)))
            .isInstanceOf(InvalidUploadRequestException.class);
    }

    @Test
    void rejectsMissingTarget() {
        assertThatThrownBy(() -> service.resolve(req(null, "original", null, "image/jpeg", null, null)))
            .isInstanceOf(InvalidUploadRequestException.class);
        assertThatThrownBy(() -> service.resolve(null))
            .isInstanceOf(InvalidUploadRequestException.class);
    }

    // ─── CATEGORY_ICON ─────────────────────────────────────────────────────

    @Test
    void categoryIconDefault() {
        UploadSpec spec = service.resolve(
            req(UploadTarget.CATEGORY_ICON, null, null, "image/png", " Nabytek Stary ", null));
        assertThat(spec.bucket()).isEqualTo("antik-pictures-new");
        assertThat(spec.key()).isEqualTo("categories/icons/nabytek-stary-" + TS + ".png");
        assertThat(spec.contentType()).isEqualTo("image/png");
        assertThat(spec.cacheControl()).isEqualTo("public, max-age=31536000, immutable");
        assertThat(spec.publicUrl())
            .isEqualTo("https://d1863of9jbuv4a.cloudfront.net/categories/icons/nabytek-stary-" + TS + ".png");
    }

    @Test
    void categoryIconHoverSvg() {
        UploadSpec spec = service.resolve(
            req(UploadTarget.CATEGORY_ICON, null, null, "image/svg+xml", "obrazy", "hover"));
        assertThat(spec.key()).isEqualTo("categories/icons/obrazy-" + TS + "-hover.svg");
    }

    @Test
    void categoryIconWebp() {
        UploadSpec spec = service.resolve(
            req(UploadTarget.CATEGORY_ICON, null, null, "image/webp", "obrazy", "default"));
        assertThat(spec.key()).isEqualTo("categories/icons/obrazy-" + TS + ".webp");
    }

    @Test
    void categoryIconFixesOldTypo() {
        UploadSpec spec = service.resolve(
            req(UploadTarget.CATEGORY_ICON, null, null, "image/png", "Svatebni-Prvky", null));
        assertThat(spec.key()).isEqualTo("categories/icons/stavebni-prvky-" + TS + ".png");
    }

    @Test
    void slugReplacesNonAlnum() {
        assertThat(UploadKeyService.slug("Sklo/Porcelán_1")).isEqualTo("sklo-porcel-n-1");
        assertThat(UploadKeyService.slug("../etc")).isEqualTo("---etc");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "///"})
    void categoryIconRejectsEmptyClassName(String className) {
        assertThatThrownBy(() -> service.resolve(
            req(UploadTarget.CATEGORY_ICON, null, null, "image/png", className, null)))
            .isInstanceOf(InvalidUploadRequestException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"image/jpeg", "image/gif", "text/html", "image/svg"})
    void categoryIconRejectsContentType(String contentType) {
        assertThatThrownBy(() -> service.resolve(
            req(UploadTarget.CATEGORY_ICON, null, null, contentType, "obrazy", null)))
            .isInstanceOf(InvalidUploadRequestException.class);
    }

    @Test
    void categoryIconRejectsUnknownKind() {
        assertThatThrownBy(() -> service.resolve(
            req(UploadTarget.CATEGORY_ICON, null, null, "image/png", "obrazy", "active")))
            .isInstanceOf(InvalidUploadRequestException.class);
    }
}
