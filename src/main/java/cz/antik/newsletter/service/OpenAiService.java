package cz.antik.newsletter.service;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

import reactor.core.publisher.Mono;

@Service
public class OpenAiService {

    private final WebClient webClient;

    @Value("${openai.api.key}")
    private String apiKey;

    @Value("${openai.api.url}")
    private String openAiApiUrl;

    public OpenAiService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    public Mono<Map<String, String>> generateDescription(String imageUrl, String keywords) {
        String systemPrompt = """
            Jsi odborník na starožitnosti a píšeš produktové popisy pro e-shop www.antik-spomysl.cz.
            Tvým úkolem je vytvořit:
            1️⃣ stručný a výstižný název produktu (maximálně 10 slov), 
            2️⃣ stručný a věcný popis v jednom odstavci ve stylu e-shopu.
            Nikdy nepoužívej slova jako 'replika' nebo 'novodobý výrobek'.
            Název a popis vrať jako JSON objekt ve formátu:
            {"title": "...", "description": "..."}.
            Odpověď vrať jako čistý JSON objekt bez uvozovek a bez jiných textů.
            """;

        String userPrompt;

        if (keywords != null && !keywords.isBlank()) {
            userPrompt = "Použij následující klíčová slova pro vytvoření názvu a popisu: "
                         + keywords + ". Popiš produkt na obrázku tak, aby odpovídal stylu popisů na webu www.antik-spomysl.cz.";
        } else {
            userPrompt = "Popiš produkt na obrázku tak, aby odpovídal stylu popisů na webu www.antik-spomysl.cz.";
        }

        Map<String, Object> payload = Map.of(
            "model", "gpt-4o",
            "messages", List.of(
                Map.of(
                    "role", "system",
                    "content", systemPrompt
                ),
                Map.of(
                    "role", "user",
                    "content", List.of(
                        Map.of("type", "text", "text", userPrompt),
                        Map.of("type", "image_url", "image_url", Map.of("url", imageUrl))
                    )
                )
            ),
            "max_tokens", 400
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
            ObjectMapper mapper = new ObjectMapper();

            // Pokud odpověď začíná uvozovkou, je to JSON-string, rozparsuj ho nejdřív jako text
            if (jsonContent.trim().startsWith("\"")) {
                String unescapedJson = mapper.readValue(jsonContent, String.class);
                return mapper.readValue(unescapedJson, Map.class);
            } else {
                // Pokud je to už čistý JSON objekt
                return mapper.readValue(jsonContent, Map.class);
            }
        } catch (Exception e) {
            throw new RuntimeException("Chyba při parsování JSON odpovědi: " + jsonContent, e);
        }
    }

}