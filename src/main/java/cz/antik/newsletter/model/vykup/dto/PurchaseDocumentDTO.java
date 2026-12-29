package cz.antik.newsletter.model.vykup.dto;

import java.time.Instant;
import java.util.List;

import cz.antik.newsletter.model.vykup.dao.PurchaseDocumentDAO;
import cz.antik.newsletter.model.vykup.dao.PurchasePayment;
import cz.antik.newsletter.model.vykup.dao.PurchaseSeller;
import cz.antik.newsletter.model.vykup.dao.PurchaseSignature;
import cz.antik.newsletter.model.vykup.dao.PurchaseStatus;
import cz.antik.newsletter.model.vykup.dao.VatMode;

/** Příjemka; items je vyplněné jen v detailu (ve výpisu null). */
public record PurchaseDocumentDTO(
    String id,
    String number,
    int year,
    PurchaseStatus status,
    PurchaseSeller seller,
    VatMode vatMode,
    PurchasePayment payment,
    List<PurchaseSignature> signatures,
    Instant sellerDataDeleteAfter,
    String createdBy,
    Instant createdAt,
    Instant updatedAt,
    Instant completedAt,
    Instant cancelledAt,
    String cancelledBy,
    String cancelReason,
    List<PurchaseItemDTO> items
) {
    public static PurchaseDocumentDTO from(PurchaseDocumentDAO d, List<PurchaseItemDTO> items) {
        return new PurchaseDocumentDTO(d.getId(), d.getNumber(), d.getYear(), d.getStatus(), d.getSeller(),
            d.getVatMode(), d.getPayment(), d.getSignatures() == null ? List.of() : d.getSignatures(),
            d.getSellerDataDeleteAfter(), d.getCreatedBy(), d.getCreatedAt(), d.getUpdatedAt(),
            d.getCompletedAt(), d.getCancelledAt(), d.getCancelledBy(), d.getCancelReason(), items);
    }
}
