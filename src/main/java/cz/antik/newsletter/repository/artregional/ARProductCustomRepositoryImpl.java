package cz.antik.newsletter.repository.artregional;

import java.util.ArrayList;
import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARProductDAO;
import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@Repository
@RequiredArgsConstructor
public class ARProductCustomRepositoryImpl implements ARProductCustomRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ARProductDAO> search(ARProductFilterInput f, Pageable pageable, Sort sort) {
        final List<Criteria> and = new ArrayList<>();

        // ---------- fulltext (contains) ----------
        if (f.getQ() != null && !f.getQ().isBlank()) {
            String rx = diacriticSensitiveRegex(f.getQ());
            Criteria cTitle = Criteria.where("title").regex(rx, "i");
            Criteria cId    = Criteria.where("customId").regex(rx, "i");
            Criteria cDesc  = Criteria.where("description").regex(rx, "i");
            and.add(new Criteria().orOperator(cTitle, cId, cDesc));
        }

        // ---------- filters (all optional) ----------
        if (notEmpty(f.getAuthorIds())) {
            List<ObjectId> authorObjectIds = f.getAuthorIds().stream()
                .map(ObjectId::new)
                .toList();
            and.add(Criteria.where("author.$id").in(authorObjectIds));
        }

        if (notEmpty(f.getCategoryIds())) {
            List<ObjectId> categoryObjectIds = f.getCategoryIds().stream()
                .map(ObjectId::new)
                .toList();
            and.add(Criteria.where("categories.$id").in(categoryObjectIds));
        }

        if (notEmpty(f.getSubcategoryIds())) {
            List<ObjectId> subcategoryObjectIds = f.getSubcategoryIds().stream()
                .map(ObjectId::new)
                .toList();
            and.add(Criteria.where("subcategories.$id").in(subcategoryObjectIds));
        }

        if (notEmpty(f.getTechniqueIds())) {
            List<ObjectId> techniqueObjectIds = f.getTechniqueIds().stream()
                .map(ObjectId::new)
                .toList();
            and.add(Criteria.where("techniques.$id").in(techniqueObjectIds));
        }

        if (notEmpty(f.getStatuses())) {
            and.add(Criteria.where("statuses").in(f.getStatuses()));
        }

        if (f.getPriceFrom() != null || f.getPriceTo() != null) {
            Criteria priceC = Criteria.where("price");
            if (f.getPriceFrom() != null) priceC = priceC.gte(f.getPriceFrom());
            if (f.getPriceTo() != null)   priceC = priceC.lte(f.getPriceTo());
            and.add(priceC);
        }

        if (f.getUsernameCreation() != null && !f.getUsernameCreation().isBlank()) {
            and.add(Criteria.where("usernameCreation").is(f.getUsernameCreation()));
        }

        if (f.getUsernameUpdate() != null && !f.getUsernameUpdate().isBlank()) {
            and.add(Criteria.where("usernameUpdate").is(f.getUsernameUpdate()));
        }

        if (f.getExcludedCustomId() != null) {
            and.add(Criteria.where("customId").ne(f.getExcludedCustomId()));
        }

        Query query = new Query();
        if (!and.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(and.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, ARProductDAO.class);

        // sorting + paging
        if (sort != null) query.with(sort);
        if (pageable != null) query.with(pageable);

        List<ARProductDAO> data = mongoTemplate.find(query, ARProductDAO.class);
        return new PageImpl<>(data, pageable, total);
    }

    private static boolean notEmpty(List<?> l) {
        return l != null && !l.isEmpty();
    }
}