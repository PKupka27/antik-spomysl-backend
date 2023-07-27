package cz.antik.newsletter.repository;


import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

public interface ProductRepository extends MongoRepository<ProductDAO, String> {

    List<ProductDAO> findFirst6ByOrderByDateCreatedDesc();

    List<ProductDAO> findFirst6ByOrderByDateCreatedDescCategory(String category);

    List<ProductDAO> findByCategory(String category);

    Page<ProductDAO> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    ProductDAO findByCustomId(String customId);

//    Page<ProductDAO> findAll(String title, Pageable pageable);

    @Query("{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?0 ,'$options': 'i'}}]}")
    Page<ProductDAO> findByNameOrId(String title, Pageable pageable);


//    fruits: { $elemMatch: {name: "goodBanana"}}
    // kdyz nepujde melo by teoreticky jit
//        c.find( { "fruits.banana.name" : "goodBanana" } )
//    You would use $in when you have a list rather than a single value like:
//
//        c.find( { "fruits.banana.name" : { "$in" : [ "rottenBanana", "badBanada" ]  }  } )
//    You would use $elemMatch when wanting multiple condition to be true for the same element like:
//
//        c.find( { "fruits.banana" : { "$elemMatch" : { "name" : "goodBanana" , "rip
//    @Query("{'categories': {'$elemMatch': {'_id': {'$in': ?0}}} }")
    @Query("{'categories': ?0 }")

    Page<ProductDAO> findByCategory(String categoryId, Pageable pageable);

//    @Query("{'subcategories': {'$in': ?0} }")
    @Query("{'subcategories':  ?0 }")
    Page<ProductDAO> findBySubCategory(String subcategory, Pageable pageable);

    Page<ProductDAO> findByStatus(ProductStatus status, Pageable pageable);

//    Page<ProductDAO> findBySubcategoriesIn(String subcategory, Pageable pageable);

}
