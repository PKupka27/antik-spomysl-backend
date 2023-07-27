package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.service.ProductService;

@RestController
@RequestMapping("/products")
@CrossOrigin(origins = {"http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/", "http://localhost:4200/"})
public class ProductController {

    @Autowired
    ProductService productService;

    @PostMapping
    public List<Product> addNewProducts(@RequestBody List<Product> products) {
        return productService.addNewProducts(products);
    }


    //    @DeleteMapping("/products")
//    public void deleteAllProducts() {
//        productRepository.deleteAll();
//    }

//    @GetMapping("/products")
//    public List<ProductDAO> getAllProducts() {
//        return productRepository.findAll();
//    }

    @GetMapping("/{customId}")
    public Product getByCustomId(@PathVariable String customId) {
        return productService.findByCustomId(customId);
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getByCustomIdOrTitle(
        @RequestParam (value = "searchedValue", required = false) String searchedValue,
        @RequestParam (value = "searchType", required = false) String searchType,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "3") int size) {
        return productService.getFilteredPageableProducts(searchedValue, searchType, page, size);
    }

    @GetMapping("/sample")
    public void createSampleData() {
        productService.createSampleData();
    }

    @GetMapping("/new")
    public List<Product> getNewestProducts() {
        return productService.getNewestProducts();
    }

    @GetMapping("/similar/{category}")
    public List<Product> getSimilarProduct(@PathVariable String category) {
        return productService.getSimilarProducts(category);
    }

}
