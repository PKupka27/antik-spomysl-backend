package cz.antik.newsletter.repository.artregional;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARProductDAO;
import cz.antik.newsletter.model.artregional.dto.ARProductPageDTO;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
public class ARProductCustomRepositoryImpl implements ARProductCustomRepository {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Override
    public ARProductPageDTO filterProducts(ARProductFilterInput filterInput) {
        Query query = new Query();
        List<Criteria> criteriaList = new ArrayList<>();

        // Fulltext search (title)
        if (filterInput.getSearch() != null && !filterInput.getSearch().isBlank()) {
            criteriaList.add(Criteria.where("title").regex(filterInput.getSearch(), "i"));
        }

        // Categories
        if (filterInput.getCategoryIds() != null && !filterInput.getCategoryIds().isEmpty()) {
            List<ObjectId> categoryObjectIds = filterInput.getCategoryIds().stream()
                .map(ObjectId::new)
                .toList();

            criteriaList.add(Criteria.where("categories.$id").in(categoryObjectIds));
        }

// Subcategories
        if (filterInput.getSubcategoryIds() != null && !filterInput.getSubcategoryIds().isEmpty()) {
            List<ObjectId> subcategoryObjectIds = filterInput.getSubcategoryIds().stream()
                .map(ObjectId::new)
                .toList();

            criteriaList.add(Criteria.where("subcategories.$id").in(subcategoryObjectIds));
        }

// Techniques
        if (filterInput.getTechniqueIds() != null && !filterInput.getTechniqueIds().isEmpty()) {
            List<ObjectId> techniqueObjectIds = filterInput.getTechniqueIds().stream()
                .map(ObjectId::new)
                .toList();

            criteriaList.add(Criteria.where("techniques.$id").in(techniqueObjectIds));
        }


        // Combine all criteria
        if (!criteriaList.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteriaList.toArray(new Criteria[0])));
        }

        // Pagination
        int page = filterInput.getPage() - 1;
        int size = filterInput.getSize();
        long total = mongoTemplate.count(query, ARProductDAO.class);
        query.with(PageRequest.of(page, size));
        List<ARProductDAO> products = mongoTemplate.find(query, ARProductDAO.class);

        int totalPages = (int) Math.ceil((double) total / size);
        return new ARProductPageDTO(products, totalPages, page + 1);
    }
}