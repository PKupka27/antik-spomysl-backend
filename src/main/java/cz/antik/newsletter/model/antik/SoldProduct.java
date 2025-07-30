package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.TextIndexed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.common.Dimension;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SoldProduct {
    @Id
    private String id;

    @TextIndexed
    private String title;

    private Double price;

    private String linkToProduct;

    private String productImageUrl;

    private List<String> otherImagesUrl;

    private String category;

    @TextIndexed
    private String customId;

    private Dimension dimension;

    private String description;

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

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }

        SoldProduct that = (SoldProduct) o;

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
}