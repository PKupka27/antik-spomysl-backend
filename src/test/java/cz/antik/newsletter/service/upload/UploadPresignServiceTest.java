package cz.antik.newsletter.service.upload;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import cz.antik.newsletter.configuration.S3Properties;
import cz.antik.newsletter.model.upload.PresignUploadRequest;
import cz.antik.newsletter.model.upload.PresignUploadResponse;
import cz.antik.newsletter.model.upload.UploadTarget;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import static org.assertj.core.api.Assertions.assertThat;

/** Podepisování je offline — testovací statické credentials, žádné volání AWS. */
class UploadPresignServiceTest {

    private static final S3Properties PROPS = new S3Properties(
        "eu-north-1", "antik-pictures-new", "artregionalnew", "https://d1863of9jbuv4a.cloudfront.net", 5);

    private final S3Presigner presigner = S3Presigner.builder()
        .region(Region.EU_NORTH_1)
        .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("AKIDTEST", "secrettest")))
        .build();

    private final UploadPresignService service = new UploadPresignService(
        presigner,
        new UploadKeyService(PROPS, Clock.fixed(Instant.ofEpochMilli(1000L), ZoneOffset.UTC)),
        PROPS);

    @AfterEach
    void close() {
        presigner.close();
    }

    @Test
    void productPresignSignsContentTypeOnly() {
        PresignUploadResponse res = service.presign(
            new PresignUploadRequest(UploadTarget.PRODUCT, "original", null, "image/jpeg", null, null));

        assertThat(res.key()).isEqualTo("1000.jpg");
        assertThat(res.uploadUrl())
            .startsWith("https://antik-pictures-new.s3.eu-north-1.amazonaws.com/1000.jpg?")
            .contains("X-Amz-Expires=300")
            .contains("X-Amz-SignedHeaders=content-type%3Bhost")
            .doesNotContain("acl");
        assertThat(res.headers()).containsExactly(java.util.Map.entry("Content-Type", "image/jpeg"));
    }

    @Test
    void categoryIconPresignSignsCacheControl() {
        PresignUploadResponse res = service.presign(
            new PresignUploadRequest(UploadTarget.CATEGORY_ICON, null, null, "image/png", "obrazy", "hover"));

        assertThat(res.key()).isEqualTo("categories/icons/obrazy-1000-hover.png");
        assertThat(res.publicUrl()).isEqualTo("https://d1863of9jbuv4a.cloudfront.net/" + res.key());
        assertThat(res.uploadUrl()).contains("cache-control%3Bcontent-type%3Bhost");
        assertThat(res.headers())
            .containsEntry("Content-Type", "image/png")
            .containsEntry("Cache-Control", "public, max-age=31536000, immutable");
    }
}
