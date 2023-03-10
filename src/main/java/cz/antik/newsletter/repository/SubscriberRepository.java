package cz.antik.newsletter.repository;

import cz.antik.newsletter.model.SubscriberDAO;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SubscriberRepository extends MongoRepository<SubscriberDAO, String> {
}
