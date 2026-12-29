package cz.antik.newsletter.model.vykup.dto;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import cz.antik.newsletter.model.vykup.dao.ItemMode;
import cz.antik.newsletter.model.vykup.dao.PurchaseItemDAO;
import cz.antik.newsletter.model.vykup.dao.PurchaseItemPhoto;

public record PurchaseItemDTO(
    String id,
    int itemId,
    String itemCode,
    String documentId,
    String documentNumber,
    String name,
    String description,
    Integer quantity,
    Long price,
    ItemMode mode,
    Integer approxQuantity,
    List<PurchaseItemPhoto> photos,
    boolean aiSuggested,
    Instant createdAt,
    Instant updatedAt
) {
    public static PurchaseItemDTO from(PurchaseItemDAO d) {
        List<PurchaseItemPhoto> photos = d.getPhotos() == null ? List.of()
            : d.getPhotos().stream().sorted(Comparator.comparingInt(PurchaseItemPhoto::getOrder)).toList();
        return new PurchaseItemDTO(d.getId(), d.getItemId(), d.getItemCode(), d.getDocumentId(),
            d.getDocumentNumber(), d.getName(), d.getDescription(), d.getQuantity(), d.getPrice(),
            d.getMode(), d.getApproxQuantity(), photos, d.isAiSuggested(), d.getCreatedAt(), d.getUpdatedAt());
    }
}
