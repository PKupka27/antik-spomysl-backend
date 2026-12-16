package cz.antik.newsletter.repository.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import cz.antik.newsletter.model.pofil.PFLProductFilterInput;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class PFLProductCustomRepositoryImpl implements PFLProductCustomRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<PFLProductDAO> search(PFLProductFilterInput f, Set<Integer> categoryIds, Pageable pageable) {
        final List<Criteria> and = new ArrayList<>();

        if (categoryIds != null && !categoryIds.isEmpty()) {
            // categoryIds array contains all ancestor category IDs — match any of them
            and.add(Criteria.where("categoryIds").in(categoryIds));
        }

        if (f.getIsAuction() != null) {
            and.add(Criteria.where("isAuction").is(f.getIsAuction()));
        }

        if (f.getQuery() != null && !f.getQuery().isBlank()) {
            String trimmed = f.getQuery().trim();
            // Diacritics-insensitive: "zelezny brod" matches "Železný Brod"
            String rx = PFLSearchRegex.build(trimmed);
            if (trimmed.matches("\\d{1,9}")) {
                // Pure number: match the public product number (pofilId, used in /postcard/{id})
                // and the legacy ident, plus text — consistent with the FE search box.
                int num = Integer.parseInt(trimmed);
                and.add(new Criteria().orOperator(
                    Criteria.where("pofilId").is(num),
                    Criteria.where("ident").is(num),
                    Criteria.where("title").regex(rx, "i"),
                    Criteria.where("description").regex(rx, "i")
                ));
            } else {
                and.add(new Criteria().orOperator(
                    Criteria.where("title").regex(rx, "i"),
                    Criteria.where("description").regex(rx, "i")
                ));
            }
        }

        // Cena v Kč (priceMin/priceMax v EUR převádí na Kč už PFLProductServiceImpl).
        if (f.getPriceMinCzk() != null || f.getPriceMaxCzk() != null) {
            Criteria priceC = Criteria.where("priceCzk");
            if (f.getPriceMinCzk() != null) priceC = priceC.gte(f.getPriceMinCzk());
            if (f.getPriceMaxCzk() != null) priceC = priceC.lte(f.getPriceMaxCzk());
            and.add(priceC);
        }

        if (f.getCondition() != null && !f.getCondition().isBlank()) {
            and.add(Criteria.where("condition").is(f.getCondition()));
        }

        if (f.getEra() != null && !f.getEra().isBlank()) {
            and.add(Criteria.where("era").is(f.getEra()));
        }

        // Only show FOR_SALE products (excludes sold/hidden products with adminStatus=None)
        and.add(Criteria.where("adminStatus").is("FOR_SALE"));

        // Only show in-stock products by default
        and.add(Criteria.where("stock").gt(0));

        Query query = new Query();
        if (!and.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(and.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, PFLProductDAO.class);

        // Sorting — apply explicitly; do NOT use query.with(pageable) which overrides sort
        String sort = f.getSort();
        if (sort != null) {
            switch (sort) {
                // priceCzk + pofilId pro stabilní stránkování při shodě ceny
                // (index pfl_sort_status_priceCzk / pfl_sort_cat_status_priceCzk se zakládá ručně v Atlasu)
                case "price_asc"    -> query.with(Sort.by(Sort.Order.asc("priceCzk"),  Sort.Order.asc("pofilId")));
                case "price_desc"   -> query.with(Sort.by(Sort.Order.desc("priceCzk"), Sort.Order.asc("pofilId")));
                case "title_asc"    -> query.with(Sort.by(Sort.Direction.ASC,  "title"));
                case "title_desc"   -> query.with(Sort.by(Sort.Direction.DESC, "title"));
                case "id_asc"       -> query.with(Sort.by(Sort.Direction.ASC,  "pofilId"));
                default             -> query.with(Sort.by(Sort.Direction.DESC, "insertedAt"));
            }
        } else {
            query.with(Sort.by(Sort.Direction.DESC, "insertedAt"));
        }

        // Paginate manually to preserve the sort set above
        query.skip((long) pageable.getPageNumber() * pageable.getPageSize());
        query.limit(pageable.getPageSize());
        List<PFLProductDAO> data = mongoTemplate.find(query, PFLProductDAO.class);
        return new PageImpl<>(data, pageable, total);
    }
}
