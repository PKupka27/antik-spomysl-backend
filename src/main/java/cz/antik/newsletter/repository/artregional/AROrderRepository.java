package cz.antik.newsletter.repository.artregional;

import org.springframework.data.mongodb.repository.MongoRepository;


import cz.antik.newsletter.model.artregional.dao.AROrderDAO;

public interface AROrderRepository extends MongoRepository<AROrderDAO, String> {
}