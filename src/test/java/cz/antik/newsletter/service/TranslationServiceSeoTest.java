package cz.antik.newsletter.service;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cz.antik.newsletter.model.antik.ImageAlt;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.antik.SeoAttributes;
import cz.antik.newsletter.model.antik.SeoFaqItem;
import cz.antik.newsletter.model.antik.SeoTranslationSource;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.service.TranslationService.SeoLangTranslation;
import cz.antik.newsletter.service.TranslationService.SeoTranslation;
import cz.antik.newsletter.service.TranslationService.SeoTranslationRun;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Překlad SEO polí cs → en/de/fr: ChatClient i repository jsou mocky,
 * kontroluje se obsah requestu na model a tvar $set/$unset zápisu.
 */
class TranslationServiceSeoTest {

    private static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");
    private static final Instant SEO_UPDATED = Instant.parse("2026-12-03T08:00:00Z");
    private static final String IMG = "https://antik-pictures-new.s3.eu-central-1.amazonaws.com/k01234/1.jpg";

    /** Pole, která job smí zapisovat. */
    private static final Set<String> ALLOWED_PREFIXES = Set.of(
        "seoTitle", "seoDescription", "seoKeywords", "aiSummary", "seoFaq", "seoAttributes", "imageAlts",
        "seoTranslationSource.", "seoTranslatedAt");

    private ProductRepository productRepository;
    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec callSpec;
    private TranslationService service;
    private final List<String> userPrompts = new ArrayList<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        productRepository = mock(ProductRepository.class);
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        callSpec = mock(ChatClient.CallResponseSpec.class);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenAnswer(inv -> {
            userPrompts.add(inv.getArgument(0));
            return requestSpec;
        });
        when(requestSpec.call()).thenReturn(callSpec);
        when(productRepository.updateSeoTranslationIfUnchanged(anyString(), any(), anyMap(), any(Update.class)))
            .thenReturn(true);

        service = new TranslationService(builder, productRepository, mock(CategoryRepository.class));
        service.setClock(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @SuppressWarnings("unchecked")
    private void modelReturns(List<SeoTranslation> response) {
        when(callSpec.entity(any(ParameterizedTypeReference.class))).thenReturn(response);
    }

    private static ProductDAO czProduct(String id) {
        ProductDAO p = new ProductDAO();
        p.setId(id);
        p.setStatus(ProductStatus.FOR_SALE);
        p.setSeoTitle("Secesní váza z českého skla");
        p.setSeoDescription("Ručně malovaná secesní váza kolem 1905.");
        p.setSeoKeywords(List.of("secesní váza", "české sklo"));
        p.setAiSummary("Secesní váza z českého skla, kolem 1905.");
        p.setSeoFaq(List.of(new SeoFaqItem("Je váza originál?", "Ano.")));
        p.setSeoAttributes(new SeoAttributes(null, "kolem 1905", "secese", "sklo", null, "Čechy", null));
        p.setImageAlts(List.of(new ImageAlt(IMG, "Secesní váza zepředu")));
        p.setSeoUpdatedAt(SEO_UPDATED);
        return p;
    }

    private static SeoLangTranslation lang(String suffix) {
        return new SeoLangTranslation(
            "Art Nouveau glass vase " + suffix,
            "Hand-painted vase c. 1905 " + suffix,
            List.of("art nouveau vase " + suffix, "bohemian glass " + suffix),
            "Summary " + suffix,
            List.of(new SeoFaqItem("Original? " + suffix, "Yes. " + suffix)),
            // author a weight česky chybí → musí se zahodit i když je model vrátí
            new SeoAttributes("Invented " + suffix, "c. 1905", "Art Nouveau", "glass " + suffix, "x", "Bohemia", "1 kg"),
            List.of(new ImageAlt(IMG, "Vase front " + suffix), new ImageAlt("https://evil/x.jpg", "x")));
    }

    private static SeoTranslation full(String id) {
        return new SeoTranslation(id, lang("en"), lang("de"), lang("fr"));
    }

    private Update capturedUpdate(String id) {
        ArgumentCaptor<Update> captor = ArgumentCaptor.forClass(Update.class);
        verify(productRepository).updateSeoTranslationIfUnchanged(eq(id), any(), anyMap(), captor.capture());
        return captor.getValue();
    }

    private static Document set(Update u) {
        Document d = (Document) u.getUpdateObject().get("$set");
        return d == null ? new Document() : d;
    }

    @Test
    void translatesPendingProducts_writesOnlySeoFieldsViaUpdate() {
        ProductDAO p = czProduct("p1");
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(p));
        modelReturns(List.of(full("p1")));

        SeoTranslationRun run = service.translatePendingSeo();

        assertThat(run.translated()).isEqualTo(1);
        verify(productRepository).findPendingSeoTranslation(TranslationService.SEO_LIMIT_PER_RUN);
        // žádný save celého dokumentu
        verify(productRepository, never()).save(any());
        verify(productRepository, never()).saveAll(anyIterable());

        Update u = capturedUpdate("p1");
        Set<String> keys = new java.util.HashSet<>(set(u).keySet());
        Document unset = (Document) u.getUpdateObject().get("$unset");
        if (unset != null) {
            keys.addAll(unset.keySet());
        }
        assertThat(u.getUpdateObject().keySet()).allMatch(op -> op.equals("$set") || op.equals("$unset"));
        assertThat(keys).allMatch(k -> ALLOWED_PREFIXES.stream().anyMatch(k::startsWith), "jen SEO pole");
        assertThat(keys).doesNotContain("keywords", "price", "publicated", "status", "title", "lastUpdated", "seoUpdatedAt");

        Document s = set(u);
        assertThat(s.get("seoTitleEn")).isEqualTo("Art Nouveau glass vase en");
        assertThat(s.get("seoTitleDe")).isEqualTo("Art Nouveau glass vase de");
        assertThat(s.get("seoTitleFr")).isEqualTo("Art Nouveau glass vase fr");
        assertThat(s.get("seoKeywordsDe")).isEqualTo(List.of("art nouveau vase de", "bohemian glass de"));
        assertThat(s.get("seoTranslationSource.en")).isEqualTo(SeoTranslationSource.MACHINE);
        assertThat(s.get("seoTranslatedAt")).isEqualTo(NOW);

        SeoAttributes attrs = (SeoAttributes) s.get("seoAttributesEn");
        assertThat(attrs.getAuthor()).isNull();
        assertThat(attrs.getWeight()).isNull();
        assertThat(attrs.getTechnique()).isNull();
        assertThat(attrs.getMaterial()).isEqualTo("glass en");

        // alt texty jen pro české URL
        assertThat(s.get("imageAltsFr")).isEqualTo(List.of(new ImageAlt(IMG, "Vase front fr")));

        // jeden request na dávku, v něm české hodnoty a cílové jazyky
        assertThat(userPrompts).hasSize(1);
        assertThat(userPrompts.get(0)).contains("\"id\":\"p1\"", "\"languages\":[\"en\",\"de\",\"fr\"]", "Secesní váza");
    }

