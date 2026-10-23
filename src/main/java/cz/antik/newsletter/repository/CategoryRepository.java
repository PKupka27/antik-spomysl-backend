package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.antik.Category;

public interface CategoryRepository extends MongoRepository<Category, String> {

    Optional<Category> findByTitleAndParentIdIsNull(String title);

    List<Category> findByTitle(String title);

    Optional<Category> findByTitleAndParentIdNotNull(String title);

    Optional<Category> findByTitleAndParentId(String title, String parentId);

    @org.springframework.data.mongodb.repository.Query("{'titleEn': {'$ne': null}, '$or': [{'titleDe': null}, {'titleFr': null}]}")
    List<Category> findMissingDeOrFr();
}