package cz.antik.newsletter.service;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.service.antik.ConfigurationService;

import reactor.core.publisher.Mono;

@Service
public class OpenAiService {

    private static final String PRODUCT_DESCRIPTION_CONFIG_KEY = "product-description-prompt";
    private static final String RENTAL_DESCRIPTION_CONFIG_KEY = "rental-description-prompt";

    private final WebClient webClient;
    private final ConfigurationService configurationService;

    @Value("${openai.api.key}")
    private String apiKey;

    @Value("${openai.api.url}")
    private String openAiApiUrl;

    public OpenAiService(WebClient.Builder webClientBuilder, ConfigurationService configurationService) {
        this.webClient = webClientBuilder.build();
        this.configurationService = configurationService;
    }

    public Mono<Map<String, String>> generateDescription(String imageUrl, List<String> otherImages, String keywords, String additionalQuery, ProductPlacement productPlacement) {
        String systemPrompt = productPlacement == ProductPlacement.RENTAL
                              ? configurationService.findByKey(RENTAL_DESCRIPTION_CONFIG_KEY).getValue()
                              : configurationService.findByKey(PRODUCT_DESCRIPTION_CONFIG_KEY).getValue();

        if (additionalQuery != null && !additionalQuery.isBlank()) {
            systemPrompt = systemPrompt + " " + additionalQuery;
        }

        String userPrompt = (keywords != null && !keywords.isBlank())
                            ? "Použij následující klíčová slova pro vytvoření názvu a popisu: " + keywords
                            : "Vytvoř název a popis na základě přiložených obrázků.";

        // 1. Create the content list starting with the text prompt
        List<Map<String, Object>> contentList = new java.util.ArrayList<>();
        contentList.add(Map.of("type", "text", "text", userPrompt));

        // 2. Add the main image
        if (imageUrl != null && !imageUrl.isBlank()) {
            contentList.add(Map.of("type", "image_url", "image_url", Map.of("url", imageUrl)));
        }

        // 3. Loop through and add all other images
        if (otherImages != null) {
            for (String url : otherImages) {
                if (url != null && !url.isBlank()) {
                    contentList.add(Map.of("type", "image_url", "image_url", Map.of("url", url)));
                }
            }
        }

        // 4. Build the final payload
        Map<String, Object> payload = Map.of(
            "model", "gpt-4o",
            "messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", contentList)
            ),
            "max_tokens", 600 // Increased slightly as multiple images require more reasoning
        );

        return webClient.post()
            .uri(openAiApiUrl)
            .header("Authorization", "Bearer " + apiKey)
            .bodyValue(payload)
            .retrieve()
            .bodyToMono(String.class)
            .map(this::parseJsonContent);
    }

    private Map<String, String> parseJsonContent(String jsonContent) {
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            // Pokud odpověď začíná uvozovkami (string v JSON), odstraň uvozovky
            if (jsonContent.trim().startsWith("\"")) {
                jsonContent = jsonContent.substring(1, jsonContent.length() - 1);
            }

            // Zpracování hlavní odpovědi
            Map<String, Object> rawMap = objectMapper.readValue(jsonContent, Map.class);

            // Zpracování "choices", které je pole a obsahuje JSON string v "content"
            List<Map<String, Object>> choices = (List<Map<String, Object>>) rawMap.get("choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");

            // Odebíráme "content", který je JSON string a parsujeme ho
            String contentString = (String) message.get("content");
            Map<String, String> contentMap = objectMapper.readValue(contentString, Map.class);

            // Extrahujeme title a description
            String title = contentMap.get("title");
            String description = contentMap.get("description");

            Map<String, String> result = new HashMap<>();
            result.put("title", title);
            result.put("description", description);

            return result;

        } catch (Exception e) {
            throw new RuntimeException("Chyba při parsování JSON odpovědi: " + jsonContent, e);
        }
    }


}