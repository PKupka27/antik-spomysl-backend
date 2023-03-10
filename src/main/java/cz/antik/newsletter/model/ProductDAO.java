package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;

public class ProductDAO {
    @Id
    private String id;
    private String title;

    private Long price;

    private String linkToProduct;

    private String productImageUrl;

    public ProductDAO(String title, Long price, String linkToProduct, String productImageUrl) {
        this.title = title;
        this.price = price;
        this.linkToProduct = linkToProduct;
        this.productImageUrl = productImageUrl;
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

    public Long getPrice() {
        return price;
    }

    public void setPrice(Long price) {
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
}
