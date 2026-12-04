package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Field;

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
@AllArgsConstructor
@NoArgsConstructor
public class ProductDAO {

    @Id
    private String id;

    @TextIndexed
    private String title;
    private String titleEn;
    private String titleDe;
    private String titleFr;

    private int numberOfPieces;
    private int quantityToBook;
    private int bookedQuantity;
    private int soldQuantity;
    private int numberOfSoldPieces;
    private String rentalSection;
    private String rentalPlacement;
    private Double price;
    private Double discountedPrice;
    // kauce for Rental
    private Double bail;
    private Long lastDiscountValue;
    private String linkToProduct;
    private String productImageUrl;
    private List<String> otherImagesUrl;
    private String category;

    @TextIndexed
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

    @CreatedDate
    @Field("dateCreated")
    private Instant dateCreated;

    @LastModifiedDate
    private Instant lastUpdated;
    private Instant publicated;

    @CreatedBy
    private String usernameCreation;

    @LastModifiedBy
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
    private List<ImageAlt> imageAlts;
    private List<ImageAlt> imageAltsEn;
    private List<ImageAlt> imageAltsDe;
    private List<ImageAlt> imageAltsFr;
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

        ProductDAO that = (ProductDAO) o;

        if (getId() != null ? !getId().equals(that.getId()) : that.getId() != null) {
            return false;
        }
        if (getTitle() != null ? !getTitle().equals(that.getTitle()) : that.getTitle() != null) {
            return false;
        }
        if (getCategory() != null ? !getCategory().equals(that.getCategory()) : that.getCategory() != null) {
            return false;
        }
        return getCustomId() != null ? getCustomId().equals(that.getCustomId()) : that.getCustomId() == null;
    }

    @Override
    public int hashCode() {
        int result = getId() != null ? getId().hashCode() : 0;
        result = 31 * result + (getTitle() != null ? getTitle().hashCode() : 0);
        result = 31 * result + (getCategory() != null ? getCategory().hashCode() : 0);
        result = 31 * result + (getCustomId() != null ? getCustomId().hashCode() : 0);
        return result;
    }

    @Override
    public String toString() {
        return id;
    }
}