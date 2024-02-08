package cz.antik.newsletter.model;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class ProductDAO {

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

//     commented because mazbe it overides value coming from api
    @CreatedDate
    @Field("dateCreated")
    private Instant dateCreated;

    @LastModifiedDate
    private Instant lastUpdated;

    private String usernameCreation;

    private String usernameUpdate;

    private ProductPlacement placement;

    private String additionalInfo;

    private Boolean rotateImage;

    public ProductDAO() {
    }

    public ProductDAO(String id, String title, Double price, String linkToProduct, String productImageUrl, String category) {
        this.id = id;
        this.title = title;
        this.price = price;
        this.linkToProduct = linkToProduct;
        this.productImageUrl = productImageUrl;
        this.category = category;
    }

    public ProductDAO(String id, String title, Double price, String linkToProduct, String productImageUrl, List<String> otherImagesUrl, String category,
                      String customId, Dimension dimension, String description, ProductStatus status, String usageStatus, String countryOfOrigin,
                      List<String> categories, List<String> subcategories, Instant dateCreated, Instant lastUpdated, String usernameCreation,
                      String usernameUpdate) {
        this.id = id;
        this.title = title;
        this.price = price;
        this.linkToProduct = linkToProduct;
        this.productImageUrl = productImageUrl;
        this.otherImagesUrl = otherImagesUrl;
        this.category = category;
        this.customId = customId;
        this.dimension = dimension;
        this.description = description;
        this.status = status;
        this.usageStatus = usageStatus;
        this.countryOfOrigin = countryOfOrigin;
        this.categories = categories;
        this.subcategories = subcategories;
        this.usernameCreation = usernameCreation;
        this.usernameUpdate = usernameUpdate;
        this.dateCreated = dateCreated;
        this.lastUpdated = lastUpdated;
    }

    public ProductDAO(String id, String title, Double price, String linkToProduct, String productImageUrl, List<String> otherImagesUrl, String category,
                      String customId, Dimension dimension, String description, ProductStatus status, String usageStatus, String countryOfOrigin,
                      List<String> categories, List<String> subcategories, Instant dateCreated, Instant lastUpdated, String usernameCreation,
                      String usernameUpdate,
                      ProductPlacement placement,
                      String additionalInfo) {
        this.id = id;
        this.title = title;
        this.price = price;
        this.linkToProduct = linkToProduct;
        this.productImageUrl = productImageUrl;
        this.otherImagesUrl = otherImagesUrl;
        this.category = category;
        this.customId = customId;
        this.dimension = dimension;
        this.description = description;
        this.status = status;
        this.usageStatus = usageStatus;
        this.countryOfOrigin = countryOfOrigin;
        this.categories = categories;
        this.subcategories = subcategories;
        this.dateCreated = dateCreated;
        this.lastUpdated = lastUpdated;
        this.usernameCreation = usernameCreation;
        this.usernameUpdate = usernameUpdate;
        this.placement = placement;
        this.additionalInfo = additionalInfo;
    }

    public ProductDAO(String id, String title, Double price, String linkToProduct, String productImageUrl, List<String> otherImagesUrl, String category,
                      String customId, Dimension dimension, String description, ProductStatus status, String usageStatus, String countryOfOrigin,
                      List<String> categories, List<String> subcategories, Instant dateCreated, Instant lastUpdated, String usernameCreation,
                      String usernameUpdate,
                      ProductPlacement placement, String additionalInfo, Boolean rotateImage) {
        this.id = id;
        this.title = title;
        this.price = price;
        this.linkToProduct = linkToProduct;
        this.productImageUrl = productImageUrl;
        this.otherImagesUrl = otherImagesUrl;
        this.category = category;
        this.customId = customId;
        this.dimension = dimension;
        this.description = description;
        this.status = status;
        this.usageStatus = usageStatus;
        this.countryOfOrigin = countryOfOrigin;
        this.categories = categories;
        this.subcategories = subcategories;
        this.dateCreated = dateCreated;
        this.lastUpdated = lastUpdated;
        this.usernameCreation = usernameCreation;
        this.usernameUpdate = usernameUpdate;
        this.placement = placement;
        this.additionalInfo = additionalInfo;
        this.rotateImage = rotateImage;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public String getLinkToProduct() {
        return linkToProduct;
    }

    public void setLinkToProduct(String linkToProduct) {
        this.linkToProduct = linkToProduct;
    }

    public String getProductImageUrl() {
        return productImageUrl;
    }

    public void setProductImageUrl(String productImageUrl) {
        this.productImageUrl = productImageUrl;
    }

    public List<String> getOtherImagesUrl() {
        return otherImagesUrl;
    }

    public void setOtherImagesUrl(List<String> otherImagesUrl) {
        this.otherImagesUrl = otherImagesUrl;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getCustomId() {
        return customId;
    }

    public void setCustomId(String customId) {
        this.customId = customId;
    }

    public Dimension getDimension() {
        return dimension;
    }

    public void setDimension(Dimension dimension) {
        this.dimension = dimension;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public void setStatus(ProductStatus status) {
        this.status = status;
    }

    public String getUsageStatus() {
        return usageStatus;
    }

    public void setUsageStatus(String usageStatus) {
        this.usageStatus = usageStatus;
    }

    public String getCountryOfOrigin() {
        return countryOfOrigin;
    }

    public void setCountryOfOrigin(String countryOfOrigin) {
        this.countryOfOrigin = countryOfOrigin;
    }

    public List<String> getCategories() {
        return categories;
    }

    public void setCategories(List<String> categories) {
        this.categories = categories;
    }

    public List<String> getSubcategories() {
        return subcategories;
    }

    public void setSubcategories(List<String> subcategories) {
        this.subcategories = subcategories;
    }

    public String getUsernameCreation() {
        return usernameCreation;
    }

    public void setUsernameCreation(String usernameCreation) {
        this.usernameCreation = usernameCreation;
    }

    public String getUsernameUpdate() {
        return usernameUpdate;
    }

    public void setUsernameUpdate(String usernameUpdate) {
        this.usernameUpdate = usernameUpdate;
    }

    public Instant getDateCreated() {
        return dateCreated;
    }

    public void setDateCreated(Instant dateCreated) {
        this.dateCreated = dateCreated;
    }

    public Instant getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(Instant lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public ProductPlacement getPlacement() {
        return placement;
    }

    public void setPlacement(ProductPlacement placement) {
        this.placement = placement;
    }

    public String getAdditionalInfo() {
        return additionalInfo;
    }

    public void setAdditionalInfo(String additionalInfo) {
        this.additionalInfo = additionalInfo;
    }

    public Boolean getRotateImage() {
        return rotateImage;
    }

    public void setRotateImage(Boolean rotateImage) {
        this.rotateImage = rotateImage;
    }
}
