package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.artregional.dao.ARBackgroundDAO;

public interface ARBackgroundRepository extends MongoRepository<ARBackgroundDAO, String>, ARBackgroundCustomRepository {
    Optional<ARBackgroundDAO> findByTitle(String title);
}