    @Test
    void optimisticCheck_usesSeoUpdatedAtFromRead() {
        ProductDAO p = czProduct("p1");
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(p));
        modelReturns(List.of(full("p1")));

        service.translatePendingSeo();

        verify(productRepository).updateSeoTranslationIfUnchanged(eq("p1"), eq(SEO_UPDATED), anyMap(), any(Update.class));
    }

    @Test
    void skipsWhenSeoUpdatedAtChangedBetweenReadAndWrite() {
        ProductDAO p = czProduct("p1");
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(p));
        modelReturns(List.of(full("p1")));
        // podmínka (seoUpdatedAt == načtené) v DB nesedí → nic se nezapsalo
        when(productRepository.updateSeoTranslationIfUnchanged(anyString(), any(), anyMap(), any(Update.class)))
            .thenReturn(false);

        SeoTranslationRun run = service.translatePendingSeo();

        assertThat(run.translated()).isZero();
        assertThat(run.skippedConcurrentChange()).isEqualTo(1);
        verify(productRepository, never()).save(any());
    }

    @Test
    void doesNotOverwriteManualLanguage() {
        ProductDAO p = czProduct("p1");
        p.setSeoTitleEn("Ruční anglický titulek");
        p.setSeoTranslationSource(new HashMap<>(Map.of("en", SeoTranslationSource.MANUAL)));
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(p));
        // i kdyby model en vrátil, nesmí se zapsat
        modelReturns(List.of(full("p1")));

        SeoTranslationRun run = service.translatePendingSeo();

        assertThat(run.translated()).isEqualTo(1);
        assertThat(userPrompts.get(0)).contains("\"languages\":[\"de\",\"fr\"]");
        Update u = capturedUpdate("p1");
        Set<String> keys = new java.util.HashSet<>(set(u).keySet());
        Document unset = (Document) u.getUpdateObject().get("$unset");
        if (unset != null) {
            keys.addAll(unset.keySet());
        }
        assertThat(keys).noneMatch(k -> k.endsWith("En")).doesNotContain("seoTranslationSource.en");
        assertThat(set(u)).containsKeys("seoTitleDe", "seoTitleFr", "seoTranslatedAt");

        // optimistická kontrola zdroje jen pro zapisované jazyky
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, SeoTranslationSource>> src = ArgumentCaptor.forClass(Map.class);
        verify(productRepository).updateSeoTranslationIfUnchanged(eq("p1"), any(), src.capture(), any(Update.class));
        assertThat(src.getValue()).containsOnlyKeys("de", "fr");
    }

    @Test
    void manualLanguageWithEmptyValue_isTranslated() {
        ProductDAO p = czProduct("p1");
        p.setSeoTitleEn("   ");
        p.setSeoTranslationSource(new HashMap<>(Map.of("en", SeoTranslationSource.MANUAL)));
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(p));
        modelReturns(List.of(full("p1")));

        service.translatePendingSeo();

        Document s = set(capturedUpdate("p1"));
        assertThat(s.get("seoTitleEn")).isEqualTo("Art Nouveau glass vase en");
        assertThat(s.get("seoTranslationSource.en")).isEqualTo(SeoTranslationSource.MACHINE);
    }

    @Test
    void allLanguagesManual_noModelCall_onlyMarksTranslatedAt() {
        ProductDAO p = czProduct("p1");
        p.setSeoTitleEn("en");
        p.setSeoTitleDe("de");
        p.setSeoTitleFr("fr");
        p.setSeoTranslationSource(new HashMap<>(Map.of(
            "en", SeoTranslationSource.MANUAL, "de", SeoTranslationSource.MANUAL, "fr", SeoTranslationSource.MANUAL)));
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(p));

        SeoTranslationRun run = service.translatePendingSeo();

        assertThat(run.nothingToTranslate()).isEqualTo(1);
        assertThat(userPrompts).isEmpty();
        assertThat(set(capturedUpdate("p1")).keySet()).containsExactly("seoTranslatedAt");
    }

    @Test
    void emptyCzechField_unsetsTranslation_missingTranslation_isPartial() {
        ProductDAO p = czProduct("p1");
        p.setAiSummary(null);
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(p));
        // fr chybí úplně, de bez seoTitle
        SeoLangTranslation de = lang("de");
        de = new SeoLangTranslation(null, de.seoDescription(), de.seoKeywords(), de.aiSummary(), de.seoFaq(),
            de.seoAttributes(), de.imageAlts());
        modelReturns(List.of(new SeoTranslation("p1", lang("en"), de, null)));

        SeoTranslationRun run = service.translatePendingSeo();

        assertThat(run.partial()).isEqualTo(1);
        Update u = capturedUpdate("p1");
        Document unset = (Document) u.getUpdateObject().get("$unset");
        assertThat(unset.keySet()).contains("aiSummaryEn", "aiSummaryDe").doesNotContain("aiSummaryFr");
        Document s = set(u);
        assertThat(s).doesNotContainKey("seoTitleDe").doesNotContainKey("seoTitleFr")
            .doesNotContainKey("seoTranslatedAt"); // zkusí se znovu příští hodinu
        assertThat(s.get("seoTitleEn")).isEqualTo("Art Nouveau glass vase en");
    }

    @Test
    void batchesOf20_oneRequestPerBatch_productMissingInResponseFails() {
        List<ProductDAO> pending = new ArrayList<>();
        List<SeoTranslation> response = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            pending.add(czProduct("p" + i));
            if (i != 3) {
                response.add(full("p" + i));
            }
        }
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(pending);
        modelReturns(response);

        SeoTranslationRun run = service.translatePendingSeo();

        assertThat(userPrompts).hasSize(2);
        assertThat(run.candidates()).isEqualTo(25);
        assertThat(run.translated()).isEqualTo(24);
        assertThat(run.failed()).isEqualTo(1);
    }

    @Test
    void modelError_failsBatch_withoutWriting() {
        when(productRepository.findPendingSeoTranslation(anyInt())).thenReturn(List.of(czProduct("p1")));
        when(callSpec.entity(any(ParameterizedTypeReference.class))).thenThrow(new RuntimeException("boom"));

        SeoTranslationRun run = service.translatePendingSeo();

        assertThat(run.failed()).isEqualTo(1);
        verify(productRepository, never()).updateSeoTranslationIfUnchanged(anyString(), any(), anyMap(), any(Update.class));
    }

    @Test
    void truncate_respectsLimitAndWordBoundary() {
        String longTitle = "Secesní váza z českého skla ručně malovaná s motivem vlčího máku a zlacením";
        String t = TranslationService.truncate(longTitle, TranslationService.SEO_TITLE_MAX);
        assertThat(t.length()).isLessThanOrEqualTo(60);
        assertThat(longTitle).startsWith(t);
        assertThat(t).doesNotEndWith(" ");
        assertThat(TranslationService.truncate("Krátký", 60)).isEqualTo("Krátký");
    }
}
