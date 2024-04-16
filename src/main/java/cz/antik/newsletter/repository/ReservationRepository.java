package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.ReservationDAO;

public interface ReservationRepository extends MongoRepository<ReservationDAO, String> {

    void deleteBySurname(String surname);
}
