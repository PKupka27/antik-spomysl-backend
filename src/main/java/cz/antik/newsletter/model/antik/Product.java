package cz.antik.newsletter.model.antik;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.common.Dimension;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Product {
    private String id;
    private String title;
    private String titleEn;
    private String titleDe;
    private String titleFr;
    private String rentalSection;
    private String rentalPlacement;
    private String rentalPlacementId;
    private Double price;
    private Double bail;
    private Double bailEur;
    private int numberOfPieces;
    private int quantityToBook;
    private int bookedQuantity;
    private int soldQuantity;
    private int numberOfSoldPieces;
    private Double discountedPrice;
    private Long lastDiscountValue;
    private Double priceEur;
    private String linkToProduct;
    private String productImageUrl;
    private List<String> otherImagesUrl;
    private String category;
    private String customId;
    private Dimension dimension;
    private Dimension innerDimension;
    private String description;
    private String descriptionEn;
    private String descriptionDe;
    private String descriptionFr;
    private ProductStatus status;
    private String usageStatus;
    private String countryOfOrigin;
    private List<String> categories = new ArrayList<>();
    private List<String> subcategories = new ArrayList<>();
    private Instant dateCreated;
    private Instant lastUpdated;
    private Instant publicated;
    private String usernameCreation;
    private String usernameUpdate;
    private ProductPlacement placement;
    private String additionalInfo;
    private String additionalInfoEn;
    private String additionalInfoDe;
    private String additionalInfoFr;
    private List<String> keywords;

    // --- SEO (fáze B); keywords výše zůstávají štítky pro web a filtry ---
    private String seoTitle;
    private String seoTitleEn;
    private String seoTitleDe;
    private String seoTitleFr;
    private String seoDescription;
    private String seoDescriptionEn;
    private String seoDescriptionDe;
    private String seoDescriptionFr;
    private List<String> seoKeywords;
    private List<String> seoKeywordsEn;
    private List<String> seoKeywordsDe;
    private List<String> seoKeywordsFr;
    private String aiSummary;
    private String aiSummaryEn;
    private String aiSummaryDe;
    private String aiSummaryFr;
    private List<SeoFaqItem> seoFaq;
    private List<SeoFaqItem> seoFaqEn;
    private List<SeoFaqItem> seoFaqDe;
    private List<SeoFaqItem> seoFaqFr;
    private SeoAttributes seoAttributes;
    private SeoAttributes seoAttributesEn;
    private SeoAttributes seoAttributesDe;
    private SeoAttributes seoAttributesFr;
    private Map<String, String> imageAlts;
    private Map<String, String> imageAltsEn;
    private Map<String, String> imageAltsDe;
    private Map<String, String> imageAltsFr;
    private SeoSource seoSource;
    private Instant seoUpdatedAt;
    /** Kdy job naposledy přeložil česká SEO pole do en/de/fr; řídí server. */
    private Instant seoTranslatedAt;
    /** Původ překladu per jazyk (klíče en/de/fr); řídí server. */
    private Map<String, SeoTranslationSource> seoTranslationSource;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }

        Product product = (Product) o;

        if (!getId().equals(product.getId())) {
            return false;
        }
        return getCustomId().equals(product.getCustomId());
    }

    @Override
    public int hashCode() {
        int result = getId().hashCode();
        result = 31 * result + getCustomId().hashCode();
        return result;
    }
}