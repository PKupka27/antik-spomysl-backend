package cz.antik.newsletter.controller.antik;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.service.antik.SoldProductService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/sold-products")
@RequiredArgsConstructor
public class SoldProductController extends BaseController {

    private final SoldProductService soldProductService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getByFilter(
        @RequestParam(value = "searchedValue", required = false) String searchedValue,
        @RequestParam(value = "searchType", required = false) String searchType,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "3") int size) {
        return soldProductService.getFilteredPageableProducts(searchedValue, searchType, page, size);
    }
}