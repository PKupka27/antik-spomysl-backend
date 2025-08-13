package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.antik.CustomerDAO;

public interface CustomerRepository extends MongoRepository<CustomerDAO, String> {
    Optional<CustomerDAO> findByEmailIgnoreCase(String email);
}