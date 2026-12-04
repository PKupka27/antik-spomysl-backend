package cz.antik.newsletter.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cz.antik.newsletter.service.TranslationService;

import lombok.RequiredArgsConstructor;

/** Ruční spuštění překladů (jinak běží hodinový job). */
@RestController
@RequestMapping("/translation")
@RequiredArgsConstructor
public class TranslationController {

    private final TranslationService translationService;

    /** Přeloží česká SEO pole jednoho produktu do en/de/fr; MANUAL jazyky nepřepíše. */
    @PostMapping("/products/{id}/seo")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> translateProductSeo(@PathVariable String id) {
        try {
            TranslationService.SeoOutcome outcome = translationService.translateProductSeo(id);
            return ResponseEntity.ok(Map.of("id", id, "outcome", outcome.name()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
