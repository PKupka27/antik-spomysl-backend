package cz.antik.newsletter.service;

import cz.antik.newsletter.model.antik.Category;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class TranslationService {

    private static final int BATCH_SIZE = 20;

    private final ChatClient chatClient;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public record ProductTranslation(String id, String titleEn, String titleDe, String titleFr, String descriptionEn, String additionalInfoEn) {}
    public record CategoryTranslation(String id, String titleEn, String titleDe, String titleFr) {}
    public record DeOrFrTranslation(String id, String titleDe, String titleFr) {}

    public TranslationService(ChatClient.Builder chatClientBuilder, ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.chatClient = chatClientBuilder.build();
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    /**
     * Translates all untranslated products (titleEn == null, status != DRAFT) in batches.
     * Returns the number of products translated.
     */
    public int translatePendingProducts() {
        List<ProductDAO> untranslated = productRepository.findUntranslated();
        if (untranslated.isEmpty()) {
            log.info("No products to translate.");
            return 0;
        }
        log.info("Found {} product(s) to translate.", untranslated.size());

        int total = 0;
        for (int i = 0; i < untranslated.size(); i += BATCH_SIZE) {
            List<ProductDAO> batch = untranslated.subList(i, Math.min(i + BATCH_SIZE, untranslated.size()));
            List<ProductTranslation> translations = translateProductBatch(batch);
            applyProductTranslations(batch, translations);
            productRepository.saveAll(batch);
            total += batch.size();
            log.info("Translated batch {}/{} ({} products)", i / BATCH_SIZE + 1, (untranslated.size() + BATCH_SIZE - 1) / BATCH_SIZE, batch.size());
        }
        return total;
    }

    /**
     * Translates a single product immediately by ID.
     */
    public void translateProduct(String productId) {
        ProductDAO product = productRepository.findById(productId)
            .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        List<ProductTranslation> translations = translateProductBatch(List.of(product));
        applyProductTranslations(List.of(product), translations);
        productRepository.save(product);
        log.info("Translated product {}", productId);
    }

    /**
     * Translates all categories that have no titleEn set.
     */
    public int translatePendingCategories() {
        List<Category> untranslated = categoryRepository.findAll().stream()
            .filter(c -> c.getTitleEn() == null || c.getTitleEn().isBlank())
            .toList();
        if (untranslated.isEmpty()) {
            log.info("No categories to translate.");
            return 0;
        }
        log.info("Found {} category/categories to translate.", untranslated.size());

        List<CategoryTranslation> translations = translateCategoryBatch(untranslated);
        applyCategoryTranslations(untranslated, translations);
        categoryRepository.saveAll(untranslated);
        return untranslated.size();
    }

    /**
     * Translates DE and FR titles for products that already have titleEn but are missing titleDe or titleFr.
     * Returns the number of products updated.
     */
    public int translateMissingLanguageProducts() {
        List<ProductDAO> missing = productRepository.findMissingDeOrFr();
        if (missing.isEmpty()) {
            log.info("No products missing DE/FR translation.");
            return 0;
        }
        log.info("Found {} product(s) missing DE/FR translation.", missing.size());

        int total = 0;
        for (int i = 0; i < missing.size(); i += BATCH_SIZE) {
            List<ProductDAO> batch = missing.subList(i, Math.min(i + BATCH_SIZE, missing.size()));
            List<DeOrFrTranslation> translations = translateDeOrFrProductBatch(batch);
            applyDeOrFrProductTranslations(batch, translations);
            productRepository.saveAll(batch);
            total += batch.size();
            log.info("Translated DE/FR batch {}/{} ({} products)", i / BATCH_SIZE + 1, (missing.size() + BATCH_SIZE - 1) / BATCH_SIZE, batch.size());
        }
        return total;
    }

    /**
     * Translates DE and FR titles for categories that already have titleEn but are missing titleDe or titleFr.
     */
    public int translateMissingLanguageCategories() {
        List<Category> missing = categoryRepository.findMissingDeOrFr();
        if (missing.isEmpty()) {
            log.info("No categories missing DE/FR translation.");
            return 0;
        }
        log.info("Found {} category/categories missing DE/FR translation.", missing.size());

        List<DeOrFrTranslation> translations = translateDeOrFrCategoryBatch(missing);
        applyDeOrFrCategoryTranslations(missing, translations);
        categoryRepository.saveAll(missing);
        return missing.size();
    }

    private List<ProductTranslation> translateProductBatch(List<ProductDAO> products) {
        String input = buildProductJson(products);
        String systemPrompt = """
            You are a professional translator specializing in antique and vintage items.
            Translate the provided Czech product data to English, German, and French.
            For each product return: id (unchanged), titleEn, titleDe, titleFr, descriptionEn, additionalInfoEn.
            If a field is null or empty, return null for that field.
            Preserve product codes, brand names, and proper nouns as-is.
            Return only a valid JSON array of objects, no other text.
            """;
        String userPrompt = "Translate these products:\n" + input;

        return chatClient.prompt()
            .system(systemPrompt)
            .user(userPrompt)
            .call()
            .entity(new ParameterizedTypeReference<>() {});
    }

    private List<CategoryTranslation> translateCategoryBatch(List<Category> categories) {
        String input = buildCategoryJson(categories);
        String systemPrompt = """
            You are a professional translator specializing in antique and vintage items.
            Translate the provided Czech category names to English, German, and French.
            For each category return: id (unchanged), titleEn, titleDe, titleFr.
            Return only a valid JSON array of objects, no other text.
            """;
        String userPrompt = "Translate these categories:\n" + input;

        return chatClient.prompt()
            .system(systemPrompt)
            .user(userPrompt)
            .call()
            .entity(new ParameterizedTypeReference<>() {});
    }

    private void applyProductTranslations(List<ProductDAO> products, List<ProductTranslation> translations) {
        if (translations == null) {
            log.warn("Received null translations from Gemini, skipping batch.");
            return;
        }
        translations.forEach(t -> products.stream()
            .filter(p -> p.getId().equals(t.id()))
            .findFirst()
            .ifPresent(p -> {
                p.setTitleEn(t.titleEn());
                p.setTitleDe(t.titleDe());
                p.setTitleFr(t.titleFr());
                p.setDescriptionEn(t.descriptionEn());
                p.setAdditionalInfoEn(t.additionalInfoEn());
            }));
    }

    private void applyCategoryTranslations(List<Category> categories, List<CategoryTranslation> translations) {
        if (translations == null) {
            log.warn("Received null translations from Gemini, skipping categories.");
            return;
        }
        translations.forEach(t -> categories.stream()
            .filter(c -> c.getId().equals(t.id()))
            .findFirst()
            .ifPresent(c -> {
                c.setTitleEn(t.titleEn());
                c.setTitleDe(t.titleDe());
                c.setTitleFr(t.titleFr());
            }));
    }

    private List<DeOrFrTranslation> translateDeOrFrProductBatch(List<ProductDAO> products) {
        String input = buildProductJson(products);
        String systemPrompt = """
            You are a professional translator specializing in antique and vintage items.
            Translate the provided Czech product titles to German and French.
            For each product return: id (unchanged), titleDe, titleFr.
            If a field is null or empty, return null for that field.
            Preserve product codes, brand names, and proper nouns as-is.
            Return only a valid JSON array of objects, no other text.
            """;
        return chatClient.prompt()
            .system(systemPrompt)
            .user("Translate these products:\n" + input)
            .call()
            .entity(new ParameterizedTypeReference<>() {});
    }

    private List<DeOrFrTranslation> translateDeOrFrCategoryBatch(List<Category> categories) {
        String input = buildCategoryJson(categories);
        String systemPrompt = """
            You are a professional translator specializing in antique and vintage items.
            Translate the provided Czech category names to German and French.
            For each category return: id (unchanged), titleDe, titleFr.
            Return only a valid JSON array of objects, no other text.
            """;
        return chatClient.prompt()
            .system(systemPrompt)
            .user("Translate these categories:\n" + input)
            .call()
            .entity(new ParameterizedTypeReference<>() {});
    }

    private void applyDeOrFrProductTranslations(List<ProductDAO> products, List<DeOrFrTranslation> translations) {
        if (translations == null) {
            log.warn("Received null DE/FR translations from Gemini, skipping batch.");
            return;
        }
        translations.forEach(t -> products.stream()
            .filter(p -> p.getId().equals(t.id()))
            .findFirst()
            .ifPresent(p -> {
                p.setTitleDe(t.titleDe());
                p.setTitleFr(t.titleFr());
            }));
    }

    private void applyDeOrFrCategoryTranslations(List<Category> categories, List<DeOrFrTranslation> translations) {
        if (translations == null) {
            log.warn("Received null DE/FR translations from Gemini, skipping categories.");
            return;
        }
        translations.forEach(t -> categories.stream()
            .filter(c -> c.getId().equals(t.id()))
            .findFirst()
            .ifPresent(c -> {
                c.setTitleDe(t.titleDe());
                c.setTitleFr(t.titleFr());
            }));
    }

    private String buildProductJson(List<ProductDAO> products) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < products.size(); i++) {
            ProductDAO p = products.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"id\":\"").append(p.getId()).append("\"");
            sb.append(",\"title\":").append(jsonString(p.getTitle()));
            sb.append(",\"description\":").append(jsonString(p.getDescription()));
            sb.append(",\"additionalInfo\":").append(jsonString(p.getAdditionalInfo()));
            sb.append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private String buildCategoryJson(List<Category> categories) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < categories.size(); i++) {
            Category c = categories.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"id\":\"").append(c.getId()).append("\"");
            sb.append(",\"title\":").append(jsonString(c.getTitle()));
            sb.append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private String jsonString(String value) {
        if (value == null) return "null";
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }
}
