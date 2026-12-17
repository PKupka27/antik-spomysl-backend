package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLProductDTO {

    private Integer id;

    private Integer pofilId;
    private Integer ident;

    private String title;
    private String description;

    /** Zobrazené EUR = priceCzk / EUR_CZK, nahoru na celé centy. Už není uložená hodnota. */
    private Double price;
    /** Stejná hodnota jako {@link #price} (zobrazené EUR). */
    private Double priceEur;
    private Double priceOriginal;
    /** Hlavní cena v celých Kč (jen pro čtení – klient ji nemění, toDAO ji ignoruje). */
    private Long priceCzk;
    private Integer categoryId;
    private List<Integer> categoryIds;
    private String categoryName;

    private String era;
    private String condition;

    private String imageFrontUrl;
    private String imageBackUrl;

    private String location;
    private String publisher;
    private String photographer;
    private String technique;

    private Boolean isAuction;
    private String auctionEndsAt;
    private Double currentBid;
    private Integer bidCount;

    private Integer stock;
    private Integer discount;
    private Boolean vatIncluded;

    private String adminStatus;
    private String insertedAt;
}
