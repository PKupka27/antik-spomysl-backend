package cz.antik.newsletter.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.TypedAggregation;
import org.springframework.data.mongodb.core.query.Query;

import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;

class ProductRepositoryImplKeywordFilterTest {

    private MongoTemplate mongoTemplate;
    private ProductRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        mongoTemplate = mock(MongoTemplate.class);
        when(mongoTemplate.count(any(Query.class), eq(ProductDAO.class))).thenReturn(0L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDAO.class))).thenReturn(Collections.emptyList());
        repository = new ProductRepositoryImpl(mongoTemplate);
    }

    private static boolean keywordMatches(String keyword, String element) {
        // Mongo option "i" ~ CASE_INSENSITIVE; UNICODE_CASE for Czech letters
        return Pattern.compile(ProductRepositoryImpl.keywordExactRegex(keyword),
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
            .matcher(element).find();
    }

    @Test
    void keywordRegex_isExactWholeElement_caseInsensitive() {
        assertThat(keywordMatches("dub", "dub")).isTrue();
        assertThat(keywordMatches("dub", "DUB")).isTrue();
        assertThat(keywordMatches("Dub", "dub")).isTrue();
        assertThat(keywordMatches("  dub ", "dub")).isTrue();
        assertThat(keywordMatches("dub", "dubový")).isFalse();
        assertThat(keywordMatches("dub", "starý dub")).isFalse();
        assertThat(keywordMatches("dub", "Dubaj")).isFalse();
        assertThat(keywordMatches("Čechy", "čechy")).isTrue();
    }

    @Test
    void keywordRegex_escapesMetacharacters() {
        assertThat(keywordMatches(".*", "dub")).isFalse();
        assertThat(keywordMatches("d.b", "dub")).isFalse();
        assertThat(keywordMatches("a|dub", "dub")).isFalse();
        assertThat(keywordMatches("19. století (empír)", "19. století (empír)")).isTrue();
        assertThat(keywordMatches("c++", "C++")).isTrue();
    }

    @Test
    void keywordFilter_addsExactKeywordsCriterion_andDoesNotTriggerScoredSearch() {
        ProductFilterRequest f = new ProductFilterRequest();
        f.setKeyword("dub");

        repository.search(f, PageRequest.of(0, 12), null);

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDAO.class));
        verify(mongoTemplate, never()).aggregate(any(TypedAggregation.class), eq(ProductDAO.class));

        Document queryDoc = captor.getValue().getQueryObject();
        Object keywordsCond = findField(queryDoc, "keywords");
        assertThat(keywordsCond).isInstanceOf(Pattern.class);
        Pattern p = (Pattern) keywordsCond;
        assertThat(p.pattern()).isEqualTo("^dub$");
        assertThat(p.flags() & Pattern.CASE_INSENSITIVE).isNotZero();
        // title/description are not involved in the keyword filter
        assertThat(findField(queryDoc, "title")).isNull();
        assertThat(findField(queryDoc, "description")).isNull();
    }

    @Test
    void blankKeyword_addsNoKeywordsCriterion() {
        ProductFilterRequest f = new ProductFilterRequest();
        f.setKeyword("   ");

        repository.search(f, PageRequest.of(0, 12), null);

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDAO.class));
        assertThat(findField(captor.getValue().getQueryObject(), "keywords")).isNull();
    }

    /** Recursively looks up a field inside a query document ($and arrays included). */
    private static Object findField(Object node, String field) {
        if (node instanceof Document doc) {
            if (doc.containsKey(field)) return doc.get(field);
            for (Object v : doc.values()) {
                Object r = findField(v, field);
                if (r != null) return r;
            }
        } else if (node instanceof List<?> list) {
            for (Object v : list) {
                Object r = findField(v, field);
                if (r != null) return r;
            }
        }
        return null;
    }
}
