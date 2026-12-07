package cz.antik.newsletter.repository;

import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.SeoTranslationSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Dotaz na čekající SEO překlady a podmíněný zápis (bez reálné Mongo DB). */
class ProductRepositoryImplSeoTranslationTest {

    private MongoTemplate mongoTemplate;
    private ProductRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        mongoTemplate = mock(MongoTemplate.class);
        repository = new ProductRepositoryImpl(mongoTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pendingFilter_notDraft_hasCzechSeo_andChangedSinceLastTranslation() {
        Document f = ProductRepositoryImpl.pendingSeoTranslationFilter();

        assertThat(f.get("status")).isEqualTo(new Document("$ne", "DRAFT"));
        List<Document> and = (List<Document>) f.get("$and");
        List<Document> hasCzech = (List<Document>) and.get(0).get("$or");
        assertThat(hasCzech).extracting(d -> d.keySet().iterator().next())
            .containsExactlyInAnyOrder("seoTitle", "seoDescription", "aiSummary", "seoKeywords.0",
                "seoFaq.0", "seoAttributes", "imageAlts.0");
        // jen česká pole – překlady samy o sobě produkt do fronty nedostanou
        assertThat(hasCzech).extracting(d -> d.keySet().iterator().next())
            .noneMatch(k -> k.matches(".*(En|De|Fr)(\\.0)?$"));

        List<Document> changed = (List<Document>) and.get(1).get("$or");
        assertThat(changed.get(0)).isEqualTo(new Document("seoTranslatedAt", null));
        assertThat(changed.get(1)).isEqualTo(new Document("$expr",
            new Document("$gt", List.of("$seoUpdatedAt", "$seoTranslatedAt"))));
    }

    @Test
    void findPending_appliesLimitSortAndSeoOnlyProjection() {
        repository.findPendingSeoTranslation(100);

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDAO.class));
        Query q = captor.getValue();
        assertThat(q.getLimit()).isEqualTo(100);
        assertThat(q.getSortObject()).isEqualTo(new Document("seoUpdatedAt", 1));
        assertThat(q.getFieldsObject().keySet())
            .contains("seoTitle", "seoTitleEn", "imageAltsFr", "seoUpdatedAt", "seoTranslatedAt", "seoTranslationSource")
            .doesNotContain("price", "keywords", "description");
    }

    @Test
    void conditionalUpdate_matchesIdSeoUpdatedAtAndSource_returnsFalseWhenNoMatch() {
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(ProductDAO.class)))
            .thenReturn(UpdateResult.acknowledged(0, 0L, null));
        Instant seoUpdatedAt = Instant.parse("2026-12-03T08:00:00Z");
        Map<String, SeoTranslationSource> expected = new HashMap<>();
        expected.put("en", null);
        expected.put("de", SeoTranslationSource.MACHINE);

        boolean written = repository.updateSeoTranslationIfUnchanged("p1", seoUpdatedAt, expected,
            new Update().set("seoTitleEn", "x"));

        assertThat(written).isFalse();
        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).updateFirst(captor.capture(), any(Update.class), eq(ProductDAO.class));
        Document q = captor.getValue().getQueryObject();
        assertThat(q.get("_id")).isEqualTo("p1");
        assertThat(q.get("seoUpdatedAt")).isEqualTo(seoUpdatedAt);
        assertThat(q).containsKey("seoTranslationSource.en");
        assertThat(q.get("seoTranslationSource.en")).isNull();
        assertThat(q.get("seoTranslationSource.de")).isEqualTo("MACHINE");
    }

    @Test
    void conditionalUpdate_returnsTrueWhenMatched() {
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(ProductDAO.class)))
            .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        assertThat(repository.updateSeoTranslationIfUnchanged("p1", null, Map.of(), new Update())).isTrue();
    }

    // ─── oprava strojových překladů (useknutý popis, titulek se značkou) ───────

    private static final Instant TRANSLATED = Instant.parse("2026-12-05T10:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-12-04T10:00:00Z");

    /** Produkt s českým SEO, přeložený po poslední změně, s kompletními popisy a čistými titulky. */
    private static Document cleanTranslated() {
        Document d = new Document("status", "FOR_SALE")
            .append("seoTitle", "Skleněná plastika Diana lovkyně")
            .append("seoDescription", "Skleněná plastika z Železného Brodu. Osobní odběr ve Spomyšli.")
            .append("seoUpdatedAt", UPDATED)
            .append("seoTranslatedAt", TRANSLATED)
            .append("seoTranslationSource", new Document("en", "MACHINE").append("de", "MACHINE").append("fr", "MACHINE"));
        d.append("seoTitleEn", "Glass sculpture Diana the huntress")
            .append("seoTitleDe", "Glasplastik Diana als Jägerin")
            .append("seoTitleFr", "Diane chasseresse, groupe en verre de Železný Brod")
            .append("seoDescriptionEn", "Glass sculpture from Železný Brod. Pickup in Spomyšl.")
            .append("seoDescriptionDe", "Glasplastik aus Železný Brod. Abholung in Spomyšl.")
            .append("seoDescriptionFr", "Groupe en verre de Železný Brod. Retrait à Spomyšl (« sur place »).");
        return d;
    }

    private static boolean pending(Document product) {
        return FilterMatcher.matches(ProductRepositoryImpl.pendingSeoTranslationFilter(), product);
    }

    @Test
    void cleanTranslatedProduct_notPending() {
        assertThat(pending(cleanTranslated())).isFalse();
    }

    @Test
    void machineDeDescriptionWithoutFinalStop_isPending() {
        Document p = cleanTranslated().append("seoDescriptionDe", "Glasplastik aus Železný Brod. Abholung in");
        assertThat(pending(p)).isTrue();
    }

    @Test
    void deDescriptionWithoutFinalStop_noSourceYet_isPending() {
        Document p = cleanTranslated().append("seoDescriptionDe", "Glasplastik aus Železný Brod. Abholung in");
        p.remove("seoTranslationSource");
        assertThat(pending(p)).isTrue();
    }

    @Test
    void manualDeDescriptionWithoutFinalStop_notPending() {
        Document p = cleanTranslated().append("seoDescriptionDe", "Glasplastik aus Železný Brod. Abholung in");
        ((Document) p.get("seoTranslationSource")).append("de", "MANUAL");
        assertThat(pending(p)).isFalse();
    }

    @Test
    void enOrDeTitleWithBrandSuffix_isPending_unlessManual() {
        assertThat(pending(cleanTranslated().append("seoTitleEn", "Glass Sculpture Diana Hunting | Antik"))).isTrue();
        assertThat(pending(cleanTranslated().append("seoTitleDe", "Glasplastur Diana |  antik spomyšl "))).isTrue();

        Document manual = cleanTranslated().append("seoTitleEn", "Glass Sculpture Diana Hunting | Antik");
        ((Document) manual.get("seoTranslationSource")).append("en", "MANUAL");
        assertThat(pending(manual)).isFalse();
    }

    @Test
    void draft_neverPending() {
        Document p = cleanTranslated().append("status", "DRAFT").append("seoDescriptionDe", "Abholung in");
        assertThat(pending(p)).isFalse();
    }

    @Test
    void projection_containsAllFieldsReadByFilterAndJob() {
        repository.findPendingSeoTranslation(100);
        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDAO.class));
        assertThat(captor.getValue().getFieldsObject().keySet()).contains(
            "status", "seoUpdatedAt", "seoTranslatedAt", "seoTranslationSource",
            "seoTitle", "seoDescription", "aiSummary",
            "seoTitleEn", "seoTitleDe", "seoTitleFr", "seoDescriptionEn", "seoDescriptionDe", "seoDescriptionFr");
    }

    /**
     * Minimální vyhodnocení Mongo filtru nad dokumentem – jen operátory, které používá
     * pendingSeoTranslationFilter ($and, $or, $ne, $nin, $not, $exists, regex, $expr/$gt, rovnost).
     * Není to Mongo; reálné chování dotazu ověří až běh proti DB.
     */
    static final class FilterMatcher {
        @SuppressWarnings("unchecked")
        static boolean matches(Document filter, Document doc) {
            for (Map.Entry<String, Object> e : filter.entrySet()) {
                String key = e.getKey();
                Object cond = e.getValue();
                boolean ok = switch (key) {
                    case "$and" -> ((List<Document>) cond).stream().allMatch(f -> matches(f, doc));
                    case "$or" -> ((List<Document>) cond).stream().anyMatch(f -> matches(f, doc));
                    case "$expr" -> expr((Document) cond, doc);
                    default -> field(get(doc, key), cond);
                };
                if (!ok) {
                    return false;
                }
            }
            return true;
        }

        private static Object get(Document doc, String path) {
            Object cur = doc;
            for (String part : path.split("\\.")) {
                if (cur instanceof Document d) {
                    cur = d.get(part);
                } else if (cur instanceof List<?> l && part.matches("\\d+")) {
                    int i = Integer.parseInt(part);
                    cur = i < l.size() ? l.get(i) : null;
                } else {
                    return null;
                }
            }
            return cur;
        }

        @SuppressWarnings("unchecked")
        private static boolean field(Object value, Object cond) {
            if (cond instanceof Pattern p) {
                return value instanceof String s && p.matcher(s).find();
            }
            if (cond instanceof Document ops && !ops.isEmpty() && ops.keySet().iterator().next().startsWith("$")) {
                for (Map.Entry<String, Object> op : ops.entrySet()) {
                    boolean ok = switch (op.getKey()) {
                        case "$ne" -> !java.util.Objects.equals(value, op.getValue());
                        case "$nin" -> ((List<Object>) op.getValue()).stream()
                            .noneMatch(x -> java.util.Objects.equals(x, value));
                        case "$exists" -> (value != null) == (Boolean) op.getValue();
                        case "$not" -> !field(value, op.getValue());
                        default -> throw new IllegalArgumentException("Unsupported operator " + op.getKey());
                    };
                    if (!ok) {
                        return false;
                    }
                }
                return true;
            }
            return java.util.Objects.equals(value, cond);
        }

        @SuppressWarnings("unchecked")
        private static boolean expr(Document e, Document doc) {
            List<Object> args = (List<Object>) e.get("$gt");
            if (args == null) {
                throw new IllegalArgumentException("Unsupported $expr " + e.toJson());
            }
            Object a = get(doc, ((String) args.get(0)).substring(1));
            Object b = get(doc, ((String) args.get(1)).substring(1));
            if (a == null) {
                return false;
            }
            return b == null || ((Comparable<Object>) a).compareTo(b) > 0;
        }
    }
}
