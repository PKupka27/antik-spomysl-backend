package cz.antik.newsletter.repository.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;

public interface PFLOrderRepository extends MongoRepository<PFLOrderDAO, String> {

    Optional<PFLOrderDAO> findByOrderNumber(String orderNumber);

    Page<PFLOrderDAO> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<PFLOrderDAO> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
}
