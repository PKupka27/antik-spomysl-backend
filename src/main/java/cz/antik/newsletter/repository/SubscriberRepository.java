package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

import cz.antik.newsletter.model.antik.SubscriberDAO;

@Repository
public interface SubscriberRepository extends MongoRepository<SubscriberDAO, String> {
    Optional<SubscriberDAO> findByEmail(String email);
}