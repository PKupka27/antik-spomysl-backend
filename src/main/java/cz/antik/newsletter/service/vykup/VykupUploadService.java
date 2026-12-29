package cz.antik.newsletter.service.vykup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import cz.antik.newsletter.configuration.AppVykupProperties;
import cz.antik.newsletter.configuration.VykupS3Config;
import cz.antik.newsletter.model.vykup.dao.PurchaseDocumentDAO;
import cz.antik.newsletter.model.vykup.dao.PurchaseItemDAO;
import cz.antik.newsletter.model.vykup.dao.PurchaseItemPhoto;
import cz.antik.newsletter.model.vykup.dao.PurchaseSignature;
import cz.antik.newsletter.model.vykup.dao.SignatureType;
import cz.antik.newsletter.model.vykup.dto.FileUrlResponse;
import cz.antik.newsletter.model.vykup.dto.PurchaseDocumentDTO;
import cz.antik.newsletter.model.vykup.dto.PurchaseItemDTO;
import cz.antik.newsletter.model.vykup.dto.VykupPresignResponse;
import cz.antik.newsletter.service.GeminiService;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Fotky položek a podpisy v privátním S3 archivu výkupů: presigned PUT, potvrzení (HeadObject),
 * presigned GET pro zobrazení a načtení fotky pro AI. Klíče generuje vždy server.
 */
@Service
public class VykupUploadService {

    private static final Logger log = LoggerFactory.getLogger(VykupUploadService.class);

    private final S3Presigner presigner;
    private final S3Client s3;
    private final AppVykupProperties props;
    private final VykupDocumentService documentService;
    private final MongoTemplate mongoTemplate;
    private final GeminiService geminiService;
    private final Clock clock;

    public VykupUploadService(@Qualifier(VykupS3Config.PRESIGNER) S3Presigner presigner,
                              @Qualifier(VykupS3Config.CLIENT) S3Client s3,
                              AppVykupProperties props,
                              VykupDocumentService documentService,
                              MongoTemplate mongoTemplate,
                              GeminiService geminiService,
                              Clock clock) {
        this.presigner = presigner;
        this.s3 = s3;
        this.props = props;
        this.documentService = documentService;
        this.mongoTemplate = mongoTemplate;
        this.geminiService = geminiService;
        this.clock = clock;
    }

    // ─── Fotky položek ───────────────────────────────────────────────────────

    /** Přidělí další pořadí n (atomicky, n se nikdy neopakuje) a vydá presigned PUT. */
    public VykupPresignResponse presignPhoto(String documentId, String itemRowId, String contentType) {
        requireContentType(contentType, VykupKeys.JPEG, "Fotka musí být image/jpeg");
        PurchaseDocumentDAO doc = documentService.requireDraft(documentId);
        documentService.requireItem(documentId, itemRowId);
        PurchaseItemDAO item = mongoTemplate.findAndModify(
            activeItemQuery(documentId, itemRowId),
            new Update().inc("lastPhotoOrder", 1),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseItemDAO.class);
        if (item == null) {
            throw new VykupNotFoundException("Položka nenalezena");
        }
        String key = VykupKeys.photoKey(doc.getNumber(), item.getItemCode(), item.getLastPhotoOrder());
        return presignPut(key, VykupKeys.JPEG);
    }

    public PurchaseItemDTO confirmPhoto(String documentId, String itemRowId, String s3Key) {
        PurchaseDocumentDAO doc = documentService.requireDraft(documentId);
        PurchaseItemDAO item = documentService.requireItem(documentId, itemRowId);
        OptionalInt n = VykupKeys.photoOrderFor(s3Key, doc.getNumber(), item.getItemCode());
        if (n.isEmpty() || n.getAsInt() > item.getLastPhotoOrder()) {
            throw new VykupValidationException("Klíč nepatří k této položce příjemky");
        }
        if (item.getPhotos() != null && item.getPhotos().stream().anyMatch(p -> s3Key.equals(p.getS3Key()))) {
            return PurchaseItemDTO.from(item); // už potvrzeno – idempotentní
        }
        verifyUploaded(s3Key, VykupKeys.JPEG);
        PurchaseItemDAO updated = mongoTemplate.findAndModify(
            activeItemQuery(documentId, itemRowId).addCriteria(where("photos.s3Key").ne(s3Key)),
            new Update().push("photos", new PurchaseItemPhoto(s3Key, n.getAsInt()))
                        .set("updatedAt", Instant.now(clock)),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseItemDAO.class);
        return PurchaseItemDTO.from(updated != null ? updated : documentService.requireItem(documentId, itemRowId));
    }

    /** Odebere fotku se zadaným pořadím ze seznamu položky; objekt v S3 zůstává. */
    public PurchaseItemDTO removePhoto(String documentId, String itemRowId, int order) {
        documentService.requireDraft(documentId);
        PurchaseItemDAO item = documentService.requireItem(documentId, itemRowId);
        if (item.getPhotos() == null || item.getPhotos().stream().noneMatch(p -> p.getOrder() == order)) {
            throw new VykupNotFoundException("Fotka nenalezena");
        }
        PurchaseItemDAO updated = mongoTemplate.findAndModify(
            activeItemQuery(documentId, itemRowId),
            new Update().pull("photos", new org.bson.Document("order", order))
                        .set("updatedAt", Instant.now(clock)),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseItemDAO.class);
        if (updated == null) {
            throw new VykupNotFoundException("Položka nenalezena");
        }
        return PurchaseItemDTO.from(updated);
    }

