package cz.antik.newsletter.service;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.service.antik.ConfigurationService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

import java.util.ArrayList;
import java.util.List;

@Service
public class GeminiService {

    private final ChatClient chatClient;
    private final ConfigurationService configurationService;

    public record ProductDescription(String title, String description) {}

    public record ProductEnrichment(String title, String description, String category, String subcategory) {}

    /** Návrh pro položku výkupu z fotky. */
    public record PhotoAnalysis(String name, String description, Integer quantity) {}

    private static final String PURCHASE_PHOTO_PROMPT =
        "Jsi expert na starožitnosti a použité zboží v antikvariátu. Podle fotky navrhni krátký výstižný "
        + "název předmětu, popis (1–3 věty: druh, materiál, styl/období, stav, viditelné poškození) a počet "
        + "kusů na fotce. Piš česky. Nic si nevymýšlej, co na fotce není vidět.";

    public GeminiService(ChatClient.Builder chatClientBuilder, ConfigurationService configurationService) {
        // Build the client from the builder
        this.chatClient = chatClientBuilder.build();
        this.configurationService = configurationService;
    }

    public ProductDescription generateDescription(
        String imageUrl,
        List<String> otherImages,
        String keywords,
        String additionalQuery,
        ProductPlacement productPlacement) {

        String systemPrompt = (productPlacement == ProductPlacement.RENTAL)
                              ? configurationService.findByKey("rental-description-prompt").getValue()
                              : configurationService.findByKey("gemini-product-description-prompt").getValue();

        if (additionalQuery != null && !additionalQuery.isBlank()) {
            systemPrompt += " " + additionalQuery;
        }

        String userPrompt = (keywords != null && !keywords.isBlank())
                            ? "Použij následující klíčová slova: " + keywords
                            : "Vytvoř název a popis na základě přiložených obrázků.";

        // Collect all image URLs as Spring Resources
        List<Resource> imageResources = new ArrayList<>();
        addImageResource(imageResources, imageUrl);
        if (otherImages != null) {
            otherImages.forEach(url -> addImageResource(imageResources, url));
        }

        return chatClient.prompt()
            .system(systemPrompt)
            .user(userSpec -> {
                userSpec.text(userPrompt);
                // Attach images using the Resource and MimeType
                for (Resource resource : imageResources) {
                    userSpec.media(MimeTypeUtils.IMAGE_JPEG, resource);
                }
            })
            .call()
            .entity(ProductDescription.class);
    }

    public ProductEnrichment enrichProduct(
        String imageUrl,
        List<String> otherImages,
        String productTitle,
        List<String> availableCategories,
        List<String> availableSubcategories) {

        String systemPrompt = """
            Jsi expert na antikvarní a starožitné předměty. Na základě přiloženého obrázku a názvu produktu:
            1. Napiš výstižný popis produktu v češtině (2–4 věty).
            2. Zvol PŘESNĚ jednu kategorii z tohoto seznamu: %s
            3. Zvol PŘESNĚ jednu podkategorii z tohoto seznamu: %s
            Pokud žádná podkategorie nevyhovuje, použij prázdný řetězec.
            Vrať: title (původní nebo mírně upravený název), description, category, subcategory.
            """.formatted(availableCategories, availableSubcategories);

        String userPrompt = "Název produktu: " + productTitle;

        List<Resource> imageResources = new ArrayList<>();
        addImageResource(imageResources, imageUrl);
        if (otherImages != null) {
            otherImages.forEach(url -> addImageResource(imageResources, url));
        }

        return chatClient.prompt()
            .system(systemPrompt)
            .user(userSpec -> {
                userSpec.text(userPrompt);
                for (Resource resource : imageResources) {
                    userSpec.media(MimeTypeUtils.IMAGE_JPEG, resource);
                }
            })
            .call()
            .entity(ProductEnrichment.class);
    }

    /** Analýza fotky výkupu (JPEG bajty); model podle spring.ai.google.genai.chat.options.model. */
    public PhotoAnalysis analyzePurchasePhoto(byte[] jpeg) {
        return chatClient.prompt()
            .system(PURCHASE_PHOTO_PROMPT)
            .user(u -> {
                u.text("Navrhni název, popis a počet kusů předmětu na fotce.");
                u.media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(jpeg));
            })
            .call()
            .entity(PhotoAnalysis.class);
    }

    private void addImageResource(List<Resource> list, String url) {
        if (url != null && !url.isBlank()) {
            try {
                list.add(new UrlResource(url));
            } catch (Exception ignored) {}
        }
    }
}