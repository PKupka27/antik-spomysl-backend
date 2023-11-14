package cz.antik.newsletter.repository;

import cz.antik.newsletter.model.ProductDAO;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CurrencyRepository extends MongoRepository<ProductDAO, String> {

}
