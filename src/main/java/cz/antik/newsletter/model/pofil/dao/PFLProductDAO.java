package cz.antik.newsletter.model.pofil.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Compound indexes for catalogue sort queries. Names and key definitions MUST match the indexes
 * already present in Atlas (created 2026-11-10) — a name mismatch with identical keys causes
 * IndexOptionsConflict on startup. Each index covers (optional categoryIds +) adminStatus as the
 * leading equality field, followed by the sort field, so MongoDB can resolve ORDER BY from the
 * index without an in-memory sort (avoids "Sort exceeded memory limit", error 292).
 *
 * <p>When adding a new sort option in PFLProductCustomRepositoryImpl, add the corresponding
 * compound index here — do NOT use allowDiskUse as it would mask slow queries.
 */
@CompoundIndexes({
    // ── no-category sorts ────────────────────────────────────────────────────────
    @CompoundIndex(name = "pfl_sort_status_insertedAt",     def = "{'adminStatus': 1, 'insertedAt': -1}"),
    @CompoundIndex(name = "pfl_sort_status_price",          def = "{'adminStatus': 1, 'price': 1}"),
    @CompoundIndex(name = "pfl_sort_status_title",          def = "{'adminStatus': 1, 'title': 1}"),
    @CompoundIndex(name = "pfl_sort_status_pofilId",        def = "{'adminStatus': 1, 'pofilId': 1}"),
    // ── with-category sorts ──────────────────────────────────────────────────────
    @CompoundIndex(name = "pfl_sort_cat_status_insertedAt", def = "{'categoryIds': 1, 'adminStatus': 1, 'insertedAt': -1}"),
    @CompoundIndex(name = "pfl_sort_cat_status_price",      def = "{'categoryIds': 1, 'adminStatus': 1, 'price': 1}"),
    @CompoundIndex(name = "pfl_sort_cat_status_title",      def = "{'categoryIds': 1, 'adminStatus': 1, 'title': 1}"),
    @CompoundIndex(name = "pfl_sort_cat_status_pofilId",    def = "{'categoryIds': 1, 'adminStatus': 1, 'pofilId': 1}"),
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "pflProducts")
public class PFLProductDAO {

    @Id
    private String id;

    /**
     * WARNING: Adding unique index on pofilId over an existing collection of ~254k documents.
     * Startup will fail if duplicate pofilId values exist in pflProducts. Verify uniqueness
     * before deploying: db.pflProducts.aggregate([{$group:{_id:"$pofilId",c:{$sum:1}}},{$match:{c:{$gt:1}}}])
     */
    @Indexed(unique = true)
    private Integer pofilId;
    private Integer ident;

    private String title;
    private String description;

    /** EUR – legacy, už se nečte (jen fallback pro import bez priceCzk). */
    private Double price;
    /** Hlavní cena v celých Kč. */
    private Long priceCzk;
    private Integer categoryId;
    private List<Integer> categoryIds;

    private String era;
    private String condition;

    private String imageFrontUrl;
    private String imageBackUrl;

    private String publisher;
    private String photographer;
    private String technique;
    /** Lokalita (místo); DB ji u části produktů má – bez pole v DAO by ji save() smazal. */
    private String location;

    private Boolean isAuction;
    private Long auctionStartsAt;
    private Long auctionEndsAt;
    private Double auctionCurrentBid;
    private Integer auctionBidCount;

    private Integer stock;
    private Integer discount;
    /** Whether the price includes VAT. null is treated as false. */
    private Boolean vatIncluded;

    private String adminStatus;
    private Long soldAt;
    private String soldOrderNumber;
    /** Set atomically during reservation; cleared when order is cancelled or reservation rolled back. */
    private String reservedOrderNumber;
    /**
     * List of order numbers that have reserved stock from this product (supports qty > 1 / multiple reservations).
     * Legacy products may have only {@link #reservedOrderNumber} set — both fields are checked during restore.
     */
    private List<String> reservedOrders;
    private Long insertedAt;
}
