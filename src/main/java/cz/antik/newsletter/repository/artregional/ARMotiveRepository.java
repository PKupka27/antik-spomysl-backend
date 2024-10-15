package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.artregional.dao.ARMotiveDAO;

public interface ARMotiveRepository extends MongoRepository<ARMotiveDAO, String> {
}
