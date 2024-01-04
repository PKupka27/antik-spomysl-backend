package cz.antik.newsletter.repository;

import cz.antik.newsletter.model.Category;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import java.util.List;

public interface CategoryRepository extends MongoRepository<Category, String> {

    Optional<Category> findByTitleAndParentIdIsNull(String title);

    List<Category> findByTitle(String title);

    Optional<Category> findByTitleAndParentIdNotNull(String title);

    Optional<Category> findByTitleAndParentId(String title, String parentId);
}
