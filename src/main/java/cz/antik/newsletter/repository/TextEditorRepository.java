package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import cz.antik.newsletter.model.antik.TextEditorDAO;


@Repository
public interface TextEditorRepository extends MongoRepository<TextEditorDAO, String> {

    TextEditorDAO findByKey(String key);

}