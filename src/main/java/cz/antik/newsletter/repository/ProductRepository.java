package cz.antik.newsletter.repository;


import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;

public interface ProductRepository extends MongoRepository<ProductDAO, String> {

    List<ProductDAO> findByCategory(String category);

    ProductDAO findByCustomId(String customId);

//    @Query("{'$or': [{'$text' : {'$search': ?0}}, {'customId': {'$regex' : ?0 ,'$options': 'i'}}]}")
    @Query("{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}")
//    @Query("{'$text' : {'$search': ?0}}")
    Page<ProductDAO> findByNameOrId(String title, String customId, Pageable pageable);

    @Query("{'categories': ?0 }")
    Page<ProductDAO> findByCategory(String categoryId, Pageable pageable);

    @Query("{'subcategories':  ?0 }")
    Page<ProductDAO> findBySubCategory(String subcategory, Pageable pageable);

    Page<ProductDAO> findByStatus(ProductStatus status, Pageable pageable);
    List<ProductDAO> findFirst6ByOrderByDateCreatedDesc();
    List<ProductDAO> findFirst6ByOrderByDateCreatedDescCategory(String category);

    Page<ProductDAO> findByOrderByDateCreatedDesc(Pageable pageable);

    @Query("{'dateCreated': {'$gte': ?0, '$lt': ?1} }")
    List<ProductDAO> findNewsProducts(Instant weekBefore, Instant now);

    @Query("{'$and': [{'dateCreated': {'$gte': ?0, '$lt': ?1} }, {'categories': ?2 }]}")
    List<ProductDAO> findNewsProductsByCategory(Instant weekBefore, Instant now, String category);

    void deleteByCustomId(String customId);

    ProductDAO findTopByOrderByCustomIdDesc();
    ProductDAO findTopByOrderByCustomIdAsc();
}
