package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.common.ScannerPasswordDAO;

public interface ScannerPasswordRepository extends MongoRepository<ScannerPasswordDAO, String> {

    ScannerPasswordDAO findFirstByOrderByDateCreatedDesc();
}