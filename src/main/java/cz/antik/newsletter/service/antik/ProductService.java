package cz.antik.newsletter.service.antik;

import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.payload.response.CustomIdResponse;
import cz.antik.newsletter.model.payload.request.DiscountProductsRequest;


public interface ProductService {

    List<Product> addNewProducts(List<Product> products);

    List<Product> findProductByCategory(String category);

    Product findByCustomId(String customId);

    Product findById(String id);

    ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size, boolean fromAdmin);

    List<Product> getNewestProducts();

    List<Product> getSimilarProducts(String category, String customId);

    List<Product> getProductForNews();

    List<Product> getSoldProductsForLastWeek();

    List<Product> getProductForNewsByCategory(String category);

    Product saveProduct(Product product);

    List<Product> saveProducts(List<Product> products);

    void deleteByCustomId(String customId);

    CustomIdResponse getLastCustomId();

    void deleteProducts(List<Product> products);

    void deleteAll();

    void convertSoldProducts();

    List<Product> discountProducts(DiscountProductsRequest request);

    void capitalizeAllProductTitles();

    ProductDAO convertDTOtoEntity(Product product);

    Product convertEntityToDTO(ProductDAO productDAO);
}