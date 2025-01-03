package cz.antik.newsletter.repository.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Set;

import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.model.artregional.dao.ARProductDAO;

public interface ARProductRepository extends MongoRepository<ARProductDAO, String> {

//    List<ARProductDAO> findByCategory(String category);

//    Set<ARProductDAO> findByPlacement(ProductPlacement productPlacement);

    ARProductDAO findByCustomId(String customId);
    ARProductDAO findByLegacyId(Long legacyId);

    Page<ARProductDAO> findByOrderByPublicatedDesc(Pageable pageable);
    Page<ARProductDAO> findByOrderByPriceDesc(Pageable pageable);

    Page<ARProductDAO> findByStatusNotInAndPlacementNotInOrderByPublicatedDesc(List<ProductStatus> statuses, List<ProductPlacement> placements,
                                                                             Pageable pageable);

    Page<ARProductDAO> findByStatusNotInOrderByPublicatedDesc(List<ProductStatus> statuses,
                                                                               Pageable pageable);
}