package cz.antik.newsletter.repository.pofil;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;

public interface PFLUserRepository extends MongoRepository<PFLUserDAO, Integer> {

    Optional<PFLUserDAO> findByEmail(String email);

    /** Case-insensitive lookup — handles legacy mixed-case emails stored before normalisation. */
    Optional<PFLUserDAO> findByEmailIgnoreCase(String email);

    Optional<PFLUserDAO> findByConfirmationToken(String confirmationToken);

    Optional<PFLUserDAO> findByPasswordResetToken(String passwordResetToken);

    long countByLoginCountGreaterThanEqual(int loginCount);
}
