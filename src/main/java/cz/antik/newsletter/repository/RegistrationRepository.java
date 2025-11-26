package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.antik.RegistrationDAO;


public interface RegistrationRepository extends MongoRepository<RegistrationDAO, String> {

    Boolean existsByContactPersonEmail(String email);
}