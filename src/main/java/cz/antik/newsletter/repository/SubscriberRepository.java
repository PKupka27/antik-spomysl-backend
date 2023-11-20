package cz.antik.newsletter.repository;

import cz.antik.newsletter.model.SubscriberDAO;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SubscriberRepository extends MongoRepository<SubscriberDAO, String> {
    Optional<SubscriberDAO> findByEmail(String email);
}
