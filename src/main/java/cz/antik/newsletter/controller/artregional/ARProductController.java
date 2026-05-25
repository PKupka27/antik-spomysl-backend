package cz.antik.newsletter.controller.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARProductDTO;
import cz.antik.newsletter.service.artregional.ARProductService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/products")
@RequiredArgsConstructor
public class ARProductController {

    private final ARProductService productService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getByFilter(
        @RequestParam(value = "searchedValue", required = false) String searchedValue,
        @RequestParam(value = "searchType", required = false) String searchType,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "3") int size,
        @RequestParam(defaultValue = "false") boolean fromAdmin) {
        return ResponseEntity.ok(productService.getFilteredPageableProducts(searchedValue, searchType, page, size, fromAdmin));
    }

    @GetMapping("/{id}")
    public ARProductDTO getProductById(@PathVariable String id) {
        return productService.findById(id);
    }

    @PostMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterProducts(
        @RequestBody ARProductFilterInput filter,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "12") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Sort sort = buildSort(filter);

        Page<ARProductDTO> result = productService.search(filter, pageable, sort);

        return ResponseEntity.ok(buildPagedResponse(result));
    }

    private Sort buildSort(ARProductFilterInput filter) {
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

    private Map<String, Object> buildPagedResponse(Page<ARProductDTO> result) {
        Map<String, Object> response = new HashMap<>();
        response.put("products", result.getContent());
        response.put("currentPage", result.getNumber());
        response.put("totalItems", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());
        return response;
    }

    @PostMapping
    public ARProductDTO addNewProduct(@RequestBody ARProductDTO product) {
        return productService.saveProduct(product);
    }

    @PutMapping("/{id}")
    public ARProductDTO updateProduct(@PathVariable String id, @RequestBody ARProductDTO product) {
        return productService.updateProduct(id, product);
    }

    @PatchMapping
    public void deleteProduct(@RequestBody List<ARProductDTO> products) {
        productService.deleteProducts(products);
    }

}