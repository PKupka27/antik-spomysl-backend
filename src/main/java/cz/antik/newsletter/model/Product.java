package cz.antik.newsletter.model;

public class Product {

    private String title;

    private Long price;

    private String linkToProduct;

    private String productImageUrl;

    public Product(String title, Long price, String linkToProduct, String productImageUrl) {
        this.title = title;
        this.price = price;
        this.linkToProduct = linkToProduct;
        this.productImageUrl = productImageUrl;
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
