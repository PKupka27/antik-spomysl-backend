package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

import cz.antik.newsletter.model.common.ERole;
import cz.antik.newsletter.model.common.Role;

public interface RoleRepository extends MongoRepository<Role, String> {
    Optional<Role> findByName(ERole name);
}