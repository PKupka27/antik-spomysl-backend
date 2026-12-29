package cz.antik.newsletter.model.vykup.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Příjemka výkupu. Upravovat lze jen ve stavu DRAFT; nic se fyzicky nemaže. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "purchase_documents")
@CompoundIndex(def = "{'year': 1, 'status': 1, 'createdAt': -1}")
public class PurchaseDocumentDAO {

    @Id
    private String id;

    /** Např. "P27001". */
    @Indexed(unique = true)
    private String number;

    private int year;

    private PurchaseStatus status;

    private PurchaseSeller seller;

    private VatMode vatMode;

    private PurchasePayment payment;

    @Builder.Default
    private List<PurchaseSignature> signatures = new ArrayList<>();

    /** Jen pole – mazací úloha údajů prodávajícího není součástí 1. fáze. */
    private Instant sellerDataDeleteAfter;

    private String createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant completedAt;
    private Instant cancelledAt;
    private String cancelledBy;
    private String cancelReason;
}
