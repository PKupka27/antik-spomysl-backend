package cz.antik.newsletter.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.SeoTranslationSource;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;

public interface ProductRepositoryCustom {
    Page<ProductDAO> search(ProductFilterRequest filter, Pageable pageable, Sort sort);

    /**
     * Produkty čekající na překlad SEO: status != DRAFT, aspoň jedno neprázdné české SEO pole
     * a (seoTranslatedAt == null nebo seoUpdatedAt > seoTranslatedAt). Načítá jen SEO pole.
     */
    List<ProductDAO> findPendingSeoTranslation(int limit);

    /**
     * Zapíše {@code update} ($set jen SEO polí) pouze pokud se od načtení nezměnilo
     * seoUpdatedAt ani zdroj překladu u zapisovaných jazyků (optimistická kontrola).
     *
     * @param expectedSource klíč jazyka (en/de/fr) → zdroj při načtení (null = nenastaveno)
     * @return true, pokud se dokument zapsal; false = mezitím změněn, přeskočeno
     */
    boolean updateSeoTranslationIfUnchanged(String id, Instant expectedSeoUpdatedAt,
                                            Map<String, SeoTranslationSource> expectedSource, Update update);
}