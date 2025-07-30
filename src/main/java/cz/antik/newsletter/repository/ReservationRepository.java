package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.antik.ReservationDAO;
import cz.antik.newsletter.model.antik.ReservationStatus;


public interface ReservationRepository extends MongoRepository<ReservationDAO, String> {

    void deleteBySurname(String surname);
    Optional<ReservationDAO> findByEmailIgnoreCaseAndStatus(String email, ReservationStatus reservationStatus);
    List<ReservationDAO> findByEmail(String email);

    @Query("{'endOfReservation': {'$gte': ?0, '$lt': ?1}, 'status': {'$in': ['CONFIRMED', 'WAITING_FOR_PAYMENT']}}")
    List<ReservationDAO> findReservationsExpiringTomorow(Instant start, Instant end);

    @Query(value = "{'status': {'$in': ?0}}", sort = "{'lastUpdated': -1}")
    List<ReservationDAO> findBystatusesIn(List<ReservationStatus> statuses);

    List<ReservationDAO> findByLastUpdatedBefore(Instant timestamp);

}