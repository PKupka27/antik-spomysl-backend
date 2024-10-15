package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.artregional.dao.ARCategoryDAO;

public interface ARCategoryRepository extends MongoRepository<ARCategoryDAO, String> {

    Optional<ARCategoryDAO> findByTitleAndParentCategoryIsNull(String title);

    List<ARCategoryDAO> findByTitle(String title);

    Optional<ARCategoryDAO> findByTitleAndParentCategoryNotNull(String title);

    Optional<ARCategoryDAO> findByTitleAndParentCategory(String title, ARCategoryDAO parentCategory);
}
