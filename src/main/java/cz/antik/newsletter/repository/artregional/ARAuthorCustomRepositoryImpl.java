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

import cz.antik.newsletter.model.artregional.ARAuthorFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARAuthorDAO;
import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@Repository
@RequiredArgsConstructor
public class ARAuthorCustomRepositoryImpl implements ARAuthorCustomRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ARAuthorDAO> search(ARAuthorFilterInput f, Pageable pageable, Sort sort) {
        final List<Criteria> and = new ArrayList<>();

        // ---------- fulltext (contains) ----------
        if (f.getQ() != null && !f.getQ().isBlank()) {
            String rx = diacriticSensitiveRegex(f.getQ());
            Criteria cName = Criteria.where("name").regex(rx, "i");
            Criteria cSurname = Criteria.where("surname").regex(rx, "i");
            Criteria cDesc = Criteria.where("description").regex(rx, "i");
            and.add(new Criteria().orOperator(cName, cSurname, cDesc));
        }

        Query query = new Query();
        if (!and.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(and.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, ARAuthorDAO.class);

        // sorting + paging
        if (sort != null) query.with(sort);
        if (pageable != null) query.with(pageable);

        List<ARAuthorDAO> data = mongoTemplate.find(query, ARAuthorDAO.class);
        return new PageImpl<>(data, pageable, total);
    }
}