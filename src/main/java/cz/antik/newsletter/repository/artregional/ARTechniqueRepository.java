package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.artregional.dao.ARTechniqueDAO;

public interface ARTechniqueRepository extends MongoRepository<ARTechniqueDAO, String> {

    Optional<ARTechniqueDAO> findByTitle(String title);
}