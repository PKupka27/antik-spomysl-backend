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

import cz.antik.newsletter.model.artregional.ARMotiveFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARMotiveDAO;
import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@Repository
@RequiredArgsConstructor
public class ARMotiveCustomRepositoryImpl implements ARMotiveCustomRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ARMotiveDAO> search(ARMotiveFilterInput f, Pageable pageable, Sort sort) {
        final List<Criteria> and = new ArrayList<>();

        if (f.getQ() != null && !f.getQ().isBlank()) {
            String rx = diacriticSensitiveRegex(f.getQ());
            and.add(Criteria.where("title").regex(rx, "i"));
        }

        Query query = new Query();
        if (!and.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(and.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, ARMotiveDAO.class);

        if (sort != null) query.with(sort);
        if (pageable != null) query.with(pageable);

        List<ARMotiveDAO> data = mongoTemplate.find(query, ARMotiveDAO.class);
        return new PageImpl<>(data, pageable, total);
    }
}
