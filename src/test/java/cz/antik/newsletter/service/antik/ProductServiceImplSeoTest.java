package cz.antik.newsletter.service.antik;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cz.antik.newsletter.model.CurrencyRatesDAO;
import cz.antik.newsletter.model.antik.ImageAlt;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.antik.SeoAttributes;
import cz.antik.newsletter.model.antik.SeoFaqItem;
import cz.antik.newsletter.model.antik.SeoSource;
import cz.antik.newsletter.model.antik.SeoTranslationSource;
import cz.antik.newsletter.model.mappers.ProductMapper;
import cz.antik.newsletter.model.mappers.SoldProductMapper;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.SoldProductRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * SEO pole produktu (fáze B): uložení/načtení přes stávající save/update,
 * null-safe update a oddělení seoKeywords od keywords.
 * Repository je nahrazené jednoduchou in-memory mapou, mapper je skutečný (MapStruct).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductServiceImplSeoTest {

    private static final String IMG = "https://antik-pictures-new.s3.eu-central-1.amazonaws.com/k01234/1.jpg";

    @Mock ProductRepository productRepository;
    @Mock CurrencyRatesRepository currencyRatesRepository;
    @Mock SoldProductRepository soldProductRepository;
    @Spy ProductMapper productMapper = Mappers.getMapper(ProductMapper.class);
    @Spy SoldProductMapper soldProductMapper = Mappers.getMapper(SoldProductMapper.class);

    @InjectMocks ProductServiceImpl service;

    private final Map<String, ProductDAO> db = new HashMap<>();

    @BeforeEach
    void setUp() {
        when(currencyRatesRepository.findByCurrencyName("CZK_EUR"))
            .thenReturn(new CurrencyRatesDAO("1", "CZK_EUR", 25.0));
        when(productRepository.findById(anyString()))
            .thenAnswer(inv -> Optional.ofNullable(db.get(inv.<String>getArgument(0))));
        when(productRepository.findByCustomId(anyString()))
            .thenAnswer(inv -> db.values().stream()
                .filter(p -> inv.getArgument(0).equals(p.getCustomId())).findFirst().orElse(null));
        when(productRepository.findAllById(anyIterable()))
            .thenAnswer(inv -> {
                List<ProductDAO> out = new ArrayList<>();
                inv.<Iterable<String>>getArgument(0).forEach(id -> { if (db.containsKey(id)) out.add(db.get(id)); });
                return out;
            });
        when(productRepository.save(any(ProductDAO.class))).thenAnswer(inv -> store(inv.getArgument(0)));
        when(productRepository.saveAll(anyIterable())).thenAnswer(inv -> {
            List<ProductDAO> out = new ArrayList<>();
            inv.<Iterable<ProductDAO>>getArgument(0).forEach(p -> out.add(store(p)));
            return out;
        });
    }

    private ProductDAO store(ProductDAO p) {
        if (p.getId() == null) {
            p.setId("id-" + (db.size() + 1));
        }
        db.put(p.getId(), p);
        return p;
    }

    /** Produkt tak, jak ho posílá admin formulář (bez SEO polí). */
    private Product baseProduct() {
        Product p = new Product();
        p.setCustomId("k01234");
        p.setTitle("Secesní váza");
        p.setPrice(4500.0);
        p.setStatus(ProductStatus.FOR_SALE);
        p.setPublicated(Instant.parse("2026-11-01T10:00:00Z"));
        p.setKeywords(new ArrayList<>(List.of("váza", "secese")));
        return p;
    }

    private Product withCsEnSeo(Product p) {
        p.setSeoTitle("Secesní váza z českého skla | Antik");
        p.setSeoTitleEn("Art Nouveau Bohemian glass vase | Antik");
        p.setSeoDescription("Ručně malovaná secesní váza z období kolem 1905.");
        p.setSeoDescriptionEn("Hand-painted Art Nouveau vase from around 1905.");
        p.setSeoKeywords(List.of("secesní váza", "české sklo"));
        p.setSeoKeywordsEn(List.of("art nouveau vase", "bohemian glass"));
        p.setAiSummary("Secesní váza z českého skla, kolem 1905.");
        p.setAiSummaryEn("Art Nouveau Bohemian glass vase, c. 1905.");
        p.setSeoFaq(List.of(new SeoFaqItem("Je váza originál?", "Ano, dobový originál.")));
        p.setSeoFaqEn(List.of(new SeoFaqItem("Is the vase original?", "Yes, a period original.")));
        p.setSeoAttributes(new SeoAttributes(null, "kolem 1905", "secese", "sklo", "ruční malba", "Čechy", "1,2 kg"));
        p.setSeoAttributesEn(new SeoAttributes(null, "c. 1905", "Art Nouveau", "glass", "hand painting", "Bohemia", "1.2 kg"));
        Map<String, String> alts = new LinkedHashMap<>();
        alts.put(IMG, "Secesní váza – pohled zepředu");
        p.setImageAlts(alts);
        p.setImageAltsEn(Map.of(IMG, "Art Nouveau vase – front view"));
        p.setSeoSource(SeoSource.MANUAL);
        return p;
    }

    @Test
    void saveAndLoad_csAndEnSeoFields() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));

        Product loaded = service.findByCustomId("k01234");
        assertThat(service.findById(saved.getId())).isNotNull();

        assertThat(loaded.getSeoTitle()).isEqualTo("Secesní váza z českého skla | Antik");
        assertThat(loaded.getSeoTitleEn()).isEqualTo("Art Nouveau Bohemian glass vase | Antik");
        assertThat(loaded.getSeoDescription()).startsWith("Ručně malovaná");
        assertThat(loaded.getSeoDescriptionEn()).startsWith("Hand-painted");
        assertThat(loaded.getSeoKeywords()).containsExactly("secesní váza", "české sklo");
        assertThat(loaded.getSeoKeywordsEn()).containsExactly("art nouveau vase", "bohemian glass");
        assertThat(loaded.getAiSummary()).isEqualTo("Secesní váza z českého skla, kolem 1905.");
        assertThat(loaded.getAiSummaryEn()).isEqualTo("Art Nouveau Bohemian glass vase, c. 1905.");
        assertThat(loaded.getSeoFaq()).extracting(SeoFaqItem::getQuestion).containsExactly("Je váza originál?");
        assertThat(loaded.getSeoFaqEn()).extracting(SeoFaqItem::getAnswer).containsExactly("Yes, a period original.");
        assertThat(loaded.getSeoAttributes().getStyle()).isEqualTo("secese");
        assertThat(loaded.getSeoAttributesEn().getMaterial()).isEqualTo("glass");
        assertThat(loaded.getImageAlts()).containsEntry(IMG, "Secesní váza – pohled zepředu");
        assertThat(loaded.getImageAltsEn()).containsEntry(IMG, "Art Nouveau vase – front view");
        assertThat(loaded.getSeoSource()).isEqualTo(SeoSource.MANUAL);
        assertThat(loaded.getSeoUpdatedAt()).isNotNull();
        // de/fr nevyplněné zůstávají null
        assertThat(loaded.getSeoTitleDe()).isNull();
        assertThat(loaded.getSeoTitleFr()).isNull();

        // imageAlts se v DB ukládá jako seznam {url, alt} (URL s tečkami nesmí být klíčem Mongo mapy)
        assertThat(db.get(saved.getId()).getImageAlts())
            .containsExactly(new ImageAlt(IMG, "Secesní váza – pohled zepředu"));
    }

    @Test
    void update_withoutSeoFields_keepsExistingSeoAndSeoUpdatedAt() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));
        Instant seoUpdatedAt = db.get(saved.getId()).getSeoUpdatedAt();

        // admin pošle jen hodnoty z formuláře – žádné SEO pole
        Product edit = baseProduct();
        edit.setId(saved.getId());
        edit.setTitle("Secesní váza (opraveno)");
        service.saveProduct(edit);

        Product loaded = service.findByCustomId("k01234");
        assertThat(loaded.getTitle()).isEqualTo("Secesní váza (opraveno)");
        assertThat(loaded.getSeoTitle()).isEqualTo("Secesní váza z českého skla | Antik");
        assertThat(loaded.getSeoTitleEn()).isEqualTo("Art Nouveau Bohemian glass vase | Antik");
        assertThat(loaded.getSeoFaq()).hasSize(1);
        assertThat(loaded.getImageAlts()).containsKey(IMG);
        assertThat(loaded.getSeoSource()).isEqualTo(SeoSource.MANUAL);
        assertThat(loaded.getSeoUpdatedAt()).isEqualTo(seoUpdatedAt);
    }

    @Test
    void update_onlyChangedCzechSeoField_bumpsSeoUpdatedAt_keepsOtherSeoAndProductFields() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));
        db.get(saved.getId()).setSeoUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));

        Product edit = baseProduct();
        edit.setId(saved.getId());
        edit.setSeoDescription("Nový český popis.");
        edit.setSeoUpdatedAt(Instant.parse("2000-01-01T00:00:00Z")); // klient nemá co nastavovat
        service.saveProduct(edit);

        Product loaded = service.findByCustomId("k01234");
        assertThat(loaded.getSeoDescription()).isEqualTo("Nový český popis.");
        assertThat(loaded.getSeoDescriptionEn()).startsWith("Hand-painted");
        assertThat(loaded.getSeoTitle()).isEqualTo("Secesní váza z českého skla | Antik");
        assertThat(loaded.getSeoUpdatedAt()).isAfter(Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(loaded.getPrice()).isEqualTo(4500.0);
        assertThat(loaded.getStatus()).isEqualTo(ProductStatus.FOR_SALE);
        assertThat(loaded.getPublicated()).isEqualTo(Instant.parse("2026-11-01T10:00:00Z"));
        assertThat(loaded.getKeywords()).containsExactly("váza", "secese");
    }

    @Test
    void update_changedTranslation_marksLanguageManual_doesNotBumpSeoUpdatedAt() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));
        ProductDAO stored = db.get(saved.getId());
        stored.setSeoUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        stored.setSeoTranslatedAt(Instant.parse("2026-01-02T00:00:00Z"));
        stored.setSeoTranslationSource(new HashMap<>(Map.of(
            "en", SeoTranslationSource.MACHINE, "de", SeoTranslationSource.MACHINE)));

        Product edit = baseProduct();
        edit.setId(saved.getId());
        edit.setSeoDescriptionDe("Neue deutsche Beschreibung.");
        edit.setSeoTitleEn(stored.getSeoTitleEn()); // beze změny → en zůstává MACHINE
        // klient nemá co nastavovat
        edit.setSeoTranslatedAt(Instant.parse("2000-01-01T00:00:00Z"));
        edit.setSeoTranslationSource(Map.of("fr", SeoTranslationSource.MANUAL));
        service.saveProduct(edit);

        ProductDAO loaded = db.get(saved.getId());
        assertThat(loaded.getSeoDescriptionDe()).isEqualTo("Neue deutsche Beschreibung.");
        assertThat(loaded.getSeoTranslationSource())
            .containsEntry("de", SeoTranslationSource.MANUAL)
            .containsEntry("en", SeoTranslationSource.MACHINE)
            .doesNotContainKey("fr");
        assertThat(loaded.getSeoUpdatedAt()).isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(loaded.getSeoTranslatedAt()).isEqualTo(Instant.parse("2026-01-02T00:00:00Z"));
    }

    @Test
    void create_withTranslation_marksThatLanguageManual() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));

        ProductDAO loaded = db.get(saved.getId());
        assertThat(loaded.getSeoTranslationSource()).containsOnly(Map.entry("en", SeoTranslationSource.MANUAL));
        assertThat(loaded.getSeoTranslatedAt()).isNull();
    }

    @Test
    void update_explicitEmptyValue_clearsSeoField() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));

        Product edit = baseProduct();
        edit.setId(saved.getId());
        edit.setSeoFaq(List.of());
        service.saveProduct(edit);

        assertThat(service.findByCustomId("k01234").getSeoFaq()).isEmpty();
        assertThat(service.findByCustomId("k01234").getSeoFaqEn()).hasSize(1);
    }

    @Test
    void keywordsAndSeoKeywords_stayIndependent() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));

        // změna štítků nesahá na seoKeywords
        Product edit = baseProduct();
        edit.setId(saved.getId());
        edit.setKeywords(List.of("sklo"));
        service.saveProduct(edit);
        Product loaded = service.findByCustomId("k01234");
        assertThat(loaded.getKeywords()).containsExactly("sklo");
        assertThat(loaded.getSeoKeywords()).containsExactly("secesní váza", "české sklo");

        // změna seoKeywords nesahá na štítky
        Product edit2 = baseProduct();
        edit2.setId(saved.getId());
        edit2.setKeywords(List.of("sklo"));
        edit2.setSeoKeywords(List.of("váza 1905"));
        service.saveProduct(edit2);
        loaded = service.findByCustomId("k01234");
        assertThat(loaded.getKeywords()).containsExactly("sklo");
        assertThat(loaded.getSeoKeywords()).containsExactly("váza 1905");

        // produkt bez SEO: seoKeywords zůstanou null (fallback na keywords řeší web), keywords se nekopírují
        Product other = baseProduct();
        other.setCustomId("k09999");
        service.saveProduct(other);
        Product loadedOther = service.findByCustomId("k09999");
        assertThat(loadedOther.getSeoKeywords()).isNull();
        assertThat(loadedOther.getKeywords()).containsExactly("váza", "secese");
        assertThat(loadedOther.getSeoUpdatedAt()).isNull();
    }

    @Test
    void bulkPut_withoutSeoFields_keepsExistingSeo() {
        Product saved = service.saveProduct(withCsEnSeo(baseProduct()));

        Product edit = baseProduct();
        edit.setId(saved.getId());
        edit.setStatus(ProductStatus.BOOKED);
        List<Product> result = service.saveProducts(List.of(edit));

        assertThat(result.get(0).getStatus()).isEqualTo(ProductStatus.BOOKED);
        assertThat(result.get(0).getSeoTitle()).isEqualTo("Secesní váza z českého skla | Antik");
        assertThat(result.get(0).getAiSummaryEn()).isEqualTo("Art Nouveau Bohemian glass vase, c. 1905.");
    }
}
