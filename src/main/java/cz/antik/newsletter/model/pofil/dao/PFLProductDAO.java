package cz.antik.newsletter.model.pofil.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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

    private Double price;
    private Integer categoryId;
    private List<Integer> categoryIds;

    private String era;
    private String condition;

    private String imageFrontUrl;
    private String imageBackUrl;

    private String publisher;
    private String photographer;
    private String technique;

    private Boolean isAuction;
    private Long auctionStartsAt;
    private Long auctionEndsAt;
    private Double auctionCurrentBid;
    private Integer auctionBidCount;

    private Integer stock;
    private Integer discount;

    private String adminStatus;
    private Long soldAt;
    private String soldOrderNumber;
    /** Set atomically during reservation; cleared when order is cancelled or reservation rolled back. */
    private String reservedOrderNumber;
    private Long insertedAt;
}
