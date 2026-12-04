package cz.antik.newsletter.service.antik;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

import cz.antik.newsletter.model.antik.ProductDAO;

/**
 * Null-safe sloučení SEO polí produktu při ukládání.
 *
 * <p>Stávající PUT /products a PUT /products/{id} přepisují celý dokument
 * (repository.save), přitom admin posílá jen hodnoty z formuláře. Aby se SEO
 * obsah neztratil, platí pro každé SEO pole: {@code null} v requestu = beze změny
 * (převezme se uložená hodnota). Smazání pole se dělá explicitně prázdnou
 * hodnotou ({@code ""}, {@code []}, {@code {}}).</p>
 *
 * <p>{@code seoUpdatedAt} řídí server: nastaví se na „teď“, pokud se změnilo
 * kterékoli obsahové SEO pole; jinak zůstane uložená hodnota. Hodnota poslaná
 * klientem se ignoruje. {@code lastUpdated} dál řeší Spring auditing.</p>
 */
final class ProductSeoMerger {

    private record SeoField<T>(Function<ProductDAO, T> getter, BiConsumer<ProductDAO, T> setter) {
        boolean isNull(ProductDAO p) {
            return getter.apply(p) == null;
        }

        void copy(ProductDAO from, ProductDAO to) {
            setter.accept(to, getter.apply(from));
        }

        boolean differs(ProductDAO a, ProductDAO b) {
            return !Objects.equals(getter.apply(a), getter.apply(b));
        }
    }

    /** Obsahová SEO pole – změna kteréhokoli z nich posune seoUpdatedAt. */
    private static final List<SeoField<?>> CONTENT_FIELDS = List.of(
        new SeoField<>(ProductDAO::getSeoTitle, ProductDAO::setSeoTitle),
        new SeoField<>(ProductDAO::getSeoTitleEn, ProductDAO::setSeoTitleEn),
        new SeoField<>(ProductDAO::getSeoTitleDe, ProductDAO::setSeoTitleDe),
        new SeoField<>(ProductDAO::getSeoTitleFr, ProductDAO::setSeoTitleFr),
        new SeoField<>(ProductDAO::getSeoDescription, ProductDAO::setSeoDescription),
        new SeoField<>(ProductDAO::getSeoDescriptionEn, ProductDAO::setSeoDescriptionEn),
        new SeoField<>(ProductDAO::getSeoDescriptionDe, ProductDAO::setSeoDescriptionDe),
        new SeoField<>(ProductDAO::getSeoDescriptionFr, ProductDAO::setSeoDescriptionFr),
        new SeoField<>(ProductDAO::getSeoKeywords, ProductDAO::setSeoKeywords),
        new SeoField<>(ProductDAO::getSeoKeywordsEn, ProductDAO::setSeoKeywordsEn),
        new SeoField<>(ProductDAO::getSeoKeywordsDe, ProductDAO::setSeoKeywordsDe),
        new SeoField<>(ProductDAO::getSeoKeywordsFr, ProductDAO::setSeoKeywordsFr),
        new SeoField<>(ProductDAO::getAiSummary, ProductDAO::setAiSummary),
        new SeoField<>(ProductDAO::getAiSummaryEn, ProductDAO::setAiSummaryEn),
        new SeoField<>(ProductDAO::getAiSummaryDe, ProductDAO::setAiSummaryDe),
        new SeoField<>(ProductDAO::getAiSummaryFr, ProductDAO::setAiSummaryFr),
        new SeoField<>(ProductDAO::getSeoFaq, ProductDAO::setSeoFaq),
        new SeoField<>(ProductDAO::getSeoFaqEn, ProductDAO::setSeoFaqEn),
        new SeoField<>(ProductDAO::getSeoFaqDe, ProductDAO::setSeoFaqDe),
        new SeoField<>(ProductDAO::getSeoFaqFr, ProductDAO::setSeoFaqFr),
        new SeoField<>(ProductDAO::getSeoAttributes, ProductDAO::setSeoAttributes),
        new SeoField<>(ProductDAO::getSeoAttributesEn, ProductDAO::setSeoAttributesEn),
        new SeoField<>(ProductDAO::getSeoAttributesDe, ProductDAO::setSeoAttributesDe),
        new SeoField<>(ProductDAO::getSeoAttributesFr, ProductDAO::setSeoAttributesFr),
        new SeoField<>(ProductDAO::getImageAlts, ProductDAO::setImageAlts),
        new SeoField<>(ProductDAO::getImageAltsEn, ProductDAO::setImageAltsEn),
        new SeoField<>(ProductDAO::getImageAltsDe, ProductDAO::setImageAltsDe),
        new SeoField<>(ProductDAO::getImageAltsFr, ProductDAO::setImageAltsFr)
    );

    /** Metadata – zachovává se při null, ale samo o sobě seoUpdatedAt neposouvá. */
    private static final SeoField<?> SOURCE_FIELD =
        new SeoField<>(ProductDAO::getSeoSource, ProductDAO::setSeoSource);

    private ProductSeoMerger() {
    }

    /**
     * Doplní do {@code incoming} chybějící (null) SEO pole z {@code existing}
     * a nastaví {@code seoUpdatedAt}. {@code existing} může být null (nový produkt).
     */
    static void merge(ProductDAO incoming, ProductDAO existing, Instant now) {
        if (existing == null) {
            boolean anySeo = CONTENT_FIELDS.stream().anyMatch(f -> !f.isNull(incoming));
            incoming.setSeoUpdatedAt(anySeo ? now : null);
            return;
        }

        boolean changed = false;
        for (SeoField<?> f : CONTENT_FIELDS) {
            if (f.isNull(incoming)) {
                f.copy(existing, incoming);
            } else if (f.differs(incoming, existing)) {
                changed = true;
            }
        }
        if (SOURCE_FIELD.isNull(incoming)) {
            SOURCE_FIELD.copy(existing, incoming);
        }
        incoming.setSeoUpdatedAt(changed ? now : existing.getSeoUpdatedAt());
    }
}
