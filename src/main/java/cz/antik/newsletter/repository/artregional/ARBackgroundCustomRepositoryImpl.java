package cz.antik.newsletter.repository.artregional;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import cz.antik.newsletter.model.artregional.ARBackgroundFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARBackgroundDAO;
import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@Repository
@RequiredArgsConstructor
public class ARBackgroundCustomRepositoryImpl implements ARBackgroundCustomRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ARBackgroundDAO> search(ARBackgroundFilterInput f, Pageable pageable, Sort sort) {
        final List<Criteria> and = new ArrayList<>();

        if (f.getQ() != null && !f.getQ().isBlank()) {
            String rx = diacriticSensitiveRegex(f.getQ());
            and.add(Criteria.where("title").regex(rx, "i"));
        }

        Query query = new Query();
        if (!and.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(and.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, ARBackgroundDAO.class);

        if (sort != null) query.with(sort);
        if (pageable != null) query.with(pageable);

        List<ARBackgroundDAO> data = mongoTemplate.find(query, ARBackgroundDAO.class);
        return new PageImpl<>(data, pageable, total);
    }
}
