package cz.antik.newsletter.repository.pofil;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;

public interface PFLCategoryRepository extends MongoRepository<PFLCategoryDAO, Integer> {

    List<PFLCategoryDAO> findByParentId(Integer parentId);

    Optional<PFLCategoryDAO> findFirstBySlug(String slug);

    List<PFLCategoryDAO> findAllBySlug(String slug);

    boolean existsByParentId(Integer parentId);

    long countByParentId(Integer parentId);
}
