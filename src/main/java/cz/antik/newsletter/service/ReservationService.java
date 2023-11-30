package cz.antik.newsletter.service;

import java.util.List;

import cz.antik.newsletter.model.Reservation;

public interface ReservationService {

    List<Reservation> getAllReservations();

    Reservation saveReservation(Reservation reservation);

}
