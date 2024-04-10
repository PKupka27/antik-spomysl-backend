package cz.antik.newsletter.service;

import java.util.List;

import cz.antik.newsletter.model.Reservation;

public interface ReservationRepository {

    List<Reservation> getAllReservations();

    Reservation saveReservation(Reservation reservation);

    Reservation confirmReservation(Reservation reservation);

    void cancelReservation(String id);

}