    // ─── Podpisy ─────────────────────────────────────────────────────────────

    public VykupPresignResponse presignSignature(String documentId, SignatureType type, String contentType) {
        if (type == null) {
            throw new VykupValidationException("Chybí typ podpisu (SELLER nebo CASH_RECEIPT)");
        }
        requireContentType(contentType, VykupKeys.PNG, "Podpis musí být image/png");
        PurchaseDocumentDAO doc = documentService.requireDraft(documentId);
        return presignPut(VykupKeys.signatureKey(doc.getNumber(), type), VykupKeys.PNG);
    }

    /** Ověří nahrání a uloží / nahradí podpis daného typu. */
    public PurchaseDocumentDTO confirmSignature(String documentId, SignatureType type, String s3Key) {
        if (type == null) {
            throw new VykupValidationException("Chybí typ podpisu (SELLER nebo CASH_RECEIPT)");
        }
        PurchaseDocumentDAO doc = documentService.requireDraft(documentId);
        if (!VykupKeys.isSignatureKeyFor(s3Key, doc.getNumber(), type)) {
            throw new VykupValidationException("Klíč nepatří k tomuto podpisu příjemky");
        }
        verifyUploaded(s3Key, VykupKeys.PNG);
        List<PurchaseSignature> signatures = new ArrayList<>(
            doc.getSignatures() == null ? List.of() : doc.getSignatures());
        signatures.removeIf(s -> s.getType() == type);
        signatures.add(PurchaseSignature.builder()
            .type(type)
            .s3Key(s3Key)
            .signedAt(Instant.now(clock))
            .signedBy(VykupDocumentService.currentUser())
            .build());
        return documentService.withItems(documentService.updateDraft(documentId, new Update().set("signatures", signatures)));
    }

    // ─── Zobrazení a AI ──────────────────────────────────────────────────────

    public FileUrlResponse presignGet(String key) {
        if (!VykupKeys.isArchiveKey(key)) {
            throw new VykupValidationException("Neplatný klíč souboru výkupu");
        }
        var presigned = presigner.presignGetObject(p -> p
            .signatureDuration(Duration.ofMinutes(props.presignMinutes()))
            .getObjectRequest(g -> g.bucket(props.photoBucket()).key(key)));
        return new FileUrlResponse(presigned.url().toString());
    }

    /** Návrh názvu, popisu a počtu kusů z fotky. Výsledek se neukládá (uloží se až přes PUT položky). */
    public GeminiService.PhotoAnalysis analyzePhoto(String s3Key) {
        if (!VykupKeys.isPhotoKey(s3Key)) {
            throw new VykupValidationException("Neplatný klíč fotky výkupu");
        }
        byte[] jpeg;
        try {
            jpeg = s3.getObjectAsBytes(GetObjectRequest.builder().bucket(props.photoBucket()).key(s3Key).build()).asByteArray();
        } catch (NoSuchKeyException e) {
            throw new VykupValidationException("Soubor nebyl nahrán");
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new VykupValidationException("Soubor nebyl nahrán");
            }
            throw e;
        }
        try {
            return geminiService.analyzePurchasePhoto(jpeg);
        } catch (RuntimeException e) {
            log.warn("Gemini analýza fotky {} selhala: {}", s3Key, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "AI analýza fotky teď není dostupná, vyplňte údaje ručně");
        }
    }

    // ─── Interní ─────────────────────────────────────────────────────────────

    private VykupPresignResponse presignPut(String key, String contentType) {
        var presigned = presigner.presignPutObject(p -> p
            .signatureDuration(Duration.ofMinutes(props.presignMinutes()))
            .putObjectRequest(put -> put.bucket(props.photoBucket()).key(key).contentType(contentType)));
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", contentType);
        return new VykupPresignResponse(presigned.url().toString(), key, headers);
    }

    private void verifyUploaded(String key, String expectedContentType) {
        HeadObjectResponse head;
        try {
            head = s3.headObject(HeadObjectRequest.builder().bucket(props.photoBucket()).key(key).build());
        } catch (NoSuchKeyException e) {
            throw new VykupValidationException("Soubor nebyl nahrán");
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new VykupValidationException("Soubor nebyl nahrán");
            }
            throw e;
        }
        if (!expectedContentType.equals(head.contentType())) {
            throw new VykupValidationException(
                "Nahraný soubor má typ " + head.contentType() + ", očekáván " + expectedContentType);
        }
        Long size = head.contentLength();
        if (size == null || size > props.maxPhotoBytes()) {
            throw new VykupValidationException(
                "Soubor je příliš velký (max. " + props.maxPhotoBytes() + " B)");
        }
    }

    private static void requireContentType(String actual, String expected, String message) {
        if (!expected.equals(actual)) {
            throw new VykupValidationException(message);
        }
    }

    private static Query activeItemQuery(String documentId, String itemRowId) {
        return query(where("_id").is(itemRowId).and("documentId").is(documentId).and("deletedAt").is(null));
    }
}
