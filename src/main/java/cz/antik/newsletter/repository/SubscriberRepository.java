package cz.antik.newsletter.repository;

import cz.antik.newsletter.model.SubscriberDAO;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface SubscriberRepository extends MongoRepository<SubscriberDAO, String> {
    Optional<SubscriberDAO> findByEmail(String email);
}
