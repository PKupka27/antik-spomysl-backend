package cz.antik.newsletter.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.List;

import cz.antik.newsletter.model.DescriptionRequest;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.service.GeminiService;
import cz.antik.newsletter.service.OpenAiService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/ai")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AiController {

    private final OpenAiService openAiService;
    private final GeminiService geminiService;

    @PostMapping("/generate-description")
    public Map<String, String> generateDescription(@RequestBody DescriptionRequest request) {
        return openAiService.generateDescription(
            request.imageUrl(),
            request.otherImages(),
            request.keywords(),
            request.additionalQuery(),
            ProductPlacement.valueOf(request.productPlacement()));
    }

    @PostMapping("/generate-description/gemini")
    public GeminiService.ProductDescription generateDescriptionGemini(@RequestBody DescriptionRequest request) {
        return geminiService.generateDescription(
            request.imageUrl(),
            request.otherImages(),
            request.keywords(),
            request.additionalQuery(),
            ProductPlacement.valueOf(request.productPlacement()));
    }
}
