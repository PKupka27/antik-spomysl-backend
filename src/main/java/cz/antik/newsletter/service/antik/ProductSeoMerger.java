package cz.antik.newsletter.service.antik;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.SeoLang;
import cz.antik.newsletter.model.antik.SeoTranslationSource;

/**
 * Null-safe sloučení SEO polí produktu při ukládání.
 *
 * <p>Stávající PUT /products a PUT /products/{id} přepisují celý dokument
 * (repository.save), přitom admin posílá jen hodnoty z formuláře. Aby se SEO
 * obsah neztratil, platí pro každé SEO pole: {@code null} v requestu = beze změny
 * (převezme se uložená hodnota). Smazání pole se dělá explicitně prázdnou
 * hodnotou ({@code ""}, {@code []}, {@code {}}).</p>
 *
 * <p>Metadata řídí server, hodnoty od klienta se ignorují:</p>
 * <ul>
 *   <li>{@code seoUpdatedAt} = „teď“, pokud se změnilo některé <b>české</b> SEO pole
 *       (podle něj job pozná, že je potřeba přeložit znovu);</li>
 *   <li>{@code seoTranslationSource[lang]} = MANUAL, pokud admin změnil některé
 *       SEO pole daného jazyka (en/de/fr) – job ho pak nepřepíše;</li>
 *   <li>{@code seoTranslatedAt} se vždy převezme z uloženého produktu (nastavuje jen job).</li>
 * </ul>
 * <p>{@code lastUpdated} dál řeší Spring auditing.</p>
 */
final class ProductSeoMerger {

    private ProductSeoMerger() {
    }

    /**
     * Doplní do {@code incoming} chybějící (null) SEO pole z {@code existing}
     * a nastaví metadata. {@code existing} může být null (nový produkt).
     */
    static void merge(ProductDAO incoming, ProductDAO existing, Instant now) {
        Map<String, SeoTranslationSource> source = new HashMap<>();
        if (existing != null && existing.getSeoTranslationSource() != null) {
            source.putAll(existing.getSeoTranslationSource());
        }

        if (existing == null) {
            boolean anyCzech = SeoLang.CZECH.stream().anyMatch(f -> f.get(incoming) != null);
            incoming.setSeoUpdatedAt(anyCzech ? now : null);
            incoming.setSeoTranslatedAt(null);
            for (SeoLang lang : SeoLang.values()) {
                if (lang.hasContent(incoming)) {
                    source.put(lang.key(), SeoTranslationSource.MANUAL);
                }
            }
        } else {
            boolean czechChanged = mergeFields(SeoLang.CZECH, incoming, existing);
            for (SeoLang lang : SeoLang.values()) {
                if (mergeFields(lang.fields(), incoming, existing)) {
                    source.put(lang.key(), SeoTranslationSource.MANUAL);
                }
            }
            if (incoming.getSeoSource() == null) {
                incoming.setSeoSource(existing.getSeoSource());
            }
            incoming.setSeoUpdatedAt(czechChanged ? now : existing.getSeoUpdatedAt());
            incoming.setSeoTranslatedAt(existing.getSeoTranslatedAt());
        }
        incoming.setSeoTranslationSource(source.isEmpty() ? null : source);
    }

    /** null pole převezme z existing; vrací true, pokud se některé poslané pole liší. */
    private static boolean mergeFields(List<SeoLang.Field<?>> fields, ProductDAO incoming, ProductDAO existing) {
        boolean changed = false;
        for (SeoLang.Field<?> f : fields) {
            if (f.get(incoming) == null) {
                f.copy(existing, incoming);
            } else if (!Objects.equals(f.get(incoming), f.get(existing))) {
                changed = true;
            }
        }
        return changed;
    }
}
