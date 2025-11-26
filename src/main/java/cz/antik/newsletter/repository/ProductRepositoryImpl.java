package cz.antik.newsletter.repository;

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

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class ProductRepositoryImpl implements ProductRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ProductDAO> search(ProductFilterRequest f, Pageable pageable, Sort sort) {
        final List<Criteria> and = new ArrayList<>();

        // ---------- visibility rules ----------
        // non-admin cannot see DRAFT
        if (!f.isFromAdmin()) {
            and.add(Criteria.where("status").ne(ProductStatus.DRAFT));
        }
        // anonymous users cannot see RENTAL
        if (!f.isFromAdmin() && !f.isLoggedIn()) {
            and.add(Criteria.where("placement").ne(ProductPlacement.RENTAL));
        }

        // ---------- fulltext (contains) ----------
        if (f.getQ() != null && !f.getQ().isBlank()) {
            String rx = diacriticSensitiveRegex(f.getQ()); // optional: keep your helper
            Criteria cTitle = Criteria.where("title").regex(rx, "i");
            Criteria cId    = Criteria.where("customId").regex(rx, "i");
            Criteria cDesc  = Criteria.where("description").regex(rx, "i");
            Criteria cKeywords  = Criteria.where("keywords").regex(rx, "i");
            and.add(new Criteria().orOperator(cTitle, cId, cDesc, cKeywords));
        }

        // ---------- filters (all optional) ----------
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
            // match ANY of provided categories (field is array)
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

        // === Similar products: category filter ===
        if (f.getCategory() != null && !f.getCategory().isBlank()) {
            and.add(Criteria.where("categories").is(f.getCategory()));
        }

        if (f.getExcludedCustomId() != null) {
            and.add(Criteria.where("customId").ne(f.getExcludedCustomId()));
        }

        Query query = new Query();
        if (!and.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(and.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, ProductDAO.class);

        // sorting + paging
        if (sort != null) query.with(sort);
        if (pageable != null) query.with(pageable);

        if (f.getLimit() != null) {
            query.limit(f.getLimit());
        }

        List<ProductDAO> data = mongoTemplate.find(query, ProductDAO.class);
        return new PageImpl<>(data, pageable, total);
    }

    private static boolean notEmpty(List<?> l) {
        return l != null && !l.isEmpty();
    }

    // keep your diacritic helper if you want smarter contains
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