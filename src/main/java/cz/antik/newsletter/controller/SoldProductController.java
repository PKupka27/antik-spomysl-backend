package cz.antik.newsletter.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.service.SoldProductService;

@RestController
@RequestMapping("/sold-products")
public class SoldProductController extends BaseController {

    private final SoldProductService soldProductService;

    public SoldProductController(SoldProductService soldProductService) {
        this.soldProductService = soldProductService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getByFilter(
        @RequestParam(value = "searchedValue", required = false) String searchedValue,
        @RequestParam(value = "searchType", required = false) String searchType,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "3") int size) {
        return soldProductService.getFilteredPageableProducts(searchedValue, searchType, page, size);
    }
}
