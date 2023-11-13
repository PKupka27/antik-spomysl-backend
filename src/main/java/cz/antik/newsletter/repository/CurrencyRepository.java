package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.ProductDAO;

public interface CurrencyRepository extends MongoRepository<ProductDAO, String> {

}
