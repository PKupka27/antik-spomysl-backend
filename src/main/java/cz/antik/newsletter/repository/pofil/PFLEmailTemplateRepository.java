package cz.antik.newsletter.repository.pofil;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLEmailTemplateDAO;

public interface PFLEmailTemplateRepository extends MongoRepository<PFLEmailTemplateDAO, String> {

    Optional<PFLEmailTemplateDAO> findByKey(String key);

    List<PFLEmailTemplateDAO> findAllByOrderByTypeAscLabelAsc();
}
