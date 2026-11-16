package cz.antik.newsletter.repository.pofil;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;

public interface PFLShippingConfigRepository extends MongoRepository<PFLShippingConfigDAO, String> {}
