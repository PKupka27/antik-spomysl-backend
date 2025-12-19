package cz.antik.newsletter.repository.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.artregional.dao.ARProductDAO;

public interface ARProductRepository extends MongoRepository<ARProductDAO, String>, ARProductCustomRepository {

//    List<ARProductDAO> findByCategory(String category);

//    Set<ARProductDAO> findByPlacement(ProductPlacement productPlacement);

    @Query(value = "{'$or': [{'title': {'$regex' : ?0,'$options': 'i'} }, {'customId': {'$regex' : ?1 ,'$options': 'i'}}]}")
    Page<ARProductDAO> findByNameOrId(String title, String customId, Pageable pageable);

    ARProductDAO findByCustomId(String customId);
    ARProductDAO findByLegacyId(Long legacyId);

    Page<ARProductDAO> findByOrderByPublicatedDesc(Pageable pageable);
    Page<ARProductDAO> findByOrderByPriceDesc(Pageable pageable);

    Page<ARProductDAO> findByStatusNotInAndPlacementNotInOrderByPublicatedDesc(List<ProductStatus> statuses, List<ProductPlacement> placements,
                                                                             Pageable pageable);

    Page<ARProductDAO> findByStatusNotInOrderByPublicatedDesc(List<ProductStatus> statuses,
                                                                               Pageable pageable);
}