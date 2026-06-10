package cz.antik.newsletter.controller.antik;

import cz.antik.newsletter.service.TranslationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/translation")
@RequiredArgsConstructor
public class TranslationController {

    private final TranslationService translationService;

    @PostMapping("/products")
    public Map<String, Integer> translateProducts() {
        int count = translationService.translatePendingProducts();
        return Map.of("translated", count);
    }

    @PostMapping("/products/{id}")
    public void translateProduct(@PathVariable String id) {
        translationService.translateProduct(id);
    }

    @PostMapping("/categories")
    public Map<String, Integer> translateCategories() {
        int count = translationService.translatePendingCategories();
        return Map.of("translated", count);
    }
}
