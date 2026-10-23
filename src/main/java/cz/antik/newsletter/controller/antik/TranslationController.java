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

    @PostMapping("/products/{id}")
    public void translateProduct(@PathVariable String id) {
        translationService.translateProduct(id);
    }

    @PostMapping("/products/migrate-languages")
    public Map<String, Integer> migrateProductLanguages() {
        int count = translationService.translateMissingLanguageProducts();
        return Map.of("translated", count);
    }

    @PostMapping("/categories/migrate-languages")
    public Map<String, Integer> migrateCategoryLanguages() {
        int count = translationService.translateMissingLanguageCategories();
        return Map.of("translated", count);
    }
}
