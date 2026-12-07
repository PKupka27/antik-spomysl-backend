package cz.antik.newsletter.repository;

import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.TypedAggregation;
import org.springframework.data.mongodb.core.query.BasicQuery;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.antik.SeoLang;
import cz.antik.newsletter.model.antik.SeoTranslationSource;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class ProductRepositoryImpl implements ProductRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ProductDAO> search(ProductFilterRequest f, Pageable pageable, Sort sort) {
        List<Criteria> base = buildBaseCriteria(f);

        String q = f.getQ();
        if (q == null || q.isBlank()) {
            return executeSimpleQuery(base, pageable, sort, f);
        }
        return executeScoredSearch(base, q.trim(), pageable, sort);
    }

    // ─── Base criteria (visibility + filters, no fulltext) ───────────────────

    private List<Criteria> buildBaseCriteria(ProductFilterRequest f) {
        List<Criteria> and = new ArrayList<>();

        if (!f.isFromAdmin()) {
            and.add(Criteria.where("status").ne(ProductStatus.DRAFT));
        }
        if (!f.isFromAdmin() && !f.isLoggedIn()) {
            and.add(Criteria.where("placement").ne(ProductPlacement.RENTAL));
        }
        if (notEmpty(f.getPlacements())) {
            and.add(Criteria.where("placement").in(f.getPlacements()));
        }
        if (notEmpty(f.getStatuses())) {
            and.add(Criteria.where("status").in(f.getStatuses()));
        }
        if (f.getPriceFrom() != null || f.getPriceTo() != null) {
            Criteria priceC = Criteria.where("price");
            if (f.getPriceFrom() != null) priceC = priceC.gte(f.getPriceFrom());
            if (f.getPriceTo() != null)   priceC = priceC.lte(f.getPriceTo());
            and.add(priceC);
        }
        if (notEmpty(f.getCategories())) {
            and.add(Criteria.where("categories").in(f.getCategories()));
        }
        if (notEmpty(f.getSubcategories())) {
            and.add(Criteria.where("subcategories").in(f.getSubcategories()));
        }
        if (f.getUsernameCreation() != null && !f.getUsernameCreation().isBlank()) {
            and.add(Criteria.where("usernameCreation").is(f.getUsernameCreation()));
        }
        if (f.getUsernameUpdate() != null && !f.getUsernameUpdate().isBlank()) {
            and.add(Criteria.where("usernameUpdate").is(f.getUsernameUpdate()));
        }
        if (f.getRentalPlacement() != null && !f.getRentalPlacement().isBlank()) {
            and.add(Criteria.where("rentalPlacement").is(f.getRentalPlacement()));
        }
        if (f.getRentalSection() != null && !f.getRentalSection().isBlank()) {
            and.add(Criteria.where("rentalSection").is(f.getRentalSection()));
        }
        if (f.getCategory() != null && !f.getCategory().isBlank()) {
            and.add(Criteria.where("categories").is(f.getCategory()));
        }
        if (f.getExcludedCustomId() != null) {
            and.add(Criteria.where("customId").ne(f.getExcludedCustomId()));
        }
        if (f.getKeyword() != null && !f.getKeyword().isBlank()) {
            // exact (whole element), case-insensitive match of one element of keywords array
            and.add(Criteria.where("keywords").regex(keywordExactRegex(f.getKeyword()), "i"));
        }
        return and;
    }

    /** ^&lt;literal keyword&gt;$ — regex metacharacters escaped, so the match is literal and whole-element. */
    static String keywordExactRegex(String keyword) {
        String trimmed = keyword.trim();
        StringBuilder sb = new StringBuilder(trimmed.length() + 8).append('^');
        for (char ch : trimmed.toCharArray()) {
            if ("\\^$.|?*+()[]{}".indexOf(ch) >= 0) sb.append('\\');
            sb.append(ch);
        }
        return sb.append('$').toString();
    }

    // ─── Simple query (no fulltext, original behaviour) ───────────────────────

    private Page<ProductDAO> executeSimpleQuery(List<Criteria> base, Pageable pageable, Sort sort, ProductFilterRequest f) {
        Query query = new Query();
        if (!base.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(base.toArray(new Criteria[0])));
        }
        long total = mongoTemplate.count(query, ProductDAO.class);
        if (sort != null)     query.with(sort);
        if (pageable != null) query.with(pageable);
        if (f.getLimit() != null) query.limit(f.getLimit());
        return new PageImpl<>(mongoTemplate.find(query, ProductDAO.class), pageable, total);
    }

    // ─── Scored aggregation search ────────────────────────────────────────────

    /**
     * Relevance scoring:
     *   customId exact match  → 200   (user searched by product ID, full match)
     *   customId partial      → 150   (user typed prefix/substring of product ID)
     *   title   whole word    → 100   (primary: full word in name)
     *   title   partial       →  50   (secondary: substring in name)
     *   description whole     →  20   (tertiary: full word in description)
     *   description partial   →   5   (quaternary: substring in description)
     *   keywords partial      →   3   (last resort)
     *
     * "Whole word" = preceded and followed by a non-word character or string boundary.
     */
    private Page<ProductDAO> executeScoredSearch(List<Criteria> base, String q, Pageable pageable, Sort sort) {
        String partial = diacriticSensitiveRegex(q);
        // (?:^|\W) … (?:\W|$) — word boundary that works for Czech diacritics
        String wholeWord = "(?:^|\\W)" + partial + "(?:\\W|$)";
        String exactId   = "^" + partial + "$";

        // $match: base filters AND (partial match on any searchable field)
        Criteria searchOr = new Criteria().orOperator(
            Criteria.where("customId").regex(partial, "i"),
            Criteria.where("title").regex(partial, "i"),
            Criteria.where("description").regex(partial, "i"),
            Criteria.where("keywords").regex(partial, "i")
        );
        List<Criteria> allCriteria = new ArrayList<>(base);
        allCriteria.add(searchOr);
        Criteria matchCriteria = allCriteria.size() == 1
            ? allCriteria.get(0)
            : new Criteria().andOperator(allCriteria.toArray(new Criteria[0]));

        // Count before pagination
        long total = mongoTemplate.count(new Query(matchCriteria), ProductDAO.class);

        // Build pipeline
        List<AggregationOperation> pipeline = new ArrayList<>();
        pipeline.add(Aggregation.match(matchCriteria));
        pipeline.add(scoringStage(partial, wholeWord, exactId));
        pipeline.add(sortStage(sort));
        if (pageable != null) {
            pipeline.add(Aggregation.skip(pageable.getOffset()));
            pipeline.add(Aggregation.limit(pageable.getPageSize()));
        }

        TypedAggregation<ProductDAO> agg = Aggregation.newAggregation(ProductDAO.class, pipeline);
        List<ProductDAO> data = mongoTemplate.aggregate(agg, ProductDAO.class).getMappedResults();
        return new PageImpl<>(data, pageable, total);
    }

    /**
     * $addFields stage: adds "_score" to each document.
     * Nested $cond gives only the highest applicable score per field (no double-counting).
     */
    private static AggregationOperation scoringStage(String partial, String wholeWord, String exactId) {
        Document score = new Document("$add", Arrays.asList(
            // customId: exact match → 200, partial match → 150, else 0
            cond(
                regexMatch(ifNull("$customId"), exactId, "i"), 200,
                cond(regexMatch(ifNull("$customId"), partial, "i"), 150, 0)
            ),

            // title: whole word → 100, else partial → 50, else 0
            cond(
                regexMatch(ifNull("$title"), wholeWord, "i"), 100,
                cond(regexMatch(ifNull("$title"), partial, "i"), 50, 0)
            ),

            // description: whole word → 20, else partial → 5, else 0
            cond(
                regexMatch(ifNull("$description"), wholeWord, "i"), 20,
                cond(regexMatch(ifNull("$description"), partial, "i"), 5, 0)
            ),

            // keywords (array): any element matches partial → 3, else 0
            cond(keywordsMatchAny(partial), 3, 0)
        ));

        return ctx -> new Document("$addFields", new Document("_score", score));
    }

    private static AggregationOperation sortStage(Sort sort) {
        return ctx -> {
            // _score DESC always first, then the caller's sort
            Document sortDoc = new Document("_score", -1);
            if (sort != null) {
                sort.forEach(order ->
                    sortDoc.append(order.getProperty(), order.isAscending() ? 1 : -1)
                );
            }
            return new Document("$sort", sortDoc);
        };
    }

    // ─── Expression helpers ───────────────────────────────────────────────────

    /** { $cond: [ condition, thenVal, elseVal ] } */
    private static Document cond(Object condition, Object thenVal, Object elseVal) {
        return new Document("$cond", Arrays.asList(condition, thenVal, elseVal));
    }

    /** { $regexMatch: { input: <input>, regex: <regex>, options: <options> } } */
    private static Document regexMatch(Object input, String regex, String options) {
        return new Document("$regexMatch",
            new Document("input", input).append("regex", regex).append("options", options));
    }

    /** { $ifNull: [ "$field", "" ] } — avoids regexMatch error on null strings */
    private static Document ifNull(String fieldRef) {
        return new Document("$ifNull", Arrays.asList(fieldRef, ""));
    }

    /**
     * Returns true if any element of the keywords array matches the partial regex.
     * { $gt: [ { $size: { $filter: { input: {$ifNull:["$keywords",[]]}, as:"kw",
     *            cond: {$regexMatch:{input:"$$kw", regex:..., options:"i"}} } } }, 0 ] }
     */
    private static Document keywordsMatchAny(String partial) {
        Document filterExpr = new Document("$filter",
            new Document("input", new Document("$ifNull", Arrays.asList("$keywords", Collections.emptyList())))
                .append("as", "kw")
                .append("cond", regexMatch("$$kw", partial, "i")));
        return new Document("$gt", Arrays.asList(new Document("$size", filterExpr), 0));
    }

    // ─── SEO translation ──────────────────────────────────────────────────────

    @Override
    public List<ProductDAO> findPendingSeoTranslation(int limit) {
        BasicQuery query = new BasicQuery(pendingSeoTranslationFilter(), seoProjection());
        query.with(Sort.by(Sort.Direction.ASC, "seoUpdatedAt")).limit(limit);
        return mongoTemplate.find(query, ProductDAO.class);
    }

    @Override
    public boolean updateSeoTranslationIfUnchanged(String id, Instant expectedSeoUpdatedAt,
                                                   Map<String, SeoTranslationSource> expectedSource,
                                                   Update update) {
        Criteria c = Criteria.where("_id").is(id).and("seoUpdatedAt").is(expectedSeoUpdatedAt);
        expectedSource.forEach((lang, src) ->
            c.and("seoTranslationSource." + lang).is(src == null ? null : src.name()));
        return mongoTemplate.updateFirst(new Query(c), update, ProductDAO.class).getMatchedCount() > 0;
    }

    static Document pendingSeoTranslationFilter() {
        List<Document> hasCzechSeo = List.of(
            new Document("seoTitle", new Document("$nin", Arrays.asList(null, ""))),
            new Document("seoDescription", new Document("$nin", Arrays.asList(null, ""))),
            new Document("aiSummary", new Document("$nin", Arrays.asList(null, ""))),
            new Document("seoKeywords.0", new Document("$exists", true)),
            new Document("seoFaq.0", new Document("$exists", true)),
            new Document("seoAttributes", new Document("$nin", Arrays.asList(null, new Document()))),
            new Document("imageAlts.0", new Document("$exists", true))
        );
        List<Document> needsTranslation = new ArrayList<>(List.of(
            new Document("seoTranslatedAt", null),
            new Document("$expr", new Document("$gt", List.of("$seoUpdatedAt", "$seoTranslatedAt")))
        ));
        // strojový překlad, který je třeba opravit: useknutý meta popis / titulek se značkou webu
        for (SeoLang lang : SeoLang.values()) {
            String suffix = lang.fields().get(0).name().substring("seoTitle".length()); // En/De/Fr
            needsTranslation.add(notManual(lang).append("seoDescription" + suffix, new Document("$nin", Arrays.asList(null, ""))
                .append("$not", Pattern.compile(SeoLang.SENTENCE_END_REGEX))));
            if (lang != SeoLang.FR) {
                needsTranslation.add(notManual(lang).append("seoTitle" + suffix,
                    Pattern.compile(BRAND_SUFFIX_IN_TITLE, Pattern.CASE_INSENSITIVE)));
            }
        }
        return new Document("status", new Document("$ne", ProductStatus.DRAFT.name()))
            .append("$and", List.of(new Document("$or", hasCzechSeo), new Document("$or", needsTranslation)));
    }

    /** EN/DE titulek uložený se značkou webu („… | Antik“), kterou web přidává sám. */
    static final String BRAND_SUFFIX_IN_TITLE = "\\|\\s*Antik(\\s+Spomyšl)?\\s*$";

    /** Jazyk není ruční překlad (MANUAL s hodnotou se nepřepisuje). */
    private static Document notManual(SeoLang lang) {
        return new Document("seoTranslationSource." + lang.key(),
            new Document("$ne", SeoTranslationSource.MANUAL.name()));
    }

    private static Document seoProjection() {
        Document fields = new Document("status", 1)
            .append("seoUpdatedAt", 1)
            .append("seoTranslatedAt", 1)
            .append("seoTranslationSource", 1);
        SeoLang.CZECH.forEach(f -> fields.append(f.name(), 1));
        for (SeoLang lang : SeoLang.values()) {
            lang.fields().forEach(f -> fields.append(f.name(), 1));
        }
        return fields;
    }

    // ─── Misc helpers ─────────────────────────────────────────────────────────

    private static boolean notEmpty(List<?> l) {
        return l != null && !l.isEmpty();
    }

    private static String diacriticSensitiveRegex(String input) {
        if (input == null) return null;
        return input
            .replaceAll("a", "[aáàäâ]")
            .replaceAll("A", "[Aaáàäâ]")
            .replaceAll("e", "[eéëèě]")
            .replaceAll("E", "[Eeéëèě]")
            .replaceAll("i", "[iíïì]")
            .replaceAll("I", "[Iiíïì]")
            .replaceAll("o", "[oóöò]")
            .replaceAll("O", "[Ooóöò]")
            .replaceAll("u", "[uüúùů]")
            .replaceAll("U", "[Uüúùů]")
            .replaceAll("y", "[yý]")
            .replaceAll("Y", "[Yý]")
            .replaceAll("s", "[sš]")
            .replaceAll("S", "[Sš]")
            .replaceAll("c", "[cč]")
            .replaceAll("C", "[Cč]")
            .replaceAll("r", "[rř]")
            .replaceAll("R", "[Rř]")
            .replaceAll("z", "[zž]")
            .replaceAll("Z", "[Zž]")
            .replaceAll("n", "[nň]")
            .replaceAll("N", "[Nň]")
            .replaceAll("d", "[dď]")
            .replaceAll("D", "[Dď]")
            .replaceAll("t", "[tť]")
            .replaceAll("T", "[Tť]");
    }
}
