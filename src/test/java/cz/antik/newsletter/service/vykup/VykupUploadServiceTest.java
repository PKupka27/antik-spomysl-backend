package cz.antik.newsletter.service.vykup;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;

import cz.antik.newsletter.configuration.AppVykupProperties;
import cz.antik.newsletter.model.vykup.dao.PurchaseDocumentDAO;
import cz.antik.newsletter.model.vykup.dao.PurchaseItemDAO;
import cz.antik.newsletter.model.vykup.dao.PurchaseStatus;
import cz.antik.newsletter.model.vykup.dao.SignatureType;
import cz.antik.newsletter.model.vykup.dto.VykupPresignResponse;
import cz.antik.newsletter.service.GeminiService;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Podepisování offline (statické testovací credentials); S3Client, Mongo a Gemini jsou mocky. */
class VykupUploadServiceTest {

    private static final String DOC_ID = "doc1";
    private static final String ROW_ID = "row1";
    private static final AppVykupProperties PROPS =
        new AppVykupProperties("antik-vykup-archiv", "eu-central-1", 5, 0, 5_000_000);

    private final S3Presigner presigner = S3Presigner.builder()
        .region(Region.EU_CENTRAL_1)
        .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("AKIDTEST", "secrettest")))
        .build();
    private final S3Client s3 = mock(S3Client.class);
    private final VykupDocumentService documents = mock(VykupDocumentService.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final GeminiService gemini = mock(GeminiService.class);
    private final VykupUploadService service = new VykupUploadService(presigner, s3, PROPS, documents, mongo, gemini,
        Clock.fixed(Instant.parse("2027-03-10T10:00:00Z"), ZoneId.of("Europe/Prague")));

    @AfterEach
    void close() {
        presigner.close();
    }

    private static PurchaseDocumentDAO draft() {
        return PurchaseDocumentDAO.builder().id(DOC_ID).number("P27001").status(PurchaseStatus.DRAFT)
                                  .signatures(new ArrayList<>()).build();
    }

    private static PurchaseItemDAO item(int lastPhotoOrder) {
        return PurchaseItemDAO.builder().id(ROW_ID).itemId(66574).itemCode("66574").documentId(DOC_ID)
                              .lastPhotoOrder(lastPhotoOrder).photos(new ArrayList<>()).build();
    }

    private void draftWithItem(int lastPhotoOrder) {
        when(documents.requireDraft(DOC_ID)).thenReturn(draft());
        when(documents.requireItem(DOC_ID, ROW_ID)).thenReturn(item(lastPhotoOrder));
    }

    private void head(String contentType, long size) {
        when(s3.headObject(any(HeadObjectRequest.class)))
            .thenReturn(HeadObjectResponse.builder().contentType(contentType).contentLength(size).build());
    }

    // ─── Presign ─────────────────────────────────────────────────────────────

    @Test
    void presignPhotoUsesNextOrderAndPrivateBucket() {
        draftWithItem(2);
        when(mongo.findAndModify(any(Query.class), any(UpdateDefinition.class), any(FindAndModifyOptions.class),
            eq(PurchaseItemDAO.class))).thenReturn(item(3));

        VykupPresignResponse res = service.presignPhoto(DOC_ID, ROW_ID, "image/jpeg");

        assertThat(res.key()).isEqualTo("P27001_66574_3.jpg");
        assertThat(res.uploadUrl())
            .startsWith("https://antik-vykup-archiv.s3.eu-central-1.amazonaws.com/P27001_66574_3.jpg?")
            .contains("X-Amz-Expires=300")
            .contains("X-Amz-SignedHeaders=content-type%3Bhost")
            .doesNotContain("acl");
        assertThat(res.headers()).containsExactly(java.util.Map.entry("Content-Type", "image/jpeg"));
    }

    @Test
    void presignPhotoAcceptsOnlyJpeg() {
        assertThatThrownBy(() -> service.presignPhoto(DOC_ID, ROW_ID, "image/png"))
            .isInstanceOf(VykupValidationException.class);
    }

    @Test
    void presignSignatureKeyAndPngOnly() {
        when(documents.requireDraft(DOC_ID)).thenReturn(draft());
        assertThat(service.presignSignature(DOC_ID, SignatureType.CASH_RECEIPT, "image/png").key())
            .isEqualTo("P27001_signature_cash.png");
        assertThatThrownBy(() -> service.presignSignature(DOC_ID, SignatureType.SELLER, "image/jpeg"))
            .isInstanceOf(VykupValidationException.class);
    }

    @Test
    void presignGetOnlyForArchiveKeys() {
        assertThat(service.presignGet("P27001_signature_seller.png").url())
            .startsWith("https://antik-vykup-archiv.s3.eu-central-1.amazonaws.com/P27001_signature_seller.png?")
            .contains("X-Amz-Expires=300");
        assertThatThrownBy(() -> service.presignGet("1735000000123.jpg")).isInstanceOf(VykupValidationException.class);
        assertThatThrownBy(() -> service.presignGet("../P27001_66574_1.jpg")).isInstanceOf(VykupValidationException.class);
    }

    // ─── Confirm ─────────────────────────────────────────────────────────────

    @Test
    void confirmPhotoRejectsForeignKey() {
        draftWithItem(3);
        assertThatThrownBy(() -> service.confirmPhoto(DOC_ID, ROW_ID, "P27002_66574_1.jpg"))
            .isInstanceOf(VykupValidationException.class).hasMessageContaining("nepatří");
        assertThatThrownBy(() -> service.confirmPhoto(DOC_ID, ROW_ID, "P27001_66575_1.jpg"))
            .isInstanceOf(VykupValidationException.class);
        // n, které server ještě nepřidělil
        assertThatThrownBy(() -> service.confirmPhoto(DOC_ID, ROW_ID, "P27001_66574_4.jpg"))
            .isInstanceOf(VykupValidationException.class);
        verifyNoInteractions(s3);
    }

    @Test
    void confirmPhotoMissingObjectIs400() {
        draftWithItem(1);
        when(s3.headObject(any(HeadObjectRequest.class))).thenThrow(NoSuchKeyException.builder().statusCode(404).build());
        assertThatThrownBy(() -> service.confirmPhoto(DOC_ID, ROW_ID, "P27001_66574_1.jpg"))
            .isInstanceOf(VykupValidationException.class).hasMessage("400 BAD_REQUEST \"Soubor nebyl nahrán\"");
    }

    @Test
    void confirmPhotoChecksContentTypeAndSize() {
        draftWithItem(1);
        head("image/png", 1000);
        assertThatThrownBy(() -> service.confirmPhoto(DOC_ID, ROW_ID, "P27001_66574_1.jpg"))
            .isInstanceOf(VykupValidationException.class).hasMessageContaining("image/jpeg");
        head("image/jpeg", 5_000_001);
        assertThatThrownBy(() -> service.confirmPhoto(DOC_ID, ROW_ID, "P27001_66574_1.jpg"))
            .isInstanceOf(VykupValidationException.class).hasMessageContaining("velký");
    }

    @Test
    void confirmPhotoAddsPhoto() {
        draftWithItem(1);
        head("image/jpeg", 200_000);
        PurchaseItemDAO withPhoto = item(1);
        withPhoto.getPhotos().add(new cz.antik.newsletter.model.vykup.dao.PurchaseItemPhoto("P27001_66574_1.jpg", 1));
        when(mongo.findAndModify(any(Query.class), any(UpdateDefinition.class), any(FindAndModifyOptions.class),
            eq(PurchaseItemDAO.class))).thenReturn(withPhoto);

        assertThat(service.confirmPhoto(DOC_ID, ROW_ID, "P27001_66574_1.jpg").photos())
            .extracting("s3Key").containsExactly("P27001_66574_1.jpg");
    }

    @Test
    void confirmSignatureRejectsKeyOfOtherType() {
        when(documents.requireDraft(DOC_ID)).thenReturn(draft());
        assertThatThrownBy(() -> service.confirmSignature(DOC_ID, SignatureType.SELLER, "P27001_signature_cash.png"))
            .isInstanceOf(VykupValidationException.class);
        verifyNoInteractions(s3);
    }

    @Test
    void confirmSignatureReplacesSameType() {
        PurchaseDocumentDAO d = draft();
        d.getSignatures().add(cz.antik.newsletter.model.vykup.dao.PurchaseSignature.builder()
            .type(SignatureType.SELLER).s3Key("P27001_signature_seller.png").build());
        when(documents.requireDraft(DOC_ID)).thenReturn(d);
        head("image/png", 30_000);
        when(documents.updateDraft(eq(DOC_ID), any())).thenReturn(d);

        service.confirmSignature(DOC_ID, SignatureType.SELLER, "P27001_signature_seller.png");

        var captor = org.mockito.ArgumentCaptor.forClass(org.springframework.data.mongodb.core.query.Update.class);
        verify(documents).updateDraft(eq(DOC_ID), captor.capture());
        var set = (org.bson.Document) captor.getValue().getUpdateObject().get("$set");
        assertThat((java.util.List<?>) set.get("signatures")).hasSize(1);
    }

    // ─── AI ──────────────────────────────────────────────────────────────────

    @Test
    void analyzeRejectsNonPhotoKey() {
        assertThatThrownBy(() -> service.analyzePhoto("P27001_signature_seller.png"))
            .isInstanceOf(VykupValidationException.class);
        verifyNoInteractions(s3, gemini);
    }

    @Test
    void analyzeReturnsGeminiResult() {
        byte[] jpeg = {1, 2, 3};
        when(s3.getObjectAsBytes(any(GetObjectRequest.class)))
            .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), jpeg));
        var analysis = new GeminiService.PhotoAnalysis("Váza", "Skleněná váza.", 1);
        when(gemini.analyzePurchasePhoto(jpeg)).thenReturn(analysis);

        assertThat(service.analyzePhoto("P27001_66574_1.jpg")).isEqualTo(analysis);
        verify(mongo, never()).findAndModify(any(Query.class), any(UpdateDefinition.class),
            any(FindAndModifyOptions.class), eq(PurchaseItemDAO.class));
    }

    @Test
    void geminiFailureIs503() {
        when(s3.getObjectAsBytes(any(GetObjectRequest.class)))
            .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), new byte[]{1}));
        when(gemini.analyzePurchasePhoto(any())).thenThrow(new RuntimeException("quota"));

        assertThatThrownBy(() -> service.analyzePhoto("P27001_66574_1.jpg"))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
