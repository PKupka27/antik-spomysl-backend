package cz.antik.newsletter.repository;

import cz.antik.newsletter.model.ERole;
import cz.antik.newsletter.model.Role;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface RoleRepository extends MongoRepository<Role, String> {
    Optional<Role> findByName(ERole name);
}
