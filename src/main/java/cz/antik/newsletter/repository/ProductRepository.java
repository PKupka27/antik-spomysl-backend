package cz.antik.newsletter.repository;


import cz.antik.newsletter.model.ProductDAO;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ProductRepository extends MongoRepository<ProductDAO, String> {

    List<ProductDAO> findByCategory(String category);
}
