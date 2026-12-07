package cz.antik.newsletter.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.antik.newsletter.model.antik.Category;
import cz.antik.newsletter.model.antik.ImageAlt;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.SeoAttributes;
import cz.antik.newsletter.model.antik.SeoFaqItem;
import cz.antik.newsletter.model.antik.SeoLang;
import cz.antik.newsletter.model.antik.SeoTranslationSource;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TranslationService {

    private static final int BATCH_SIZE = 20;
    static final int SEO_LIMIT_PER_RUN = 100;
    static final int SEO_TITLE_MAX = 60;
    static final int SEO_DESCRIPTION_MAX = 160;
    /** Kratší zbytek po zkrácení na celou větu se nepovažuje za použitelný meta popis. */
    static final int SEO_DESCRIPTION_MIN_FIT = 50;

    private static final Pattern SENTENCE_END = Pattern.compile(SeoLang.SENTENCE_END_REGEX);
    /** Konec věty uvnitř textu: . ! ? (+ uzavírací uvozovka/závorka), mezera a další věta (ne malé písmeno ani číslo – „ca. 1905“). */
    private static final Pattern INNER_SENTENCE_END = Pattern.compile("[.!?][\"')\\]]?(?=\\s+[^\\p{Ll}\\p{N}\\s])");
    private static final Pattern BRAND_SUFFIX = Pattern.compile(SeoLang.BRAND_SUFFIX_REGEX,
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private final ChatClient chatClient;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private Clock clock = Clock.systemUTC();

    public record ProductTranslation(String id, String titleEn, String titleDe, String titleFr, String descriptionEn, String descriptionDe, String descriptionFr, String additionalInfoEn, String additionalInfoDe, String additionalInfoFr) {}
    public record CategoryTranslation(String id, String titleEn, String titleDe, String titleFr) {}

    /** SEO obsah v jednom cílovém jazyce, jak ho vrací model. */
    public record SeoLangTranslation(String seoTitle, String seoDescription, List<String> seoKeywords, String aiSummary,
                                     List<SeoFaqItem> seoFaq, SeoAttributes seoAttributes, List<ImageAlt> imageAlts) {}

    /** Odpověď modelu pro jeden produkt; jazyk, který se nepřekládal, je null. */
    public record SeoTranslation(String id, SeoLangTranslation en, SeoLangTranslation de, SeoLangTranslation fr) {
        SeoLangTranslation get(SeoLang lang) {
            return switch (lang) {
                case EN -> en;
                case DE -> de;
                case FR -> fr;
            };
        }
    }

    /** Výsledek běhu překladu SEO – jen počty, žádné texty. */
    public record SeoTranslationRun(int candidates, int translated, int partial, int nothingToTranslate,
                                    int skippedConcurrentChange, int failed) {
        public static SeoTranslationRun empty() {
            return new SeoTranslationRun(0, 0, 0, 0, 0, 0);
        }
    }

    /** Výsledek pro jeden produkt. */
    public enum SeoOutcome { TRANSLATED, PARTIAL, NOTHING_TO_TRANSLATE, SKIPPED_CONCURRENT_CHANGE, FAILED }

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

    // ─── SEO překlady (cs → en/de/fr) ─────────────────────────────────────────

    /**
     * Přeloží česká SEO pole produktů, u kterých se změnila od posledního překladu
     * (max {@value #SEO_LIMIT_PER_RUN} na běh, dávky po {@value #BATCH_SIZE}, jeden request na dávku).
     * Jazyk s ručním překladem (MANUAL a neprázdná hodnota) se nepřekládá.
     * Zapisuje se jen $set SEO polí s optimistickou kontrolou seoUpdatedAt; při změně
     * mezi čtením a zápisem se produkt přeskočí a vezme se při příštím běhu.
     */
    public SeoTranslationRun translatePendingSeo() {
        List<ProductDAO> pending = productRepository.findPendingSeoTranslation(SEO_LIMIT_PER_RUN);
        if (pending.isEmpty()) {
            log.info("SEO translation: no products pending.");
            return SeoTranslationRun.empty();
        }
        log.info("SEO translation: {} product(s) pending.", pending.size());

        Map<SeoOutcome, Integer> counts = new HashMap<>();
        for (int i = 0; i < pending.size(); i += BATCH_SIZE) {
            List<ProductDAO> batch = pending.subList(i, Math.min(i + BATCH_SIZE, pending.size()));
            translateSeoBatch(batch).forEach(o -> counts.merge(o, 1, Integer::sum));
        }
        SeoTranslationRun run = new SeoTranslationRun(pending.size(),
            counts.getOrDefault(SeoOutcome.TRANSLATED, 0),
            counts.getOrDefault(SeoOutcome.PARTIAL, 0),
            counts.getOrDefault(SeoOutcome.NOTHING_TO_TRANSLATE, 0),
            counts.getOrDefault(SeoOutcome.SKIPPED_CONCURRENT_CHANGE, 0),
            counts.getOrDefault(SeoOutcome.FAILED, 0));
        log.info("SEO translation finished: {}", run);
        return run;
    }

    /**
     * Okamžitě přeloží SEO jednoho produktu (bez ohledu na seoTranslatedAt).
     * Ruční (MANUAL) jazyky ani tady nepřepisuje.
     */
    public SeoOutcome translateProductSeo(String productId) {
        ProductDAO product = productRepository.findById(productId)
            .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        SeoOutcome outcome = translateSeoBatch(List.of(product)).get(0);
        log.info("SEO translation of product {}: {}", productId, outcome);
        return outcome;
    }

    private List<SeoOutcome> translateSeoBatch(List<ProductDAO> batch) {
        Instant now = Instant.now(clock);
        Map<String, List<SeoLang>> targets = new LinkedHashMap<>();
        for (ProductDAO p : batch) {
            targets.put(p.getId(), SeoLang.hasCzechContent(p) ? targetLanguages(p) : List.of());
        }

        List<ProductDAO> toTranslate = batch.stream().filter(p -> !targets.get(p.getId()).isEmpty()).toList();
        Map<String, SeoTranslation> translations = Map.of();
        boolean requestFailed = false;
        if (!toTranslate.isEmpty()) {
            try {
                translations = requestSeoTranslations(toTranslate, targets);
            } catch (Exception e) {
                // bez message – může obsahovat texty produktů z odpovědi modelu
                log.warn("SEO translation batch of {} product(s) failed: {}", toTranslate.size(), e.getClass().getSimpleName());
                requestFailed = true;
            }
        }

        List<SeoOutcome> outcomes = new ArrayList<>(batch.size());
        for (ProductDAO p : batch) {
            List<SeoLang> langs = targets.get(p.getId());
            if (langs.isEmpty()) {
                outcomes.add(markNothingToTranslate(p, now));
            } else if (requestFailed || !translations.containsKey(p.getId())) {
                outcomes.add(SeoOutcome.FAILED);
            } else {
                outcomes.add(writeSeoTranslation(p, langs, translations.get(p.getId()), now));
            }
        }
        return outcomes;
    }

    /** Jazyky, které se smí přeložit: všechny kromě MANUAL s neprázdnou hodnotou. */
    private static List<SeoLang> targetLanguages(ProductDAO p) {
        return Arrays.stream(SeoLang.values()).filter(l -> !l.isLockedManual(p)).toList();
    }

    private SeoOutcome markNothingToTranslate(ProductDAO p, Instant now) {
        Update update = new Update().set("seoTranslatedAt", now);
        boolean written = productRepository.updateSeoTranslationIfUnchanged(p.getId(), p.getSeoUpdatedAt(), Map.of(), update);
        return written ? SeoOutcome.NOTHING_TO_TRANSLATE : SeoOutcome.SKIPPED_CONCURRENT_CHANGE;
    }

    private SeoOutcome writeSeoTranslation(ProductDAO p, List<SeoLang> langs, SeoTranslation t, Instant now) {
        Update update = new Update();
        Map<String, SeoTranslationSource> expectedSource = new HashMap<>();
        boolean complete = true;
        boolean anyWritten = false;

        for (SeoLang lang : langs) {
            SeoLangTranslation lt = t.get(lang);
            if (lt == null) {
                complete = false;
                continue;
            }
            for (int i = 0; i < SeoLang.CZECH.size(); i++) {
                SeoLang.Field<?> source = SeoLang.CZECH.get(i);
                String target = lang.fields().get(i).name();
                Object czech = source.get(p);
                if (SeoLang.isEmpty(czech)) {
                    update.unset(target);
                    continue;
                }
                Object value = translatedValue(source.name(), lt, czech);
                if (SeoLang.isEmpty(value)) {
                    complete = false; // nech uloženou hodnotu, zkusí se příště
                } else {
                    update.set(target, value);
                }
            }
            update.set("seoTranslationSource." + lang.key(), SeoTranslationSource.MACHINE);
            Map<String, SeoTranslationSource> src = p.getSeoTranslationSource();
            expectedSource.put(lang.key(), src == null ? null : src.get(lang.key()));
            anyWritten = true;
        }
        if (!anyWritten) {
            return SeoOutcome.FAILED;
        }
        if (complete) {
            update.set("seoTranslatedAt", now);
        }
        boolean written = productRepository.updateSeoTranslationIfUnchanged(p.getId(), p.getSeoUpdatedAt(), expectedSource, update);
        if (!written) {
            return SeoOutcome.SKIPPED_CONCURRENT_CHANGE;
        }
        return complete ? SeoOutcome.TRANSLATED : SeoOutcome.PARTIAL;
    }

    /** Hodnota z odpovědi modelu, očištěná a omezená podle zdrojového českého pole. */
    private static Object translatedValue(String field, SeoLangTranslation lt, Object czech) {
        return switch (field) {
            case "seoTitle" -> truncate(stripBrandSuffix(lt.seoTitle()), SEO_TITLE_MAX);
            case "seoDescription" -> fitMetaDescription(lt.seoDescription(), SEO_DESCRIPTION_MAX);
            case "seoKeywords" -> lt.seoKeywords() == null ? null : lt.seoKeywords().stream()
                .filter(Objects::nonNull).map(String::trim).filter(k -> !k.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new)).stream().toList();
            case "aiSummary" -> lt.aiSummary() == null ? null : lt.aiSummary().trim();
            case "seoFaq" -> lt.seoFaq() == null ? null : lt.seoFaq().stream()
                .filter(f -> f != null && !SeoLang.isEmpty(f.getQuestion()) && !SeoLang.isEmpty(f.getAnswer()))
                .toList();
            case "seoAttributes" -> attributesLike((SeoAttributes) czech, lt.seoAttributes());
            case "imageAlts" -> altsLike(castAlts(czech), lt.imageAlts());
            default -> throw new IllegalStateException("Unknown SEO field " + field);
        };
    }

    /** Přeložené hodnoty jen pro klíče, které má česká verze. */
    private static SeoAttributes attributesLike(SeoAttributes cs, SeoAttributes tr) {
        if (tr == null) {
            return null;
        }
        return new SeoAttributes(
            keep(cs.getAuthor(), tr.getAuthor()),
            keep(cs.getPeriod(), tr.getPeriod()),
            keep(cs.getStyle(), tr.getStyle()),
            keep(cs.getMaterial(), tr.getMaterial()),
            keep(cs.getTechnique(), tr.getTechnique()),
            keep(cs.getOrigin(), tr.getOrigin()),
            keep(cs.getWeight(), tr.getWeight()));
    }

    private static String keep(String cs, String tr) {
        return SeoLang.isEmpty(cs) || SeoLang.isEmpty(tr) ? null : tr.trim();
    }

    /** Alt texty se stejnými URL a ve stejném pořadí jako česká verze; jiné URL se zahodí. */
    private static List<ImageAlt> altsLike(List<ImageAlt> cs, List<ImageAlt> tr) {
        if (tr == null) {
            return null;
        }
        Map<String, String> byUrl = new HashMap<>();
        tr.stream().filter(a -> a != null && a.getUrl() != null && !SeoLang.isEmpty(a.getAlt()))
            .forEach(a -> byUrl.putIfAbsent(a.getUrl(), a.getAlt().trim()));
        return cs.stream()
            .filter(a -> a != null && byUrl.containsKey(a.getUrl()))
            .map(a -> new ImageAlt(a.getUrl(), byUrl.get(a.getUrl())))
            .toList();
    }

    @SuppressWarnings("unchecked")
    private static List<ImageAlt> castAlts(Object o) {
        return (List<ImageAlt>) o;
    }

    /** Odřízne značku webu na konci titulku („… | Antik“, „… - Antik Spomyšl“); web ji do &lt;title&gt; přidává sám. */
    static String stripBrandSuffix(String title) {
        if (title == null) {
            return null;
        }
        return BRAND_SUFFIX.matcher(title).replaceFirst("");
    }

    /**
     * Meta popis jako kompletní text končící větou (. ! ?), nejvýše max znaků.
     * Delší text se zkrátí na poslední celou větu v limitu; když žádná není nebo by zbylo
     * méně než {@value #SEO_DESCRIPTION_MIN_FIT} znaků, nebo text nekončí větou, vrátí null –
     * useknutý popis („… Abholung in“) se nikdy neuloží a překlad se zkusí příště.
     */
    static String fitMetaDescription(String s, int max) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String v = s.trim();
        if (v.length() <= max) {
            return SENTENCE_END.matcher(v).find() ? v : null;
        }
        Matcher m = INNER_SENTENCE_END.matcher(v);
        int end = -1;
        while (m.find() && m.end() <= max) {
            end = m.end();
        }
        if (end < SEO_DESCRIPTION_MIN_FIT) {
            return null;
        }
        return v.substring(0, end);
    }

    /** Zkrátí na max znaků, pokud možno na hranici slova. */
    static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        String v = s.trim();
        if (v.length() <= max) {
            return v;
        }
        String cut = v.substring(0, max);
        int space = cut.lastIndexOf(' ');
        if (space > max / 2) {
            cut = cut.substring(0, space);
        }
        return cut.replaceAll("[\\s,;:–-]+$", "");
    }

    private Map<String, SeoTranslation> requestSeoTranslations(List<ProductDAO> products, Map<String, List<SeoLang>> targets)
        throws JsonProcessingException {
        String systemPrompt = """
            You are a professional SEO translator for an antique and vintage shop.
            Translate the Czech SEO content of each product into the languages listed in its "languages" field (en, de, fr).
            Return ONLY a valid JSON array, one object per product:
            {"id": <unchanged>, "en": {...} | null, "de": {...} | null, "fr": {...} | null}
            Each language object has: seoTitle, seoDescription, seoKeywords, aiSummary, seoFaq, seoAttributes, imageAlts.
            Rules:
            - Fill only languages listed in "languages"; other languages must be null.
            - If a Czech field is missing or empty, return null for it.
            - seoTitle: a natural product name for search results in the target language, at most 60 characters, NOT a literal translation (e.g. French "Diane chasseresse, groupe en verre de Železný Brod", not word-for-word). Keep place and maker names (Železný Brod, Spomyšl) unchanged. Do NOT add any site/brand suffix such as "| Antik", "| Antik Spomyšl" or "- Antik Spomyšl"; if the Czech title contains one, drop it. Use correct specialist vocabulary (e.g. German "Glasplastik" / "Glasskulptur", never "Glasplastur").
            - seoDescription: a complete standalone meta description, at most 160 characters, ending with a sentence (. ! or ?). If a literal translation would exceed 160 characters, rewrite it shorter in the target language (keep the item, origin, dimensions, pickup). Never cut a sentence mid-way or leave a hanging preposition ("Abholung in", "retrait à", "pickup in").
            - Price: if the Czech seoDescription or aiSummary contains a price (e.g. "3 900 Kč"), keep it in the translation, in CZK ("3 900 CZK" or "3,900 CZK" by language convention), and never drop it when shortening. If the Czech text has no price, do not invent one.
            - seoKeywords: natural search phrases a native speaker would type in the target language, not word-for-word translations; array of strings.
            - aiSummary: fluent factual summary in the target language.
            - seoFaq: array of {"question", "answer"}; translate both, keep the same number and order.
            - seoAttributes: object with keys author, period, style, material, technique, origin, weight; translate values only, never change keys; author names stay as-is.
            - imageAlts: array of {"url", "alt"}; keep every url exactly unchanged, translate only alt.
            - Preserve product codes, brand names and proper nouns. Do not invent facts.
            """;
        String userPrompt = "Products:\n" + buildSeoJson(products, targets);

        List<SeoTranslation> result = chatClient.prompt()
            .system(systemPrompt)
            .user(userPrompt)
            .call()
            .entity(new ParameterizedTypeReference<List<SeoTranslation>>() {});
        if (result == null) {
            throw new IllegalStateException("Empty SEO translation response");
        }
        return result.stream()
            .filter(t -> t != null && t.id() != null && targets.containsKey(t.id()))
            .collect(Collectors.toMap(SeoTranslation::id, Function.identity(), (a, b) -> a));
    }

    String buildSeoJson(List<ProductDAO> products, Map<String, List<SeoLang>> targets) throws JsonProcessingException {
        List<Map<String, Object>> items = new ArrayList<>();
        for (ProductDAO p : products) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", p.getId());
            item.put("languages", targets.get(p.getId()).stream().map(SeoLang::key).toList());
            for (SeoLang.Field<?> f : SeoLang.CZECH) {
                Object v = f.get(p);
                if (!SeoLang.isEmpty(v)) {
                    item.put(f.name(), v);
                }
            }
            items.add(item);
        }
        return objectMapper.writeValueAsString(items);
    }

    /** Pro testy. */
    void setClock(Clock clock) {
        this.clock = clock;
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

    private List<ProductTranslation> translateProductBatch(List<ProductDAO> products) {
        String input = buildProductJson(products);
        String systemPrompt = """
            You are a professional translator specializing in antique and vintage items.
            Translate the provided Czech product data to English, German, and French.
            For each product return: id (unchanged), titleEn, titleDe, titleFr, descriptionEn, descriptionDe, descriptionFr, additionalInfoEn, additionalInfoDe, additionalInfoFr.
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
                p.setDescriptionDe(t.descriptionDe());
                p.setDescriptionFr(t.descriptionFr());
                p.setAdditionalInfoEn(t.additionalInfoEn());
                p.setAdditionalInfoDe(t.additionalInfoDe());
                p.setAdditionalInfoFr(t.additionalInfoFr());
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
