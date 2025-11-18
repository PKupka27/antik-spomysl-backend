package cz.antik.newsletter.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.service.OpenAiService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final OpenAiService openAiService;

    @PostMapping("/generate-description")
    public Mono<Map<String, String>> generateDescription(@RequestBody Map<String, String> request) {
        String imageUrl = request.get("imageUrl");
        String keywords = request.getOrDefault("keywords", "");
        String additionalQuery = request.getOrDefault("additionalQuery", "");
        ProductPlacement productPlacement = ProductPlacement.valueOf(request.getOrDefault("productPlacement", ""));
        return openAiService.generateDescription(imageUrl, keywords, additionalQuery, productPlacement);
    }
}