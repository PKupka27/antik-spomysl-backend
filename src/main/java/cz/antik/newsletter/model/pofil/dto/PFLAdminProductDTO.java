package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Pofil produkt pro admin (výpis všech stavů, detail, editace). Na rozdíl od veřejného
 * {@link PFLProductDTO} obsahuje {@code location}, stav prodeje/rezervace a aktivní objednávky.
 * Fotky ({@code imageFrontUrl}/{@code imageBackUrl}) jsou jen pro čtení.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminProductDTO {

    private Integer pofilId;
    private Integer ident;

    private String title;
    /** Ve výpisu null (projekce), v detailu/PATCH vyplněné. */
    private String description;

    /** Hlavní cena v celých Kč. */
    private Long priceCzk;
    /** Zobrazené EUR = priceCzk / kurz pro zákazníky, nahoru na celé centy. */
    private Double priceEur;

    private Integer categoryId;
    private String categoryName;
    private List<Integer> categoryIds;
    /** Vedlejší kategorie („listy“ v categoryIds kromě categoryId); jen detail/PATCH, ve výpisu null. */
    private List<PFLAdminCategoryRefDTO> extraCategories;

    private String era;
    private String condition;
    private String location;
    private String publisher;
    private String photographer;
    private String technique;

    private String imageFrontUrl;
    private String imageBackUrl;

    private Boolean isAuction;
    private String auctionEndsAt;

    private Integer stock;
    private Integer discount;
    private Boolean vatIncluded;

    private String adminStatus;
    /** Epoch sekundy jako String. */
    private String soldAt;
    private String soldOrderNumber;
    private List<String> reservedOrders;
    /** Epoch sekundy jako String. */
    private String insertedAt;

    /** Čísla aktivních objednávek s tímto produktem; jen detail/PATCH, ve výpisu null. */
    private List<String> activeOrderNumbers;
}
