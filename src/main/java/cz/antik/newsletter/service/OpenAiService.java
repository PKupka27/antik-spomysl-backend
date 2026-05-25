package cz.antik.newsletter.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.client.OpenAiClient;
import cz.antik.newsletter.client.OpenAiClient.ChatResponse;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.service.antik.ConfigurationService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OpenAiService {

    private static final String PRODUCT_DESCRIPTION_CONFIG_KEY = "product-description-prompt";
    private static final String RENTAL_DESCRIPTION_CONFIG_KEY = "rental-description-prompt";

    private final OpenAiClient openAiClient;
    private final ConfigurationService configurationService;

    public Map<String, String> generateDescription(String imageUrl, List<String> otherImages, String keywords, String additionalQuery, ProductPlacement productPlacement) {
        String systemPrompt = productPlacement == ProductPlacement.RENTAL
                              ? configurationService.findByKey(RENTAL_DESCRIPTION_CONFIG_KEY).getValue()
                              : configurationService.findByKey(PRODUCT_DESCRIPTION_CONFIG_KEY).getValue();

        if (additionalQuery != null && !additionalQuery.isBlank()) {
            systemPrompt = systemPrompt + " " + additionalQuery;
        }

        String userPrompt = (keywords != null && !keywords.isBlank())
                            ? "Použij následující klíčová slova pro vytvoření názvu a popisu: " + keywords
                            : "Vytvoř název a popis na základě přiložených obrázků.";

        List<Map<String, Object>> contentList = new ArrayList<>();
        contentList.add(Map.of("type", "text", "text", userPrompt));

        if (imageUrl != null && !imageUrl.isBlank()) {
            contentList.add(Map.of("type", "image_url", "image_url", Map.of("url", imageUrl)));
        }

        if (otherImages != null) {
            for (String url : otherImages) {
                if (url != null && !url.isBlank()) {
                    contentList.add(Map.of("type", "image_url", "image_url", Map.of("url", url)));
                }
            }
        }

        Map<String, Object> payload = Map.of(
            "model", "gpt-4o",
            "messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", contentList)
            ),
            "max_tokens", 600
        );

        ChatResponse response = openAiClient.chat(payload);
        return parseContent(response.choices().get(0).message().content());
    }

    private Map<String, String> parseContent(String content) {
        try {
            return new ObjectMapper().readValue(content, Map.class);
        } catch (Exception e) {
            throw new RuntimeException("Chyba při parsování JSON odpovědi: " + content, e);
        }
    }
}
