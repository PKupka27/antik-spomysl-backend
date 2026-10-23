package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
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

    List<ProductDAO> findFirst6ByOrderByPublicatedDesc();

    @Query("{'publicated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}, 'placement': {'$nin': ['RENTAL']}}")
    List<ProductDAO> findNewsProducts(Instant weekBefore, Instant now);

    @Query("{'lastUpdated': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['SOLD']}}")
    List<ProductDAO> findSoldProductsForLastWeek(Instant weekBefore, Instant now);

    @Query("{'$and': [{'publicated': {'$gte': ?0, '$lt': ?1}}, {'$or': [{'categories': ?2}, {'subcategories': ?2}]}, {'status': {'$in': ['FOR_SALE', 'BOOKED', 'LENT']}}]}")
    List<ProductDAO> findNewsProductsByCategory(Instant weekBefore, Instant now, String category);

    Optional<ProductDAO> findTopByCustomIdStartingWithOrderByPublicatedDesc(String prefix);

    List<ProductDAO> findByStatusAndLastUpdatedBefore(ProductStatus status, Instant date);

    List<ProductDAO> findByCustomIdBetween(String from, String to);

    @Query("{'titleEn': null, 'status': {'$nin': ['DRAFT']}}")
    List<ProductDAO> findUntranslated();

    @Query("{'titleEn': {'$ne': null}, '$or': [{'titleDe': null}, {'titleFr': null}], 'status': {'$nin': ['DRAFT']}}")
    List<ProductDAO> findMissingDeOrFr();
}