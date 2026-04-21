package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.artregional.dao.ARAuthorDAO;

public interface ARAuthorRepository extends MongoRepository<ARAuthorDAO, String>, ARAuthorCustomRepository {
}