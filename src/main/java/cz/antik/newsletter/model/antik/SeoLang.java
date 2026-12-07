package cz.antik.newsletter.model.antik;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Cílové jazyky překladu SEO obsahu a přístup k jejich polím.
 * Pořadí polí v {@link #CZECH} a {@link #fields()} je stejné
 * (seoTitle, seoDescription, seoKeywords, aiSummary, seoFaq, seoAttributes, imageAlts),
 * takže {@code CZECH.get(i)} je zdrojem pro {@code lang.fields().get(i)}.
 */
public enum SeoLang {
    EN("en"),
    DE("de"),
    FR("fr");

    /** Jedno SEO pole produktu; {@code name} je zároveň název pole v MongoDB. */
    public record Field<T>(String name, Function<ProductDAO, T> getter, BiConsumer<ProductDAO, T> setter) {
        public T get(ProductDAO p) {
            return getter.apply(p);
        }

        public void set(ProductDAO p, T value) {
            setter.accept(p, value);
        }

        public void copy(ProductDAO from, ProductDAO to) {
            setter.accept(to, getter.apply(from));
        }
    }

    /**
     * Konec kompletní věty: . ! ? případně za ní uzavírací uvozovka/závorka a bílé znaky.
     * Stejný výraz používá Java (TranslationService) i Mongo filtr čekajících překladů.
     */
    public static final String SENTENCE_END_REGEX = "[.!?][\"')\\]]?\\s*$";

    /** Značka webu na konci titulku („… | Antik“, „… – Antik Spomyšl“); web ji přidává sám. */
    public static final String BRAND_SUFFIX_REGEX = "\\s*[|–-]\\s*Antik(\\s+Spomyšl)?\\s*$";

    /** Česká (zdrojová) SEO pole. */
    public static final List<Field<?>> CZECH = List.of(
        new Field<>("seoTitle", ProductDAO::getSeoTitle, ProductDAO::setSeoTitle),
        new Field<>("seoDescription", ProductDAO::getSeoDescription, ProductDAO::setSeoDescription),
        new Field<>("seoKeywords", ProductDAO::getSeoKeywords, ProductDAO::setSeoKeywords),
        new Field<>("aiSummary", ProductDAO::getAiSummary, ProductDAO::setAiSummary),
        new Field<>("seoFaq", ProductDAO::getSeoFaq, ProductDAO::setSeoFaq),
        new Field<>("seoAttributes", ProductDAO::getSeoAttributes, ProductDAO::setSeoAttributes),
        new Field<>("imageAlts", ProductDAO::getImageAlts, ProductDAO::setImageAlts)
    );

    private static final List<Field<?>> EN_FIELDS = List.of(
        new Field<>("seoTitleEn", ProductDAO::getSeoTitleEn, ProductDAO::setSeoTitleEn),
        new Field<>("seoDescriptionEn", ProductDAO::getSeoDescriptionEn, ProductDAO::setSeoDescriptionEn),
        new Field<>("seoKeywordsEn", ProductDAO::getSeoKeywordsEn, ProductDAO::setSeoKeywordsEn),
        new Field<>("aiSummaryEn", ProductDAO::getAiSummaryEn, ProductDAO::setAiSummaryEn),
        new Field<>("seoFaqEn", ProductDAO::getSeoFaqEn, ProductDAO::setSeoFaqEn),
        new Field<>("seoAttributesEn", ProductDAO::getSeoAttributesEn, ProductDAO::setSeoAttributesEn),
        new Field<>("imageAltsEn", ProductDAO::getImageAltsEn, ProductDAO::setImageAltsEn)
    );

    private static final List<Field<?>> DE_FIELDS = List.of(
        new Field<>("seoTitleDe", ProductDAO::getSeoTitleDe, ProductDAO::setSeoTitleDe),
        new Field<>("seoDescriptionDe", ProductDAO::getSeoDescriptionDe, ProductDAO::setSeoDescriptionDe),
        new Field<>("seoKeywordsDe", ProductDAO::getSeoKeywordsDe, ProductDAO::setSeoKeywordsDe),
        new Field<>("aiSummaryDe", ProductDAO::getAiSummaryDe, ProductDAO::setAiSummaryDe),
        new Field<>("seoFaqDe", ProductDAO::getSeoFaqDe, ProductDAO::setSeoFaqDe),
        new Field<>("seoAttributesDe", ProductDAO::getSeoAttributesDe, ProductDAO::setSeoAttributesDe),
        new Field<>("imageAltsDe", ProductDAO::getImageAltsDe, ProductDAO::setImageAltsDe)
    );

    private static final List<Field<?>> FR_FIELDS = List.of(
        new Field<>("seoTitleFr", ProductDAO::getSeoTitleFr, ProductDAO::setSeoTitleFr),
        new Field<>("seoDescriptionFr", ProductDAO::getSeoDescriptionFr, ProductDAO::setSeoDescriptionFr),
        new Field<>("seoKeywordsFr", ProductDAO::getSeoKeywordsFr, ProductDAO::setSeoKeywordsFr),
        new Field<>("aiSummaryFr", ProductDAO::getAiSummaryFr, ProductDAO::setAiSummaryFr),
        new Field<>("seoFaqFr", ProductDAO::getSeoFaqFr, ProductDAO::setSeoFaqFr),
        new Field<>("seoAttributesFr", ProductDAO::getSeoAttributesFr, ProductDAO::setSeoAttributesFr),
        new Field<>("imageAltsFr", ProductDAO::getImageAltsFr, ProductDAO::setImageAltsFr)
    );

    private final String key;

    SeoLang(String key) {
        this.key = key;
    }

    /** Klíč v {@code seoTranslationSource} (en/de/fr). */
    public String key() {
        return key;
    }

    public List<Field<?>> fields() {
        return switch (this) {
            case EN -> EN_FIELDS;
            case DE -> DE_FIELDS;
            case FR -> FR_FIELDS;
        };
    }

    /** Má jazyk aspoň jedno neprázdné SEO pole? */
    public boolean hasContent(ProductDAO p) {
        return fields().stream().anyMatch(f -> !isEmpty(f.get(p)));
    }

    /** Ruční překlad s neprázdnou hodnotou – job ho nesmí přepsat. */
    public boolean isLockedManual(ProductDAO p) {
        Map<String, SeoTranslationSource> src = p.getSeoTranslationSource();
        return src != null && src.get(key) == SeoTranslationSource.MANUAL && hasContent(p);
    }

    public static boolean hasCzechContent(ProductDAO p) {
        return CZECH.stream().anyMatch(f -> !isEmpty(f.get(p)));
    }

    /** null, prázdný/bílý text, prázdná kolekce/mapa, SeoAttributes bez hodnot. */
    public static boolean isEmpty(Object v) {
        if (v == null) {
            return true;
        }
        if (v instanceof String s) {
            return s.isBlank();
        }
        if (v instanceof Collection<?> c) {
            return c.isEmpty();
        }
        if (v instanceof Map<?, ?> m) {
            return m.isEmpty();
        }
        if (v instanceof SeoAttributes a) {
            return Stream.of(a.getAuthor(), a.getPeriod(), a.getStyle(), a.getMaterial(),
                    a.getTechnique(), a.getOrigin(), a.getWeight())
                .allMatch(x -> x == null || x.isBlank());
        }
        return false;
    }
}
