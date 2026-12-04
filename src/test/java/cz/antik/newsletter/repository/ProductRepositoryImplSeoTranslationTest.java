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
}
