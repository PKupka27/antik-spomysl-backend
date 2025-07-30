package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.antik.ProductListDAO;

public interface ProductListRepository extends MongoRepository<ProductListDAO, String> {
}