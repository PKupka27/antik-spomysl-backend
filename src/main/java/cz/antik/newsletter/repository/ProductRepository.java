package cz.antik.newsletter.repository;


import cz.antik.newsletter.model.ProductDAO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

public interface ProductRepository extends MongoRepository<ProductDAO, String> {

    List<ProductDAO> findByCategory(String category);

    Page<ProductDAO> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    ProductDAO findByCustomId(String customId);

//    Page<ProductDAO> findAll(String title, Pageable pageable);

    @Query("{'$or': [{'title': ?0 }, {'customId': ?0 }]}")
    Page<ProductDAO> findByNameOrId(String title, Pageable pageable);

    @Query("{'categories': {'$in': ?0} }")
    Page<ProductDAO> findByCategory(String category, Pageable pageable);

    @Query("{'subcategories': {'$in': ?0} }")
    Page<ProductDAO> findBySubCategory(String subcategory, Pageable pageable);

//    Page<ProductDAO> findBySubcategoriesIn(String subcategory, Pageable pageable);

}
