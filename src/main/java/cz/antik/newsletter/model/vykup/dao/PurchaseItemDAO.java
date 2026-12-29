package cz.antik.newsletter.model.vykup.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Řádek příjemky. Víc kusů za jednu cenu = 1 řádek a 1 ID.
 * Odebrání z konceptu je měkké (deletedAt), ID se nikdy znovu nepoužije.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "purchase_items")
public class PurchaseItemDAO {

    @Id
    private String id;

    @Indexed(unique = true)
    private int itemId;

    /** String.format("%05d", itemId), např. "66574". */
    private String itemCode;

    @Indexed
    private String documentId;

    private String documentNumber;

    private String name;
    private String description;
    private Integer quantity;
    /** Výkupní cena za celý řádek v celých Kč. */
    private Long price;
    private ItemMode mode;
    /** Jen pro UNOPENED_BOX: "cca X ks". */
    private Integer approxQuantity;

    @Builder.Default
    private List<PurchaseItemPhoto> photos = new ArrayList<>();

    /** Nejvyšší přidělené pořadí fotky (zvyšuje se při presign) – po smazání fotky se n neopakuje. */
    private int lastPhotoOrder;

    private boolean aiSuggested;

    private Instant createdAt;
    private Instant updatedAt;

    /** Měkké odebrání řádku z konceptu. */
    private Instant deletedAt;
    private String deletedBy;
}
