package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.artregional.dao.ARProductDAO;

public interface ARProductRepository extends MongoRepository<ARProductDAO, String> {
}
