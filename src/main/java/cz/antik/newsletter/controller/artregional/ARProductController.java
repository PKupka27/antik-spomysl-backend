package cz.antik.newsletter.controller.artregional;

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

import java.util.List;
import java.util.Map;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.artregional.dto.ARProductDTO;
import cz.antik.newsletter.service.artregional.ARProductService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/products")
@RequiredArgsConstructor
public class ARProductController extends BaseController {

    private final ARProductService productService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getByFilter(
        @RequestParam(value = "searchedValue", required = false) String searchedValue,
        @RequestParam(value = "searchType", required = false) String searchType,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "3") int size,
        @RequestParam(defaultValue = "false") boolean fromAdmin) {
        return productService.getFilteredPageableProducts(searchedValue, searchType, page, size, fromAdmin);
    }

    @GetMapping("/{id}")
    public ARProductDTO getProductById(@PathVariable String id) {
        return productService.findById(id);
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