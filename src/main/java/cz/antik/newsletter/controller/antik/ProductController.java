package cz.antik.newsletter.controller.antik;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;
import cz.antik.newsletter.model.payload.response.CustomIdResponse;
import cz.antik.newsletter.model.payload.request.DiscountProductsRequest;
import cz.antik.newsletter.service.antik.ProductService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController extends BaseController {

    private final ProductService productService;

    @PostMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterProducts(
        @RequestBody ProductFilterRequest filter,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "12") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Sort sort = buildSort(filter);

        Page<Product> result = productService.search(filter, pageable, sort);

        return ResponseEntity.ok(buildPagedResponse(result));
    }


    @PostMapping
    public List<Product> addNewProducts(@RequestBody List<Product> products) {
        return productService.addNewProducts(products);
    }

    @PostMapping("/new")
    public Product addNewProduct(@RequestBody Product product) {
        return productService.saveProduct(product);
    }

    @PutMapping("/{id}")
    public Product editProduct(@RequestBody Product product, @PathVariable String id) {
        return productService.saveProduct(product);
    }

    @PutMapping()
    public List<Product> editProducts(@RequestBody List<Product> products) {
        return productService.saveProducts(products);
    }

    @PatchMapping()
    public void destroyProducts(@RequestBody List<Product> products) {
        productService.deleteProducts(products);
    }

    @GetMapping("/{customId}")
    public Product getProductByCustomId(@PathVariable String customId) {
        return productService.findByCustomId(customId);
    }

    @GetMapping("/id/{id}")
    public Product getProductById(@PathVariable String id) {
        return productService.findById(id);
    }

    @GetMapping("/custom-id")
    public ResponseEntity<CustomIdResponse> getProductByCustomId() {
        return ResponseEntity.ok(productService.getLastCustomId());
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getByFilter(
        @RequestParam(value = "searchedValue", required = false) String searchedValue,
        @RequestParam(value = "searchType", required = false) String searchType,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "3") int size,
        @RequestParam(defaultValue = "false") boolean fromAdmin) {
        return productService.getFilteredPageableProducts(searchedValue, searchType, page, size, fromAdmin);
    }

    @GetMapping("/new")
    public List<Product> getNewestProducts() {
        return productService.getNewestProducts();
    }

    @GetMapping("/similar/{category}/{customId}")
    public List<Product> getSimilarProduct(@PathVariable String category, @PathVariable String customId) {
        return productService.getSimilarProducts(category,customId);
    }

    @PutMapping("/discount")
    public List<Product> updateProducts(@RequestBody DiscountProductsRequest request) {
        return productService.discountProducts(request);
    }

    private Sort buildSort(ProductFilterRequest filter) {
        if (filter.getSortFields() == null || filter.getSortFields().isEmpty()) {
            return Sort.by(Sort.Order.desc("publicated")); // default sort
        }

        List<Sort.Order> orders = new ArrayList<>();
        for (int i = 0; i < filter.getSortFields().size(); i++) {
            String field = filter.getSortFields().get(i);
            String dir = (filter.getSortDirections() != null && i < filter.getSortDirections().size())
                         ? filter.getSortDirections().get(i)
                         : "desc";
            orders.add("asc".equalsIgnoreCase(dir)
                       ? Sort.Order.asc(field)
                       : Sort.Order.desc(field));
        }
        return Sort.by(orders);
    }

    /** Builds consistent JSON response for pageable data */
    private Map<String, Object> buildPagedResponse(Page<Product> result) {
        Map<String, Object> response = new HashMap<>();
        response.put("products", result.getContent());
        response.put("currentPage", result.getNumber());
        response.put("totalItems", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());
        return response;
    }
}