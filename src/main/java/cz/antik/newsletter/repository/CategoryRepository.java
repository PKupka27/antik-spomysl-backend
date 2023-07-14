package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import cz.antik.newsletter.model.Category;

public interface CategoryRepository extends MongoRepository<Category, String> {
}
