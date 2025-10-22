package cz.antik.newsletter.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;

public interface ProductRepository extends MongoRepository<ProductDAO, String> {

    List<ProductDAO> findByCategory(String category);

    List<ProductDAO> findByPlacementAndUsernameUpdateIgnoreCase(
        ProductPlacement productPlacement,
        String usernameUpdate
    );

    Set<ProductDAO> findByPlacement(ProductPlacement productPlacement);

    ProductDAO findByCustomId(String customId);

    ProductDAO findByCustomIdAndTitle(String customId, String title);

    @Query(value = "{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}", sort = "{'publicated': -1}")
    Page<ProductDAO> findByNameOrId(String title, String customId, Pageable pageable);

    @Query("{'$and': [{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}, {'status': {'$ne': ?2}}],}")
    Page<ProductDAO> findByNameOrIdAndStatusNot(String title, String customId, ProductStatus status, Pageable pageable);

    @Query(value = "{'$and': [{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}, {'status': {'$ne': ?2}}, {'placement': {'$ne': ?3}}],}", sort = "{'publicated': -1}")
    Page<ProductDAO> findByNameOrIdAndStatusNotAndPlacementNot(String title, String customId, ProductStatus status, ProductPlacement placement,
                                                               Pageable pageable);

    @Query(value = "{'categories': ?0 }", sort = "{'publicated': 1}")
    Page<ProductDAO> findByCategory(String categoryId, Pageable pageable);

    Page<ProductDAO> findByStatusNotInAndPlacementNotInAndCustomIdStartingWithOrderByCustomIdAsc(List<ProductStatus> statuses,
                                                                                                 List<ProductPlacement> placements, String prefix,
                                                                                                 Pageable pageable);

    @Query("{'$and': [{'categories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$ne': ?2}}]}")
    Page<ProductDAO> findByCategoryAndStatusNotAndPlacementNot(String categoryId, ProductStatus status, ProductPlacement placement, Pageable pageable);

    @Query(value = "{'$and': [{'categories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$ne': ?2}}]}", sort = "{'publicated': -1}")
    Page<ProductDAO> findByCategoryAndStatusNotAndPlacementNotOrderByPublicatedDesc(String categoryId, ProductStatus status, ProductPlacement placement,
                                                                                    Pageable pageable);

    @Query(value = "{'$and': [{'subcategories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$ne': ?2}}]}", sort = "{'publicated': -1}")
    Page<ProductDAO> findBySubCategoryAndStatusNotAndPlacementNot(String subcategory, ProductStatus status, ProductPlacement placement, Pageable pageable);

    @Query(value = "{'subcategories': ?0 }", sort = "{'publicated': 1}")
    Page<ProductDAO> findBySubCategory(String subcategory, Pageable pageable);

    Page<ProductDAO> findByStatus(ProductStatus status, Pageable pageable);

    Page<ProductDAO> findByStatusOrderByPublicatedDesc(ProductStatus status, Pageable pageable);

    Page<ProductDAO> findByUsernameCreationOrUsernameUpdateOrderByPublicatedDesc(String usernameCreation, String usernameUpdate, Pageable pageable);

    Page<ProductDAO> findByStatusAndPlacementNotIn(ProductStatus status, List<ProductPlacement> placement, Pageable pageable);

    Page<ProductDAO> findByStatusAndPlacementNotInOrderByPublicatedDesc(ProductStatus status, List<ProductPlacement> placement, Pageable pageable);

    List<ProductDAO> findFirst6ByOrderByPublicatedDesc();

    @Aggregation(pipeline = {
        "{'$match': {'categories': ?0, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}, 'customId': {'$ne': ?2 }}}",
        "{'$sort': {'publicated':  -1}}",
        "{'$limit':  ?1}"
    })
    List<ProductDAO> findFirst6ByCategoryOrderByPublicatedDesc(String category, int limit, String excludedProductId);

    Page<ProductDAO> findByOrderByPublicatedDesc(Pageable pageable);

    Page<ProductDAO> findByStatusNotInAndPlacementNotInOrderByPublicatedDesc(List<ProductStatus> statuses, List<ProductPlacement> placements,
                                                                             Pageable pageable);

    @Query(sort = "{'publicated': 1}")
    Page<ProductDAO> findByStatusNotInAndPlacementNotInOrderByCustomIdDesc(List<ProductStatus> statuses, List<ProductPlacement> placements, Pageable pageable);

    @Query("{'publicated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}}")
    List<ProductDAO> findNewsProducts(Instant weekBefore, Instant now);

    @Query("{'lastUpdated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['SOLD']}}")
    List<ProductDAO> findSoldProductsForLastWeek(Instant weekBefore, Instant now);

    @Query("{'$and': [{'publicated': {'$gte': ?0, '$lt': ?1}}, {'categories': ?2}, {'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}}]}")
    List<ProductDAO> findNewsProductsByCategory(Instant weekBefore, Instant now, String category);


    void deleteByCustomId(String customId);

    ProductDAO findTopByOrderByPublicatedDesc();

    List<ProductDAO> findByStatusAndLastUpdatedBefore(ProductStatus status, Instant date);

    Page<ProductDAO> findByPlacementOrderByPublicatedDesc(ProductPlacement productPlacement, Pageable paging);

    Optional<ProductDAO> findTopByCustomIdStartingWithOrderByCustomIdDesc(String prefix);

//    @Aggregation(pipeline = {
//        "{ $group: { _id: \"$customId\", count: { $sum: 1 } } }",
//        "{ $match: { count: { $gt: 1 } } }"
//    })
//    List<DuplicateCustomId> findDuplicateCustomIds();

    List<ProductDAO> findByCustomIdIn(List<String> customIds);

}