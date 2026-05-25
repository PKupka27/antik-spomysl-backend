package cz.antik.newsletter.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.configuration.OpenAiProperties;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.service.antik.ConfigurationService;

@Service
public class OpenAiService {

    private static final String PRODUCT_DESCRIPTION_CONFIG_KEY = "product-description-prompt";
    private static final String RENTAL_DESCRIPTION_CONFIG_KEY = "rental-description-prompt";

    private final RestClient restClient;
    private final ConfigurationService configurationService;
    private final OpenAiProperties openAiProperties;

    public OpenAiService(ConfigurationService configurationService, OpenAiProperties openAiProperties) {
        this.restClient = RestClient.create();
        this.configurationService = configurationService;
        this.openAiProperties = openAiProperties;
    }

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

        String response = restClient.post()
            .uri(openAiProperties.url())
            .contentType(MediaType.APPLICATION_JSON)
            .header("Authorization", "Bearer " + openAiProperties.key())
            .body(payload)
            .retrieve()
            .body(String.class);

        return parseJsonContent(response);
    }

    private Map<String, String> parseJsonContent(String jsonContent) {
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            if (jsonContent.trim().startsWith("\"")) {
                jsonContent = jsonContent.substring(1, jsonContent.length() - 1);
            }

            Map<String, Object> rawMap = objectMapper.readValue(jsonContent, Map.class);
            List<Map<String, Object>> choices = (List<Map<String, Object>>) rawMap.get("choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            String contentString = (String) message.get("content");
            Map<String, String> contentMap = objectMapper.readValue(contentString, Map.class);

            Map<String, String> result = new HashMap<>();
            result.put("title", contentMap.get("title"));
            result.put("description", contentMap.get("description"));
            return result;

        } catch (Exception e) {
            throw new RuntimeException("Chyba při parsování JSON odpovědi: " + jsonContent, e);
        }
    }
}
