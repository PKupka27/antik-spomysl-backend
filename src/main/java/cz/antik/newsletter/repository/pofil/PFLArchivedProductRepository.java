package cz.antik.newsletter.repository.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLArchivedProductDAO;

public interface PFLArchivedProductRepository extends MongoRepository<PFLArchivedProductDAO, String> {

    Optional<PFLArchivedProductDAO> findByPofilId(Integer pofilId);

    Page<PFLArchivedProductDAO> findByAdminStatus(String adminStatus, Pageable pageable);

    Page<PFLArchivedProductDAO> findByAdminStatusAndTitleContainingIgnoreCase(String adminStatus, String title, Pageable pageable);

    Page<PFLArchivedProductDAO> findByTitleContainingIgnoreCase(String title, Pageable pageable);
}
