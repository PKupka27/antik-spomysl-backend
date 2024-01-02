package cz.antik.newsletter.repository;

import cz.antik.newsletter.model.Category;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CategoryRepository extends MongoRepository<Category, String> {

    Category findByTitleAndParentIdIsNull(String title);

    Category findByTitleAndParentIdIsNotNull(String title);
}
