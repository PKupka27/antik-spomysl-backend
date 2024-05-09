package cz.antik.newsletter.service;

import java.util.List;

import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.ReservationAction;

public interface ReservationService {

    List<Reservation> getAllReservations();

    Reservation saveReservation(Reservation reservation);

    Reservation changeReservationStatus(Reservation reservation, ReservationAction action);
    void checkExpirationComingReservations();

    Reservation createNewReservation(Reservation reservation);
}
