package cz.antik.newsletter.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.ProductStatus;

public interface ProductRepository extends MongoRepository<ProductDAO, String> {

    List<ProductDAO> findByCategory(String category);

    Set<ProductDAO> findByPlacement(ProductPlacement productPlacement);

    ProductDAO findByCustomId(String customId);

    @Query(value = "{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}", sort = "{'dateCreated': -1}")
    Page<ProductDAO> findByNameOrId(String title, String customId, Pageable pageable);

    @Query("{'$and': [{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}, {'status': {'$ne': ?2}}],}")
    Page<ProductDAO> findByNameOrIdAndStatusNot(String title, String customId, ProductStatus status, Pageable pageable);

    @Query(value = "{'$and': [{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}, {'status': {'$ne': ?2}}, {'placement': {'$ne': ?3}}],}", sort = "{'dateCreated': -1}")
    Page<ProductDAO> findByNameOrIdAndStatusNotAndPlacementNot(String title, String customId, ProductStatus status, ProductPlacement placement,
                                                               Pageable pageable);

    @Query(value = "{'categories': ?0 }", sort = "{'dateCreated': 1}")
    Page<ProductDAO> findByCategory(String categoryId, Pageable pageable);

    Page<ProductDAO> findByStatusNotInAndPlacementNotInAndCustomIdStartingWithOrderByCustomIdAsc(List<ProductStatus> statuses,
                                                                                                 List<ProductPlacement> placements, String prefix,
                                                                                                 Pageable pageable);

    @Query("{'$and': [{'categories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$ne': ?2}}]}")
    Page<ProductDAO> findByCategoryAndStatusNotAndPlacementNot(String categoryId, ProductStatus status, ProductPlacement placement, Pageable pageable);

    @Query(value = "{'$and': [{'categories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$ne': ?2}}]}", sort = "{'dateCreated': -1}")
    Page<ProductDAO> findByCategoryAndStatusNotAndPlacementNotOrderByDateCreatedDesc(String categoryId, ProductStatus status, ProductPlacement placement,
                                                                                     Pageable pageable);

    @Query(value = "{'$and': [{'subcategories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$ne': ?2}}]}", sort = "{'dateCreated': -1}")
    Page<ProductDAO> findBySubCategoryAndStatusNotAndPlacementNot(String subcategory, ProductStatus status, ProductPlacement placement, Pageable pageable);

    @Query(value = "{'subcategories': ?0 }", sort = "{'dateCreated': 1}")
    Page<ProductDAO> findBySubCategory(String subcategory, Pageable pageable);

    Page<ProductDAO> findByStatus(ProductStatus status, Pageable pageable);

    Page<ProductDAO> findByStatusOrderByDateCreatedDesc(ProductStatus status, Pageable pageable);

    Page<ProductDAO> findByUsernameCreationOrUsernameUpdateOrderByDateCreatedDesc(String usernameCreation, String usernameUpdate, Pageable pageable);

    Page<ProductDAO> findByStatusAndPlacementNotIn(ProductStatus status, List<ProductPlacement> placement, Pageable pageable);

    Page<ProductDAO> findByStatusAndPlacementNotInOrderByDateCreatedDesc(ProductStatus status, List<ProductPlacement> placement, Pageable pageable);

    List<ProductDAO> findFirst6ByOrderByDateCreatedDesc();

    @Aggregation(pipeline = {
        "{'$match': {'categories': ?0, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}, 'customId': {'$ne': ?2 }}}",
        "{'$sort': {'dateCreated':  -1}}",
        "{'$limit':  ?1}"
    })
    List<ProductDAO> findFirst6ByCategoryOrderByDateCreatedDesc(String category, int limit,  String excludedProductId);

    Page<ProductDAO> findByOrderByDateCreatedDesc(Pageable pageable);

    Page<ProductDAO> findByStatusNotInAndPlacementNotInOrderByDateCreatedDesc(List<ProductStatus> statuses, List<ProductPlacement> placements,
                                                                              Pageable pageable);

    @Query(sort = "{'dateCreated': 1}")
    Page<ProductDAO> findByStatusNotInAndPlacementNotInOrderByCustomIdDesc(List<ProductStatus> statuses, List<ProductPlacement> placements, Pageable pageable);

    @Query("{'dateCreated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}}")
    List<ProductDAO> findNewsProducts(Instant weekBefore, Instant now);

    @Query("{'lastUpdated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['SOLD']}}")
    List<ProductDAO> findSoldProductsForLastWeek(Instant weekBefore, Instant now);

    @Query("{'$and': [{'dateCreated': {'$gte': ?0, '$lt': ?1}}, {'categories': ?2}, {'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}}]}")
    List<ProductDAO> findNewsProductsByCategory(Instant weekBefore, Instant now, String category);


    void deleteByCustomId(String customId);

    ProductDAO findTopByOrderByDateCreatedDesc();

    List<ProductDAO> findByStatusAndLastUpdatedBefore(ProductStatus status, Instant date);

}
