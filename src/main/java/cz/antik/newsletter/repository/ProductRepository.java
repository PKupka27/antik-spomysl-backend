package cz.antik.newsletter.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;

public interface ProductRepository extends MongoRepository<ProductDAO, String>, ProductRepositoryCustom {

    List<ProductDAO> findByCategory(String category);

    List<ProductDAO> findByPlacementAndUsernameUpdateIgnoreCase(
        ProductPlacement productPlacement,
        String usernameUpdate
    );

    ProductDAO findByCustomId(String customId);

    ProductDAO findByCustomIdAndTitle(String customId, String title);

    @Query(value = "{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}", sort = "{'publicated': -1}")
    Page<ProductDAO> findByNameOrId(String title, String customId, Pageable pageable);

    @Query(value = "{'$and': ["
                   + "{'$or': [{'title': {'$regex': ?0, '$options': 'i'}}, {'customId': {'$regex': ?1, '$options': 'i'}}]}, "
                   + "{'status': {'$ne': ?2}}, "
                   + "{'placement': {'$nin': ?3}}"
                   + "]}", sort = "{'publicated': -1}")
    Page<ProductDAO> findByNameOrIdAndStatusNotAndPlacementNotIn(
        String title,
        String customId,
        ProductStatus status,
        List<ProductPlacement> placements,
        Pageable pageable);


    @Query(value = "{'categories': ?0 }", sort = "{'publicated': 1}")
    Page<ProductDAO> findByCategory(String categoryId, Pageable pageable);

    @Query(value = "{'$and': [{'categories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$nin': ?2}}]}", sort = "{'publicated': -1}")
    Page<ProductDAO> findByCategoryAndStatusNotAndPlacementNotInOrderByPublicatedDesc(String categoryId, ProductStatus status, List<ProductPlacement> placements,
                                                                                    Pageable pageable);

    @Query(value = "{'$and': [{'subcategories': ?0 }, {'status': {'$ne': ?1}}, {'placement': {'$nin': ?2}}]}", sort = "{'publicated': -1}")
    Page<ProductDAO> findBySubCategoryAndStatusNotAndPlacementNotIn(String subcategory, ProductStatus status, List<ProductPlacement> placements, Pageable pageable);

    @Query(value = "{'subcategories': ?0 }", sort = "{'publicated': 1}")
    Page<ProductDAO> findBySubCategory(String subcategory, Pageable pageable);

    Page<ProductDAO> findByStatusOrderByPublicatedDesc(ProductStatus status, Pageable pageable);

    Page<ProductDAO> findByUsernameCreationOrUsernameUpdateOrderByPublicatedDesc(String usernameCreation, String usernameUpdate, Pageable pageable);

    Page<ProductDAO> findByStatusAndPlacementNotInOrderByPublicatedDesc(ProductStatus status, List<ProductPlacement> placement, Pageable pageable);

    List<ProductDAO> findFirst6ByOrderByPublicatedDesc();

    @Aggregation(pipeline = {
        "{'$match': {'categories': ?0, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}, 'customId': {'$ne': ?2 }}}",
        "{'$sort': {'publicated':  -1}}",
        "{'$limit':  ?1}"
    })
    List<ProductDAO> findFirst6ByCategoryOrderByPublicatedDesc(String category, int limit, String excludedProductId);

    @Aggregation(pipeline = {
        "{'$match': {'categories': ?0, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}, 'placement': {'$nin': ['RENTAL']}, 'customId': {'$ne': ?2 }}}",
        "{'$sort': {'publicated':  -1}}",
        "{'$limit':  ?1}"
    })
    List<ProductDAO> findFirst6ByCategoryAndPlacementNotInOrderByPublicatedDesc(String category, int limit, String excludedProductId);

    Page<ProductDAO> findByOrderByPublicatedDesc(Pageable pageable);

    Page<ProductDAO> findByStatusNotInAndPlacementNotInOrderByPublicatedDesc(List<ProductStatus> statuses, List<ProductPlacement> placements,
                                                                             Pageable pageable);

    @Query("{'publicated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}, 'placement': {'$nin': ['RENTAL']}}")
    List<ProductDAO> findNewsProducts(Instant weekBefore, Instant now);

    @Query("{'lastUpdated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['SOLD']}}")
    List<ProductDAO> findSoldProductsForLastWeek(Instant weekBefore, Instant now);

    @Query("{'$and': [{'publicated': {'$gte': ?0, '$lt': ?1}}, {'categories': ?2}, {'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}}]}")
    List<ProductDAO> findNewsProductsByCategory(Instant weekBefore, Instant now, String category);

    ProductDAO findTopByOrderByPublicatedDesc();

    Optional<ProductDAO> findTopByCustomIdStartingWithOrderByPublicatedDesc(String prefix);

    List<ProductDAO> findByStatusAndLastUpdatedBefore(ProductStatus status, Instant date);

    Page<ProductDAO> findByPlacementOrderByPublicatedDesc(ProductPlacement productPlacement, Pageable paging);

    Optional<ProductDAO> findTopByCustomIdStartingWithOrderByCustomIdDesc(String prefix);

}