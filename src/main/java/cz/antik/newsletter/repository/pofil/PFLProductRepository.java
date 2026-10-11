package cz.antik.newsletter.repository.pofil;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;

public interface PFLProductRepository extends MongoRepository<PFLProductDAO, String>, PFLProductCustomRepository {

    Optional<PFLProductDAO> findByPofilId(Integer pofilId);

    List<PFLProductDAO> findByPofilIdIn(Collection<Integer> pofilIds);
}
