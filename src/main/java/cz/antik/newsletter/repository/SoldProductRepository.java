package cz.antik.newsletter.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.SoldProduct;

public interface SoldProductRepository extends MongoRepository<SoldProduct, String> {

    SoldProduct findByCustomId(String customId);

    @Query(value = "{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}", sort = "{'lastUpdated': -1}")
    Page<SoldProduct> findByNameOrId(String title, String customId, Pageable pageable);

    Page<SoldProduct> findByOrderByDateCreatedDesc(Pageable pageable);

}
