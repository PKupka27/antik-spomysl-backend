package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.SoldProduct;

public interface SoldProductRepository extends MongoRepository<SoldProduct, String> {
}
