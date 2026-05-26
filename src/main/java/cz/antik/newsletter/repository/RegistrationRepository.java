package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.antik.RegistrationDAO;


public interface RegistrationRepository extends MongoRepository<RegistrationDAO, String> {

    Boolean existsByContactPersonEmail(String email);

    Optional<RegistrationDAO> findByContactPersonEmail(String email);
}