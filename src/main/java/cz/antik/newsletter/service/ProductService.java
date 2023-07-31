package cz.antik.newsletter.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import java.util.List;
import java.util.Map;


public interface ProductService {

    List<Product> getNewProducts();

    List<Product> addNewProducts(List<Product> products);

    List<Product> findProductByCategory(String category);

    Product findByCustomId(String customId);
    ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size);

    List<Product> getNewestProducts();

    List<Product> getSimilarProducts(String category);
    List<Product> getProductForNews();
    List<Product> getProductForNewsByCategory(String category);


}
