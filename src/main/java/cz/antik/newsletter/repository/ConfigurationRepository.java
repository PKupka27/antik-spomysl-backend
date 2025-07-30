package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.antik.ConfigurationDAO;

public interface ConfigurationRepository extends MongoRepository<ConfigurationDAO, String> {

    ConfigurationDAO findByKey(String key);
}