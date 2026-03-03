package cz.antik.newsletter.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Map;
import java.util.List;

import cz.antik.newsletter.model.DescriptionRequest;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.service.GeminiService;
import cz.antik.newsletter.service.OpenAiService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final OpenAiService openAiService;
    private final GeminiService geminiService;

    @PostMapping("/generate-description")
    public Mono<Map<String, String>> generateDescription(@RequestBody DescriptionRequest request) {

        return openAiService.generateDescription(
            request.imageUrl(),
            request.otherImages(), // This is now correctly a List<String>
            request.keywords(),
            request.additionalQuery(),
            ProductPlacement.valueOf(request.productPlacement()));
    }

    @PostMapping("/generate-description/gemini")
    public GeminiService.ProductDescription generateDescriptionGemini(@RequestBody DescriptionRequest request) {

        GeminiService.ProductDescription result =  geminiService.generateDescription(
            request.imageUrl(),
            request.otherImages(), // This is now correctly a List<String>
            request.keywords(),
            request.additionalQuery(),
            ProductPlacement.valueOf(request.productPlacement()));

        return result;
    }
}