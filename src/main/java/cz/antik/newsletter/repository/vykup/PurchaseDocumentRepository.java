package cz.antik.newsletter.repository.vykup;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.vykup.dao.PurchaseDocumentDAO;

public interface PurchaseDocumentRepository extends MongoRepository<PurchaseDocumentDAO, String> {
}
