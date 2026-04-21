package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.artregional.dao.ARMotiveDAO;

public interface ARMotiveRepository extends MongoRepository<ARMotiveDAO, String>, ARMotiveCustomRepository {
    Optional<ARMotiveDAO> findByTitle(String title);
}