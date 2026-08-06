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

import cz.antik.newsletter.model.antik.CustomerDAO;
import cz.antik.newsletter.model.payload.request.CustomerFilterRequest;

import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@Repository
@RequiredArgsConstructor
public class CustomerRepositoryImpl implements CustomerRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<CustomerDAO> search(CustomerFilterRequest filter, Pageable pageable, Sort sort) {
        final List<Criteria> and = new ArrayList<>();

        if (filter.getQ() != null && !filter.getQ().isBlank()) {
            String rx = diacriticSensitiveRegex(filter.getQ());
            and.add(new Criteria().orOperator(
                Criteria.where("email").regex(rx, "i"),
                Criteria.where("name").regex(rx, "i"),
                Criteria.where("surname").regex(rx, "i"),
                Criteria.where("phone").regex(rx, "i")
            ));
        }

        Query query = new Query();
        if (!and.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(and.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, CustomerDAO.class);

        if (sort != null) query.with(sort);
        if (pageable != null) query.with(pageable);

        List<CustomerDAO> data = mongoTemplate.find(query, CustomerDAO.class);
        return new PageImpl<>(data, pageable, total);
    }
}